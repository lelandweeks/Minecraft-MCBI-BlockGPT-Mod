package ai.mcbi.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
    assertEquals(
        URI.create("http://localhost:3000/blockgpt/a/Ab3-x_9"),
        overriddenWith("http://localhost:3000").answerUri("Ab3-x_9"));
  }

  @Test
  void withoutAnOverrideRequestsGoToMcbiAi() {
    assertEquals(URI.create("https://mcbi.ai"), Site.fromSystemProperty(USER_AGENT).address());
  }

  @Test
  void anOverrideToThisComputerIsUsed() {
    assertUsed("http://localhost:3000");
    assertUsed("http://127.0.0.1:3000");
    assertUsed("http://[::1]:3000");
    assertUsed("https://localhost:3000");
  }

  @Test
  void anyOtherOverrideIsIgnored() {
    assertIgnored("https://staging.example.com");
    assertIgnored("http://localhost.example.com");
    assertIgnored("http://127.0.0.1.example.com");
    assertIgnored("http://127.0.0.2:3000");
    assertIgnored("http://localhost@example.com");
    assertIgnored("not an address");
  }

  @Test
  void requestsOverPlainHttpUseHttp11() {
    assertEquals(Optional.of(HttpClient.Version.HTTP_1_1), requestVersion("http://localhost:3000"));
  }

  @Test
  void requestsOverHttpsLeaveTheVersionToTheClient() {
    assertEquals(Optional.empty(), requestVersion("https://mcbi.ai"));
    assertEquals(Optional.empty(), requestVersion("https://localhost:3000"));
  }

  private static void assertUsed(String override) {
    assertEquals(URI.create(override), overriddenWith(override).address());
  }

  private static void assertIgnored(String override) {
    assertEquals(URI.create("https://mcbi.ai"), overriddenWith(override).address());
  }

  private static Site overriddenWith(String override) {
    System.setProperty(Site.ADDRESS_PROPERTY, override);
    try {
      return Site.fromSystemProperty(USER_AGENT);
    } finally {
      System.clearProperty(Site.ADDRESS_PROPERTY);
    }
  }

  private static Optional<HttpClient.Version> requestVersion(String address) {
    final Site site = site(address);
    return site.request(site.oracleUri()).build().version();
  }

  private static Site site(String address) {
    return new Site(URI.create(address), USER_AGENT);
  }
}
