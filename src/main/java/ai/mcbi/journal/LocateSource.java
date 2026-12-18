package ai.mcbi.journal;

import java.util.Arrays;
import java.util.Optional;

public enum LocateSource {
  LOCATE("locate"),
  MAP("map");

  private final String journalName;

  LocateSource(String journalName) {
    this.journalName = journalName;
  }

  public static Optional<LocateSource> fromJournalName(String name) {
    return Arrays.stream(values()).filter(source -> source.journalName.equals(name)).findFirst();
  }

  public String journalName() {
    return journalName;
  }
}
