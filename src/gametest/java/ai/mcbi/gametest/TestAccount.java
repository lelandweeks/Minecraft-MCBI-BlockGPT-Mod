package ai.mcbi.gametest;

import ai.mcbi.account.AccountFile;
import ai.mcbi.journal.WorldIds;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

// Signs the player in to the stub's account and out again, through the commands. A test that signs
// in signs out before it ends, since the account outlasts the world.
final class TestAccount {
  private TestAccount() {}

  static void signIn(TestPlayer player) {
    player.type("/mcbi signin");
    player.waitForChat(
        List.of(
            PlayerText.of(
                "mcbi.account.signin.code",
                StubSite.USER_CODE,
                PlayerText.of("mcbi.duration.minutes", StubSite.CODE_LASTS_MINUTES)),
            PlayerText.of("mcbi.account.signin.link"),
            PlayerText.of("mcbi.account.signed_in", StubSite.HANDLE)));
  }

  static void signOut(TestPlayer player) {
    player.type("/mcbi signout");
    player.waitForChat(List.of(PlayerText.of("mcbi.account.signed_out")));
  }

  // Where the mod keeps this game's sign-in.
  static Path file() {
    final Path computerFile =
        FabricLoader.getInstance().getGameDir().resolve("mcbi").resolve(WorldIds.COMPUTER_FILE);
    final String deviceId = new WorldIds(computerFile).deviceId().orElseThrow();
    return AccountFile.path(Path.of(System.getProperty("user.home")), deviceId);
  }
}
