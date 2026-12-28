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
// the Portals tab. Then goes both ways in creative mode, where a portal acts at once. A line in
// chat says when the game made a portal: for the first trip, and for one from a portal far away in
// the Nether.
public final class WidePortalGameTest implements FabricClientGameTest {
  private static final String OVERWORLD = "minecraft:overworld";
  private static final String NETHER = "minecraft:the_nether";
  private static final Pattern ONE_LINK = Pattern.compile("1 link\\..*");

  private static final Pattern NEW_PORTAL = PlayerText.exactly("mcbi.new_portal");

  // Chosen: 800 blocks in the Overworld, past the 128 in which the game looks for a portal.
  private static final int FAR_IN_NETHER = 100;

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
      player.waitForLineMatching(NEW_PORTAL);
      player.clearChat();
      travel(context, player, player.position(), Level.OVERWORLD);
      travel(context, player, east, Level.NETHER);
      player.expectNoLineMatching(NEW_PORTAL);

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
      final MemoryLog log = MemoryLog.in(world.getWorldSave().getSaveDirectory());
      final Place nether = checkTrips(context, log, middle);
      final SettingsPage page = SettingsPage.open(context, player);
      page.openTab(ScreenTab.PORTALS);
      page.waitForText(ONE_LINK);
      player.takeScreenshot("tab-portals-wide");
      page.done();

      player.runAsServer("gamemode creative @a");
      travel(context, player, player.position(), Level.OVERWORLD);
      travel(context, player, west, Level.NETHER);
      final List<JsonObject> creative = waitForTrips(context, log, 5).subList(3, 5);
      checkTrip(creative.getFirst(), nether, middle);
      checkTrip(creative.getLast(), middle, nether);

      player.expectNoLineMatching(NEW_PORTAL);
      player.moveTo(player.position().getX() + FAR_IN_NETHER, player.position().getZ());
      final BlockPos far = player.position().north(BLOCKS_IN_FRONT);
      buildPortal(player, far, far.east());
      travel(context, player, far, Level.OVERWORLD);
      player.waitForLineMatching(NEW_PORTAL);
      player.takeScreenshot("new-portal");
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
        "execute at @a run fill %d %d %d %d %d %d minecraft:%s"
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

  // Returns the place of the portal in the Nether.
  private static Place checkTrips(ClientGameTestContext context, MemoryLog log, Place middle) {
    final List<JsonObject> trips = waitForTrips(context, log, 3);
    final Place nether = place(trips.getFirst(), "to");
    if (!nether.dimension().equals(NETHER)) {
      throw new AssertionError(nether + " is not in the Nether");
    }
    checkTrip(trips.get(0), middle, nether);
    checkTrip(trips.get(1), nether, middle);
    checkTrip(trips.get(2), middle, nether);
    return nether;
  }

  private static List<JsonObject> waitForTrips(
      ClientGameTestContext context, MemoryLog log, int count) {
    try {
      context.waitFor(client -> trips(log).size() == count, WRITE_TIMEOUT_TICKS);
    } catch (AssertionError error) {
      throw new AssertionError("The log's trips are " + trips(log) + ", not " + count, error);
    }
    return trips(log);
  }

  private static List<JsonObject> trips(MemoryLog log) {
    return log.lines().stream()
        .filter(line -> line.get("type").getAsString().equals("portal_trip"))
        .toList();
  }

  private static void checkTrip(JsonObject trip, Place from, Place to) {
    if (!place(trip, "from").equals(from) || !place(trip, "to").equals(to)) {
      throw new AssertionError(trip + " is not from " + from + " to " + to);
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
