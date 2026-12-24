package ai.mcbi.measurement;

import ai.mcbi.Mcbi;
import ai.mcbi.guesses.ChunkContents;
import ai.mcbi.guesses.ChunkReader;
import ai.mcbi.guesses.GuessRules;
import ai.mcbi.guesses.RuleSet;
import ai.mcbi.port.GameCalls;
import ai.mcbi.structures.ChunkStructures;
import ai.mcbi.structures.FoundStructure;
import ai.mcbi.structures.ReachingStructure;
import ai.mcbi.structures.StructureNames;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

// Generates chunks on a server with no players and records what is in them.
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

  // Chosen: as many chunks as a square, so memory use stays level.
  private static final int BATCH_SIZE = 289;

  // Chosen: below this many chunks in memory, the last batch is mostly unloaded.
  private static final int UNLOADED_CHUNKS = 2000;

  // Chosen: 0.1 ms, as the game's own server waits for tasks.
  private static final long POLL_NANOS = 100_000;

  // Chosen: a batch takes seconds. An error on one of the game's worker threads leaves a chunk that
  // never comes.
  private static final long BATCH_TIMEOUT_NANOS = TimeUnit.MINUTES.toNanos(3);

  private final ClientGameTestContext context;
  private final TestServerContext server;
  private final Random random;
  private final StructureNames names = StructureNames.load();
  private final ChunkReader wideReader = ChunkReader.of(GuessRules.load().blocks(RuleSet.WIDE));
  private final ChunkReader allReader =
      ChunkReader.of(
          BuiltInRegistries.BLOCK.keySet().stream()
              .map(Object::toString)
              .collect(Collectors.toSet()));

  WorldSampler(ClientGameTestContext context, TestServerContext server, String seed) {
    this.context = context;
    this.server = server;
    this.random = new Random(seed.hashCode());
  }

  List<ChunkSample> sample() {
    final List<ChunkSample> samples = new ArrayList<>();
    for (ResourceKey<Level> dimension : List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
      final Map<ChunkPos, Set<PlacedStructure>> structureChunks =
          server.computeOnServer(running -> structureChunks(running.getLevel(dimension)));
      samples.addAll(sample(dimension, List.copyOf(structureChunks.keySet()), structureChunks));
      for (int i = 0; i < SQUARES.get(dimension); i++) {
        samples.addAll(sample(dimension, randomSquare(), Map.of()));
      }
      Mcbi.LOGGER.info("Sampled {} chunks up to {}", samples.size(), dimension.identifier());
    }
    return samples;
  }

  private List<ChunkSample> sample(
      ResourceKey<Level> dimension,
      List<ChunkPos> chunks,
      Map<ChunkPos, Set<PlacedStructure>> searched) {
    final List<ChunkSample> samples = new ArrayList<>();
    for (int from = 0; from < chunks.size(); from += BATCH_SIZE) {
      final List<ChunkPos> batch = chunks.subList(from, Math.min(from + BATCH_SIZE, chunks.size()));
      server.runOnServer(running -> {
        final ServerLevel level = running.getLevel(dimension);
        generate(level, batch);
        batch.forEach(
            chunk -> samples.add(sample(level, chunk, searched.getOrDefault(chunk, Set.of()))));
        batch.forEach(chunk ->
            level.getChunkSource().removeTicketWithRadius(TicketType.PLAYER_LOADING, chunk, 0));
      });
      waitForUnload(dimension);
    }
    return samples;
  }

  private void waitForUnload(ResourceKey<Level> dimension) {
    while (server.computeOnServer(
            running -> running.getLevel(dimension).getChunkSource().getLoadedChunksCount())
        > UNLOADED_CHUNKS) {
      context.waitTick();
    }
  }

  // Runs the chunk tasks that need the server thread while the workers generate.
  private static void generate(ServerLevel level, Collection<ChunkPos> chunks) {
    final ServerChunkCache source = level.getChunkSource();
    final CompletableFuture<?> all =
        CompletableFuture.allOf(
            chunks.stream()
                .map(
                    chunk -> source.addTicketAndLoadWithRadius(TicketType.PLAYER_LOADING, chunk, 0))
                .toArray(CompletableFuture[]::new));
    final long start = System.nanoTime();
    while (!all.isDone()) {
      if (System.nanoTime() - start > BATCH_TIMEOUT_NANOS) {
        throw new IllegalStateException("A chunk was never generated. Run the measurement again");
      }
      if (!source.pollTask()) {
        LockSupport.parkNanos(POLL_NANOS);
      }
    }
    all.join();
  }

  private ChunkSample sample(ServerLevel level, ChunkPos position, Set<PlacedStructure> searched) {
    final LevelChunk chunk =
        level.getChunkSource().getChunkNow(GameCalls.chunkX(position), GameCalls.chunkZ(position));
    final long start = System.nanoTime();
    final ChunkContents wide = wideReader.read(chunk);
    final long readNanos = System.nanoTime() - start;
    final ChunkContents all = allReader.read(chunk);
    if (!all.blocks().entrySet().containsAll(wide.blocks().entrySet())) {
      throw new AssertionError("The two readings of chunk " + position + " differ");
    }
    final Set<PlacedStructure> reaching =
        ChunkStructures.reaching(level, position).stream()
            .map(WorldSampler::placed)
            .collect(Collectors.toSet());
    final Set<PlacedStructure> near = new HashSet<>(referenced(level, chunk));
    near.removeAll(reaching);
    return new ChunkSample(
        GameCalls.chunkX(position),
        GameCalls.chunkZ(position),
        searched,
        reaching,
        near,
        all,
        readNanos);
  }

  private static PlacedStructure placed(ReachingStructure structure) {
    return placed(structure.id(), structure.start());
  }

  private static PlacedStructure placed(String id, StructureStart structure) {
    final ChunkPos start = structure.getChunkPos();
    return new PlacedStructure(id, GameCalls.chunkX(start), GameCalls.chunkZ(start));
  }

  private static Set<PlacedStructure> referenced(ServerLevel level, LevelChunk chunk) {
    final Registry<Structure> registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
    final Set<PlacedStructure> found = new HashSet<>();
    for (Map.Entry<Structure, LongSet> entry : chunk.getAllReferences().entrySet()) {
      final String id = registry.getKey(entry.getKey()).toString();
      for (long start : entry.getValue()) {
        found.add(new PlacedStructure(id, ChunkPos.getX(start), ChunkPos.getZ(start)));
      }
    }
    return found;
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
        final PlacedStructure placed = placed(structure.getRegisteredName(), start);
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
