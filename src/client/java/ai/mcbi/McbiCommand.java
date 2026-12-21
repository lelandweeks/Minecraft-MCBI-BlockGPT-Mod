package ai.mcbi;

import ai.mcbi.account.AccountLink;
import ai.mcbi.answers.WorldAnswers;
import ai.mcbi.ask.AskCommand;
import ai.mcbi.journal.JournalCommand;
import ai.mcbi.settings.Settings;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

// One greedy argument, since a literal node for a command word would also claim questions that
// start with it.
public final class McbiCommand {
  private static final String NAME = "mcbi";
  private static final String SHORT_NAME = "bi";
  private static final String INPUT_ARGUMENT = "question";

  private final Targets targets;

  public McbiCommand(Targets targets) {
    this.targets = targets;
  }

  public void register() {
    ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> {
      dispatcher.register(command(NAME));
      dispatcher.register(command(SHORT_NAME));
    });
  }

  private LiteralArgumentBuilder<FabricClientCommandSource> command(String name) {
    return LiteralArgumentBuilder.<FabricClientCommandSource>literal(name)
        .then(
            RequiredArgumentBuilder.<FabricClientCommandSource, String>argument(
                    INPUT_ARGUMENT, StringArgumentType.greedyString())
                .executes(this::run));
  }

  private int run(CommandContext<FabricClientCommandSource> context) {
    final FabricClientCommandSource source = context.getSource();
    return switch (CommandInput.parse(StringArgumentType.getString(context, INPUT_ARGUMENT))) {
      case CommandInput.ShowJournal showJournal -> succeed(targets.journal()::show);
      case CommandInput.ShowStructures showStructures ->
          succeed(targets.worldAnswers()::showStructures);
      case CommandInput.ShowDeath showDeath -> succeed(targets.worldAnswers()::showDeath);
      case CommandInput.ShowPlaces showPlaces -> succeed(targets.worldAnswers()::showPlaces);
      case CommandInput.OpenSettings openSettings -> succeed(targets.settings()::openFromCommand);
      case CommandInput.SignIn signIn -> succeed(targets.account()::signIn);
      case CommandInput.SignOut signOut -> succeed(targets.account()::signOut);
      case CommandInput.Ask question -> targets.ask().ask(source, question.question());
    };
  }

  private static int succeed(Runnable command) {
    command.run();
    return Command.SINGLE_SUCCESS;
  }

  public record Targets(
      AskCommand ask,
      JournalCommand journal,
      WorldAnswers worldAnswers,
      Settings settings,
      AccountLink account) {}
}
