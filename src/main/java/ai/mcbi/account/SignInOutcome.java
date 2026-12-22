package ai.mcbi.account;

public sealed interface SignInOutcome {
  record SignedIn(Credentials credentials, boolean isWorldHistoryOn) implements SignInOutcome {}

  record Failed(AccountFailure failure) implements SignInOutcome {}
}
