package ai.mcbi.net;

import java.net.http.HttpRequest;
import java.util.Optional;
import java.util.function.Supplier;

// What every request with the account token carries: the token, and this computer's random id, by
// which mcbi.ai tells a player's linked mods apart.
public final class TokenHeaders {
  private static final String DEVICE_ID = "MCBI-Device-Id";

  // Empty when the id cannot be read or saved.
  private final Supplier<Optional<String>> deviceId;

  public TokenHeaders(Supplier<Optional<String>> deviceId) {
    this.deviceId = deviceId;
  }

  public Optional<String> deviceId() {
    return deviceId.get();
  }

  public HttpRequest.Builder add(HttpRequest.Builder request, String token) {
    request.header("Authorization", "Bearer " + token);
    deviceId().ifPresent(id -> request.header(DEVICE_ID, id));
    return request;
  }
}
