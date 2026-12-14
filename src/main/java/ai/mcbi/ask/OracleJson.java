package ai.mcbi.ask;

import ai.mcbi.Mcbi;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.Optional;
import java.util.regex.Pattern;

public final class OracleJson {
  // mcbi.ai's answer ids are at most 32 characters.
  private static final int ANSWER_ID_MAX_CHARS = 32;
  private static final Pattern ANSWER_ID =
      Pattern.compile("[A-Za-z0-9_-]{1," + ANSWER_ID_MAX_CHARS + "}");

  // Chosen: about twice the longest action name or group key known, nearest_structure at 17.
  private static final int ACTION_KEY_MAX_CHARS = 32;
  private static final Pattern ACTION_KEY =
      Pattern.compile("[a-z0-9_-]{1," + ACTION_KEY_MAX_CHARS + "}");

  private OracleJson() {}

  // Empty when the line is not an event; an event of an unknown type is Other.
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
      case "world_action" -> Optional.of(new AnswerEvent.Action(worldAction(object.get())));
      default -> Optional.of(new AnswerEvent.Other());
    };
  }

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

  // Args must be an object even for actions that take none.
  private static WorldAction worldAction(JsonObject line) {
    final Optional<String> name = stringField(line, "action").filter(OracleJson::isActionKey);
    if (name.isEmpty()) {
      Mcbi.LOGGER.warn("The answer stream sent a world action with a malformed name");
      return new WorldAction.Unsupported("");
    }
    final JsonElement args = line.get("args");
    if (args == null || !args.isJsonObject()) {
      return unsupported(name.get());
    }
    return knownAction(name.get(), args.getAsJsonObject()).orElseGet(() -> unsupported(name.get()));
  }

  private static WorldAction unsupported(String name) {
    Mcbi.LOGGER.warn(
        "The answer stream asked for world action \"{}\", which this mod cannot run", name);
    return new WorldAction.Unsupported(name);
  }

  private static boolean isActionKey(String text) {
    return ACTION_KEY.matcher(text).matches();
  }

  private static Optional<WorldAction> knownAction(String name, JsonObject args) {
    return switch (name) {
      case "nearest_structure" ->
          stringField(args, "structure")
              .filter(OracleJson::isActionKey)
              .map(WorldAction.NearestStructure::new);
      case "list_structures" -> Optional.of(new WorldAction.ListStructures());
      case "last_death" -> Optional.of(new WorldAction.LastDeath());
      case "journal_summary" -> Optional.of(new WorldAction.JournalSummary());
      case "favorite_places" -> Optional.of(new WorldAction.FavoritePlaces());
      default -> Optional.empty();
    };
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
