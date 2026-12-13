package ai.mcbi.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import org.junit.jupiter.api.Test;

class SiteTest {
  private static final String USER_AGENT = "MCBI-BlockGPT/test";

  @Test
  void answerUriPointsAtTheSavedAnswerOnMcbiAi() {
    assertEquals(
        URI.create("https://mcbi.ai/blockgpt/a/Ab3-x_9"),
        new Site(Site.ADDRESS, USER_AGENT).answerUri("Ab3-x_9"));
  }

  @Test
  void answerUriFollowsTheAddressOverride() {
    System.setProperty(Site.ADDRESS_PROPERTY, "http://localhost:3000");
    try {
      assertEquals(
          URI.create("http://localhost:3000/blockgpt/a/Ab3-x_9"),
          Site.fromSystemProperty(USER_AGENT).answerUri("Ab3-x_9"));
    } finally {
      System.clearProperty(Site.ADDRESS_PROPERTY);
    }
  }
}
