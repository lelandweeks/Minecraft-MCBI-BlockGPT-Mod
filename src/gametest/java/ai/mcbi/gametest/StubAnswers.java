package ai.mcbi.gametest;

// Answer streams in mcbi.ai's format, as OracleClientTest writes them.
final class StubAnswers {
  static final String FIRST_PARAGRAPH = "Mine around y 15 in the Nether.";
  static final String SECOND_PARAGRAPH = "Beds and TNT clear more blocks at once.";
  static final String THIRD_PARAGRAPH = "Bring fire resistance.";
  static final String ANSWER_ID = "game-test";

  private static final String ANSWER =
      "{\"type\":\"answer_id\",\"id\":\""
          + ANSWER_ID
          + "\"}\n{\"type\":\"text\",\"text\":\""
          + String.join("\\n\\n", FIRST_PARAGRAPH, SECOND_PARAGRAPH, THIRD_PARAGRAPH)
          + "\"}\n{\"type\":\"answered\"}\n";
  private static final String PICTURES = "{\"type\":\"blocks\"}\n";
  private static final String DONE = "{\"type\":\"done\"}\n";

  static final StubReply WITHOUT_PICTURES = StubReply.ok(ANSWER + DONE);
  static final StubReply WITH_PICTURES = StubReply.ok(ANSWER + PICTURES + DONE);

  static final StubReply LAST_DEATH = worldAction("last_death", "{}");
  static final StubReply NEAREST_VILLAGE =
      worldAction("nearest_structure", "{\"structure\":\"village\"}");

  private StubAnswers() {}

  // args is the JSON object mcbi.ai sends with the action.
  static StubReply worldAction(String action, String args) {
    return StubReply.ok(
        "{\"type\":\"world_action\",\"action\":\"" + action + "\",\"args\":" + args + "}\n" + DONE);
  }
}
