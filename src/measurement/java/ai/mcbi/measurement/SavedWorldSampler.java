package ai.mcbi.measurement;

import ai.mcbi.Mcbi;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;

// Samples every finished chunk of a saved world.
final class SavedWorldSampler {
  // A region file starts with a 4-byte place for each of its 32 by 32 chunks, 0 for one not saved.
  private static final int REGION_SIZE = 32;

  private final TestServerContext server;
  private final ChunkSampler sampler;

  SavedWorldSampler(TestServerContext server, ChunkSampler sampler) {
    this.server = server;
    this.sampler = sampler;
  }

  void sample() {
    for (ResourceKey<Level> dimension : List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
      final Map<Path, List<ChunkPos>> finished =
          server.computeOnServer(running -> finishedChunks(running.getLevel(dimension)));
      final Set<ChunkPos> all =
          finished.values().stream().flatMap(List::stream).collect(Collectors.toSet());
      finished
          .values()
          .forEach(chunks -> sampler.sample(dimension, chunks, Map.of(), all::contains));
      Mcbi.LOGGER.info("Sampled {}", dimension.identifier());
    }
  }

  // By region file.
  private static Map<Path, List<ChunkPos>> finishedChunks(ServerLevel level) {
    final Map<Path, List<ChunkPos>> chunks = new TreeMap<>();
    regions(level).forEach(region -> chunks.put(region, finished(level, savedChunks(region))));
    return chunks;
  }

  private static List<Path> regions(ServerLevel level) {
    final Path folder =
        DimensionType.getStorageFolder(
                level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT))
            .resolve("region");
    try (Stream<Path> files = Files.list(folder)) {
      return files.filter(file -> file.toString().endsWith(".mca")).sorted().toList();
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not list " + folder, exception);
    }
  }

  private static List<ChunkPos> savedChunks(Path region) {
    // Named r.<x>.<z>.mca.
    final String[] name = region.getFileName().toString().split("\\.");
    final int regionX = Integer.parseInt(name[1]);
    final int regionZ = Integer.parseInt(name[2]);
    final List<ChunkPos> saved = new ArrayList<>();
    try (var header = new DataInputStream(Files.newInputStream(region))) {
      for (int i = 0; i < REGION_SIZE * REGION_SIZE && header.available() > 0; i++) {
        if (header.readInt() != 0) {
          saved.add(
              new ChunkPos(
                  regionX * REGION_SIZE + i % REGION_SIZE,
                  regionZ * REGION_SIZE + i / REGION_SIZE));
        }
      }
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + region, exception);
    }
    return saved;
  }

  // Loading an unfinished chunk would generate the rest of it.
  private static List<ChunkPos> finished(ServerLevel level, List<ChunkPos> saved) {
    return saved.stream().filter(chunk -> isFinished(level, chunk)).toList();
  }

  // The field is Status in chunks an older game saved, and status in those a newer one has. A newer
  // game redoes a step of a finished chunk. Until then retrogen holds the status it had.
  private static boolean isFinished(ServerLevel level, ChunkPos chunk) {
    final var fields =
        new CollectFields(
            new FieldSelector(StringTag.TYPE, "Status"),
            new FieldSelector(StringTag.TYPE, "status"),
            new FieldSelector("retrogen", StringTag.TYPE, "target_status"));
    level.getChunkSource().chunkScanner().scanChunk(chunk, fields).join();
    return fields.getResult() instanceof CompoundTag tag
        && (isFull(tag, "Status")
            || isFull(tag, "status")
            || isFull(tag.getCompoundOrEmpty("retrogen"), "target_status"));
  }

  private static boolean isFull(CompoundTag tag, String field) {
    return tag.getStringOr(field, "").equals("minecraft:full");
  }
}
