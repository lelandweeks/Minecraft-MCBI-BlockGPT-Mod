package ai.mcbi.measurement;

import ai.mcbi.Mcbi;
import ai.mcbi.port.GameCalls;
import ai.mcbi.structures.FoundStructure;
import ai.mcbi.structures.StructureNames;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

// Picks the chunks to generate in a new world: those that structures touch, and random squares.
final class WorldSampler {
  // Chosen: 44 squares of 17 by 17 chunks are 12,716 chunks a seed, over 100,000 in 8 seeds. Most
  // are in the overworld, which has most of the structures.
  private static final int SQUARE_RADIUS = 8;
  private static final Map<ResourceKey<Level>, Integer> SQUARES =
      Map.of(Level.OVERWORLD, 24, Level.NETHER, 10, Level.END, 10);

  // Chosen: 24,000 blocks, the reach of the stronghold rings, so strongholds can be met.
  private static final int CHUNKS_FROM_ORIGIN = 1500;

  // Chosen: at least 3 of each kind a seed is 24 in 8 seeds.
  private static final int STRUCTURES_PER_KIND = 3;

  // Chosen: enough places to search from to find a rare structure, without searching for minutes.
  private static final int SEARCHES_PER_STRUCTURE = 12;

  // The search radius /locate uses.
  private static final int SEARCH_RADIUS = 100;

  private final TestServerContext server;
  private final ChunkSampler chunks;
  private final Random random;
  private final StructureNames names = StructureNames.load();

  WorldSampler(TestServerContext server, ChunkSampler chunks, String seed) {
    this.server = server;
    this.chunks = chunks;
    this.random = new Random(seed.hashCode());
  }

  void sample() {
    for (ResourceKey<Level> dimension : List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
      final Map<ChunkPos, Set<PlacedStructure>> structureChunks =
          server.computeOnServer(running -> structureChunks(running.getLevel(dimension)));
      chunks.sample(dimension, List.copyOf(structureChunks.keySet()), structureChunks);
      for (int i = 0; i < SQUARES.get(dimension); i++) {
        chunks.sample(dimension, randomSquare(), Map.of());
      }
      Mcbi.LOGGER.info("Sampled {}", dimension.identifier());
    }
  }

  private List<ChunkPos> randomSquare() {
    final ChunkPos center = randomChunk();
    return ChunkPos.rangeClosed(center, SQUARE_RADIUS).toList();
  }

  private ChunkPos randomChunk() {
    return new ChunkPos(
        random.nextInt(-CHUNKS_FROM_ORIGIN, CHUNKS_FROM_ORIGIN),
        random.nextInt(-CHUNKS_FROM_ORIGIN, CHUNKS_FROM_ORIGIN));
  }

  // Every chunk a piece of the searched-for structures touches, with those structures.
  private Map<ChunkPos, Set<PlacedStructure>> structureChunks(ServerLevel level) {
    final List<Holder.Reference<Structure>> here =
        level
            .registryAccess()
            .lookupOrThrow(Registries.STRUCTURE)
            .listElements()
            .filter(structure -> generatesIn(level, structure))
            .toList();
    final Map<String, Long> idsPerKind =
        here.stream().collect(Collectors.groupingBy(this::kindOf, Collectors.counting()));
    final Map<ChunkPos, Set<PlacedStructure>> chunks = new HashMap<>();
    for (Holder.Reference<Structure> structure : here) {
      final int ids = idsPerKind.get(kindOf(structure)).intValue();
      final int wanted = Math.ceilDiv(STRUCTURES_PER_KIND, ids);
      for (StructureStart start : find(level, structure, wanted)) {
        final PlacedStructure placed = ChunkSampler.placed(structure.getRegisteredName(), start);
        start.getPieces().stream()
            .flatMap(piece -> chunksOf(piece).stream())
            .forEach(chunk -> chunks.computeIfAbsent(chunk, key -> new HashSet<>()).add(placed));
      }
    }
    return chunks;
  }

  private static boolean generatesIn(ServerLevel level, Holder<Structure> structure) {
    return !level
        .getChunkSource()
        .getGeneratorState()
        .getPlacementsForStructure(structure)
        .isEmpty();
  }

  private String kindOf(Holder<Structure> structure) {
    return names.kindOf(new FoundStructure(structure.getRegisteredName(), false)).key();
  }

  private Collection<StructureStart> find(
      ServerLevel level, Holder<Structure> structure, int wanted) {
    final Map<ChunkPos, StructureStart> found = new HashMap<>();
    for (int i = 0; i < SEARCHES_PER_STRUCTURE && found.size() < wanted; i++) {
      final BlockPos from = randomChunk().getWorldPosition();
      final var nearest =
          level
              .getChunkSource()
              .getGenerator()
              .findNearestMapStructure(
                  level, HolderSet.direct(structure), from, SEARCH_RADIUS, false);
      if (nearest != null) {
        final ChunkPos chunk = GameCalls.chunkContaining(nearest.getFirst());
        found.put(chunk, startIn(level, chunk, structure.value()));
      }
    }
    if (found.size() < wanted) {
      Mcbi.LOGGER.warn("Found {} of {} {}", found.size(), wanted, structure.getRegisteredName());
    }
    return found.values();
  }

  private static StructureStart startIn(ServerLevel level, ChunkPos chunk, Structure structure) {
    return level
        .getChunkSource()
        .getChunk(
            GameCalls.chunkX(chunk), GameCalls.chunkZ(chunk), ChunkStatus.STRUCTURE_STARTS, true)
        .getStartForStructure(structure);
  }

  private static List<ChunkPos> chunksOf(StructurePiece piece) {
    final BoundingBox box = piece.getBoundingBox();
    return ChunkPos.rangeClosed(
            new ChunkPos(
                SectionPos.blockToSectionCoord(box.minX()),
                SectionPos.blockToSectionCoord(box.minZ())),
            new ChunkPos(
                SectionPos.blockToSectionCoord(box.maxX()),
                SectionPos.blockToSectionCoord(box.maxZ())))
        .toList();
  }
}
