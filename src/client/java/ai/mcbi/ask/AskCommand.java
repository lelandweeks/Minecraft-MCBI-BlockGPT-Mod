package ai.mcbi.ask;

import ai.mcbi.net.Site;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.net.URI;
import java.time.Duration;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/** {@code /mcbi <question>}: a client command, so the server never sees it. */
public final class AskCommand {
  private static final String QUESTION_ARGUMENT = "question";
  private static final Duration ONE_MINUTE = Duration.ofMinutes(1);
  private static final long SECONDS_PER_MINUTE = 60;

  private final OracleClient oracle;
  private final Site site;
  // Read and written on the client thread only.
  private boolean isAsking;

  public AskCommand(OracleClient oracle, Site site) {
    this.oracle = oracle;
    this.site = site;
  }

  public void register() {
    ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) ->
        dispatcher.register(
            ClientCommands.literal("mcbi")
                .then(
                    ClientCommands.argument(QUESTION_ARGUMENT, StringArgumentType.greedyString())
                        .executes(this::ask))));
  }

  private int ask(CommandContext<FabricClientCommandSource> context) {
    final FabricClientCommandSource source = context.getSource();
    final String question = StringArgumentType.getString(context, QUESTION_ARGUMENT).strip();
    if (isAsking) {
      source.sendError(Component.translatable("mcbi.ask.still_answering"));
      return 0;
    }
    if (question.isEmpty()) {
      source.sendError(Component.translatable(Failure.QUESTION_MISSING.langKey()));
      return 0;
    }
    if (question.length() > OracleClient.QUESTION_MAX_CHARS) {
      source.sendError(
          Component.translatable(Failure.TOO_LONG.langKey(), OracleClient.QUESTION_MAX_CHARS));
      return 0;
    }
    isAsking = true;
    source.sendFeedback(Component.translatable("mcbi.ask.asking").withStyle(ChatFormatting.GRAY));
    Thread.ofVirtual()
        .name("mcbi-ask")
        .start(() -> {
          final AskOutcome outcome = oracle.ask(question);
          Minecraft.getInstance().execute(() -> show(question, outcome));
        });
    return Command.SINGLE_SUCCESS;
  }

  private void show(String question, AskOutcome outcome) {
    isAsking = false;
    final ChatComponent chat = Minecraft.getInstance().gui.hud.getChat();
    switch (outcome) {
      case AskOutcome.Answered answered -> {
        chat.addClientSystemMessage(Component.literal(answered.paragraph()));
        chat.addClientSystemMessage(fullAnswerLink(fullAnswerUri(question, answered)));
      }
      case AskOutcome.Failed failed ->
          chat.addClientSystemMessage(failureMessage(failed).withStyle(ChatFormatting.RED));
    }
  }

  // Without an id, from an older mcbi.ai, the link asks the question again.
  private URI fullAnswerUri(String question, AskOutcome.Answered answered) {
    return answered.answerId().map(site::answerUri).orElseGet(() -> site.askUri(question));
  }

  private static Component fullAnswerLink(URI uri) {
    return Component.translatable("mcbi.ask.full_answer")
        .withStyle(style ->
            style
                .withColor(ChatFormatting.AQUA)
                .withUnderlined(true)
                .withClickEvent(new ClickEvent.OpenUrl(uri))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(uri.toString()))));
  }

  private static MutableComponent failureMessage(AskOutcome.Failed failed) {
    if (failed.failure() != Failure.RATE_LIMITED) {
      return Component.translatable(failed.failure().langKey());
    }
    final Duration retryAfter = failed.retryAfter().orElse(ONE_MINUTE);
    if (retryAfter.compareTo(ONE_MINUTE) <= 0) {
      return Component.translatable("mcbi.ask.failure.rate_limited_soon");
    }
    // Rounded up, so the time named is never earlier than the site will take a question again.
    final long minutes = Math.ceilDiv(retryAfter.toSeconds(), SECONDS_PER_MINUTE);
    return Component.translatable("mcbi.ask.failure.rate_limited_minutes", minutes);
  }
}
