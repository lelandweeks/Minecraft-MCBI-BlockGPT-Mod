package ai.mcbi.port;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.Structure;

// The game calls whose form differs between Minecraft release lines. Each line has its own copy.
public final class GameCalls {
  private GameCalls() {}

  public static ChunkPos chunkContaining(BlockPos position) {
    return ChunkPos.containing(position);
  }

  public static boolean areEntitiesLoaded(ServerLevel level, BlockPos position) {
    return level.areEntitiesLoaded(chunkContaining(position).pack());
  }

  public static int chunkX(ChunkPos chunk) {
    return chunk.x();
  }

  public static int chunkZ(ChunkPos chunk) {
    return chunk.z();
  }

  // Read from the world's settings, which never change, so any thread may ask.
  public static long seed(MinecraftServer server) {
    return server.getWorldGenSettings().options().seed();
  }

  // The game's own data pack, without any data pack a world adds.
  public static PackResources gameData() {
    return ServerPacksSource.createVanillaPackSource();
  }

  public static boolean hasStart(
      StructureManager structures, Structure structure, ChunkAccess chunk) {
    return structures.getStartForStructure(SectionPos.bottomOf(chunk), structure, chunk) != null;
  }
}
