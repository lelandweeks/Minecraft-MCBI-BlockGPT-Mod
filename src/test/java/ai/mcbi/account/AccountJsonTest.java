package ai.mcbi.account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// Answers written as mcbi.ai's contract for the /api/mod/ endpoints gives them.
class AccountJsonTest {
  private static final String LINK =
      """
      {"device_code": "dc_7Qx-9fLm2pV", "user_code": "ABCD-EFGH",
       "verification_url": "https://mcbi.ai/link",
       "verification_url_complete": "https://mcbi.ai/link?code=ABCD-EFGH",
       "expires_in": 600, "interval": 5}
      """;
  private static final String HTML = "<html><body>Bad gateway</body></html>";

  @Test
  void readsTheSwitch() {
    assertEquals(
        Optional.of(true), AccountJson.parseSettings(200, "{\"mod_features_need_link\": true}"));
    assertEquals(
        Optional.of(false), AccountJson.parseSettings(200, "{\"mod_features_need_link\": false}"));
  }

  @Test
  void aSwitchOfAnotherShapeIsNoAnswer() {
    assertEquals(
        Optional.empty(), AccountJson.parseSettings(200, "{\"mod_features_need_link\": 1}"));
    assertEquals(
        Optional.empty(), AccountJson.parseSettings(200, "{\"mod_features_need_link\": \"true\"}"));
    assertEquals(Optional.empty(), AccountJson.parseSettings(200, "{}"));
    assertEquals(Optional.empty(), AccountJson.parseSettings(200, HTML));
    assertEquals(
        Optional.empty(), AccountJson.parseSettings(500, "{\"mod_features_need_link\": true}"));
  }

  @Test
  void readsTheSignInCode() {
    assertEquals(
        new LinkAnswer.Started(
            new LinkCode(
                "dc_7Qx-9fLm2pV",
                "ABCD-EFGH",
                URI.create("https://mcbi.ai/link?code=ABCD-EFGH"),
                Duration.ofMinutes(10),
                Duration.ofSeconds(5))),
        AccountJson.parseLink(200, LINK));
  }

  @Test
  void aSignInCodeMayHoldDigits() {
    assertEquals(
        "AB2C-9XYZ",
        ((LinkAnswer.Started)
                AccountJson.parseLink(200, LINK.replace("ABCD-EFGH\",", "AB2C-9XYZ\",")))
            .code()
            .userCode());
  }

  @Test
  void rateLimitsAndErrorsEndTheSignIn() {
    assertEquals(
        new LinkAnswer.Failed(AccountFailure.RATE_LIMITED),
        AccountJson.parseLink(429, "{\"error\": \"rate-limited\"}"));
    assertEquals(
        new LinkAnswer.Failed(AccountFailure.UNEXPECTED), AccountJson.parseLink(502, HTML));
  }

  @Test
  void aSignInCodeOfAnotherShapeIsUnexpected() {
    final var unexpected = new LinkAnswer.Failed(AccountFailure.UNEXPECTED);
    assertEquals(
        unexpected,
        AccountJson.parseLink(200, LINK.replace("\"interval\": 5", "\"interval\": 2.5")));
    assertEquals(
        unexpected,
        AccountJson.parseLink(200, LINK.replace("\"expires_in\": 600", "\"expires_in\": \"600\"")));
    assertEquals(
        unexpected, AccountJson.parseLink(200, LINK.replace("ABCD-EFGH\",", "abcd-efgh\",")));
    assertEquals(
        unexpected,
        AccountJson.parseLink(200, LINK.replace("https://mcbi.ai/link?code", "javascript:alert")));
    assertEquals(unexpected, AccountJson.parseLink(200, LINK.replace("dc_7Qx-9fLm2pV", "dc 7Qx")));
    assertEquals(
        unexpected,
        AccountJson.parseLink(200, LINK.replace("\"expires_in\": 600", "\"expires_in\": 1e10000")));
    assertEquals(unexpected, AccountJson.parseLink(200, "{}"));
    assertEquals(unexpected, AccountJson.parseLink(200, HTML));
  }

  @Test
  void readsTheApprovedToken() {
    assertEquals(
        new TokenAnswer.Approved(new Credentials("mt_Zk81-qR", "steve"), false),
        parseToken(200, "{\"token\": \"mt_Zk81-qR\", \"handle\": \"steve\"}"));
    assertEquals(
        new TokenAnswer.Approved(new Credentials("mt_Zk81-qR", "steve"), true),
        parseToken(
            200, "{\"token\": \"mt_Zk81-qR\", \"handle\": \"steve\", \"world_history\": true}"));
  }

