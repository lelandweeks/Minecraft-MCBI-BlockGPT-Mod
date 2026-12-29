package ai.mcbi.gametest;

import ai.mcbi.estimates.ServerEstimates;
import java.util.List;
import java.util.Properties;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;

// On a dedicated server: estimates a village, keeps it out of world history, finds it
// with /locate structure, and lets the server turn the stack off.
public final class ServerGameTest implements FabricClientGameTest {
  // Chosen: added to the stub's port, which each line has its own of.
  private static final int ABOVE_STUB_PORT = 100;

  // Chosen: past the 5 s the mod waits after joining, and one of its once-a-second scans.
  private static final int ESTIMATE_WAIT_TICKS = 7 * 20;

  private static final List<DrawnStack.Line> ESTIMATED_VILLAGE =
      List.of(new DrawnStack.Line("Village", "minecraft:bell"));

  // What a player types comes after their name.
  private static final Pattern TYPED_BY_PLAYER =
      Pattern.compile("<.+> " + ServerEstimates.OFF_MESSAGE);
  private static final String NEXT_MESSAGE = "Welcome";

  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestDedicatedServerContext server =
        Village.worldBuilder(context).createServer(properties())) {
      final Village village = Village.find(server);
      // Only AutoCloseable is common to what connect returns on every release line.
      try (AutoCloseable connection = server.connect()) {
        final var player = new TestPlayer(context, server);
        estimate(context, player, village);
        locate(player, village);
        turnOffByServer(context, player, village);
      } catch (Exception exception) {
        throw new IllegalStateException("The server test failed", exception);
      }
    }
    final SettingsPage left = SettingsPage.openFromTitle(context);
    left.press(SettingsPage.STRUCTURE_STACK_SHOWN_ON_SERVERS, "mcbi.settings.on");
    left.doneToTitle();
  }

  private static Properties properties() {
    final var properties = new Properties();
    properties.setProperty("server-port", Integer.toString(StubSite.port() + ABOVE_STUB_PORT));
    return properties;
  }

  private static void estimate(ClientGameTestContext context, TestPlayer player, Village village) {
    village.standIn(player);
    context.waitTicks(ESTIMATE_WAIT_TICKS);
    DrawnStack.waitFor(context, List.of());
    SettingsPage.change(
        context, player, SettingsPage.STRUCTURE_STACK_SHOWN_ON_SERVERS, "mcbi.settings.off");
    DrawnStack.waitFor(context, ESTIMATED_VILLAGE);
    player.takeScreenshot("structures-on-server");
    player.type("/mcbi structures");
    player.waitForChat(List.of(PlayerText.of("mcbi.answers.structures.none_on_server")));
  }

  private static void locate(TestPlayer player, Village village) {
    player.runAsServer("op @a");
    village.standAway(player);
    player.type("/locate structure minecraft:village_plains");
    player.waitForChat(
        List.of(
            PlayerText.of(
                "commands.locate.structure.success",
                "minecraft:village_plains",
                PlayerText.of(
                    "chat.square_brackets",
                    PlayerText.of("chat.coordinates", village.x(), "~", village.z())),
                Village.BLOCKS_AWAY)));
    player.type("/mcbi structures");
    player.waitForChat(
        List.of(
            PlayerText.of(
                "mcbi.answers.structures.header", PlayerText.of("mcbi.dimension.overworld")),
            PlayerText.of(
                "mcbi.answers.structures.kind_from_locate",
                "Village",
                1,
                village.position(),
                Village.distance())));
    player.takeScreenshot("server-locate");
  }

  private static void turnOffByServer(
      ClientGameTestContext context, TestPlayer player, Village village) {
    village.standIn(player);
    player.type(ServerEstimates.OFF_MESSAGE);
    player.waitForChatMatching(List.of(TYPED_BY_PLAYER));
    DrawnStack.waitFor(context, ESTIMATED_VILLAGE);

    player.runAsServer("tellraw @a \"" + ServerEstimates.OFF_MESSAGE + "\"");
    player.runAsServer("tellraw @a \"" + NEXT_MESSAGE + "\"");
    player.waitForChatMatching(List.of(TYPED_BY_PLAYER, Pattern.compile(NEXT_MESSAGE)));
    DrawnStack.waitFor(context, List.of());
    player.takeScreenshot("structures-on-server-off-by-server");
    context.waitTicks(ESTIMATE_WAIT_TICKS);
    DrawnStack.waitFor(context, List.of());

    final SettingsPage page = SettingsPage.open(context, player);
    page.expectGray(SettingsPage.STRUCTURE_STACK_SHOWN_ON_SERVERS, "mcbi.settings.off");
    player.takeScreenshot("settings-stack-off-by-server");
    page.cancel();
  }
}
