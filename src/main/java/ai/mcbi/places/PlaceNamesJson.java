package ai.mcbi.places;

import ai.mcbi.Mcbi;
import ai.mcbi.account.AccountJson;
import ai.mcbi.net.JsonFields;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// The body and the answer of POST /api/mod/places/names.
public final class PlaceNamesJson {
  private static final int HTTP_OK = 200;
  private static final int HTTP_UNAUTHORIZED = 401;

  private PlaceNamesJson() {}

  public static String request(List<PlaceDetails> places) {
    final var array = new JsonArray();
    places.forEach(place -> array.add(place.toJson()));
    final var body = new JsonObject();
    body.add("places", array);
    return body.toString();
  }

  public static PlaceNamesAnswer parse(int status, String body, int placesSent) {
    if (status == HTTP_UNAUTHORIZED) {
      Mcbi.LOGGER.warn(
          "mcbi.ai no longer accepts the saved MCBI token: {}", AccountJson.errorName(body));
      return new PlaceNamesAnswer.TokenInvalid();
    }
    if (status != HTTP_OK) {
      Mcbi.LOGGER.warn(
          "mcbi.ai did not name the favorite places: {} {}", status, AccountJson.errorName(body));
      return new PlaceNamesAnswer.Failed();
    }
    final Optional<JsonElement> names =
        JsonFields.parseObject(body).map(object -> object.get("names"));
    if (names.isEmpty()
        || !names.get().isJsonArray()
        || names.get().getAsJsonArray().size() != placesSent) {
      Mcbi.LOGGER.warn("mcbi.ai sent names for the favorite places that the mod could not read");
      return new PlaceNamesAnswer.Failed();
    }
    final List<Optional<PlaceName>> read = new ArrayList<>();
    for (JsonElement name : names.get().getAsJsonArray()) {
      read.add(name.isJsonObject() ? PlaceName.read(name.getAsJsonObject()) : Optional.empty());
    }
    return new PlaceNamesAnswer.Named(read);
  }
}
