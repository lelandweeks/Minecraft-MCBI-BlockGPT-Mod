package ai.mcbi.places;

import static ai.mcbi.net.JsonFields.stringField;

import com.google.gson.JsonObject;
import java.util.Optional;
import java.util.regex.Pattern;

public record PlaceName(String name, PlaceKind kind) {
  // The longest name mcbi.ai sends.
  private static final int NAME_MAX_CHARS = 24;
  private static final Pattern NAME =
      Pattern.compile("[\\p{L}\\p{Nd} '-]{1," + NAME_MAX_CHARS + "}");

  // Empty unless both name and kind are ones the mod shows.
  public static Optional<PlaceName> read(JsonObject object) {
    final Optional<String> name =
        stringField(object, "name").filter(text -> NAME.matcher(text).matches() && !text.isBlank());
    final Optional<PlaceKind> kind = stringField(object, "kind").flatMap(PlaceKind::fromId);
    if (name.isEmpty() || kind.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(new PlaceName(name.get(), kind.get()));
  }

  public void writeTo(JsonObject object) {
    object.addProperty("name", name);
    object.addProperty("kind", kind.id());
  }
}
