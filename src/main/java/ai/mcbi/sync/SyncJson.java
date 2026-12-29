package ai.mcbi.sync;

import static ai.mcbi.net.JsonFields.parseObject;
import static ai.mcbi.net.JsonFields.stringField;
import static ai.mcbi.net.JsonFields.wholeNumberField;

import ai.mcbi.Mcbi;
import ai.mcbi.account.AccountJson;
import ai.mcbi.account.Reply;
import ai.mcbi.journal.DeviceEvent;
import ai.mcbi.journal.JournalFile;
import ai.mcbi.journal.WorldInfo;
import ai.mcbi.journal.WorldRecord;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

// The bodies and answers of mcbi.ai's /api/mod/worlds/ endpoints. Never logs a body.
public final class SyncJson {
  static final int HTTP_UNAUTHORIZED = 401;
  static final int HTTP_NO_CONTENT = 204;
  private static final int HTTP_OK = 200;
  private static final int HTTP_NOT_FOUND = 404;
  private static final int HTTP_CONFLICT = 409;
  private static final int HTTP_TOO_LARGE = 413;
  private static final int HTTP_TOO_MANY_REQUESTS = 429;

  // The longest name mcbi.ai takes.
  private static final int NAME_MAX_CHARS = 256;
  private static final Pattern CONTROL_CHARACTERS = Pattern.compile("\\p{Cc}");

  // Chosen: it goes into an address, so only visible ASCII. 256 is far above the 47 characters
  // mcbi.ai sends.
  private static final Pattern CURSOR = Pattern.compile("[\\x21-\\x7E]{1,256}");
  private static final Pattern DEVICE_ID = Pattern.compile("[A-Za-z0-9_-]{8,64}");

  private SyncJson() {}

  public static String request(WorldRecord record, int fromEvent, List<JsonObject> lines) {
    final WorldInfo world = record.world();
    final var events = new JsonArray();
    lines.forEach(events::add);
    final var body = new JsonObject();
    body.addProperty("world_key", world.id());
    body.addProperty("device_id", record.deviceId());
    body.addProperty("name", sendableName(world));
    body.addProperty("kind", world.kind().journalName());
    body.addProperty("game_version", world.gameVersion());
    world.seed().ifPresent(seed -> body.addProperty("seed", seed.toString()));
    body.addProperty("from_event", fromEvent);
    body.add("events", events);
    return body.toString();
  }

  public static SendAnswer parseSend(Reply.Answered reply) {
    final Optional<Integer> confirmed =
        parseObject(reply.body())
            .flatMap(body -> wholeNumberField(body, "confirmed_event", 0, Integer.MAX_VALUE));
    final boolean isCounted = reply.status() == HTTP_OK || reply.status() == HTTP_CONFLICT;
    if (isCounted && confirmed.isPresent()) {
      return new SendAnswer.Counted(confirmed.get(), reply.status() == HTTP_OK);
    }
    warn("take the world history", reply);
    return switch (reply.status()) {
      case HTTP_TOO_LARGE -> new SendAnswer.TooLarge();
      case HTTP_TOO_MANY_REQUESTS -> new SendAnswer.RateLimited(reply.retryAfter());
      default -> new SendAnswer.Refused();
    };
  }

  public static MemoryAnswer parseMemory(Reply.Answered reply) {
    final Optional<JsonObject> body = parseObject(reply.body());
    final Optional<String> error = body.flatMap(object -> stringField(object, "error"));
    if (reply.status() == HTTP_NOT_FOUND && error.equals(Optional.of("unknown-world"))) {
      return new MemoryAnswer.UnknownWorld();
    }
    if (reply.status() != HTTP_OK) {
      warn("send the world history", reply);
      return reply.status() == HTTP_TOO_MANY_REQUESTS
          ? new MemoryAnswer.RateLimited(reply.retryAfter())
          : new MemoryAnswer.Failed();
    }
    final Optional<String> cursor =
        body.flatMap(object -> stringField(object, "cursor"))
            .filter(text -> CURSOR.matcher(text).matches());
    final Optional<List<DeviceEvent>> events = body.flatMap(SyncJson::events);
    if (cursor.isEmpty() || events.isEmpty()) {
      Mcbi.LOGGER.warn("mcbi.ai sent world history the mod could not read");
      return new MemoryAnswer.Failed();
    }
    return new MemoryAnswer.Page(events.get(), cursor.get());
  }

  static void warn(String asked, Reply.Answered reply) {
    Mcbi.LOGGER.warn(
        "mcbi.ai did not {}: {} {}", asked, reply.status(), AccountJson.errorName(reply.body()));
  }

  // Empty when any event cannot be read, such as one from a newer version of the mod, so the
  // download starts from it again after an update.
  private static Optional<List<DeviceEvent>> events(JsonObject body) {
    final JsonElement array = body.get("events");
    if (array == null || !array.isJsonArray()) {
      return Optional.empty();
    }
    final List<DeviceEvent> events = new ArrayList<>();
    for (JsonElement element : array.getAsJsonArray()) {
      if (!element.isJsonObject()) {
        return Optional.empty();
      }
      final JsonObject line = element.getAsJsonObject();
      final Optional<String> deviceId =
          stringField(line, "device_id").filter(id -> DEVICE_ID.matcher(id).matches());
      if (deviceId.isEmpty()) {
        return Optional.empty();
      }
      try {
        events.add(new DeviceEvent(deviceId.get(), JournalFile.readSynced(line)));
      } catch (JsonParseException exception) {
        return Optional.empty();
      }
    }
    return Optional.of(events);
  }

  // The player types the name, so it can be blank, long or hold a control character.
  private static String sendableName(WorldInfo world) {
    final String name = CONTROL_CHARACTERS.matcher(world.name()).replaceAll("").strip();
    if (name.isEmpty()) {
      return world.id();
    }
    return name.length() <= NAME_MAX_CHARS ? name : name.substring(0, NAME_MAX_CHARS);
  }
}
