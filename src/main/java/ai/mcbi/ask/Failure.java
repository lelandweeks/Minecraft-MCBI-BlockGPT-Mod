package ai.mcbi.ask;

import java.io.IOException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Locale;
import java.util.Optional;

/** Every way a question can fail, each with its own message in the lang file. */
public enum Failure {
  QUESTION_MISSING,
  TOO_LONG,
  SIGN_IN_REQUIRED,
  REFUSED,
  QUESTION_IN_FLIGHT,
  RATE_LIMITED,
  DAILY_LIMIT_REACHED,
  BUSY,
  STARTING,
  UNAVAILABLE,
  ANSWER_FAILED,
  OFFLINE,
  TIMED_OUT,
  UNEXPECTED;

  /**
   * A refusal from /api/oracle, by its status and error code as apps/web/app/api/oracle/route.ts
   * sends them, and the gateway timeouts in front of it.
   */
  public static Failure forRefusal(int status, Optional<String> error) {
    final String code = error.orElse("");
    return switch (status) {
      case 400 -> forBadRequest(code);
      case 401 -> SIGN_IN_REQUIRED;
      case 403 -> REFUSED;
      case 409 -> QUESTION_IN_FLIGHT;
      case 429 -> RATE_LIMITED;
      case 502 -> ANSWER_FAILED;
      case 503 -> forUnavailable(code);
      case 504, 524 -> TIMED_OUT;
      default -> UNEXPECTED;
    };
  }

  /** A request that never got an answer from the site. */
  public static Failure forException(IOException exception) {
    // A connection that cannot even open is the network, not a slow answer.
    if (exception instanceof HttpConnectTimeoutException) {
      return OFFLINE;
    }
    return exception instanceof HttpTimeoutException ? TIMED_OUT : OFFLINE;
  }

  public String langKey() {
    return "mcbi.ask.failure." + name().toLowerCase(Locale.ROOT);
  }

  private static Failure forBadRequest(String code) {
    return switch (code) {
      case "question-required" -> QUESTION_MISSING;
      case "question-too-long" -> TOO_LONG;
      default -> UNEXPECTED;
    };
  }

  private static Failure forUnavailable(String code) {
    return switch (code) {
      case "daily-budget-exhausted" -> DAILY_LIMIT_REACHED;
      case "oracle-busy" -> BUSY;
      case "oracle-loading" -> STARTING;
      default -> UNAVAILABLE;
    };
  }
}
