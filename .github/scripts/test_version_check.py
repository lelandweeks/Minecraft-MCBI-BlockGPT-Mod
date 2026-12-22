import unittest

import version_check
from version_check import Check, Plan

SUPPORTED = ["1.21.11", "26.1", "26.2", "26.3", "26.4"]

FAILED = Check(
    version="26.4.2",
    loader_version="0.20.2",
    fabric_api_version="0.171.0+26.4.2",
    build_line="26.4",
    failures=("build",),
    run_url="https://github.com/example/actions/runs/1",
)

GAME_TEST_LOG = (
    "[Render thread/INFO] (mcbi-gametest) loaded\n"
    "java.lang.AssertionError: Chat shows [] and not [Signed in as GameTester]\n"
    "\tat knot//ai.mcbi.gametest.TestPlayer.waitForChat(TestPlayer.java:63)\n"
    "\tat knot//ai.mcbi.gametest.BackupGameTest.runTest(BackupGameTest.java:75)\n"
)


class ReleaseLineTest(unittest.TestCase):
    def test_real_ids_are_on_the_line_of_their_first_two_parts(self):
        self.assertEqual("26.4", version_check.release_line("26.4.1"))
        self.assertEqual("26.4", version_check.release_line("26.4.1-rc-2"))
        self.assertEqual("27.1", version_check.release_line("27.1-pre-1"))
        self.assertEqual("26.1", version_check.release_line("26.1-snapshot-1"))
        self.assertEqual("26.4", version_check.release_line("26.4"))

    def test_an_old_version_keeps_all_three_parts(self):
        self.assertEqual("1.21.11", version_check.release_line("1.21.11"))

    def test_anything_else_is_refused(self):
        for version in ("25w14a", "26", "26.4.1-rc", "26.4; rm -rf /", ""):
            with self.subTest(version=version):
                with self.assertRaises(ValueError):
                    version_check.release_line(version)

    def test_only_a_version_without_a_suffix_is_a_full_release(self):
        self.assertTrue(version_check.is_full_release("26.4.1"))
        self.assertFalse(version_check.is_full_release("26.4.1-rc-2"))
        self.assertFalse(version_check.is_full_release("26.1-snapshot-1"))

    def test_lines_are_ordered_by_number(self):
        self.assertEqual("26.10", version_check.newest_line(["26.9", "26.10", "1.21.11"]))


class PlanTest(unittest.TestCase):
    def test_a_version_on_a_supported_line_builds_that_line(self):
        self.assertEqual(
            Plan("supported", "26.4", "26.4", False),
            version_check.plan("26.4.1-rc-2", "snapshot", SUPPORTED),
        )
        self.assertEqual(
            Plan("supported", "26.1", "26.1", False),
            version_check.plan("26.1-snapshot-1", "snapshot", SUPPORTED),
        )

    def test_a_release_on_a_supported_line_opens_no_pull_request(self):
        self.assertEqual(
            Plan("supported", "26.4", "26.4", False),
            version_check.plan("26.4.1", "release", SUPPORTED),
        )

    def test_a_new_line_builds_the_newest_supported_line(self):
        self.assertEqual(
            Plan("new", "27.1", "26.4", False),
            version_check.plan("27.1-pre-1", "snapshot", SUPPORTED),
        )

    def test_a_release_on_a_new_line_opens_a_pull_request(self):
        self.assertEqual(
            Plan("new", "27.1", "26.4", True), version_check.plan("27.1", "release", SUPPORTED)
        )

    def test_an_older_line_that_is_not_supported_is_left_alone(self):
        self.assertEqual(
            Plan("none", "1.21.10", "26.4", False),
            version_check.plan("1.21.10", "release", SUPPORTED),
        )


class TextTest(unittest.TestCase):
    def test_titles(self):
        self.assertEqual("Breaks on 26.4.1-rc-2", version_check.breaks_title("26.4.1-rc-2"))
        self.assertEqual("No Mod Menu build for 27.1", version_check.mod_menu_title("27.1"))
        self.assertEqual("Add 27.1", version_check.add_line_title("27.1"))

    def test_the_marker_changes_with_the_versions_and_the_failures(self):
        marker = version_check.failure_marker(FAILED)
        self.assertIn(marker, version_check.failure_text(FAILED))
        newer_fabric_api = Check(**{**FAILED.__dict__, "fabric_api_version": "0.171.1+26.4.2"})
        self.assertNotEqual(marker, version_check.failure_marker(newer_fabric_api))
        more_failures = Check(**{**FAILED.__dict__, "failures": ("build", "game test")})
        self.assertNotEqual(marker, version_check.failure_marker(more_failures))

    def test_the_pull_request_lists_the_failures(self):
        check = Check(**{**FAILED.__dict__, "version": "27.1", "failures": ("game test",)})
        body = version_check.add_line_body(check)
        self.assertIn("`versions/27.1/` starts as a copy of `versions/26.4/`", body)
        self.assertIn("- game test", body)

    def test_a_pull_request_without_failures_says_so(self):
        check = Check(**{**FAILED.__dict__, "version": "27.1", "failures": ()})
        self.assertIn("The build and the game test pass.", version_check.add_line_body(check))


