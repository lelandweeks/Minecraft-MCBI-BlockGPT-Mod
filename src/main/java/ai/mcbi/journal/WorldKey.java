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
  public static WorldKey forServer(String address) {
    return new WorldKey(SERVER_PREFIX + encode(address.strip().toLowerCase(Locale.ROOT)));
  }

  // The game tells the client a Realm's name but not its id, so renaming a Realm starts a new
  // journal.
  public static WorldKey forRealm(String name) {
    return new WorldKey(REALM_PREFIX + encode(name));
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
