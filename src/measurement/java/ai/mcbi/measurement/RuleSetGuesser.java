package ai.mcbi.measurement;

import ai.mcbi.guesses.GuessRules;
import ai.mcbi.guesses.RuleSet;
import java.util.Locale;
import java.util.Set;

record RuleSetGuesser(GuessRules rules, RuleSet ruleSet) implements Guesser {
  @Override
  public String name() {
    return ruleSet.name().toLowerCase(Locale.ROOT);
  }

  @Override
  public Set<String> kinds() {
    return rules.keys();
  }

  @Override
  public Set<String> guess(ChunkSample chunk) {
    return rules.guess(chunk.contents(), ruleSet);
  }

  @Override
  public Set<String> seen(String kind, ChunkSample chunk) {
    return rules.blocksSeen(kind, chunk.contents(), ruleSet);
  }
}
