package ai.mcbi.gametest;

import java.util.List;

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
}
