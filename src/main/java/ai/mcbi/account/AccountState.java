package ai.mcbi.account;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// The account in use and whether the mod's world features need one linked. Every change is saved to
// config/mcbi-account.json. Client thread only.
public final class AccountState {
  private final Path path;
  private final List<Runnable> listeners = new ArrayList<>();
  private Optional<Boolean> linkRequired;
  private Optional<Credentials> credentials;

  public AccountState(Path path, SavedAccount saved) {
    this.path = path;
    this.linkRequired = saved.linkRequired();
    this.credentials = saved.credentials();
  }

  public boolean isLinkRequired() {
    return linkRequired.orElse(false);
  }

  public Optional<Credentials> credentials() {
    return credentials;
  }

  public boolean isSignedIn() {
    return credentials.isPresent();
  }

  // Each change returns false when the file could not be written; the change still holds until
  // the game closes.
  public boolean changeLinkRequired(boolean isRequired) {
    if (linkRequired.equals(Optional.of(isRequired))) {
      return true;
    }
    linkRequired = Optional.of(isRequired);
    return saveAndTell();
  }

  public boolean signIn(Credentials signedIn) {
    credentials = Optional.of(signedIn);
    return saveAndTell();
  }

  public boolean signOut() {
    credentials = Optional.empty();
    return saveAndTell();
  }

  // listener runs on the client thread after each change.
  public void listen(Runnable listener) {
    listeners.add(listener);
  }

  private boolean saveAndTell() {
    final boolean hasSaved = AccountFile.save(path, new SavedAccount(linkRequired, credentials));
    for (Runnable listener : listeners) {
      listener.run();
    }
    return hasSaved;
  }
}
