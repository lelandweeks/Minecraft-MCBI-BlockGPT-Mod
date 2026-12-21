package ai.mcbi.account;

import static ai.mcbi.net.JsonFields.booleanField;
import static ai.mcbi.net.JsonFields.parseObject;
import static ai.mcbi.net.JsonFields.stringField;
import static ai.mcbi.net.JsonFields.wholeNumberField;

import ai.mcbi.Mcbi;
import ai.mcbi.net.Site;
import com.google.gson.JsonObject;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import java.util.regex.Pattern;

// Reads the answers of mcbi.ai's /api/mod/ endpoints. Never logs a body, which can hold a secret.
public final class AccountJson {
  // Field names as mcbi.ai sends them; config/mcbi-account.json keeps the same names.
  static final String LINK_REQUIRED = "mod_features_need_link";
  static final String TOKEN = "token";
  static final String HANDLE = "handle";
  private static final String DEVICE_CODE = "device_code";
  private static final String USER_CODE = "user_code";
  private static final String VERIFICATION_URL_COMPLETE = "verification_url_complete";
  private static final String EXPIRES_IN = "expires_in";
  private static final String WORLD_HISTORY = "world_history";
  private static final String INTERVAL = "interval";
  private static final String ERROR = "error";

  private static final String AUTHORIZATION_PENDING = "authorization_pending";
  private static final String SLOW_DOWN = "slow_down";

  // Chosen: the error names mcbi.ai sends are short words; anything else is not logged.
  private static final Pattern LOGGED_ERROR_NAME = Pattern.compile("[a-z0-9_-]{1,64}");

  private static final int HTTP_OK = 200;
  private static final int HTTP_NO_CONTENT = 204;
  private static final int HTTP_UNAUTHORIZED = 401;

  // Chosen: secrets go into a header or a JSON string, so only visible ASCII. 512 is far above
  // the length of any random token.
  private static final Pattern SECRET = Pattern.compile("[\\x21-\\x7E]{1,512}");

  // Two groups of four, as mcbi.ai makes them.
  private static final Pattern USER_CODE_SHAPE = Pattern.compile("[A-Z0-9]{4}-[A-Z0-9]{4}");

  private static final char FORMATTING_SIGN = '\u00A7';

  // Chosen: longer than any handle mcbi.ai gives, and short enough for one settings row.
  private static final int HANDLE_MAX_CHARS = 64;

  // Chosen: one minute to one hour, long enough to approve a code and short enough that polling
  // ends. mcbi.ai sends 600, ten minutes.
  private static final int EXPIRES_IN_MIN_SECONDS = 60;
  private static final int EXPIRES_IN_MAX_SECONDS = 3600;

  // Chosen: one second to one minute, so polling neither floods mcbi.ai nor stalls. mcbi.ai sends
  // 5.
  private static final int INTERVAL_MIN_SECONDS = 1;
  private static final int INTERVAL_MAX_SECONDS = 60;

  private AccountJson() {}

  // GET /api/mod/settings. Empty when the answer cannot be read.
  public static Optional<Boolean> parseSettings(int status, String body) {
    final Optional<Boolean> isRequired = parseObject(body).flatMap(AccountJson::linkRequired);
    if (status != HTTP_OK || isRequired.isEmpty()) {
      Mcbi.LOGGER.warn("Could not read mcbi.ai's mod settings: {} {}", status, errorName(body));
      return Optional.empty();
    }
    return isRequired;
  }

  // POST /api/mod/link.
  public static LinkAnswer parseLink(int status, String body) {
    if (status != HTTP_OK) {
      Mcbi.LOGGER.warn("mcbi.ai did not start a sign-in: {} {}", status, errorName(body));
      return new LinkAnswer.Failed(AccountFailure.forError(status, errorCode(body)));
    }
    final Optional<LinkCode> code = parseObject(body).flatMap(AccountJson::linkCode);
    if (code.isEmpty()) {
      Mcbi.LOGGER.warn("mcbi.ai sent a sign-in code the mod could not read");
      return new LinkAnswer.Failed(AccountFailure.UNEXPECTED);
    }
    return new LinkAnswer.Started(code.get());
  }

  // POST /api/mod/token.
  public static TokenAnswer parseToken(int status, String body, Optional<Duration> retryAfter) {
    if (status == HTTP_OK) {
      return parseObject(body)
          .flatMap(AccountJson::approved)
          .orElseGet(AccountJson::unreadableToken);
    }
    if (status == AccountFailure.HTTP_TOO_MANY_REQUESTS) {
      Mcbi.LOGGER.warn("mcbi.ai limited how often the sign-in may ask; asking again later");
      return new TokenAnswer.RateLimited(retryAfter);
    }
    final Optional<String> error = errorCode(body);
    return switch (error.orElse("")) {
      case AUTHORIZATION_PENDING -> new TokenAnswer.Pending();
      case SLOW_DOWN -> new TokenAnswer.SlowDown();
      default -> {
        Mcbi.LOGGER.warn("mcbi.ai ended the sign-in: {} {}", status, errorName(body));
        yield new TokenAnswer.Failed(AccountFailure.forError(status, error));
      }
    };
  }

