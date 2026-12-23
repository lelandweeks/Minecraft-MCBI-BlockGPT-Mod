package ai.mcbi.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.mcbi.answers.WantedTrade;
import ai.mcbi.settings.ScreenTab;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AnswerReaderTest {
  private static final String SOURCES =
      "{\"type\":\"sources\",\"sources\":[{\"n\":1,\"title\":\"Obsidian\",\"kind\":\"wiki\"}]}";
  private static final String MOD_LIMIT = "{\"type\":\"error\",\"error\":\"mod-limit-reached\"}";

  @Test
  void keepsTheAnswerIdSentBeforeTheText() throws IOException {
    assertEquals(
        new AskOutcome.Answered("Yes.", Optional.of("Ab3-x_9")),
        AnswerReader.read(
            stream(answerId("Ab3-x_9"), SOURCES, text("Yes."), "{\"type\":\"done\"}")));
  }

  @Test
  void anAnswerWithoutAnIdHasNoId() throws IOException {
    assertEquals(
        answered("Yes."), AnswerReader.read(stream(SOURCES, text("Yes."), "{\"type\":\"done\"}")));
  }

  @Test
  void aMalformedAnswerIdCountsAsNoId() throws IOException {
    final String tooLong = "a".repeat(33);
    for (String id : new String[] {"", "has space", "../a", "é", tooLong}) {
      assertEquals(
          answered("Yes."),
          AnswerReader.read(stream(answerId(id), text("Yes."), "{\"type\":\"done\"}")),
          id);
    }
    assertEquals(
        answered("Yes."),
        AnswerReader.read(
            stream("{\"type\":\"answer_id\",\"id\":7}", text("Yes."), "{\"type\":\"done\"}")));
  }

  @Test
  void anAnswerIdAfterTheFirstParagraphIsIgnored() throws IOException {
    final var stream = stream(text("Yes.\\n\\nMore"), answerId("Ab3-x_9"), "{\"type\":\"done\"}");

    assertEquals(answered("Yes."), AnswerReader.read(stream));
    assertEquals(answerId("Ab3-x_9"), stream.readLine());
  }

  @Test
  void stopsReadingOnceTheFirstParagraphHasArrived() throws IOException {
    final var stream =
        stream(
            "{\"type\":\"spent\",\"usage\":{}}",
            SOURCES,
            text("Mine obsidian with a diam"),
            text("ond pickaxe [1].\\n\\nIt takes"),
            text(" 9.4 seconds [1]."),
            "{\"type\":\"answered\",\"usage\":{}}");

    assertEquals(answered("Mine obsidian with a diamond pickaxe."), AnswerReader.read(stream));
    assertEquals(text(" 9.4 seconds [1]."), stream.readLine());
  }

  @Test
  void aShortAnswerEndsWithTheAnswer() throws IOException {
    assertEquals(
        answered("No."),
        AnswerReader.read(stream(SOURCES, text("No [1]."), "{\"type\":\"answered\"}")));
    assertEquals(
        answered("No."),
        AnswerReader.read(stream(text("No [1]."), "{\"type\":\"done\",\"stop_reason\":null}")));
  }

  @Test
  void ignoresEventsItHasNoUseFor() throws IOException {
    assertEquals(
        answered("Yes."),
        AnswerReader.read(
            stream(
                "{\"type\":\"anvil-order\"}",
                "",
                "{\"type\":\"some-later-event\",\"text\":42}",
                text("Yes."),
                "{\"type\":\"done\"}")));
  }

  @Test
  void anErrorEventFailsTheQuestion() throws IOException {
    assertEquals(
        new AskOutcome.Failed(Failure.ANSWER_FAILED),
        AnswerReader.read(stream(text("Half"), "{\"type\":\"error\",\"error\":\"overloaded\"}")));
  }

  @Test
  void theModLimitFailsTheQuestionWhereverItEndsTheStream() throws IOException {
    final var modLimit = new AskOutcome.Failed(Failure.MOD_LIMIT_REACHED);

    assertEquals(modLimit, AnswerReader.read(stream(answerId("Ab3-x_9"), MOD_LIMIT)));
    assertEquals(modLimit, AnswerReader.read(stream(MOD_LIMIT)));
    assertEquals(
        modLimit,
        AnswerReader.read(
            stream(
                answerId("Ab3-x_9"),
                "{\"type\":\"spent\",\"usage\":{}}",
                SOURCES,
                "{\"type\":\"error\",\"error\":\"mod-limit-reached\",\"usage\":{}}")));
  }

  @Test
  void aStreamCutShortFailsTheQuestion() throws IOException {
    assertEquals(
        new AskOutcome.Failed(Failure.ANSWER_FAILED), AnswerReader.read(stream(text("Half an"))));
  }

  @Test
  void anEmptyAnswerFailsTheQuestion() throws IOException {
    assertEquals(
        new AskOutcome.Failed(Failure.ANSWER_FAILED),
        AnswerReader.read(stream(SOURCES, "{\"type\":\"done\"}")));
  }

  @Test
  void aLineThatIsNotAnEventFailsTheQuestion() throws IOException {
    assertEquals(
        new AskOutcome.Failed(Failure.UNEXPECTED),
        AnswerReader.read(stream("<html>Bad gateway</html>")));
    assertEquals(
        new AskOutcome.Failed(Failure.UNEXPECTED),
        AnswerReader.read(stream("{\"type\":\"text\",\"text\":7}")));
  }

  @Test
  void eachWorldActionIsRead() throws IOException {
    assertEquals(
        acted(new WorldAction.NearestStructure("village")),
        AnswerReader.read(
            stream(
                answerId("Ab3-x_9"), action("nearest_structure", "{\"structure\":\"village\"}"))));
    assertEquals(
        acted(new WorldAction.ListStructures()),
        AnswerReader.read(stream(answerId("Ab3-x_9"), action("list_structures", "{}"))));
    assertEquals(
        acted(new WorldAction.LastDeath()),
        AnswerReader.read(stream(answerId("Ab3-x_9"), action("last_death", "{}"))));
    assertEquals(
        acted(new WorldAction.JournalSummary()),
        AnswerReader.read(stream(answerId("Ab3-x_9"), action("journal_summary", "{}"))));
    assertEquals(
        acted(new WorldAction.FavoritePlaces()),
        AnswerReader.read(stream(answerId("Ab3-x_9"), action("favorite_places", "{}"))));
  }

  @Test
  void aWorldActionEndsTheAnswerWithoutReadingFurther() throws IOException {
    final BufferedReader stream =
        stream(action("last_death", "{}"), text("Yes."), "{\"type\":\"done\"}");

    assertEquals(acted(new WorldAction.LastDeath()), AnswerReader.read(stream));
    assertEquals(text("Yes."), stream.readLine());
  }

  @Test
  void anUnknownWorldActionIsUnsupported() throws IOException {
    assertEquals(
        acted(new WorldAction.Unsupported("plan_enchants")),
        AnswerReader.read(stream(answerId("Ab3-x_9"), action("plan_enchants", "{}"))));
    assertEquals(
        acted(new WorldAction.Unsupported("")),
        AnswerReader.read(stream("{\"type\":\"world_action\",\"args\":{}}")));
  }

  @Test
  void aWorldActionWithAMalformedNameIsUnsupported() throws IOException {
    for (String name : new String[] {"Last_Death", "a".repeat(33), "last death\\n"}) {
      assertEquals(
          acted(new WorldAction.Unsupported("")),
          AnswerReader.read(stream(action(name, "{}"))),
          name);
    }
  }

  @Test
  void theArgsOfANewWorldActionAreRead() throws IOException {
    final Map<WorldAction, String> lines =
        new LinkedHashMap<>(
            Map.of(
                new WorldAction.LeastExplored(),
                action("least_explored", "{}"),
                new WorldAction.NearestBiome("minecraft:cherry_grove"),
                action("nearest_biome", "{\"biome\":\"minecraft:cherry_grove\"}"),
                new WorldAction.FindTrade(new WantedTrade.SellsEnchantment("minecraft:mending")),
                action("find_trade", "{\"enchantment\":\"minecraft:mending\"}"),
                new WorldAction.FindTrade(new WantedTrade.SellsItem("minecraft:glass")),
                action("find_trade", "{\"item\":\"minecraft:glass\",\"side\":\"sells\"}"),
                new WorldAction.FindTrade(new WantedTrade.BuysItem("minecraft:stick")),
                action("find_trade", "{\"item\":\"minecraft:stick\",\"side\":\"buys\"}"),
                new WorldAction.CurrentSession(),
                action("session_summary", "{\"session\":\"current\"}"),
                new WorldAction.LastSession(),
                action("session_summary", "{\"session\":\"last\"}"),
                new WorldAction.ListPortals(),
                action("list_portals", "{}"),
                new WorldAction.SignIn(),
                action("sign_in", "{}"),
                new WorldAction.SignOut(),
                action("sign_out", "{}")));
    lines.put(
        new WorldAction.OpenScreen(ScreenTab.SETTINGS),
        action("open_screen", "{\"tab\":\"settings\"}"));
    lines.put(
        new WorldAction.OpenScreen(ScreenTab.WORLD), action("open_screen", "{\"tab\":\"world\"}"));
    lines.put(
        new WorldAction.OpenScreen(ScreenTab.PORTALS),
        action("open_screen", "{\"tab\":\"portals\"}"));
    for (Map.Entry<WorldAction, String> line : lines.entrySet()) {
      assertEquals(acted(line.getKey()), AnswerReader.read(stream(line.getValue())));
    }
  }

  @Test
  void aNewWorldActionWithAMissingOrMalformedArgIsUnsupported() throws IOException {
    final Map<String, List<String>> args =
        Map.of(
            "nearest_biome",
            List.of(
                "{}", "{\"biome\":7}", "{\"biome\":\"Cherry Grove\"}", "{\"biome\":\"desert\"}"),
            "find_trade",
            List.of(
                "{}",
                "{\"enchantment\":\"mending\"}",
                "{\"item\":\"minecraft:glass\"}",
                "{\"side\":\"sells\"}",
                "{\"item\":\"minecraft:glass\",\"side\":\"trades\"}",
                "{\"enchantment\":\"minecraft:mending\",\"item\":\"minecraft:glass\"}"),
            "session_summary",
            List.of("{}", "{\"session\":\"first\"}", "{\"session\":1}"),
            "open_screen",
            List.of("{}", "{\"tab\":\"stats\"}", "{\"tab\":1}"));
    for (Map.Entry<String, List<String>> action : args.entrySet()) {
      for (String wrong : action.getValue()) {
        assertEquals(
            acted(new WorldAction.Unsupported(action.getKey())),
            AnswerReader.read(stream(action(action.getKey(), wrong))),
            wrong);
      }
    }
  }

  @Test
  void aWorldActionWithMissingOrWrongArgsIsUnsupported() throws IOException {
    for (String args :
        new String[] {
          "{}", "{\"structure\":7}", "[]", "\"village\"", "{\"structure\":\"Village Plains\"}"
        }) {
      assertEquals(
          acted(new WorldAction.Unsupported("nearest_structure")),
          AnswerReader.read(stream(action("nearest_structure", args))),
          args);
    }
    assertEquals(
        acted(new WorldAction.Unsupported("last_death")),
        AnswerReader.read(stream("{\"type\":\"world_action\",\"action\":\"last_death\"}")));
  }

  private static AskOutcome acted(WorldAction action) {
    return new AskOutcome.Acted(action);
  }

  private static String action(String name, String args) {
    return "{\"type\":\"world_action\",\"action\":\"" + name + "\",\"args\":" + args + "}";
  }

  private static AskOutcome answered(String paragraph) {
    return new AskOutcome.Answered(paragraph, Optional.empty());
  }

  private static String answerId(String id) {
    return "{\"type\":\"answer_id\",\"id\":\"" + id + "\"}";
  }

  private static String text(String json) {
    return "{\"type\":\"text\",\"text\":\"" + json + "\"}";
  }

  private static BufferedReader stream(String... lines) {
    return new BufferedReader(new StringReader(String.join("\n", lines) + "\n"));
  }
}
