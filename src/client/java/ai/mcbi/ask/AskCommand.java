package ai.mcbi.ask;

import ai.mcbi.account.AccountState;
import ai.mcbi.account.Credentials;
import ai.mcbi.net.Site;
import ai.mcbi.port.ClientGameCalls;
import ai.mcbi.share.PlayerDetails;
import ai.mcbi.share.WorldDetails;
import com.mojang.brigadier.Command;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

public final class AskCommand {
  private static final Duration ONE_MINUTE = Duration.ofMinutes(1);
  private static final long SECONDS_PER_MINUTE = 60;

  private final OracleClient oracle;
  private final Site site;
  // Runs on the client thread.
  private final Consumer<WorldAction> worldActions;
  private final AccountState account;
  // Read and written on the client thread only.
  private boolean isAsking;

  public AskCommand(
      OracleClient oracle, Site site, Consumer<WorldAction> worldActions, AccountState account) {
    this.oracle = oracle;
    this.site = site;
    this.worldActions = worldActions;
    this.account = account;
  }

  public int ask(FabricClientCommandSource source, String question) {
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
    final WorldDetails details = PlayerDetails.read(source.getPlayer());
    final Optional<String> token =
        account.credentials().filter(linked -> site.canSendSecrets()).map(Credentials::token);
    isAsking = true;
    source.sendFeedback(Component.translatable("mcbi.ask.asking").withStyle(ChatFormatting.GRAY));
    Thread.ofVirtual()
        .name("mcbi-ask")
        .start(() -> {
          final AskOutcome outcome =
              token.isPresent()
                  ? oracle.askWhole(question, details, token.get())
                  : oracle.askFirstParagraph(question, details);
          Minecraft.getInstance().execute(() -> show(question, outcome));
        });
    return Command.SINGLE_SUCCESS;
  }

  private void show(String question, AskOutcome outcome) {
    isAsking = false;
    switch (outcome) {
      case AskOutcome.Answered answered -> {
        ClientGameCalls.showInChat(Component.literal(answered.paragraph()));
        ClientGameCalls.showInChat(fullAnswerLink(answerUri(question, answered.answerId())));
        ClientGameCalls.showInChat(
            Component.translatable("mcbi.ask.see_whole_answers").withStyle(ChatFormatting.GRAY));
      }
      case AskOutcome.AnsweredWhole answered -> {
        for (String paragraph : answered.paragraphs()) {
          ClientGameCalls.showInChat(Component.literal(paragraph));
        }
        if (answered.hasPictures()) {
          ClientGameCalls.showInChat(fullAnswerLink(answerUri(question, answered.answerId())));
        }
      }
      case AskOutcome.Acted acted -> worldActions.accept(acted.action());
      case AskOutcome.Failed failed ->
          ClientGameCalls.showInChat(failureMessage(failed).withStyle(ChatFormatting.RED));
    }
  }

  private URI answerUri(String question, Optional<String> answerId) {
    return answerId.map(site::answerUri).orElseGet(() -> site.askUri(question));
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
    // Rounded up so the player never tries again before the site allows it.
    final long minutes = Math.ceilDiv(retryAfter.toSeconds(), SECONDS_PER_MINUTE);
    return Component.translatable("mcbi.ask.failure.rate_limited_minutes", minutes);
  }
}
