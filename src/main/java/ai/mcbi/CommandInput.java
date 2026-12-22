package ai.mcbi;

// What follows /mcbi or /bi. A command word alone runs its command, matched exactly; with more
// words, or in another letter case, it is a question.
public sealed interface CommandInput {
  String MEMORY = "memory";
  // Does what MEMORY does. Left out of the README.
  String JOURNAL = "journal";
  String STRUCTURES = "structures";
  String DEATH = "death";
  String PLACES = "places";
  String SETTINGS = "settings";
  String SIGNIN = "signin";
  String SIGNOUT = "signout";

  record ShowJournal() implements CommandInput {}

  record ShowStructures() implements CommandInput {}

  record ShowDeath() implements CommandInput {}

  record ShowPlaces() implements CommandInput {}

  record OpenSettings() implements CommandInput {}

  record SignIn() implements CommandInput {}

  record SignOut() implements CommandInput {}

  record Ask(String question) implements CommandInput {}

  static CommandInput parse(String input) {
    final String text = input.strip();
    return switch (text) {
      case MEMORY, JOURNAL -> new ShowJournal();
      case STRUCTURES -> new ShowStructures();
      case DEATH -> new ShowDeath();
      case PLACES -> new ShowPlaces();
      case SETTINGS -> new OpenSettings();
      case SIGNIN -> new SignIn();
      case SIGNOUT -> new SignOut();
      default -> new Ask(text);
    };
  }
}
