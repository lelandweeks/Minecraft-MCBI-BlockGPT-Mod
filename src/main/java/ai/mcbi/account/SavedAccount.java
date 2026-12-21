package ai.mcbi.account;

import java.util.Optional;

// config/mcbi-account.json. linkRequired is the last answer mcbi.ai gave to whether
// the mod's world features need a linked account.
public record SavedAccount(Optional<Boolean> linkRequired, Optional<Credentials> credentials) {
  public static final SavedAccount NONE = new SavedAccount(Optional.empty(), Optional.empty());
}
