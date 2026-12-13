package ai.mcbi.journal;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

// Names each world's journal file. Different worlds never share a name.
public record WorldKey(String fileName) {
  private static final String SINGLEPLAYER_PREFIX = "world_";
  private static final String SERVER_PREFIX = "server_";
  private static final String EXTENSION = ".json";

  // Characters safe in a file name on every desktop system; all others are percent-encoded.
  private static final String SAFE_CHARACTERS =
      "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789._-";
  private static final char[] HEX_DIGITS = "0123456789ABCDEF".toCharArray();

  public static WorldKey forSingleplayer(String saveFolderName) {
    return new WorldKey(SINGLEPLAYER_PREFIX + encode(saveFolderName) + EXTENSION);
  }

  // Host names ignore case, so play.example.com and Play.Example.com share a journal.
  public static WorldKey forServer(String address) {
    return new WorldKey(
        SERVER_PREFIX + encode(address.strip().toLowerCase(Locale.ROOT)) + EXTENSION);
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
