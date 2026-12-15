package ai.mcbi.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.util.Optional;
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

  @Test
  void secretsGoOverHttps() {
    assertTrue(site("https://mcbi.ai").canSendSecrets());
    assertTrue(site("https://staging.example.com").canSendSecrets());
  }

  @Test
  void secretsGoOverHttpOnlyToThisComputer() {
    assertTrue(site("http://localhost:3000").canSendSecrets());
    assertTrue(site("http://127.0.0.1:3000").canSendSecrets());
    assertTrue(site("http://[::1]:3000").canSendSecrets());
  }

  @Test
  void secretsNeverGoOverHttpToAnotherHost() {
    assertFalse(site("http://localhost.example.com").canSendSecrets());
    assertFalse(site("http://localhost.example.com:3000").canSendSecrets());
    assertFalse(site("http://127.0.0.1.example.com").canSendSecrets());
    assertFalse(site("http://127.0.0.2:3000").canSendSecrets());
    assertFalse(site("http://mcbi.ai").canSendSecrets());
  }

  @Test
  void requestsOverPlainHttpUseHttp11() {
    assertEquals(Optional.of(HttpClient.Version.HTTP_1_1), requestVersion("http://localhost:3000"));
    assertEquals(
        Optional.of(HttpClient.Version.HTTP_1_1), requestVersion("http://staging.example.com"));
  }

  @Test
  void requestsOverHttpsLeaveTheVersionToTheClient() {
    assertEquals(Optional.empty(), requestVersion("https://mcbi.ai"));
    assertEquals(Optional.empty(), requestVersion("https://localhost:3000"));
  }

  private static Optional<HttpClient.Version> requestVersion(String address) {
    final Site site = site(address);
    return site.request(site.oracleUri()).build().version();
  }

  private static Site site(String address) {
    return new Site(URI.create(address), USER_AGENT);
  }
}
