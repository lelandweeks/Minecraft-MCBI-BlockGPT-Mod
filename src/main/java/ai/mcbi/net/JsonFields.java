package ai.mcbi.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.math.BigDecimal;
import java.util.Optional;

// Reads JSON from outside the mod. Each method is empty when the value is missing or of another
// type.
public final class JsonFields {
  private JsonFields() {}

  public static Optional<JsonObject> parseObject(String text) {
    try {
      final JsonElement element = JsonParser.parseString(text);
      return element.isJsonObject() ? Optional.of(element.getAsJsonObject()) : Optional.empty();
    } catch (JsonParseException exception) {
      return Optional.empty();
    }
  }

  public static Optional<String> stringField(JsonObject object, String name) {
    return primitive(object, name).filter(JsonPrimitive::isString).map(JsonPrimitive::getAsString);
  }

  public static Optional<Boolean> booleanField(JsonObject object, String name) {
    return primitive(object, name)
        .filter(JsonPrimitive::isBoolean)
        .map(JsonPrimitive::getAsBoolean);
  }

  public static Optional<JsonObject> objectField(JsonObject object, String name) {
    return Optional.ofNullable(object.get(name))
        .filter(JsonElement::isJsonObject)
        .map(JsonElement::getAsJsonObject);
  }

  public static Optional<JsonArray> arrayField(JsonObject object, String name) {
    return Optional.ofNullable(object.get(name))
        .filter(JsonElement::isJsonArray)
        .map(JsonElement::getAsJsonArray);
  }

  // Empty also when the number has a fraction or lies outside min to max.
  public static Optional<Integer> wholeNumberField(
      JsonObject object, String name, int min, int max) {
    final Optional<BigDecimal> number =
        primitive(object, name).filter(JsonPrimitive::isNumber).flatMap(JsonFields::bigDecimal);
    if (number.isEmpty()) {
      return Optional.empty();
    }
    final boolean isWhole = number.get().stripTrailingZeros().scale() <= 0;
    final boolean isInRange =
        number.get().compareTo(BigDecimal.valueOf(min)) >= 0
            && number.get().compareTo(BigDecimal.valueOf(max)) <= 0;
    if (!isWhole || !isInRange) {
      return Optional.empty();
    }
    return Optional.of(number.get().intValue());
  }

  // Gson refuses numbers with very large exponents, such as 1e10000.
  private static Optional<BigDecimal> bigDecimal(JsonPrimitive number) {
    try {
      return Optional.of(number.getAsBigDecimal());
    } catch (NumberFormatException exception) {
      return Optional.empty();
    }
  }

  private static Optional<JsonPrimitive> primitive(JsonObject object, String name) {
    final JsonElement value = object.get(name);
    if (value == null || !value.isJsonPrimitive()) {
      return Optional.empty();
    }
    return Optional.of(value.getAsJsonPrimitive());
  }
}
