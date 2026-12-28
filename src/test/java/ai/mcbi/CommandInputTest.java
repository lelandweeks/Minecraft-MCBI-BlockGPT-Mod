package ai.mcbi;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CommandInputTest {
  @Test
  void historyAloneIsTheJournalCommand() {
    assertEquals(new CommandInput.ShowJournal(), CommandInput.parse("history"));
  }

  @Test
  void historyWithSurroundingSpacesIsTheJournalCommand() {
    assertEquals(new CommandInput.ShowJournal(), CommandInput.parse(" history "));
  }

  @Test
  void historyFollowedByMoreWordsIsAQuestion() {
    assertEquals(
        new CommandInput.Ask("history of minecraft?"), CommandInput.parse("history of minecraft?"));
  }

  @Test
  void otherInputIsAQuestion() {
    assertEquals(
        new CommandInput.Ask("how do I find ancient debris"),
        CommandInput.parse("how do I find ancient debris"));
  }

  @Test
  void eachCommandWordAloneRunsItsCommand() {
    assertEquals(new CommandInput.ShowStructures(), CommandInput.parse("structures"));
    assertEquals(new CommandInput.ShowDeath(), CommandInput.parse(" death "));
    assertEquals(new CommandInput.ShowPlaces(), CommandInput.parse("places"));
    assertEquals(new CommandInput.OpenSettings(), CommandInput.parse("settings"));
    assertEquals(new CommandInput.SignIn(), CommandInput.parse("signin"));
    assertEquals(new CommandInput.SignOut(), CommandInput.parse("signout"));
  }

  @Test
  void aCommandWordFollowedByMoreTextIsAQuestion() {
    assertEquals(
        new CommandInput.Ask("structures near me"), CommandInput.parse("structures near me"));
    assertEquals(new CommandInput.Ask("death messages"), CommandInput.parse("death messages"));
    assertEquals(new CommandInput.Ask("places to build"), CommandInput.parse("places to build"));
  }

  @Test
  void aCommandWordInAnotherCaseIsAQuestion() {
    assertEquals(new CommandInput.Ask("Structures"), CommandInput.parse("Structures"));
    assertEquals(new CommandInput.Ask("DEATH"), CommandInput.parse("DEATH"));
    assertEquals(new CommandInput.Ask("History"), CommandInput.parse("History"));
  }

  @Test
  void theCommandWordsOf020ForTheHistoryAreQuestions() {
    assertEquals(new CommandInput.Ask("memory"), CommandInput.parse("memory"));
    assertEquals(new CommandInput.Ask("journal"), CommandInput.parse("journal"));
  }
}
