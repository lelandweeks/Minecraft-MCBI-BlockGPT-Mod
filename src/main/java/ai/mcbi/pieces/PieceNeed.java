package ai.mcbi.pieces;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

// What makes a match: the share of the compared blocks that are right, and how many kinds of block
// are among them.
public record PieceNeed(double share, int kinds) {
  private static final String RESOURCE = "/assets/mcbi/piece-needs.json";

  // By the structure's group key.
  public static Map<String, PieceNeed> load() {
    try (InputStream stream = PieceNeed.class.getResourceAsStream(RESOURCE);
        Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      return new Gson().fromJson(reader, new TypeToken<Map<String, PieceNeed>>() {}.getType());
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + RESOURCE, exception);
    }
  }
}
