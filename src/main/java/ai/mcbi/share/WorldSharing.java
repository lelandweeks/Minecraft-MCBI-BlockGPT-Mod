package ai.mcbi.share;

import ai.mcbi.account.AccountState;
import ai.mcbi.account.Credentials;
import ai.mcbi.config.ConfigState;
import ai.mcbi.net.Site;
import java.util.Optional;
import java.util.function.Supplier;

// The one check for every request that carries world details, made as the request is built.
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

  // Each account turns sharing on for itself, so signing out turns it off. Checked at startup too,
  // since the account file can go missing between games.
  public void register() {
    account.listen(this::turnOffWhenSignedOut);
    turnOffWhenSignedOut();
  }

  // details runs only when they may be sent.
  public Optional<SharedDetails> share(Supplier<WorldDetails> details) {
    return token().map(token -> new SharedDetails(token, details.get()));
  }

  // The account token to send with the details. Empty when they may not be sent: the player is
  // signed out or has sharing off, or the development address could let others read the token.
  public Optional<String> token() {
    if (!config.current().isSharingWorldDetails() || !site.canSendSecrets()) {
      return Optional.empty();
    }
    return account.credentials().map(Credentials::token);
  }

  private void turnOffWhenSignedOut() {
    if (!account.isSignedIn() && config.current().isSharingWorldDetails()) {
      config.change(config.current().withSharingWorldDetails(false));
    }
  }
}
