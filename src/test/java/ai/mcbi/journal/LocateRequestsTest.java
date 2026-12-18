package ai.mcbi.journal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class LocateRequestsTest {
  private static final String OVERWORLD = "minecraft:overworld";

  private final LocateRequests requests = new LocateRequests();

  @Test
  void anAnswerToThePlayersOwnLocateIsTakenOnce() {
    requests.commandSent("locate structure minecraft:fortress", OVERWORLD);

    assertTrue(requests.takeAnswer(answer("minecraft:fortress")));
    assertFalse(requests.takeAnswer(answer("minecraft:fortress")));
  }

  @Test
  void theNamespaceMayBeLeftOut() {
    requests.commandSent("minecraft:locate structure fortress", OVERWORLD);
    requests.commandSent("locate structure #village", OVERWORLD);

    assertTrue(requests.takeAnswer(answer("minecraft:fortress")));
    assertTrue(requests.takeAnswer(answer("#minecraft:village")));
  }

  @Test
  void anAnswerForAnotherStructureIsNotTaken() {
    requests.commandSent("locate structure minecraft:mansion", OVERWORLD);

    assertFalse(requests.takeAnswer(answer("minecraft:fortress")));
    assertFalse(requests.takeAnswer(answer("#minecraft:mansion")));
  }

  @Test
  void anyOtherCommandEndsTheWait() {
    for (String other :
        List.of(
            "execute in minecraft:the_nether run locate structure minecraft:fortress",
            "say hello",
            "locate biome minecraft:plains",
            "locate",
            "")) {
      requests.commandSent("locate structure minecraft:fortress", OVERWORLD);
      requests.commandSent(other, OVERWORLD);

      assertFalse(requests.takeAnswer(answer("minecraft:fortress")), other);
    }
  }

  @Test
  void anAnswerInAnotherDimensionThanTheOneAskedInIsNotTaken() {
    requests.commandSent("locate structure minecraft:fortress", "minecraft:the_nether");

    assertFalse(requests.takeAnswer(answer("minecraft:fortress")));
  }

  @Test
  void aFailedSearchEndsTheWaitForThatStructureOnly() {
    requests.commandSent("locate structure minecraft:mansion", OVERWORLD);
    requests.commandSent("locate structure minecraft:fortress", OVERWORLD);

    requests.searchFailed("minecraft:mansion");

    assertFalse(requests.takeAnswer(answer("minecraft:mansion")));
    assertTrue(requests.takeAnswer(answer("minecraft:fortress")));
  }

  private static LocatedStructure answer(String id) {
    return new LocatedStructure(
        Instant.parse("2026-12-13T10:15:30Z"), id, OVERWORLD, 0, 0, LocateSource.LOCATE);
  }
}
