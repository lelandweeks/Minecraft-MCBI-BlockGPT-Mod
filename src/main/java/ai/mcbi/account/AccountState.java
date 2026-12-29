package ai.mcbi.account;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// The account in use and whether the mod's world features need one linked. Every change is saved to
// the account file. Client thread only.
public final class AccountState {
  // Empty when this computer's id is not known, so nothing can be saved.
  private final Optional<Path> path;
  private final List<Runnable> listeners = new ArrayList<>();
  private Optional<Boolean> linkRequired;
  private Optional<Credentials> credentials;

  public AccountState(Optional<Path> path, SavedAccount saved) {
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
    final var changed = new SavedAccount(linkRequired, credentials);
    final boolean hasSaved = path.isPresent() && AccountFile.save(path.get(), changed);
    for (Runnable listener : listeners) {
      listener.run();
    }
    return hasSaved;
  }
}
