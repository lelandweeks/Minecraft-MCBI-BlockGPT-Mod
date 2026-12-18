package ai.mcbi.places;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// Answers written from mcbi.ai's contract.
class PlaceNamesJsonTest {
  private static final Optional<PlaceName> MAIN_BASE =
      Optional.of(new PlaceName("Main base", PlaceKind.BASE));

  @Test
  void readsOneNamePerPlaceInOrder() {
    assertEquals(
        new PlaceNamesAnswer.Named(
            List.of(MAIN_BASE, Optional.of(new PlaceName("Steve's mine-2", PlaceKind.MINE)))),
        parse(
            200,
            "{\"names\": [{\"name\": \"Main base\", \"kind\": \"base\"},"
                + " {\"name\": \"Steve's mine-2\", \"kind\": \"mine\"}]}",
            2));
  }

  @Test
  void aNameOrKindOutsideTheRulesLeavesOnlyThatPlaceUnnamed() {
    for (String bad :
        List.of(
            "{\"name\": \"A name of twenty-five cha\", \"kind\": \"base\"}",
            "{\"name\": \"\", \"kind\": \"base\"}",
            "{\"name\": \" \", \"kind\": \"base\"}",
            "{\"name\": \"Base\\nTwo\", \"kind\": \"base\"}",
            "{\"name\": \"§cBase\", \"kind\": \"base\"}",
            "{\"name\": \"Base!\", \"kind\": \"base\"}",
            "{\"name\": 7, \"kind\": \"base\"}",
            "{\"name\": \"Base\", \"kind\": \"castle\"}",
            "{\"name\": \"Base\", \"kind\": \"Base\"}",
            "{\"name\": \"Base\"}",
            "null",
            "\"Base\"")) {
      assertEquals(
          new PlaceNamesAnswer.Named(List.of(Optional.empty(), MAIN_BASE)),
          parse(
              200, "{\"names\": [" + bad + ", {\"name\": \"Main base\", \"kind\": \"base\"}]}", 2),
          bad);
    }
  }

  @Test
  void aNameOfTwentyFourCharactersIsKept() {
    final String name = "A name of twenty-four ch";

    assertEquals(
        new PlaceNamesAnswer.Named(List.of(Optional.of(new PlaceName(name, PlaceKind.OTHER)))),
        parse(200, "{\"names\": [{\"name\": \"" + name + "\", \"kind\": \"other\"}]}", 1));
  }

  @Test
  void aListOfTheWrongLengthGivesNoNames() {
    final String one = "{\"names\": [{\"name\": \"Main base\", \"kind\": \"base\"}]}";

    assertEquals(new PlaceNamesAnswer.Failed(), parse(200, one, 2));
    assertEquals(new PlaceNamesAnswer.Failed(), parse(200, "{\"names\": []}", 1));
    assertEquals(new PlaceNamesAnswer.Failed(), parse(200, "{\"names\": \"Main base\"}", 1));
    assertEquals(new PlaceNamesAnswer.Failed(), parse(200, "{}", 1));
    assertEquals(new PlaceNamesAnswer.Failed(), parse(200, "<html></html>", 1));
  }

  @Test
  void onlyA401SaysTheTokenNoLongerWorks() {
    assertEquals(
        new PlaceNamesAnswer.TokenInvalid(), parse(401, "{\"error\": \"token-invalid\"}", 1));
    assertEquals(new PlaceNamesAnswer.Failed(), parse(429, "{\"error\": \"rate-limited\"}", 1));
    assertEquals(new PlaceNamesAnswer.Failed(), parse(429, "{\"error\": \"limit-reached\"}", 1));
    assertEquals(new PlaceNamesAnswer.Failed(), parse(503, "{\"error\": \"unavailable\"}", 1));
    assertEquals(new PlaceNamesAnswer.Failed(), parse(404, "<html></html>", 1));
  }

  private static PlaceNamesAnswer parse(int status, String body, int placesSent) {
    return PlaceNamesJson.parse(status, body, placesSent);
  }
}
