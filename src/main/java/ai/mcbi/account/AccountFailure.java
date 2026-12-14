package ai.mcbi.account;

import java.io.IOException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Locale;
import java.util.Optional;

public enum AccountFailure {
  SIGNIN_OFF,
  EXPIRED,
  DENIED,
  RATE_LIMITED,
  OFFLINE,
  TIMED_OUT,
  UNEXPECTED;

  private static final int HTTP_TOO_MANY_REQUESTS = 429;

  // Error names from mcbi.ai's /api/mod/ endpoints. Rate limits answer 429, as /api/oracle does.
  public static AccountFailure forError(int status, Optional<String> error) {
    return switch (error.orElse("")) {
      case "sign-in-off" -> SIGNIN_OFF;
      case "expired_token" -> EXPIRED;
      case "access_denied" -> DENIED;
      default -> status == HTTP_TOO_MANY_REQUESTS ? RATE_LIMITED : UNEXPECTED;
    };
  }

  // A connection that cannot open means no network, not a slow answer.
  public static AccountFailure forException(IOException exception) {
    final boolean isSlowAnswer =
        exception instanceof HttpTimeoutException
            && !(exception instanceof HttpConnectTimeoutException);
    return isSlowAnswer ? TIMED_OUT : OFFLINE;
  }

  public String langKey() {
    return "mcbi.account.failure." + name().toLowerCase(Locale.ROOT);
  }
}
