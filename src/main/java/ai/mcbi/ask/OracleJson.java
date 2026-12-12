package ai.mcbi.ask;

import ai.mcbi.Mcbi;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.Optional;
import java.util.regex.Pattern;

/** Reads what /api/oracle sends: its stream's event lines and the body of a refusal. */
public final class OracleJson {
  // mcbi.ai's answer ids are at most 32 characters.
  private static final int ANSWER_ID_MAX_CHARS = 32;
  private static final Pattern ANSWER_ID =
      Pattern.compile("[A-Za-z0-9_-]{1," + ANSWER_ID_MAX_CHARS + "}");

  private OracleJson() {}

  /** One line of the stream as an event; empty when the line is not an event. */
  public static Optional<AnswerEvent> parseEvent(String line) {
    final Optional<JsonObject> object = parseObject(line);
    final Optional<String> type = object.flatMap(o -> stringField(o, "type"));
    if (type.isEmpty()) {
      return Optional.empty();
    }
    return switch (type.get()) {
      case "answer_id" -> Optional.of(answerId(object.get()));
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

  private static AnswerEvent answerId(JsonObject object) {
    final Optional<String> id = stringField(object, "id");
    if (id.isPresent() && ANSWER_ID.matcher(id.get()).matches()) {
      return new AnswerEvent.AnswerId(id.get());
    }
    Mcbi.LOGGER.warn("The answer stream sent a malformed answer id; linking by question instead");
    return new AnswerEvent.Other();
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
