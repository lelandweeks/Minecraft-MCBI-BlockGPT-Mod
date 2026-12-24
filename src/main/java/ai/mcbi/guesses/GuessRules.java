package ai.mcbi.guesses;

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

public final class GuessRules {
  private static final String RESOURCE = "/assets/mcbi/structure-guesses.json";

  private final List<GuessRule> rules;

  private GuessRules(List<GuessRule> rules) {
    this.rules = List.copyOf(rules);
  }

  public static GuessRules load() {
    try (InputStream stream = GuessRules.class.getResourceAsStream(RESOURCE);
        Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
      return new GuessRules(new Gson().fromJson(reader, RulesFile.class).rules());
    } catch (IOException exception) {
      throw new UncheckedIOException("Could not read " + RESOURCE, exception);
    }
  }

  // The group keys of the structures the chunk's blocks point to.
  public Set<String> guess(ChunkContents chunk) {
    return rules.stream()
        .filter(rule -> rule.pointsTo(chunk))
        .map(GuessRule::key)
        .collect(Collectors.toSet());
  }

  public Set<String> keys() {
    return rules.stream().map(GuessRule::key).collect(Collectors.toSet());
  }

  // Every block a rule counts.
  public Set<String> blocks() {
    return rules.stream().flatMap(GuessRules::blocks).collect(Collectors.toSet());
  }

  // The blocks in the chunk that the rules for one structure count.
  public Set<String> blocksSeen(String key, ChunkContents chunk) {
    return rules.stream()
        .filter(rule -> rule.key().equals(key))
        .flatMap(GuessRules::blocks)
        .filter(chunk.blocks()::containsKey)
        .collect(Collectors.toSet());
  }

  List<GuessRule> rules() {
    return rules;
  }

  private static Stream<String> blocks(GuessRule rule) {
    return rule.anyOf().stream().flatMap(List::stream).flatMap(sign -> sign.blocks().stream());
  }

  private record RulesFile(List<GuessRule> rules) {}
}
