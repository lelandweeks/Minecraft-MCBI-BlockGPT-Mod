package ai.mcbi.account;

// The answer to POST /api/mod/link.
public sealed interface LinkAnswer {
  record Started(LinkCode code) implements LinkAnswer {}

  record Failed(AccountFailure failure) implements LinkAnswer {}
}
