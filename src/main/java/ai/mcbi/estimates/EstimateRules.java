package ai.mcbi.estimates;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class EstimateRules {
  private static final String RESOURCE = "/assets/mcbi/structure-estimates.json";

  private final List<EstimateRule> rules;

  private EstimateRules(List<EstimateRule> rules) {
    this.rules = List.copyOf(rules);
  }

  public static EstimateRules load() {
    try (InputStream stream = EstimateRules.class.getResourceAsStream(RESOURCE);
        Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      return new EstimateRules(new Gson().fromJson(reader, RulesFile.class).rules());
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + RESOURCE, exception);
    }
  }

  // The group keys of the structures the chunk's blocks point to.
  public Set<String> estimate(ChunkContents chunk) {
    return rules.stream()
        .filter(rule -> rule.pointsTo(chunk))
        .map(EstimateRule::key)
        .collect(Collectors.toSet());
  }

  public Set<String> keys() {
    return rules.stream().map(EstimateRule::key).collect(Collectors.toSet());
  }

  // Every block a rule counts.
  public Set<String> blocks() {
    return rules.stream().flatMap(EstimateRules::blocks).collect(Collectors.toSet());
  }

  // The blocks in the chunk that the rules for one structure count.
  public Set<String> blocksSeen(String key, ChunkContents chunk) {
    return rules.stream()
        .filter(rule -> rule.key().equals(key))
        .flatMap(EstimateRules::blocks)
        .filter(chunk.blocks()::containsKey)
        .collect(Collectors.toSet());
  }

  List<EstimateRule> rules() {
    return rules;
  }

  private static Stream<String> blocks(EstimateRule rule) {
    return rule.anyOf().stream().flatMap(List::stream).flatMap(sign -> sign.blocks().stream());
  }

  private record RulesFile(List<EstimateRule> rules) {}
}
