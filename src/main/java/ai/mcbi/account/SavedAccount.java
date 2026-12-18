package ai.mcbi.account;

import java.util.Optional;

// config/mcbi-account.json. accountsRequired is the last answer mcbi.ai gave.
public record SavedAccount(Optional<Boolean> accountsRequired, Optional<Credentials> credentials) {
  public static final SavedAccount NONE = new SavedAccount(Optional.empty(), Optional.empty());
}
