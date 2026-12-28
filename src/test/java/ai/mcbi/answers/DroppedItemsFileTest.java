package ai.mcbi.answers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import ai.mcbi.journal.Place;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DroppedItemsFileTest {
  private static final Place DEATH = new Place("minecraft:the_nether", 12, 64, -8);
  private static final UUID ITEM = UUID.fromString("5c1f8f0e-9a1c-4f55-8f0b-8f1f5a3f7c11");
  private static final List<DeathItems> DEATHS =
      List.of(
          new DeathItems(
              DEATH,
              Map.of(
                  ITEM,
                  new DroppedItem(
                      "minecraft:diamond", new Place("minecraft:the_nether", 13, 63, -8), 1200))));

  @TempDir private Path folder;

  @Test
  void whatIsSavedIsRead() {
    DroppedItemsFile.save(folder, DEATHS);

    assertEquals(DEATHS, DroppedItemsFile.load(folder));
  }

  @Test
  void theFileGoesWithTheLastItem() {
    DroppedItemsFile.save(folder, DEATHS);
    DroppedItemsFile.save(folder, List.of());

    assertFalse(Files.exists(folder.resolve(DroppedItemsFile.NAME)));
    assertEquals(List.of(), DroppedItemsFile.load(folder));
  }

  @Test
  void aBrokenFileHoldsNoItems() throws IOException {
    final String saved = DroppedItemsFile.write(DEATHS);
    for (String broken :
        List.of(
            "",
            "[]",
            saved.substring(0, saved.length() / 2),
            saved.replace("\"schema_version\":1", "\"schema_version\":2"),
            saved.replace(ITEM.toString(), "item-1"),
            saved.replace("\"age\":1200", "\"age\":\"old\""),
            saved.replace("\"deaths\":[", "\"deaths\":[1,"))) {
      Files.writeString(folder.resolve(DroppedItemsFile.NAME), broken);
      assertEquals(List.of(), DroppedItemsFile.load(folder), broken);
    }
  }
}
