package ai.mcbi;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CommandInputTest {
  @Test
  void journalAloneIsTheJournalCommand() {
    assertEquals(new CommandInput.ShowJournal(), CommandInput.parse("journal"));
  }

  @Test
  void journalWithSurroundingSpacesIsTheJournalCommand() {
    assertEquals(new CommandInput.ShowJournal(), CommandInput.parse(" journal "));
  }

  @Test
  void journalFollowedByMoreWordsIsAQuestion() {
    assertEquals(
        new CommandInput.Ask("journal entries in minecraft?"),
        CommandInput.parse("journal entries in minecraft?"));
  }

  @Test
  void otherInputIsAQuestion() {
    assertEquals(
        new CommandInput.Ask("how do I find ancient debris"),
        CommandInput.parse("how do I find ancient debris"));
  }
}
