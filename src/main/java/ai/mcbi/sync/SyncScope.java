package ai.mcbi.sync;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

// What a world's sync progress belongs to. When any part differs, as after linking another account
// or moving the save to another computer, the progress starts over.
public record SyncScope(String linkId, String worldId, String deviceId) {
  // linkId names the link without giving the token away.
  public static SyncScope of(String token, String worldId, String deviceId) {
    final UUID linkId = UUID.nameUUIDFromBytes(token.getBytes(StandardCharsets.UTF_8));
    return new SyncScope(linkId.toString(), worldId, deviceId);
  }
}
