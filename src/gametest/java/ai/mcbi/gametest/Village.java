package ai.mcbi.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.StructureTags;

// The village nearest the spawn of a flat world with the seed Fabric's game tests use, so it stands
// at the same spot on every run. x and z are the ones /locate shows. A village from
// /place structure would not do: the game keeps no record of one, so no mod can find it.
record Village(int x, int z) {
  // Chosen: past the houses of any village, which reach 80 blocks from its middle, and close enough
  // that the player still sees chunks of it.
  static final int BLOCKS_AWAY = 100;

  // The search radius /locate uses.
  private static final int SEARCH_RADIUS = 100;

  static TestWorldBuilder worldBuilder(ClientGameTestContext context) {
    return context.worldBuilder().adjustSettings(settings -> settings.setGenerateStructures(true));
  }

  static Village find(TestServerContext server) {
    final BlockPos found =
        server.computeOnServer(running ->
            running
                .overworld()
                .findNearestMapStructure(
                    StructureTags.VILLAGE, BlockPos.ZERO, SEARCH_RADIUS, false));
    return new Village(found.getX(), found.getZ());
  }

  void standIn(TestPlayer player) {
    player.moveTo(x, z);
  }

  void standAway(TestPlayer player) {
    player.moveTo(x + BLOCKS_AWAY, z);
  }

  String position() {
    return PlayerText.position(x, z);
  }

  static String distance() {
    return PlayerText.of("mcbi.answers.blocks", BLOCKS_AWAY);
  }
}
