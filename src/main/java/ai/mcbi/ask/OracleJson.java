package ai.mcbi.ask;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.Optional;

/** Reads what /api/oracle sends: its stream's event lines and the body of a refusal. */
public final class OracleJson {
  private OracleJson() {}

  /** One line of the stream as an event; empty when the line is not an event. */
  public static Optional<AnswerEvent> parseEvent(String line) {
    final Optional<JsonObject> object = parseObject(line);
    final Optional<String> type = object.flatMap(o -> stringField(o, "type"));
    if (type.isEmpty()) {
      return Optional.empty();
    }
    return switch (type.get()) {
      case "text" -> stringField(object.get(), "text").map(AnswerEvent.Text::new);
      case "answered", "done" -> Optional.of(new AnswerEvent.End());
      case "error" ->
          Optional.of(new AnswerEvent.Error(stringField(object.get(), "error").orElse("")));
      default -> Optional.of(new AnswerEvent.Other());
    };
  }

  /** The {@code error} code of a refusal's body, {@code {"error": "rate-limited"}}. */
  public static Optional<String> parseErrorCode(String body) {
    return parseObject(body).flatMap(o -> stringField(o, "error"));
  }

  private static Optional<JsonObject> parseObject(String text) {
    try {
      final JsonElement element = JsonParser.parseString(text);
      return element.isJsonObject() ? Optional.of(element.getAsJsonObject()) : Optional.empty();
    } catch (JsonParseException exception) {
      return Optional.empty();
    }
  }

  private static Optional<String> stringField(JsonObject object, String name) {
    final JsonElement value = object.get(name);
    final boolean isString =
        value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString();
    return isString ? Optional.of(value.getAsString()) : Optional.empty();
  }
}
