package ai.mcbi.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import ai.mcbi.account.AccountFile;
import ai.mcbi.account.AccountState;
import ai.mcbi.account.Credentials;
import ai.mcbi.account.SavedAccount;
import ai.mcbi.config.ConfigFile;
import ai.mcbi.config.ConfigState;
import ai.mcbi.net.Site;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldHistoryTest {
  private static final String TOKEN = "token-1";
  private static final Optional<Credentials> SIGNED_IN =
      Optional.of(new Credentials(TOKEN, "steve"));
  private static final Optional<Credentials> SIGNED_OUT = Optional.empty();
  private static final String ON = "{\"world_history\": true}";
  private static final String OFF = "{\"world_history\": false}";
  private static final String MISSING = "{}";

  @TempDir Path folder;

  @Test
  void onlySignedInWithTheSettingOnIsAllowed() throws IOException {
    assertEquals(Optional.of(TOKEN), history(SIGNED_IN, ON, Site.ADDRESS).token());
    assertEquals(Optional.empty(), history(SIGNED_IN, OFF, Site.ADDRESS).token());
    assertEquals(Optional.empty(), history(SIGNED_IN, MISSING, Site.ADDRESS).token());
    assertEquals(Optional.empty(), history(SIGNED_OUT, ON, Site.ADDRESS).token());
    assertEquals(Optional.empty(), history(SIGNED_OUT, OFF, Site.ADDRESS).token());
    assertEquals(Optional.empty(), history(SIGNED_OUT, MISSING, Site.ADDRESS).token());
  }

  @Test
  void turningTheSettingOffEndsItAtOnce() throws IOException {
    final var config = config(ON);
    final var history =
        new WorldHistory(account(SIGNED_IN), config, new Site(Site.ADDRESS, "test"));

    config.change(config.current().withWorldHistoryOn(false));

    assertEquals(Optional.empty(), history.token());
  }

  @Test
  void signingOutTurnsTheSettingOffAndSavesIt() throws IOException {
    final var account = account(SIGNED_IN);
    final var config = config(ON);
    final var history = new WorldHistory(account, config, new Site(Site.ADDRESS, "test"));
    history.register(token -> {});

    account.signOut();

    assertEquals(Optional.empty(), history.token());
    assertFalse(config.current().isWorldHistoryOn());
    assertFalse(config.readFile().isWorldHistoryOn());

    account.signIn(new Credentials("token-2", "alex"));

    assertEquals(Optional.empty(), history.token());
  }

  @Test
  void otherAccountChangesKeepTheSettingOn() throws IOException {
    final var account = account(SIGNED_IN);
    final var history = new WorldHistory(account, config(ON), new Site(Site.ADDRESS, "test"));
    history.register(token -> {});

    account.changeLinkRequired(true);
    account.signIn(new Credentials(TOKEN, "new-handle"));

    assertEquals(Optional.of(TOKEN), history.token());
  }

  @Test
  void startingSignedOutTurnsTheSettingOff() throws IOException {
    final var config = config(ON);

    new WorldHistory(account(SIGNED_OUT), config, new Site(Site.ADDRESS, "test"))
        .register(token -> {});

    assertFalse(config.readFile().isWorldHistoryOn());
  }

  @Test
  void aDevelopmentAddressOverHttpIsAllowedOnlyOnThisComputer() throws IOException {
    assertEquals(
        Optional.of(TOKEN), history(SIGNED_IN, ON, URI.create("http://localhost:3000")).token());
    assertEquals(
        Optional.empty(), history(SIGNED_IN, ON, URI.create("http://example.com")).token());
  }

  private WorldHistory history(Optional<Credentials> credentials, String configText, URI address)
      throws IOException {
    return new WorldHistory(account(credentials), config(configText), new Site(address, "test"));
  }

  private AccountState account(Optional<Credentials> credentials) {
    return new AccountState(
        folder.resolve(AccountFile.NAME), new SavedAccount(Optional.empty(), credentials));
  }

  private ConfigState config(String text) throws IOException {
    final Path path = folder.resolve(ConfigFile.NAME);
    Files.writeString(path, text);
    return new ConfigState(path, ConfigFile.load(path));
  }
}
