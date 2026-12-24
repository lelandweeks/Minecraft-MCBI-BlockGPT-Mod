package ai.mcbi.measurement;

import ai.mcbi.Mcbi;
import ai.mcbi.pieces.BlockKinds;
import ai.mcbi.pieces.PieceBlock;
import ai.mcbi.pieces.TellingBlocks;
import ai.mcbi.structures.FoundStructure;
import ai.mcbi.structures.StructureNames;
import com.google.gson.Gson;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

// Records the blocks that are the same in every copy of a piece the game builds in code.
final class PieceRecorder {
  private static final Set<String> BUILT_IN_CODE =
      Set.of(
          "desert-temple",
          "jungle-temple",
          "mineshaft",
          "nether-fortress",
          "ocean-monument",
          "stronghold",
          "witch-hut");

  // Chosen: 24 or more of each kind over 4 seeds.
  private static final int STRUCTURES_PER_SEED = 6;

  // Chosen: fewer copies than this could share a block by chance.
  private static final int MIN_COPIES = 8;

  // Chosen: most copies. Caves and other pieces cut into many, above all mineshafts.
  private static final double FIXED_SHARE = 0.5;

  private final StructureNames names = StructureNames.load();
  private final BlockKinds kinds = BlockKinds.load();
  private final Map<Shape, Copies> copies =
      new TreeMap<>((a, b) -> a.toString().compareTo(b.toString()));

  void record(TestServerContext server, String seed) {
    final var search = new StructureSearch(new Random(seed.hashCode()));
    for (ResourceKey<Level> dimension : List.of(Level.OVERWORLD, Level.NETHER)) {
      final List<Holder.Reference<Structure>> structures =
          server.computeOnServer(running -> builtInCode(running.getLevel(dimension)));
      for (Holder.Reference<Structure> structure : structures) {
        server.runOnServer(running -> {
          final ServerLevel level = running.getLevel(dimension);
          search
              .find(level, structure, STRUCTURES_PER_SEED)
              .forEach(start -> record(level, kindOf(structure), structure, start));
        });
      }
    }
  }

  void write(Path path) {
    final List<Map<String, Object>> pieces = new ArrayList<>();
    copies.forEach((shape, recorded) -> {
      final List<PieceBlock> fixed = recorded.fixed();
      final List<PieceBlock> telling =
          TellingBlocks.pick(kinds, fixed, shape.sizeX(), shape.sizeZ());
      Mcbi.LOGGER.info(
          "{}: {} copies, {} fixed blocks, {} kept",
          shape,
          recorded.count,
          fixed.size(),
          telling.size());
      if (!telling.isEmpty()) {
        final Map<String, List<Integer>> places = new TreeMap<>();
        telling.forEach(block ->
            places
                .computeIfAbsent(block.id(), id -> new ArrayList<>())
                .addAll(List.of(block.x(), block.y(), block.z())));
        final Map<String, Object> piece = new TreeMap<>();
        piece.put("key", shape.key());
        piece.put("name", shape.name());
        piece.put("size", List.of(shape.sizeX(), shape.sizeY(), shape.sizeZ()));
        piece.put("blocks", places);
        pieces.add(piece);
      }
    });
    final var gson = new Gson();
    // One piece a line, so a change to one shows as one.
    final String text =
        pieces.stream()
            .map(piece -> "    " + gson.toJson(piece))
            .collect(Collectors.joining(",\n", "{\n  \"pieces\": [\n", "\n  ]\n}\n"));
    try {
      Files.createDirectories(path.getParent());
      Files.writeString(path, text);
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not write " + path, exception);
    }
    Mcbi.LOGGER.info("Wrote {}", path);
  }

  private List<Holder.Reference<Structure>> builtInCode(ServerLevel level) {
    return level
        .registryAccess()
        .lookupOrThrow(Registries.STRUCTURE)
        .listElements()
        .filter(structure -> BUILT_IN_CODE.contains(kindOf(structure)))
        .filter(structure -> StructureSearch.generatesIn(level, structure))
        .toList();
  }

  private String kindOf(Holder<Structure> structure) {
    return names.kindOf(new FoundStructure(structure.getRegisteredName(), false)).key();
  }

  private void record(
      ServerLevel level, String key, Holder<Structure> structure, StructureStart start) {
    final Set<ChunkPos> chunks =
        start.getPieces().stream()
            .flatMap(piece -> StructureSearch.chunksOf(piece).stream())
            .collect(Collectors.toSet());
    ChunkSampler.load(level, chunks);
    for (StructurePiece piece : start.getPieces()) {
      final Direction facing = piece.getOrientation();
      if (facing != null) {
        record(level, key, structure.getRegisteredName(), piece, facing);
      }
    }
    chunks.forEach(chunk ->
        level.getChunkSource().removeTicketWithRadius(TicketType.PLAYER_LOADING, chunk, 0));
  }

  private void record(
      ServerLevel level, String key, String id, StructurePiece piece, Direction facing) {
    final BoundingBox box = piece.getBoundingBox();
    final boolean isAlongX = facing.getAxis() == Direction.Axis.X;
    final String type = BuiltInRegistries.STRUCTURE_PIECE.getKey(piece.getType()).toString();
    final var shape =
        new Shape(
            key,
            id + "/" + type,
            isAlongX ? box.getZSpan() : box.getXSpan(),
            box.getYSpan(),
            isAlongX ? box.getXSpan() : box.getZSpan());
    final Copies recorded = copies.computeIfAbsent(shape, made -> new Copies(new HashMap<>()));
    recorded.count++;
    BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())
        .forEach(place -> {
          final String block =
              kinds.kindOf(
                  BuiltInRegistries.BLOCK.getKey(level.getBlockState(place).getBlock()).toString());
          if (kinds.isTelling(block)) {
            recorded.blocks.merge(
                new PieceBlock(
                    isAlongX ? place.getZ() - box.minZ() : place.getX() - box.minX(),
                    place.getY() - box.minY(),
                    depth(place, box, facing),
                    block),
                1,
                Integer::sum);
          }
        });
  }

  // As the game counts it: away from the way the piece faces.
  private static int depth(BlockPos place, BoundingBox box, Direction facing) {
    return switch (facing) {
      case NORTH -> box.maxZ() - place.getZ();
      case SOUTH -> place.getZ() - box.minZ();
      case WEST -> box.maxX() - place.getX();
      default -> place.getX() - box.minX();
    };
  }

  private record Shape(String key, String name, int sizeX, int sizeY, int sizeZ) {}

  private static final class Copies {
    private final Map<PieceBlock, Integer> blocks;
    private int count;

    Copies(Map<PieceBlock, Integer> blocks) {
      this.blocks = blocks;
    }

    List<PieceBlock> fixed() {
      if (count < MIN_COPIES) {
        return List.of();
      }
      return blocks.entrySet().stream()
          .filter(entry -> entry.getValue() >= count * FIXED_SHARE)
          .map(Map.Entry::getKey)
          .toList();
    }
  }
}
