package ai.mcbi.access;

import ai.mcbi.account.AccountState;

// Every gated feature asks here before it runs, including the world actions BlockGPT sends.
// Asking BlockGPT, journal recording, /mcbi journal, signing in and out and the settings screen
// never ask.
public final class FeatureAccess {
  private final AccountState accountState;

  public FeatureAccess(AccountState accountState) {
    this.accountState = accountState;
  }

  public boolean isAllowed() {
    return !accountState.isAccountsRequired() || accountState.isSignedIn();
  }
}
