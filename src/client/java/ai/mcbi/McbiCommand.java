package ai.mcbi;

import ai.mcbi.account.AccountLink;
import ai.mcbi.answers.WorldAnswers;
import ai.mcbi.ask.AskCommand;
import ai.mcbi.journal.JournalCommand;
import ai.mcbi.settings.Settings;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

// One greedy argument, since a literal node for a command word would also claim questions that
// start with it.
public record McbiCommand(
    AskCommand ask,
    JournalCommand journal,
    WorldAnswers worldAnswers,
    Settings settings,
    AccountLink account) {
  private static final String INPUT_ARGUMENT = "question";

  public void register() {
    ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) ->
        dispatcher.register(
            ClientCommands.literal("mcbi")
                .then(
                    ClientCommands.argument(INPUT_ARGUMENT, StringArgumentType.greedyString())
                        .executes(this::run))));
  }

  private int run(CommandContext<FabricClientCommandSource> context) {
    final FabricClientCommandSource source = context.getSource();
    return switch (CommandInput.parse(StringArgumentType.getString(context, INPUT_ARGUMENT))) {
      case CommandInput.ShowJournal showJournal -> succeed(journal::show);
      case CommandInput.ShowStructures showStructures -> succeed(worldAnswers::showStructures);
      case CommandInput.ShowDeath showDeath -> succeed(worldAnswers::showDeath);
      case CommandInput.ShowPlaces showPlaces -> succeed(worldAnswers::showPlaces);
      case CommandInput.OpenSettings openSettings -> succeed(settings::openFromCommand);
      case CommandInput.SignIn signIn -> succeed(account::signIn);
      case CommandInput.SignOut signOut -> succeed(account::signOut);
      case CommandInput.Ask question -> ask.ask(source, question.question());
    };
  }

  private static int succeed(Runnable command) {
    command.run();
    return Command.SINGLE_SUCCESS;
  }
}
