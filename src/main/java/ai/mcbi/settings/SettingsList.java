package ai.mcbi.settings;

import ai.mcbi.config.Corner;
import java.util.List;

// Every setting the screen shows, in order.
public final class SettingsList {
  public static final List<SettingSection> SECTIONS =
      List.of(
          new SettingSection(
              "mcbi.settings.your_world",
              true,
              List.of(
                  new SettingRow.Value(
                      "mcbi.settings.remember_your_worlds",
                      "mcbi.settings.remember_your_worlds.description",
                      config -> onOrOff(config.isJournalEnabled()),
                      config -> config.withJournalEnabled(!config.isJournalEnabled())))),
          new SettingSection(
              "mcbi.settings.structure_stack",
              false,
              List.of(
                  new SettingRow.Value(
                      "mcbi.settings.structure_stack_shown",
                      "mcbi.settings.structure_stack_shown.description",
                      config -> shownOrHidden(config.isStructureStackShown()),
                      config -> config.withStructureStackShown(!config.isStructureStackShown())),
                  new SettingRow.Value(
                      "mcbi.settings.structure_stack_corner",
                      "mcbi.settings.structure_stack_corner.description",
                      config -> cornerKey(config.structureStackCorner()),
                      config ->
                          config.withStructureStackCorner(config.structureStackCorner().next())))),
          new SettingSection(
              "mcbi.settings.controls",
              false,
              List.of(
                  new SettingRow.Keys(
                      "mcbi.settings.keys",
                      "mcbi.settings.keys.description",
                      "mcbi.settings.keys.button"))));

  private static final SettingRow MCBI_ACCOUNT =
      new SettingRow.Account(
          "mcbi.settings.mcbi_account",
          "mcbi.settings.mcbi_account.description",
          "mcbi.settings.mcbi_account.signin",
          "mcbi.settings.mcbi_account.signed_in",
          "mcbi.settings.mcbi_account.signout");

  // After SECTIONS, only while accounts are required and the player is signed out.
  public static final SettingSection SIGNED_OUT_ACCOUNT =
      new SettingSection("mcbi.settings.account", false, List.of(MCBI_ACCOUNT));

  // After SECTIONS, only while the player is signed in.
  public static final SettingSection SIGNED_IN_ACCOUNT =
      new SettingSection(
          "mcbi.settings.account",
          false,
          List.of(
              MCBI_ACCOUNT,
              new SettingRow.Value(
                  "mcbi.settings.share_world_details",
                  "mcbi.settings.share_world_details.description",
                  config -> onOrOff(config.isSharingWorldDetails()),
                  config -> config.withSharingWorldDetails(!config.isSharingWorldDetails()))));

  private SettingsList() {}

  private static String onOrOff(boolean isOn) {
    return isOn ? "mcbi.settings.on" : "mcbi.settings.off";
  }

  private static String shownOrHidden(boolean isShown) {
    return isShown ? "mcbi.settings.shown" : "mcbi.settings.hidden";
  }

  private static String cornerKey(Corner corner) {
    return "mcbi.settings.corner." + corner.configName();
  }
}
