package ai.mcbi.gametest;

import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

// Shows the world memory counts with /mcbi memory and /mcbi journal.
public final class MemoryGameTest implements FabricClientGameTest {
  // Chosen: twice the 5 s after which JournalStore writes what it has recorded.
  private static final int ALL_WRITTEN_TICKS = 2 * 5 * 20;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      final var log = MemoryLog.in(world.getWorldSave().getSaveDirectory());
      player.waitForChunks();
      context.waitTicks(ALL_WRITTEN_TICKS);
      final long chunks =
          log.lines().stream().filter(line -> MemoryLog.type(line).equals("chunk_loaded")).count();
      // The flat world is all plains, and nothing has happened in it yet.
      final List<String> expected =
          List.of(
              PlayerText.of("mcbi.journal.counts", chunks, 1, 0, 0, 0, 0),
              PlayerText.of("mcbi.journal.folder", log.folder()));
      player.type("/mcbi memory");
      player.waitForChat(expected);
      player.type("/mcbi journal");
      player.waitForChat(expected);
      player.takeScreenshot("memory");
    }
  }
}
