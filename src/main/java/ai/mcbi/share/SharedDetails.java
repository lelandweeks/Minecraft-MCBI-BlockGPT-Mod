package ai.mcbi.share;

// World details with the account token they are sent with. Made only by WorldSharing.
public record SharedDetails(String token, WorldDetails details) {
  // A record's own toString would print the token.
  @Override
  public String toString() {
    return "SharedDetails[hidden]";
  }
}
