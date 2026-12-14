package ai.mcbi.account;

// The answer to GET /api/mod/account.
public sealed interface AccountCheck {
  record Valid(String handle) implements AccountCheck {}

  // mcbi.ai answered 401: the token no longer works.
  record TokenInvalid() implements AccountCheck {}

  // Any other answer, or none; the token may still work.
  record Unknown() implements AccountCheck {}
}
