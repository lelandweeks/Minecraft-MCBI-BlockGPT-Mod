package ai.mcbi;

// What follows /mcbi. The journal command is the word journal alone; with more words, a question.
public sealed interface CommandInput {
  String JOURNAL = "journal";

  record ShowJournal() implements CommandInput {}

  record Ask(String question) implements CommandInput {}

  static CommandInput parse(String input) {
    final String text = input.strip();
    return JOURNAL.equals(text) ? new ShowJournal() : new Ask(text);
  }
}
