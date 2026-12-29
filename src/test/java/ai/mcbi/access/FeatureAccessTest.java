package ai.mcbi.access;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.mcbi.account.AccountFile;
import ai.mcbi.account.AccountState;
import ai.mcbi.account.Credentials;
import ai.mcbi.account.SavedAccount;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureAccessTest {
  private static final Optional<Credentials> SIGNED_IN =
      Optional.of(new Credentials("token-1", "steve"));
  private static final Optional<Credentials> SIGNED_OUT = Optional.empty();

  @TempDir Path folder;

  @Test
  void withNoAnswerSavedOrFetchedEveryoneIsAllowed() {
    assertTrue(isAllowed(Optional.empty(), SIGNED_OUT, Optional.empty()));
    assertTrue(isAllowed(Optional.empty(), SIGNED_IN, Optional.empty()));
  }

  @Test
  void theSavedAnswerDecidesUntilMcbiAiAnswers() {
    assertFalse(isAllowed(Optional.of(true), SIGNED_OUT, Optional.empty()));
    assertTrue(isAllowed(Optional.of(true), SIGNED_IN, Optional.empty()));
    assertTrue(isAllowed(Optional.of(false), SIGNED_OUT, Optional.empty()));
    assertTrue(isAllowed(Optional.of(false), SIGNED_IN, Optional.empty()));
  }

  @Test
  void theFetchedAnswerReplacesTheSavedOne() {
    assertFalse(isAllowed(Optional.empty(), SIGNED_OUT, Optional.of(true)));
    assertTrue(isAllowed(Optional.empty(), SIGNED_IN, Optional.of(true)));
    assertFalse(isAllowed(Optional.of(false), SIGNED_OUT, Optional.of(true)));
    assertTrue(isAllowed(Optional.of(true), SIGNED_OUT, Optional.of(false)));
    assertTrue(isAllowed(Optional.of(true), SIGNED_IN, Optional.of(false)));
  }

  @Test
  void signingOutWhileAccountsAreRequiredRefuses() {
    final var state =
        new AccountState(
            Optional.of(AccountFile.path(folder, "device-1")),
            new SavedAccount(Optional.of(true), SIGNED_IN));
    final var access = new FeatureAccess(state);

    state.signOut();

    assertFalse(access.isAllowed());
  }

  // fetched is empty when mcbi.ai could not be reached.
  private boolean isAllowed(
      Optional<Boolean> saved, Optional<Credentials> credentials, Optional<Boolean> fetched) {
    final var state =
        new AccountState(
            Optional.of(AccountFile.path(folder, "device-1")),
            new SavedAccount(saved, credentials));
    fetched.ifPresent(state::changeLinkRequired);
    return new FeatureAccess(state).isAllowed();
  }
}
