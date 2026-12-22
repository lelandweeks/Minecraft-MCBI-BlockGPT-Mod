package ai.mcbi.sync;

import ai.mcbi.account.AccountState;
import ai.mcbi.account.Credentials;
import ai.mcbi.config.ConfigState;
import java.util.Optional;
import java.util.function.Consumer;

// The one check for everything "Back up your worlds to mcbi.ai" allows: sending and fetching world
// memory and naming favorite places. Client thread only.
public final class WorldHistory {
  private final AccountState account;
  private final ConfigState config;

  public WorldHistory(AccountState account, ConfigState config) {
    this.account = account;
    this.config = config;
  }

  // tokenChanged takes token() now and after each change to the account or the settings. Each link
  // turns the switch on for itself, so unlinking turns it off. Checked now too, since the account
  // file can go missing between games.
  public void register(Consumer<Optional<String>> tokenChanged) {
    account.listen(() -> {
      turnOffWhenUnlinked();
      tokenChanged.accept(token());
    });
    config.listen(changed -> tokenChanged.accept(token()));
    turnOffWhenUnlinked();
    tokenChanged.accept(token());
  }

  // The account token to send world history with. Empty when none may be sent: the player is not
  // linked or has the switch off.
  public Optional<String> token() {
    if (!config.current().isWorldHistoryOn()) {
      return Optional.empty();
    }
    return account.credentials().map(Credentials::token);
  }

  private void turnOffWhenUnlinked() {
    if (!account.isSignedIn() && config.current().isWorldHistoryOn()) {
      config.change(config.current().withWorldHistoryOn(false));
    }
  }
}
