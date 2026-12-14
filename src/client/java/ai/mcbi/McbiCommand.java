package ai.mcbi;

import ai.mcbi.ask.AskCommand;
import ai.mcbi.journal.JournalCommand;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

// One greedy argument, since a literal journal node would also claim questions that start with it.
public final class McbiCommand {
  private static final String INPUT_ARGUMENT = "question";

  private final AskCommand ask;
  private final JournalCommand journal;

  public McbiCommand(AskCommand ask, JournalCommand journal) {
    this.ask = ask;
    this.journal = journal;
  }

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
      case CommandInput.ShowJournal showJournal -> journal.show(source);
      case CommandInput.Ask question -> ask.ask(source, question.question());
    };
  }
}
