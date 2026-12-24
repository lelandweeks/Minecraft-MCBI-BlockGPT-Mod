package ai.mcbi.measurement;

import ai.mcbi.Mcbi;
import ai.mcbi.guesses.ChunkContents;
import ai.mcbi.guesses.ChunkReader;
import ai.mcbi.guesses.GuessRules;
import ai.mcbi.guesses.RuleSet;
import ai.mcbi.pieces.BlockKinds;
import ai.mcbi.pieces.NearbyChunks;
import ai.mcbi.pieces.Piece;
import ai.mcbi.pieces.PieceFinder;
import ai.mcbi.pieces.PieceMatch;
import ai.mcbi.pieces.PieceNeed;
import ai.mcbi.pieces.RecordedPieces;
import ai.mcbi.pieces.TemplatePieces;
import ai.mcbi.port.GameCalls;
import ai.mcbi.structures.ChunkStructures;
import ai.mcbi.structures.ReachingStructure;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

// Loads chunks on a server with no players and hands on what is in each.
final class ChunkSampler {
  // Chosen: as many chunks as a square, so memory use stays level.
  private static final int BATCH_SIZE = 289;

  // Chosen: below this many chunks in memory, the last batch is mostly unloaded.
  private static final int UNLOADED_CHUNKS = 2000;

  // Chosen: 0.1 ms, as the game's own server waits for tasks.
  private static final long POLL_NANOS = 100_000;

  // Chosen: a batch takes seconds. An error on one of the game's worker threads leaves a chunk that
  // never comes.
  private static final long BATCH_TIMEOUT_NANOS = TimeUnit.MINUTES.toNanos(3);

  // Chosen: the lowest share the report tries is 70%. Lower ones show what was nearly found.
  private static final double MIN_SHARE = 0.6;

  // Chosen: half the cores of the Mac this runs on, so the times are close to those in a game.
  private static final int WORKERS = 5;

  private final ClientGameTestContext context;
  private final TestServerContext server;
  private final Consumer<ChunkSample> samples;
  private final ChunkReader rulesReader = ChunkReader.of(ruleBlocks());
  private final ChunkReader allReader =
      ChunkReader.of(
          BuiltInRegistries.BLOCK.keySet().stream()
              .map(Object::toString)
              .collect(Collectors.toSet()));

  private final PieceFinder finder;
  private final int[] kindByBlock;
  private final ExecutorService workers;

