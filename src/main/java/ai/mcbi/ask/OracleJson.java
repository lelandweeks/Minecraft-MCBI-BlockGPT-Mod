package ai.mcbi.ask;

import static ai.mcbi.net.JsonFields.parseObject;
import static ai.mcbi.net.JsonFields.stringField;

import ai.mcbi.IdFormat;
import ai.mcbi.Mcbi;
import ai.mcbi.answers.WantedTrade;
import ai.mcbi.settings.ScreenTab;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
      case "answered" -> Optional.of(new AnswerEvent.TextEnd());
      case "done" -> Optional.of(new AnswerEvent.End());
      case "blocks", "query", "making", "making-object", "anvil-order" ->
          Optional.of(new AnswerEvent.Pictures());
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
      case "least_explored" -> Optional.of(new WorldAction.LeastExplored());
      case "nearest_biome" -> idField(args, "biome").map(WorldAction.NearestBiome::new);
      case "find_trade" -> wantedTrade(args).map(WorldAction.FindTrade::new);
      case "session_summary" -> stringField(args, "session").flatMap(OracleJson::session);
      case "list_portals" -> Optional.of(new WorldAction.ListPortals());
      case "open_screen" -> stringField(args, "tab").flatMap(OracleJson::openScreen);
      case "sign_in" -> Optional.of(new WorldAction.SignIn());
      case "sign_out" -> Optional.of(new WorldAction.SignOut());
      default -> Optional.empty();
    };
  }

  // Empty when the args name both an enchantment and an item, since only one can be meant.
  private static Optional<WantedTrade> wantedTrade(JsonObject args) {
    if (args.has("enchantment")) {
      return args.has("item")
          ? Optional.empty()
          : idField(args, "enchantment").map(WantedTrade.SellsEnchantment::new);
    }
    final Optional<String> item = idField(args, "item");
    final Optional<String> side = stringField(args, "side");
    if (item.isEmpty() || side.isEmpty()) {
      return Optional.empty();
    }
    return switch (side.get()) {
      case "sells" -> Optional.of(new WantedTrade.SellsItem(item.get()));
      case "buys" -> Optional.of(new WantedTrade.BuysItem(item.get()));
      default -> Optional.empty();
    };
  }

  private static Optional<WorldAction> session(String name) {
    return switch (name) {
      case "current" -> Optional.of(new WorldAction.CurrentSession());
      case "last" -> Optional.of(new WorldAction.LastSession());
      default -> Optional.empty();
    };
  }

  private static Optional<WorldAction> openScreen(String tab) {
    return switch (tab) {
      case "settings" -> Optional.of(new WorldAction.OpenScreen(ScreenTab.SETTINGS));
      case "world" -> Optional.of(new WorldAction.OpenScreen(ScreenTab.WORLD));
      case "portals" -> Optional.of(new WorldAction.OpenScreen(ScreenTab.PORTALS));
      default -> Optional.empty();
    };
  }

  private static Optional<String> idField(JsonObject args, String name) {
    return stringField(args, name).filter(IdFormat::isId);
  }
}
