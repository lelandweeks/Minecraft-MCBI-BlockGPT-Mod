package ai.mcbi.account;

// The answer to one POST /api/mod/token.
public sealed interface TokenAnswer {
  record Approved(Credentials credentials) implements TokenAnswer {}

  record Pending() implements TokenAnswer {}

  record SlowDown() implements TokenAnswer {}

  record Failed(AccountFailure failure) implements TokenAnswer {}
}
