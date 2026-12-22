package ai.mcbi.gametest;

import java.util.Optional;

// retryAfterSeconds is the Retry-After header.
record StubReply(int status, Optional<Integer> retryAfterSeconds, String body) {
  private static final int HTTP_OK = 200;
  private static final int HTTP_NO_CONTENT = 204;
  private static final int HTTP_NOT_FOUND = 404;
  private static final int HTTP_TOO_MANY_REQUESTS = 429;

  static final StubReply NO_CONTENT = new StubReply(HTTP_NO_CONTENT, Optional.empty(), "");
  static final StubReply NOT_FOUND = new StubReply(HTTP_NOT_FOUND, Optional.empty(), "");

  static StubReply ok(String body) {
    return new StubReply(HTTP_OK, Optional.empty(), body);
  }

  static StubReply error(int status, String name) {
    return new StubReply(status, Optional.empty(), "{\"error\":\"" + name + "\"}");
  }

  static StubReply rateLimited(int retryAfterSeconds) {
    return new StubReply(
        HTTP_TOO_MANY_REQUESTS, Optional.of(retryAfterSeconds), "{\"error\":\"rate-limited\"}");
  }
}
