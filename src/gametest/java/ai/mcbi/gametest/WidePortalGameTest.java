package ai.mcbi.gametest;

import ai.mcbi.journal.Place;
import ai.mcbi.pictures.PortalBox;
import ai.mcbi.settings.ScreenTab;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

// Goes into a wide portal at one end, comes back, goes in at the other end, and finds one row on
// the Portals tab.
public final class WidePortalGameTest implements FabricClientGameTest {
  private static final String OVERWORLD = "minecraft:overworld";
  private static final String NETHER = "minecraft:the_nether";
  private static final Pattern ONE_LINK = Pattern.compile("1 link\\..*");

  private static final int WIDTH = 10;
  // Chosen: half of the portal is in the next chunk, which can load after the player's.
  private static final int FIRST_BLOCK_IN_CHUNK = 11;
  private static final int BLOCKS_IN_FRONT = 4;

  // Chosen: a minute for a slow CI runner to make the Nether, as in PortalPicturesGameTest.
  private static final int TRIP_TIMEOUT_TICKS = 60 * 20;
  // Chosen: longer than the half second after a trip in which the game takes no other.
  private static final int OUT_OF_PORTAL_TICKS = 2 * 20;
  // Chosen: four times the 5 s after which JournalStore writes what it has recorded.
  private static final int WRITE_TIMEOUT_TICKS = 4 * 5 * 20;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      final var player = new TestPlayer(context, world.getServer());
      player.waitForChunks();
      // Level 5 takes all damage, also in the Nether's lava.
      player.runAsServer("effect give @a minecraft:resistance infinite 4");
      final BlockPos west = findWestEnd(player.position());
      final BlockPos east = west.east(WIDTH - 1);
      buildPortal(player, west, east);

      travel(context, player, west, Level.NETHER);
      travel(context, player, player.position(), Level.OVERWORLD);
      travel(context, player, east, Level.NETHER);

      final Place middle =
          new PortalBox(
                  OVERWORLD,
                  west.getX(),
                  west.getY(),
                  west.getZ(),
                  east.getX(),
                  east.getY() + 2,
                  east.getZ())
              .middle();
      checkTrips(context, MemoryLog.in(world.getWorldSave().getSaveDirectory()), middle);
      final SettingsPage page = SettingsPage.open(context, player);
      page.openTab(ScreenTab.PORTALS);
      page.waitForText(ONE_LINK);
      player.takeScreenshot("tab-portals-wide");
      page.done();
    }
  }

  private static BlockPos findWestEnd(BlockPos player) {
    final int chunk = SectionPos.blockToSectionCoord(player.getX());
    return new BlockPos(
        SectionPos.sectionToBlockCoord(chunk, FIRST_BLOCK_IN_CHUNK),
        player.getY(),
        player.getZ() - BLOCKS_IN_FRONT);
  }

  private static void buildPortal(TestPlayer player, BlockPos west, BlockPos east) {
    fill(player, west.offset(-1, -1, 0), east.offset(1, 3, 0), "obsidian");
    fill(player, west, east.above(2), "nether_portal[axis=x]");
  }

  private static void fill(TestPlayer player, BlockPos from, BlockPos to, String block) {
    player.runAsServer(
        "fill %d %d %d %d %d %d minecraft:%s"
            .formatted(
                from.getX(), from.getY(), from.getZ(), to.getX(), to.getY(), to.getZ(), block));
  }

  // Leaves the portal the player is in, then goes through the one at the block.
  private static void travel(
      ClientGameTestContext context, TestPlayer player, BlockPos portal, ResourceKey<Level> to) {
    move(player, player.position().south(BLOCKS_IN_FRONT));
    context.waitTicks(OUT_OF_PORTAL_TICKS);
    move(player, portal);
    context.waitFor(
        client -> client.level != null && client.level.dimension() == to, TRIP_TIMEOUT_TICKS);
    player.waitForChunks();
  }

  private static void move(TestPlayer player, BlockPos to) {
    player.runAsServer(
        "execute as @a at @s run tp @s %d %d %d".formatted(to.getX(), to.getY(), to.getZ()));
  }

  private static void checkTrips(ClientGameTestContext context, MemoryLog log, Place middle) {
    context.waitFor(client -> trips(log).size() == 3, WRITE_TIMEOUT_TICKS);
    final List<JsonObject> trips = trips(log);
    checkPlace(trips.get(0), "from", middle);
    checkPlace(trips.get(1), "to", middle);
    checkPlace(trips.get(2), "from", middle);
    final Place nether = place(trips.get(0), "to");
    if (!nether.dimension().equals(NETHER)) {
      throw new AssertionError(nether + " is not in the Nether");
    }
    checkPlace(trips.get(1), "from", nether);
    checkPlace(trips.get(2), "to", nether);
  }

  private static List<JsonObject> trips(MemoryLog log) {
    return log.lines().stream()
        .filter(line -> line.get("type").getAsString().equals("portal_trip"))
        .toList();
  }

  private static void checkPlace(JsonObject trip, String end, Place expected) {
    if (!place(trip, end).equals(expected)) {
      throw new AssertionError("The " + end + " of " + trip + " is not " + expected);
    }
  }

  private static Place place(JsonObject trip, String end) {
    final JsonObject place = trip.getAsJsonObject(end);
    return new Place(
        place.get("dimension").getAsString(),
        place.get("x").getAsInt(),
        place.get("y").getAsInt(),
        place.get("z").getAsInt());
  }
}
