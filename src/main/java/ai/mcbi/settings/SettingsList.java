package ai.mcbi.settings;

import ai.mcbi.config.Corner;
import java.util.List;
import java.util.Optional;

// Every setting the screen shows, in order.
public final class SettingsList {
  private static final SettingRow WORLD_HISTORY =
      new SettingRow.Value(
          "mcbi.settings.journal",
          Optional.of("mcbi.settings.journal.description"),
          config -> onOrPaused(config.isJournalEnabled()),
          config -> config.withJournalEnabled(!config.isJournalEnabled()));

  private static final SettingRow SHOW_WHERE_YOU_DIED =
      new SettingRow.Value(
          "mcbi.settings.death_line",
          Optional.of("mcbi.settings.death_line.description"),
          config -> onOrOff(config.isDeathLineShown()),
          config -> config.withDeathLineShown(!config.isDeathLineShown()));

  private static final SettingRow SYNC_HISTORY =
      new SettingRow.Value(
          "mcbi.settings.world_history",
          Optional.empty(),
          config -> onOrOff(config.isWorldHistoryOn()),
          config -> config.withWorldHistoryOn(!config.isWorldHistoryOn()));

  private static final SettingRow NEW_HISTORY =
      new SettingRow.NewHistory(
          "mcbi.settings.new_history",
          "mcbi.settings.new_history.description",
          "mcbi.settings.new_history.start");

  private static final SettingSection STRUCTURE_STACK =
      new SettingSection(
          "mcbi.settings.structure_stack",
          List.of(
              new SettingRow.Value(
                  "mcbi.settings.structure_stack_shown",
                  Optional.of("mcbi.settings.structure_stack_shown.description"),
                  config -> shownOrHidden(config.isStructureStackShown()),
                  config -> config.withStructureStackShown(!config.isStructureStackShown())),
              new SettingRow.ServerValue(
                  new SettingRow.Value(
                      "mcbi.settings.structure_stack_shown_on_servers",
                      Optional.of("mcbi.settings.structure_stack_shown_on_servers.description"),
                      config -> onOrOff(config.isStructureStackShownOnServers()),
                      config ->
                          config.withStructureStackShownOnServers(
                              !config.isStructureStackShownOnServers())),
                  "mcbi.settings.off",
                  "mcbi.structure_stack.off_by_server"),
              new SettingRow.Value(
                  "mcbi.settings.structure_stack_corner",
                  Optional.of("mcbi.settings.structure_stack_corner.description"),
                  config -> cornerKey(config.structureStackCorner()),
                  config ->
                      config.withStructureStackCorner(config.structureStackCorner().next()))));

  private static final SettingSection CONTROLS =
      new SettingSection(
          "mcbi.settings.controls",
          List.of(
              new SettingRow.Keys(
                  "mcbi.settings.keys",
                  "mcbi.settings.keys.description",
                  "mcbi.settings.keys.button")));

  private static final SettingSection ACCOUNT =
      new SettingSection(
          "mcbi.settings.account",
          List.of(
              new SettingRow.Account(
                  "mcbi.settings.mcbi_account",
                  "mcbi.settings.mcbi_account.description",
                  "mcbi.settings.mcbi_account.signin",
                  "mcbi.settings.mcbi_account.signed_in",
                  "mcbi.settings.mcbi_account.signout")));

  public static final List<SettingSection> LINKED =
      List.of(
          history(
              List.of(
                  WORLD_HISTORY,
                  SHOW_WHERE_YOU_DIED,
                  SYNC_HISTORY,
                  NEW_HISTORY,
                  new SettingRow.StoredWorld("mcbi.settings.stored_world"))),
          STRUCTURE_STACK,
          CONTROLS,
          ACCOUNT);

  public static final List<SettingSection> NOT_LINKED =
      List.of(
          history(List.of(WORLD_HISTORY, SHOW_WHERE_YOU_DIED, NEW_HISTORY)),
          STRUCTURE_STACK,
          CONTROLS,
          ACCOUNT);

  private SettingsList() {}

  private static SettingSection history(List<SettingRow> rows) {
    return new SettingSection("mcbi.settings.history", rows);
  }

  private static String onOrOff(boolean isOn) {
    return isOn ? "mcbi.settings.on" : "mcbi.settings.off";
  }

  private static String onOrPaused(boolean isOn) {
    return isOn ? "mcbi.settings.on" : "mcbi.settings.paused";
  }

  private static String shownOrHidden(boolean isShown) {
    return isShown ? "mcbi.settings.shown" : "mcbi.settings.hidden";
  }

  private static String cornerKey(Corner corner) {
    return "mcbi.settings.corner." + corner.configName();
  }
}
