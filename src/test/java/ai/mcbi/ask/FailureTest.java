package ai.mcbi.ask;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FailureTest {
  @Test
  void mapsEachRefusalOfTheRoute() {
    assertEquals(Failure.SIGN_IN_REQUIRED, refusal(401, "sign-in-required"));
    assertEquals(Failure.REFUSED, refusal(403, "handle-required"));
    assertEquals(Failure.QUESTION_IN_FLIGHT, refusal(409, "question-in-flight"));
    assertEquals(Failure.RATE_LIMITED, refusal(429, "rate-limited"));
    assertEquals(Failure.DAILY_LIMIT_REACHED, refusal(503, "daily-budget-exhausted"));
    assertEquals(Failure.BUSY, refusal(503, "oracle-busy"));
    assertEquals(Failure.STARTING, refusal(503, "oracle-loading"));
    assertEquals(Failure.UNAVAILABLE, refusal(503, "oracle-unavailable"));
    assertEquals(Failure.UNAVAILABLE, refusal(503, "oracle-not-configured"));
    assertEquals(Failure.ANSWER_FAILED, refusal(502, "oracle-unreachable"));
    assertEquals(Failure.ANSWER_FAILED, refusal(502, "oracle-error"));
    assertEquals(Failure.QUESTION_MISSING, refusal(400, "question-required"));
    assertEquals(Failure.TOO_LONG, refusal(400, "question-too-long"));
    assertEquals(Failure.UNEXPECTED, refusal(400, "invalid-body"));
  }

  @Test
  void mapsRefusalsFromOutsideTheRoute() {
    assertEquals(Failure.UNAVAILABLE, Failure.forRefusal(503, Optional.empty()));
    assertEquals(Failure.TIMED_OUT, Failure.forRefusal(504, Optional.empty()));
    assertEquals(Failure.TIMED_OUT, Failure.forRefusal(524, Optional.empty()));
    assertEquals(Failure.UNEXPECTED, Failure.forRefusal(500, Optional.empty()));
    assertEquals(Failure.UNEXPECTED, Failure.forRefusal(404, Optional.empty()));
  }

  @Test
  void mapsEachErrorThatEndsTheAnswerStream() {
    assertEquals(Failure.MOD_LIMIT_REACHED, Failure.forStreamError("mod-limit-reached"));
    assertEquals(Failure.ANSWER_FAILED, Failure.forStreamError("upstream-400"));
    assertEquals(Failure.ANSWER_FAILED, Failure.forStreamError("upstream-529"));
    assertEquals(Failure.ANSWER_FAILED, Failure.forStreamError("internal"));
    assertEquals(Failure.ANSWER_FAILED, Failure.forStreamError(""));
  }

  @Test
  void mapsANetworkThatCannotBeReachedToOffline() {
    assertEquals(Failure.OFFLINE, Failure.forException(new ConnectException()));
    assertEquals(Failure.OFFLINE, Failure.forException(new UnknownHostException("mcbi.ai")));
    assertEquals(Failure.OFFLINE, Failure.forException(new HttpConnectTimeoutException("")));
  }

  @Test
  void mapsASlowAnswerToTimedOut() {
    assertEquals(Failure.TIMED_OUT, Failure.forException(new HttpTimeoutException("")));
  }

  @Test
  void readsTheErrorCodeOfARefusal() {
    assertEquals(
        Optional.of("rate-limited"), OracleJson.parseErrorCode("{\"error\":\"rate-limited\"}"));
    assertEquals(Optional.empty(), OracleJson.parseErrorCode("{\"error\":429}"));
    assertEquals(Optional.empty(), OracleJson.parseErrorCode("<html>Bad gateway</html>"));
  }

  private static Failure refusal(int status, String code) {
    return Failure.forRefusal(status, Optional.of(code));
  }
}