  @Test
  void readsEachErrorNameOfTheTokenEndpoint() {
    assertEquals(new TokenAnswer.Pending(), token(400, "authorization_pending"));
    assertEquals(new TokenAnswer.SlowDown(), token(400, "slow_down"));
    assertEquals(new TokenAnswer.Failed(AccountFailure.EXPIRED), token(400, "expired_token"));
    assertEquals(new TokenAnswer.Failed(AccountFailure.DENIED), token(400, "access_denied"));
    assertEquals(new TokenAnswer.Failed(AccountFailure.UNEXPECTED), token(400, "invalid_grant"));
  }

  @Test
  void aRateLimitOfTheTokenEndpointKeepsItsWait() {
    final Optional<Duration> retryAfter = Optional.of(Duration.ofSeconds(30));
    assertEquals(
        new TokenAnswer.RateLimited(retryAfter),
        AccountJson.parseToken(429, "{\"error\": \"rate-limited\"}", retryAfter));
    assertEquals(new TokenAnswer.RateLimited(Optional.empty()), parseToken(429, HTML));
  }

  @Test
  void aTokenOfAnotherShapeIsUnexpected() {
    final var unexpected = new TokenAnswer.Failed(AccountFailure.UNEXPECTED);
    assertEquals(unexpected, parseToken(200, "{\"token\": \"mt_Zk81-qR\"}"));
    assertEquals(unexpected, parseToken(200, "{\"token\": \"\", \"handle\": \"steve\"}"));
    assertEquals(unexpected, parseToken(200, "{\"token\": \"a b\", \"handle\": \"steve\"}"));
    assertEquals(unexpected, parseToken(200, "{\"token\": \"ab\", \"handle\": \"a\\nb\"}"));
    assertEquals(unexpected, parseToken(200, "{\"token\": \"ab\", \"handle\": \"\u00A7cred\"}"));
    assertEquals(unexpected, parseToken(200, HTML));
    assertEquals(unexpected, parseToken(400, HTML));
  }

  @Test
  void readsTheAccountCheck() {
    assertEquals(
        new AccountCheck.Valid("steve"), AccountJson.parseAccount(200, "{\"handle\": \"steve\"}"));
    assertEquals(
        new AccountCheck.TokenInvalid(),
        AccountJson.parseAccount(401, "{\"error\": \"token-invalid\"}"));
    assertEquals(new AccountCheck.TokenInvalid(), AccountJson.parseAccount(401, HTML));
  }

  @Test
  void anyOtherAccountAnswerKeepsTheToken() {
    assertEquals(new AccountCheck.Unknown(), AccountJson.parseAccount(500, HTML));
    assertEquals(
        new AccountCheck.Unknown(), AccountJson.parseAccount(429, "{\"error\": \"rate-limited\"}"));
    assertEquals(new AccountCheck.Unknown(), AccountJson.parseAccount(200, "{\"handle\": 7}"));
    assertEquals(new AccountCheck.Unknown(), AccountJson.parseAccount(200, HTML));
  }

  @Test
  void noContentOrAnUnknownTokenMeansUnlinked() {
    assertEquals(new UnlinkAnswer.Unlinked(), AccountJson.parseUnlink(204, Optional.empty()));
    assertEquals(new UnlinkAnswer.Unlinked(), AccountJson.parseUnlink(401, Optional.empty()));
  }

  @Test
  void onlyARateLimitOfTheUnlinkIsTriedAgain() {
    final Optional<Duration> retryAfter = Optional.of(Duration.ofSeconds(30));
    assertEquals(new UnlinkAnswer.TryAgain(retryAfter), AccountJson.parseUnlink(429, retryAfter));
    assertEquals(new UnlinkAnswer.Refused(), AccountJson.parseUnlink(200, Optional.empty()));
    assertEquals(new UnlinkAnswer.Refused(), AccountJson.parseUnlink(503, Optional.empty()));
  }

  @Test
  void secretsAreLeftOutOfTheRecordsText() {
    assertFalse(new Credentials("mt_Zk81-qR", "steve").toString().contains("mt_Zk81-qR"));
    final LinkAnswer link = AccountJson.parseLink(200, LINK);
    assertFalse(link.toString().contains("dc_7Qx-9fLm2pV"));
  }

  private static TokenAnswer token(int status, String error) {
    return parseToken(status, "{\"error\": \"" + error + "\"}");
  }

  private static TokenAnswer parseToken(int status, String body) {
    return AccountJson.parseToken(status, body, Optional.empty());
  }
}
