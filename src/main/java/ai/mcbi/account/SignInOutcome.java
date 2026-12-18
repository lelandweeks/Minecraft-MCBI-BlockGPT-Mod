package ai.mcbi.account;

public sealed interface SignInOutcome {
  record SignedIn(Credentials credentials) implements SignInOutcome {}

  record Failed(AccountFailure failure) implements SignInOutcome {}
}
