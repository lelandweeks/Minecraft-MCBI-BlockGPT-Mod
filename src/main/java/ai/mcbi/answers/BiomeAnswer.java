package ai.mcbi.answers;

import ai.mcbi.IdNames;
import ai.mcbi.journal.ChunkLoaded;
import ai.mcbi.journal.Place;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

public final class BiomeAnswer {
  private static final Set<Character> VOWELS = Set.of('A', 'E', 'I', 'O', 'U');

  private BiomeAnswer() {}

  public static ChatText describeNearest(List<ChunkLoaded> chunks, String biome, Place player) {
    final ChatText name = GameNames.biome(biome);
    final List<ChunkLoaded> holding =
        chunks.stream().filter(chunk -> chunk.biomes().contains(biome)).toList();
    final List<ChunkLoaded> here =
        holding.stream().filter(chunk -> chunk.dimension().equals(player.dimension())).toList();
    if (!here.isEmpty()) {
      return nearest(here, name, player);
    }
    if (!holding.isEmpty()) {
      final Set<String> dimensions =
          holding.stream()
              .map(ChunkLoaded::dimension)
              .collect(Collectors.toCollection(TreeSet::new));
      return new ChatText.Translated(
          "mcbi.answers.biome.other_dimension",
          name,
          DimensionNames.name(player.dimension()),
          ChatText.joined(dimensions.stream().map(DimensionNames::name).toList()));
    }
    final boolean takesAn = VOWELS.contains(IdNames.toTitleWords(biome).charAt(0));
    return new ChatText.Translated(
        takesAn ? "mcbi.answers.biome.none_an" : "mcbi.answers.biome.none", name);
  }

  // here is not empty.
  private static ChatText nearest(List<ChunkLoaded> here, ChatText name, Place player) {
    final ChunkLoaded nearest =
        here.stream()
            .min(Comparator.comparingDouble(chunk -> distance(chunk, player)))
            .orElseThrow();
    return new ChatText.Translated(
        "mcbi.answers.biome.found",
        name,
        Position.describe(ChunkCenter.block(nearest.x()), ChunkCenter.block(nearest.z())),
        GroundDistance.describeBlocks(distance(nearest, player)));
  }

  private static double distance(ChunkLoaded chunk, Place player) {
    return GroundDistance.measureBetween(
        player.x(), player.z(), ChunkCenter.block(chunk.x()), ChunkCenter.block(chunk.z()));
  }
}