  // GET /api/mod/account.
  public static AccountCheck parseAccount(int status, String body) {
    if (status == HTTP_UNAUTHORIZED) {
      Mcbi.LOGGER.warn("mcbi.ai no longer accepts the saved MCBI token: {}", errorName(body));
      return new AccountCheck.TokenInvalid();
    }
    final Optional<String> handle = parseObject(body).flatMap(AccountJson::handle);
    if (status != HTTP_OK || handle.isEmpty()) {
      Mcbi.LOGGER.warn("Could not check the MCBI account: {} {}", status, errorName(body));
      return new AccountCheck.Unknown();
    }
    return new AccountCheck.Valid(handle.get());
  }

  // POST /api/mod/unlink.
  public static UnlinkAnswer parseUnlink(int status, Optional<Duration> retryAfter) {
    if (status == HTTP_NO_CONTENT || status == HTTP_UNAUTHORIZED) {
      return new UnlinkAnswer.Unlinked();
    }
    Mcbi.LOGGER.warn("mcbi.ai did not unlink the mod: {}", status);
    if (status == AccountFailure.HTTP_TOO_MANY_REQUESTS) {
      return new UnlinkAnswer.TryAgain(retryAfter);
    }
    return new UnlinkAnswer.Refused();
  }

  public static String errorName(String body) {
    return loggedName(errorCode(body));
  }

  // Safe to log: other text in a reply can repeat what the request held.
  public static String loggedName(Optional<String> error) {
    return error
        .filter(name -> LOGGED_ERROR_NAME.matcher(name).matches())
        .orElse("(no error name)");
  }

  static Optional<Boolean> linkRequired(JsonObject object) {
    return booleanField(object, LINK_REQUIRED);
  }

  static Optional<Credentials> credentials(JsonObject object) {
    final Optional<String> token = secret(object, TOKEN);
    final Optional<String> handle = handle(object);
    if (token.isEmpty() || handle.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(new Credentials(token.get(), handle.get()));
  }

  private static Optional<LinkCode> linkCode(JsonObject object) {
    final Optional<String> deviceCode = secret(object, DEVICE_CODE);
    final Optional<String> userCode =
        stringField(object, USER_CODE).filter(code -> USER_CODE_SHAPE.matcher(code).matches());
    final Optional<URI> url =
        stringField(object, VERIFICATION_URL_COMPLETE).flatMap(Site::webAddress);
    final Optional<Integer> expiresIn =
        wholeNumberField(object, EXPIRES_IN, EXPIRES_IN_MIN_SECONDS, EXPIRES_IN_MAX_SECONDS);
    final Optional<Integer> interval =
        wholeNumberField(object, INTERVAL, INTERVAL_MIN_SECONDS, INTERVAL_MAX_SECONDS);
    if (deviceCode.isEmpty()
        || userCode.isEmpty()
        || url.isEmpty()
        || expiresIn.isEmpty()
        || interval.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        new LinkCode(
            deviceCode.get(),
            userCode.get(),
            url.get(),
            Duration.ofSeconds(expiresIn.get()),
            Duration.ofSeconds(interval.get())));
  }

  private static Optional<TokenAnswer> approved(JsonObject object) {
    final boolean isWorldHistoryOn = booleanField(object, WORLD_HISTORY).orElse(false);
    return credentials(object)
        .map(credentials -> new TokenAnswer.Approved(credentials, isWorldHistoryOn));
  }

  private static TokenAnswer unreadableToken() {
    Mcbi.LOGGER.warn("mcbi.ai approved the sign-in but sent a token the mod could not read");
    return new TokenAnswer.Failed(AccountFailure.UNEXPECTED);
  }

  private static Optional<String> secret(JsonObject object, String name) {
    return stringField(object, name).filter(value -> SECRET.matcher(value).matches());
  }

  // No control characters, which would break the line the handle is shown on, and no §, which
  // starts a formatting code in the game's text.
  private static Optional<String> handle(JsonObject object) {
    return stringField(object, HANDLE)
        .filter(handle -> !handle.isEmpty() && handle.length() <= HANDLE_MAX_CHARS)
        .filter(handle -> handle.chars().noneMatch(Character::isISOControl))
        .filter(handle -> handle.indexOf(FORMATTING_SIGN) < 0);
  }

  private static Optional<String> errorCode(String body) {
    return parseObject(body).flatMap(object -> stringField(object, ERROR));
  }
}
