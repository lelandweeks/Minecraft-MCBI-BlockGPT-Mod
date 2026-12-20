package ai.mcbi.journal;

import ai.mcbi.port.GameCalls;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

public final class CarriedMaps {
  private CarriedMaps() {}

  // Server thread only. The client is never sent a map's dimension, so this needs the server's map
  // data.
  public static List<LocatedStructure> findTargets(ServerPlayer player, Instant time) {
    final Inventory inventory = player.getInventory();
    final List<LocatedStructure> targets = new ArrayList<>();
    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
      targets.addAll(targetsOf(inventory.getItem(slot), player.level(), time));
    }
    return targets;
  }

  private static List<LocatedStructure> targetsOf(ItemStack map, ServerLevel level, Instant time) {
    final MapDecorations markers = map.get(DataComponents.MAP_DECORATIONS);
    final MapItemSavedData data = MapItem.getSavedData(map, level);
    if (markers == null || data == null) {
      return List.of();
    }
    final ServerLevel mapLevel = level.getServer().getLevel(data.dimension);
    if (mapLevel == null) {
      return List.of();
    }
    final String dimension = data.dimension.identifier().toString();
    final List<LocatedStructure> targets = new ArrayList<>();
    for (MapDecorations.Entry marker : markers.decorations().values()) {
      final int x = Mth.floor(marker.x());
      final int z = Mth.floor(marker.z());
      structure(map, marker, mapLevel)
          .filter(structure -> startsAt(structure, new BlockPos(x, 0, z), mapLevel))
          .map(structure ->
              new LocatedStructure(
                  time, structure.getRegisteredName(), dimension, x, z, LocateSource.MAP))
          .ifPresent(targets::add);
    }
    return targets;
  }

  // Empty when a data pack has put several structures in the map's tag.
  private static Optional<Holder<Structure>> structure(
      ItemStack map, MapDecorations.Entry marker, ServerLevel level) {
    return ExplorerMaps.structureTag(
            BuiltInRegistries.ITEM.getKey(map.getItem()).toString(),
            marker.type().getRegisteredName(),
            nameKey(map))
        .map(tag -> TagKey.create(Registries.STRUCTURE, Identifier.parse(tag)))
        .flatMap(tag -> level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(tag))
        .filter(structures -> structures.size() == 1)
        .map(structures -> structures.get(0));
  }

  // Whether the structure starts in that chunk and /locate shows it at position.
  private static boolean startsAt(
      Holder<Structure> structure, BlockPos position, ServerLevel level) {
    final ChunkPos chunk = GameCalls.chunkContaining(position);
    return level.getChunkSource().getGeneratorState().getPlacementsForStructure(structure).stream()
        .filter(placement -> placement.getLocatePos(chunk).equals(position))
        .anyMatch(placement -> hasStart(structure.value(), placement, chunk, level));
  }

  // As /locate looks: the game's record of the chunk first, then the chunk's own structure starts.
  // The record is missing for a map's unexplored target once the world is opened again.
  private static boolean hasStart(
      Structure structure, StructurePlacement placement, ChunkPos position, ServerLevel level) {
    final StructureManager structures = level.structureManager();
    return switch (structures.checkStructurePresence(position, structure, placement, false)) {
      case START_PRESENT -> true;
      case START_NOT_PRESENT -> false;
      case CHUNK_LOAD_NEEDED -> {
        final ChunkAccess chunk =
            level.getChunk(
                GameCalls.chunkX(position),
                GameCalls.chunkZ(position),
                ChunkStatus.STRUCTURE_STARTS);
        yield GameCalls.hasStart(structures, structure, chunk);
      }
    };
  }

  private static Optional<String> nameKey(ItemStack map) {
    final Component name = map.get(DataComponents.ITEM_NAME);
    return name != null && name.getContents() instanceof TranslatableContents translation
        ? Optional.of(translation.getKey())
        : Optional.empty();
  }
}
