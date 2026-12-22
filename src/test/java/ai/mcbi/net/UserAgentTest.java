package ai.mcbi.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.http.HttpRequest;
import java.util.List;
import org.junit.jupiter.api.Test;

class UserAgentTest {
  @Test
  void requestsCarryTheModVersion() {
    final var site = new Site(Site.ADDRESS, UserAgent.forVersions("0.2.0+26.4", "26.4.1"));
    final HttpRequest request = site.request(site.oracleUri()).build();
    assertEquals(
        List.of(
            "MCBI-BlockGPT/0.2.0+26.4 (Minecraft 26.4.1; Fabric mod;"
                + " +https://github.com/lelandweeks/Minecraft-MCBI-BlockGPT-Mod)"),
        request.headers().allValues("User-Agent"));
  }
}
