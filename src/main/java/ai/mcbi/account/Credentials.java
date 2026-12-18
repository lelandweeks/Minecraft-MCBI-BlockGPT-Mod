package ai.mcbi.account;

// The token is a secret: it goes only into requests to mcbi.ai's /api/mod/ endpoints and questions
// that share world details, never into the log or the game's text.
public record Credentials(String token, String handle) {
  // A record's own toString would print the token.
  @Override
  public String toString() {
    return "Credentials[handle=" + handle + ", token=hidden]";
  }
}