class LineFilesTest(unittest.TestCase):
    def test_the_new_line_takes_the_dispatch_versions_and_the_newest_java(self):
        newest = (
            "# check these on https://fabricmc.net/develop and Modrinth\n"
            "minecraft_version=26.4.1\n"
            "loader_version=0.20.1\n"
            "fabric_api_version=0.170.0+26.4.1\n"
            "# The only Mod Menu builds for 26.4 are release candidates.\n"
            "modmenu_version=22.0.0-rc.3\n"
            "java_version=25\n"
        )
        check = Check(**{**FAILED.__dict__, "version": "27.1", "fabric_api_version": "0.180.0+27.1"})
        self.assertEqual(
            "# check these on https://fabricmc.net/develop and Modrinth\n"
            "minecraft_version=27.1\n"
            "loader_version=0.20.2\n"
            "fabric_api_version=0.180.0+27.1\n"
            "modmenu_version=23.0.0\n"
            "java_version=25\n",
            version_check.line_properties(newest, check, "23.0.0"),
        )

    def test_the_root_properties_name_the_new_line(self):
        self.assertEqual(
            "org.gradle.parallel=true\nminecraft_version=27.1\nmod_version=0.2.0\n",
            version_check.with_newest_line(
                "org.gradle.parallel=true\nminecraft_version=26.4\nmod_version=0.2.0\n", "27.1"
            ),
        )

    def test_the_supported_range_moves_to_the_new_line(self):
        self.assertEqual(
            "Minecraft 1.21.11 and 26.1 to 27.1.",
            version_check.with_line_range("Minecraft 1.21.11 and 26.1 to 26.4.", "26.4", "27.1"),
        )


class MarkReadyTest(unittest.TestCase):
    PULL_REQUESTS = [
        {"number": 1, "title": "Add 27.1", "isDraft": True},
        {"number": 2, "title": "Add 27.2", "isDraft": True},
        {"number": 3, "title": "Add 27.1 and more", "isDraft": True},
        {"number": 4, "title": "Add 26.9", "isDraft": False},
        {"number": 5, "title": "ask: something else", "isDraft": True},
    ]

    def test_a_draft_is_ready_once_mcbi_lists_a_release_on_its_line(self):
        self.assertEqual(
            [(1, "27.1")],
            version_check.pull_requests_to_mark_ready(self.PULL_REQUESTS, ["26.4.1", "27.1"]),
        )

    def test_a_listed_pre_release_or_an_unknown_id_is_not_enough(self):
        self.assertEqual(
            [],
            version_check.pull_requests_to_mark_ready(
                self.PULL_REQUESTS, ["27.1-pre-1", "27.2-rc-1", "nonsense"]
            ),
        )

    def test_the_versions_answer_is_read_strictly(self):
        self.assertEqual(["26.4.1"], version_check.parse_mcbi_versions('{"versions": ["26.4.1"]}'))
        for text in ('["26.4.1"]', '{"versions": "26.4.1"}', '{"versions": [26.4]}', "{}"):
            with self.subTest(text=text):
                with self.assertRaises(ValueError):
                    version_check.parse_mcbi_versions(text)


SOURCES = "/home/runner/work/mod/mod/src/client/java/ai/mcbi"
MOD_MENU_ERROR = (
    f"{SOURCES}/settings/ModMenuSettings.java:5: error: "
    "package com.terraformersmc.modmenu.api does not exist\n"
)
OTHER_ERROR = f"{SOURCES}/ask/AskCommand.java:70: error: cannot find symbol\n"
# Gradle repeats each error, indented, under "What went wrong".
MOD_MENU_ONLY_LOG = "> Task :26.4:compileClientJava FAILED\n" + MOD_MENU_ERROR + "  " + MOD_MENU_ERROR
UNRESOLVED_LOG = (
    "> Could not resolve all files for configuration ':26.4:clientCompileClasspath'.\n"
    "   > Could not find com.terraformersmc:modmenu:22.0.0-rc.3.\n"
)
TEST_FAILURE_LOG = "WorldDetailsTest > anEmptyHandSendsNoHeldItem() FAILED\n"


class ChooseModMenuTest(unittest.TestCase):
    def test_a_snapshot_pre_release_or_release_candidate_uses_the_pinned_version(self):
        for version in ("26.1-snapshot-1", "27.1-pre-1", "26.4.1-rc-2"):
            with self.subTest(version=version):
                self.assertEqual(
                    ("22.0.0-rc.3", False),
                    version_check.choose_mod_menu(version, "22.0.0-rc.3", None),
                )

    def test_a_release_uses_the_build_modrinth_lists_for_it(self):
        self.assertEqual(
            ("22.0.0", False), version_check.choose_mod_menu("26.4.1", "22.0.0-rc.3", "22.0.0")
        )

    def test_a_release_without_a_build_uses_the_pinned_version_and_is_missing_one(self):
        self.assertEqual(
            ("22.0.0-rc.3", True), version_check.choose_mod_menu("27.1", "22.0.0-rc.3", None)
        )


