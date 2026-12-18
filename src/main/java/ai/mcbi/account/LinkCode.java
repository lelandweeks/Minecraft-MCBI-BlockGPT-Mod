package ai.mcbi.account;

import java.net.URI;
import java.time.Duration;

// deviceCode is a secret, sent only back to mcbi.ai; userCode is the code the player approves.
public record LinkCode(
    String deviceCode,
    String userCode,
    URI verificationUrlComplete,
    Duration expiresIn,
    Duration interval) {
  // A record's own toString would print the device code.
  @Override
  public String toString() {
    return "LinkCode[userCode=" + userCode + ", deviceCode=hidden]";
  }
}