  ChunkSampler(
      ClientGameTestContext context, TestServerContext server, Consumer<ChunkSample> samples) {
    this.context = context;
    this.server = server;
    this.samples = samples;
    final long start = System.nanoTime();
    final BlockKinds kinds = BlockKinds.load();
    final List<Piece> pieces = new ArrayList<>(TemplatePieces.load(kinds));
    pieces.addAll(RecordedPieces.load(kinds));
    this.finder = new PieceFinder(kinds, pieces, lowered(PieceNeed.load()));
    this.kindByBlock = NearbyChunks.numberBlocks(kinds);
    Mcbi.LOGGER.info(
        "Read {} pieces in {} ms",
        pieces.size(),
        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
    this.workers =
        Executors.newFixedThreadPool(
            WORKERS,
            task -> {
              final var worker = new Thread(task, "piece-finder");
              worker.setDaemon(true);
              return worker;
            });
  }

  // searched holds the structures a chunk was picked for. canLoad says which chunks around the
  // sampled ones may be loaded too.
  void sample(
      ResourceKey<Level> dimension,
      List<ChunkPos> chunks,
      Map<ChunkPos, Set<PlacedStructure>> searched,
      Predicate<ChunkPos> canLoad) {
    for (int from = 0; from < chunks.size(); from += BATCH_SIZE) {
      final List<ChunkPos> batch = chunks.subList(from, Math.min(from + BATCH_SIZE, chunks.size()));
      server.runOnServer(running -> {
        final ServerLevel level = running.getLevel(dimension);
        final Set<ChunkPos> loaded = withNeighbors(batch, canLoad);
        load(level, loaded);
        // Each chunk is copied here, on the server thread, and searched on another.
        final List<CompletableFuture<ChunkSample>> sampled =
            batch.stream()
                .map(chunk -> sample(level, chunk, searched.getOrDefault(chunk, Set.of())))
                .toList();
        sampled.forEach(sample -> samples.accept(sample.join()));
        loaded.forEach(chunk ->
            level.getChunkSource().removeTicketWithRadius(TicketType.PLAYER_LOADING, chunk, 0));
      });
      waitForUnload(dimension);
    }
  }

  private static Set<ChunkPos> withNeighbors(List<ChunkPos> chunks, Predicate<ChunkPos> canLoad) {
    final Set<ChunkPos> all = new HashSet<>(chunks);
    chunks.stream()
        .flatMap(chunk -> ChunkPos.rangeClosed(chunk, 1))
        .filter(canLoad)
        .forEach(all::add);
    return all;
  }

  private void waitForUnload(ResourceKey<Level> dimension) {
    while (server.computeOnServer(
            running -> running.getLevel(dimension).getChunkSource().getLoadedChunksCount())
        > UNLOADED_CHUNKS) {
      context.waitTick();
    }
  }

  // The report tries several shares, so the samples hold matches below what a guess needs.
  private static Map<String, PieceNeed> lowered(Map<String, PieceNeed> needs) {
    return needs.entrySet().stream()
        .collect(
            Collectors.toMap(
                Map.Entry::getKey, need -> new PieceNeed(MIN_SHARE, need.getValue().kinds())));
  }

  // Generates the chunks, or reads them from a saved world. Runs the chunk tasks that need the
  // server thread while the workers do the rest.
  static void load(ServerLevel level, Collection<ChunkPos> chunks) {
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

  private CompletableFuture<ChunkSample> sample(
      ServerLevel level, ChunkPos position, Set<PlacedStructure> searched) {
    final LevelChunk chunk =
        level.getChunkSource().getChunkNow(GameCalls.chunkX(position), GameCalls.chunkZ(position));
    final long start = System.nanoTime();
    final ChunkContents counted = rulesReader.read(chunk);
    final long readNanos = System.nanoTime() - start;
    final ChunkContents all = allReader.read(chunk);
    if (!all.blocks().entrySet().containsAll(counted.blocks().entrySet())) {
      throw new AssertionError("The two readings of chunk " + position + " differ");
    }
    final Set<PlacedStructure> reaching =
        ChunkStructures.reaching(level, position).stream()
            .map(ChunkSampler::placed)
            .collect(Collectors.toSet());
    final Set<PlacedStructure> near = new HashSet<>(referenced(level, chunk));
    near.removeAll(reaching);
    final long inhabitedTicks = chunk.getInhabitedTime();
    final long copyStart = System.nanoTime();
    final NearbyChunks blocks =
        NearbyChunks.copy(
            kindByBlock,
            chunk,
            (x, z) ->
                Optional.ofNullable(
                    level
                        .getChunkSource()
                        .getChunkNow(
                            GameCalls.chunkX(position) + x, GameCalls.chunkZ(position) + z)));
    final long copyNanos = System.nanoTime() - copyStart;
    return CompletableFuture.supplyAsync(
        () -> {
          final long findStart = System.nanoTime();
          final Set<PieceMatch> matches = finder.find(blocks);
          final long findNanos = System.nanoTime() - findStart;
          return new ChunkSample(
              GameCalls.chunkX(position),
              GameCalls.chunkZ(position),
              searched,
              reaching,
              near,
              all,
              inhabitedTicks,
              readNanos,
              copyNanos,
              findNanos,
              SampledMatches.best(matches));
        },
        workers);
  }

  private static PlacedStructure placed(ReachingStructure structure) {
    return placed(structure.id(), structure.start());
  }

  static PlacedStructure placed(String id, StructureStart structure) {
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

  private static Set<String> ruleBlocks() {
    final GuessRules rules = GuessRules.load();
    return Arrays.stream(RuleSet.values())
        .flatMap(ruleSet -> rules.blocks(ruleSet).stream())
        .collect(Collectors.toSet());
  }
}