class ModMenuProblemTest(unittest.TestCase):
    def test_a_pre_release_that_compiles_has_no_problem(self):
        self.assertIsNone(version_check.mod_menu_problem(False, ""))
        self.assertIsNone(version_check.mod_menu_problem(False, OTHER_ERROR))
        self.assertIsNone(version_check.mod_menu_problem(False, TEST_FAILURE_LOG))

    def test_a_release_without_a_build_is_missing_one(self):
        self.assertEqual("missing", version_check.mod_menu_problem(True, ""))

    def test_a_pinned_version_that_fails_to_compile_is_a_problem(self):
        self.assertEqual("fails", version_check.mod_menu_problem(False, MOD_MENU_ONLY_LOG))
        self.assertEqual("fails", version_check.mod_menu_problem(False, UNRESOLVED_LOG))
        self.assertEqual("fails", version_check.mod_menu_problem(True, MOD_MENU_ONLY_LOG))

    def test_each_problem_has_its_own_text(self):
        self.assertIn(
            "lists no Mod Menu build",
            version_check.mod_menu_text("missing", "27.1", "22.0.0-rc.3", "https://x/run"),
        )
        self.assertIn(
            "Mod Menu 22.0.0-rc.3 does not compile against Minecraft 27.1-pre-1",
            version_check.mod_menu_text("fails", "27.1-pre-1", "22.0.0-rc.3", "https://x/run"),
        )


class ModMenuTest(unittest.TestCase):
    def test_takes_the_first_build_modrinth_lists(self):
        self.assertEqual(
            "23.0.0-rc.1",
            version_check.newest_build(
                '[{"version_number": "23.0.0-rc.1"}, {"version_number": "23.0.0-beta.2"}]'
            ),
        )

    def test_an_empty_list_means_no_build(self):
        self.assertIsNone(version_check.newest_build("[]"))

    def test_any_other_answer_is_refused(self):
        for text in ("{}", '[{"id": "x"}]', '[{"version_number": "1.0; rm -rf /"}]'):
            with self.subTest(text=text):
                with self.assertRaises(ValueError):
                    version_check.newest_build(text)


class FailuresTest(unittest.TestCase):
    def test_each_failed_step_is_named_and_skipped_steps_are_not(self):
        self.assertEqual(
            ("build or unit tests",),
            version_check.failures("failure", "skipped", "skipped", TEST_FAILURE_LOG, ""),
        )
        self.assertEqual(
            (
                "game tests: BackupGameTest failed, and the tests after it did not run",
                "mixin errors in the game's log",
            ),
            version_check.failures("success", "failure", "failure", "", GAME_TEST_LOG),
        )
        self.assertEqual((), version_check.failures("success", "success", "success", "", ""))

    def test_a_game_that_stops_outside_a_test_names_none(self):
        self.assertEqual(
            ("game tests: the game stopped and its log names no test",),
            version_check.failures("success", "failure", "success", "", "Minecraft has crashed!"),
        )

    def test_a_build_stopped_by_mod_menu_alone_is_not_a_break(self):
        self.assertEqual(
            (), version_check.failures("failure", "skipped", "skipped", MOD_MENU_ONLY_LOG, "")
        )
        self.assertEqual((), version_check.failures("failure", "skipped", "skipped", UNRESOLVED_LOG, ""))

    def test_a_build_with_other_errors_besides_mod_menu_is_a_break(self):
        self.assertEqual(
            ("build or unit tests",),
            version_check.failures("failure", "skipped", "skipped", MOD_MENU_ERROR + OTHER_ERROR, ""),
        )


class MixinErrorsTest(unittest.TestCase):
    def test_finds_failed_mixins_and_nothing_else(self):
        log = (
            "[main/INFO] (mixin) SpongePowered MIXIN Subsystem Version=0.8.7\n"
            "[main/ERROR] (mixin) Mixin apply for mod fabric-screen-api-v1 failed "
            "fabric-screen-api-v1.mixins.json:ScreenMixin\n"
            "[Render thread/WARN] (mcbi) Could not reach mcbi.ai's /api/mod/settings\n"
            "org.spongepowered.asm.mixin.injection.throwables.InvalidInjectionException: x\n"
        )
        self.assertEqual(2, len(version_check.mixin_errors(log)))
        self.assertEqual([], version_check.mixin_errors("[main/INFO] (mixin) Loaded 12 mixins\n"))


if __name__ == "__main__":
    unittest.main()
