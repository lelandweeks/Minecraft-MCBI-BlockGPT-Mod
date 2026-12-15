package ai.mcbi.share;

import ai.mcbi.account.AccountState;
import ai.mcbi.account.Credentials;
import ai.mcbi.config.ConfigState;
import ai.mcbi.net.Site;
import java.util.Optional;

// Every request that carries world details asks here as it is built, and nothing else decides.
// Client thread only.
public final class WorldSharing {
  private final AccountState account;
  private final ConfigState config;
  private final Site site;

  public WorldSharing(AccountState account, ConfigState config, Site site) {
    this.account = account;
    this.config = config;
    this.site = site;
  }

  // The account token to send with the details. Empty when they may not be sent: the player is
  // signed out or has sharing off, or the development address could let others read the token.
  public Optional<String> token() {
    if (!config.current().isSharingWorldDetails() || !site.canSendSecrets()) {
      return Optional.empty();
    }
    return account.credentials().map(Credentials::token);
  }
}
