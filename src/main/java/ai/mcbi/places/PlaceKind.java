package ai.mcbi.places;

import java.util.Arrays;
import java.util.Optional;

public enum PlaceKind {
  BASE("base"),
  MINE("mine"),
  FARM("farm"),
  STORAGE("storage"),
  VILLAGE("village"),
  PORTAL("portal"),
  OUTPOST("outpost"),
  OTHER("other");

  private final String id;

  PlaceKind(String id) {
    this.id = id;
  }

  public static Optional<PlaceKind> fromId(String id) {
    return Arrays.stream(values()).filter(kind -> kind.id.equals(id)).findFirst();
  }

  public String id() {
    return id;
  }

  public String langKey() {
    return "mcbi.place_kind." + id;
  }
}
