package ai.mcbi.journal;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

// Names the journal folder of a server or Realm in the game folder. Different keys never share a
// name. A single-player journal lives in its world's save folder instead.
public record WorldKey(String folderName) {
  private static final String SERVER_PREFIX = "server_";
  private static final String REALM_PREFIX = "realm_";

  // Characters safe in a file name on every desktop system; all others are percent-encoded.
  private static final String SAFE_CHARACTERS =
      "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789._-";
  private static final char[] HEX_DIGITS = "0123456789ABCDEF".toCharArray();

  // Host names ignore case, so play.example.com and Play.Example.com share a journal.
  public static WorldKey forServer(String address, int historyNumber) {
    return new WorldKey(SERVER_PREFIX + encode(serverId(address, historyNumber)));
  }

  public static String serverId(String address, int historyNumber) {
    return HistoryNumber.addToId(address.strip().toLowerCase(Locale.ROOT), historyNumber);
  }

  public static WorldKey forRealm(long id, int historyNumber) {
    return new WorldKey(REALM_PREFIX + encode(realmId(id, historyNumber)));
  }

  public static String realmId(long id, int historyNumber) {
    return HistoryNumber.addToId(Long.toString(id), historyNumber);
  }

  private static String encode(String name) {
    final var encoded = new StringBuilder();
    for (byte b : name.getBytes(StandardCharsets.UTF_8)) {
      final char c = (char) (b & 0xFF);
      if (SAFE_CHARACTERS.indexOf(c) >= 0) {
        encoded.append(c);
        continue;
      }
      encoded.append('%').append(HEX_DIGITS[(b >> 4) & 0xF]).append(HEX_DIGITS[b & 0xF]);
    }
    return encoded.toString();
  }
}
