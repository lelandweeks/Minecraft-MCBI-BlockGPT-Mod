package ai.mcbi.gametest;

import java.util.List;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;

// Turns the backup on in the sample world, two of whose favorite places have no name, and never
// asks for the list. The stub names one of them. Listing the places after that shows the name, and
// asks for no more the same day.
public final class PlaceNamesGameTest implements FabricClientGameTest {
  private static final String BACK_UP = "mcbi.settings.world_history";

  private static final Pattern NAMED_PLACE =
      Pattern.compile(".*" + Pattern.quote(StubSite.PLACE_NAME) + ".*");

  // WorldSync looks once a minute whether a minute has passed since its last send, which the test
  // before this one can have made. Half a minute is added for the requests.
  private static final int SEND_TIMEOUT_TICKS = 150 * 20;
  // Chosen: the mod looks for places without a name as it answers.
  private static final int NOTHING_ASKED_TICKS = 5 * 20;

  @Override
  public void runTest(ClientGameTestContext context) {
    final TestWorldSave save;
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      save = world.getWorldSave();
      new TestPlayer(context, world.getServer()).waitForChunks();
    }
    final var log = MemoryLog.in(save.getSaveDirectory());
    log.waitForClosed(context);
    log.replaceWithSample();
    try (StubSite site = StubSite.start();
        TestSingleplayerContext world = save.open()) {
      final var player = new TestPlayer(context, world.getServer());
      player.waitForChunks();
      TestAccount.signIn(player);
      SettingsPage.change(context, player, BACK_UP, "mcbi.settings.off");
      context.waitFor(client -> isNamed(log), SEND_TIMEOUT_TICKS);

      player.type("/mcbi places");
      player.waitForLineMatching(NAMED_PLACE);
      context.waitTicks(NOTHING_ASKED_TICKS);
      checkAskedOnce(site);
      TestAccount.signOut(player);
    }
  }

  private static boolean isNamed(MemoryLog log) {
    return log.lines().stream()
        .filter(line -> MemoryLog.type(line).equals("favorite_place"))
        .anyMatch(line -> line.get("name").getAsString().equals(StubSite.PLACE_NAME));
  }

  private static void checkAskedOnce(StubSite site) {
    final List<String> asked =
        site.requests().stream()
            .filter(request -> request.startsWith(StubSite.PLACE_NAMES_PATH))
            .toList();
    if (asked.size() != 1) {
      throw new AssertionError("The stub was asked for names with " + asked);
    }
  }
}
