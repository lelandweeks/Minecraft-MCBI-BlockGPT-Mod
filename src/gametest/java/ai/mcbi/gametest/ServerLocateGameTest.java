package ai.mcbi.gametest;

import java.util.List;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;

// Runs /locate structure on a dedicated server and lists what it found.
public final class ServerLocateGameTest implements FabricClientGameTest {
  // Chosen: added to the stub's port, which each line has its own of.
  private static final int ABOVE_STUB_PORT = 100;

  @Override
  public void runTest(ClientGameTestContext context) {
    try (TestDedicatedServerContext server =
        Village.worldBuilder(context).createServer(properties())) {
      final Village village = Village.find(server);
      // Only AutoCloseable is common to what connect returns on every release line.
      try (AutoCloseable connection = server.connect()) {
        locate(context, new TestPlayer(context, server), village);
      } catch (Exception exception) {
        throw new IllegalStateException("The server test failed", exception);
      }
    }
  }

  private static Properties properties() {
    final var properties = new Properties();
    properties.setProperty("server-port", Integer.toString(StubSite.port() + ABOVE_STUB_PORT));
    return properties;
  }

  private static void locate(ClientGameTestContext context, TestPlayer player, Village village) {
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
}
