package ai.mcbi;

// What follows /mcbi. A command word alone runs its command, matched exactly; with more words, or
// in another letter case, it is a question.
public sealed interface CommandInput {
  String JOURNAL = "journal";
  String STRUCTURES = "structures";
  String DEATH = "death";

  record ShowJournal() implements CommandInput {}

  record ShowStructures() implements CommandInput {}

  record ShowDeath() implements CommandInput {}

  record Ask(String question) implements CommandInput {}

  static CommandInput parse(String input) {
    final String text = input.strip();
    return switch (text) {
      case JOURNAL -> new ShowJournal();
      case STRUCTURES -> new ShowStructures();
      case DEATH -> new ShowDeath();
      default -> new Ask(text);
    };
  }
}
