package ai.mcbi.measurement;

import ai.mcbi.guesses.ChunkContents;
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
  public Set<String> guess(ChunkContents chunk) {
    return rules.guess(chunk, ruleSet);
  }

  @Override
  public Set<String> seen(String kind, ChunkContents chunk) {
    return rules.blocksSeen(kind, chunk, ruleSet);
  }
}
