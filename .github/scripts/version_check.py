"""Decides what the version check does for a Minecraft version, and does it with the gh CLI.

The functions above the command line section are pure and unit tested in test_version_check.py.
"""

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from pathlib import Path

# 26.4, 26.4.1, 26.4.1-rc-2, 27.1-pre-1, 26.1-snapshot-1, and the old 1.21.11.
VERSION_PATTERN = re.compile(r"^(\d+)\.(\d+)(?:\.(\d+))?(?:-([a-z]+)-(\d+))?$")
# Fabric Loader and Fabric API versions, such as 0.20.1 and 0.170.0+26.4.1.
DEPENDENCY_VERSION_PATTERN = re.compile(r"^[0-9A-Za-z.+-]+$")
ADD_LINE_TITLE_PATTERN = re.compile(r"^Add (\S+)$")

# The kind the dispatch gives a full release, as Mojang's version manifest names it.
RELEASE_KIND = "release"

# What a failed mixin writes to the game's log. A failed required mixin also crashes the game.
MIXIN_ERROR_PATTERN = re.compile(
    r"Mixin apply (?:for mod \S+ )?failed|InvalidInjectionException|InjectionError"
    r"|MixinApplyError|MixinTransformerError|Critical injection failure"
)

# The line of a failed game test's stack trace that names the test.
GAME_TEST_PATTERN = re.compile(r"\bai\.mcbi\.gametest\.(\w+)\.runTest\(")

# A javac error as Gradle prints it: the source file, its line, then "error:".
JAVA_ERROR_PATTERN = re.compile(r"^\s*(\S+\.java):\d+: error:")
# The one class that compiles against Mod Menu, and what Gradle says when Mod Menu cannot be had.
MOD_MENU_SOURCE = "ModMenuSettings.java"
MOD_MENU_UNRESOLVED_PATTERN = re.compile(r"Could not (?:find|resolve) com\.terraformersmc:modmenu")

MCBI_VERSIONS_URL = "https://mcbi.ai/api/minecraft-versions"
MOD_MENU_VERSIONS_URL = "https://api.modrinth.com/v2/project/modmenu/version"
USER_AGENT = "mcbi-mod-version-check"
# Chosen: both services answer in well under a second; 30 s allows a slow runner.
REQUEST_TIMEOUT_SECONDS = 30

ADD_LINE_BRANCH_PREFIX = "version-check/add-"
# Chosen: far more open issues or pull requests than this repository has.
OPEN_ITEMS_LIMIT = "1000"
BOT_NAME = "github-actions[bot]"
BOT_EMAIL = "41898282+github-actions[bot]@users.noreply.github.com"


@dataclass(frozen=True)
class Plan:
    """What to do for one version.

    mode is "supported" when its line has a folder, "new" when its line is newer than every
    supported line, and "none" otherwise. build_line is the line whose code is built.
    """

    mode: str
    line: str
    build_line: str
    opens_pull_request: bool


@dataclass(frozen=True)
class Check:
    """One dispatch's versions and what failed, as the issue and pull request texts give them."""

    version: str
    loader_version: str
    fabric_api_version: str
    build_line: str
    failures: tuple
    run_url: str


def parse_version(version):
    match = VERSION_PATTERN.match(version)
    if match is None:
        raise ValueError(f"Not a Minecraft version: {version!r}")
    return match


def check_version(version):
    parse_version(version)
    return version


def release_line(version):
    """The release number's first two parts: 26.4.1-rc-2 is on 26.4.

    Before 26.1 the first number was always 1 and the second named the release, so 1.21.11 keeps
    all three parts, as its folder does.
    """
    major, minor, patch = parse_version(version).group(1, 2, 3)
    if major == "1" and patch is not None:
        return f"{major}.{minor}.{patch}"
    return f"{major}.{minor}"


def is_full_release(version):
    """A version with no -pre-, -rc- or -snapshot- part."""
    return parse_version(version).group(4) is None


def line_order(line):
    return tuple(int(part) for part in line.split("."))


def newest_line(lines):
    return max(lines, key=line_order)


def plan(version, kind, supported_lines):
    line = release_line(version)
    if line in supported_lines:
        return Plan("supported", line, line, False)
    newest = newest_line(supported_lines)
    if line_order(line) > line_order(newest):
        return Plan("new", line, newest, kind == RELEASE_KIND)
    return Plan("none", line, newest, False)


def check_dependency_version(value):
    if DEPENDENCY_VERSION_PATTERN.match(value) is None:
        raise ValueError(f"Not a dependency version: {value!r}")
    return value


def breaks_title(version):
    return f"Breaks on {version}"


def mod_menu_title(version):
    return f"No Mod Menu build for {version}"


def add_line_title(line):
    return f"Add {line}"


def failure_marker(check):
    """A hidden line that names one dispatch's result, so the same result is reported once."""
    failed = ",".join(check.failures)
    return (
        f"<!-- version-check {check.version} loader={check.loader_version} "
        f"fabric-api={check.fabric_api_version} failed={failed} -->"
    )


def failure_list(check):
    return "\n".join(f"- {failure}" for failure in check.failures)


def failure_text(check):
    return (
        f"The {check.build_line} line's code fails on Minecraft {check.version}, with Fabric "
        f"Loader {check.loader_version} and Fabric API {check.fabric_api_version}:\n\n"
        f"{failure_list(check)}\n\nLogs and screenshots: {check.run_url}\n\n{failure_marker(check)}"
    )


def mod_menu_text(problem, version, mod_menu_version, run_url):
    if problem == "missing":
        return (
            f"Modrinth lists no Mod Menu build for Minecraft {version}. The build uses Mod Menu "
            f"{mod_menu_version} until there is one.\n"
        )
    return (
        f"Mod Menu {mod_menu_version} does not compile against Minecraft {version}, so the build "
        f"stopped before the game test.\n\nLogs: {run_url}\n"
    )


def add_line_body(check):
    text = (
        f"Adds the {release_line(check.version)} release line for Minecraft {check.version}, "
        f"with Fabric Loader {check.loader_version} and Fabric API {check.fabric_api_version}.\n\n"
        f"- `versions/{release_line(check.version)}/` starts as a copy of "
        f"`versions/{check.build_line}/`.\n"
        f"- `minecraft_version` in `gradle.properties` names the new line.\n\n"
        f"It stays a draft until mcbi.ai lists the version.\n"
    )
    if not check.failures:
        return text + f"\nThe build and the game test pass. Run: {check.run_url}\n"
    return text + f"\nFailures:\n\n{failure_list(check)}\n\nRun: {check.run_url}\n"


def line_properties(newest_properties, check, mod_menu_version):
    """The new line's gradle.properties: this dispatch's versions, and the newest line's Java."""
    java_version = re.search(r"(?m)^java_version=(.*)$", newest_properties).group(1)
    return (
        "# check these on https://fabricmc.net/develop and Modrinth\n"
        f"minecraft_version={check.version}\n"
        f"loader_version={check.loader_version}\n"
        f"fabric_api_version={check.fabric_api_version}\n"
        f"modmenu_version={mod_menu_version}\n"
        f"java_version={java_version}\n"
    )


def with_newest_line(properties, line):
    """The root gradle.properties with minecraft_version set to line."""
    return re.sub(r"(?m)^minecraft_version=.*$", f"minecraft_version={line}", properties)


def with_line_range(text, newest, line):
    """README and CLAUDE.md name the supported range as "26.1 to <newest>"."""
    return text.replace(f"26.1 to {newest}", f"26.1 to {line}")


def parse_mcbi_versions(text):
    """The version ids in mcbi.ai's {"versions": [...]}. Raises ValueError for any other shape."""
    data = json.loads(text)
    if not isinstance(data, dict) or not isinstance(data.get("versions"), list):
        raise ValueError("The answer has no versions list")
    versions = data["versions"]
    if not all(isinstance(version, str) for version in versions):
        raise ValueError("The versions list holds something other than text")
    return versions


def newest_build(text):
    """The newest version number in Modrinth's version list, which lists the newest first."""
    data = json.loads(text)
    if not isinstance(data, list):
        raise ValueError("Modrinth's answer is not a list")
    if not data:
        return None
    if not isinstance(data[0], dict) or not isinstance(data[0].get("version_number"), str):
        raise ValueError("Modrinth's newest version has no version number")
    return check_dependency_version(data[0]["version_number"])


def pull_requests_to_mark_ready(pull_requests, mcbi_versions):
    """The open draft "Add <line>" pull requests whose line has a full release mcbi.ai lists.

    Each pull request is a dict with number, title and isDraft, as gh pr list gives them.
    """
    released_lines = set()
    for version in mcbi_versions:
        if VERSION_PATTERN.match(version) and is_full_release(version):
            released_lines.add(release_line(version))
    ready = []
    for pull_request in pull_requests:
        match = ADD_LINE_TITLE_PATTERN.match(pull_request["title"])
        if pull_request["isDraft"] and match and match.group(1) in released_lines:
            ready.append((pull_request["number"], match.group(1)))
    return ready


def choose_mod_menu(version, line_mod_menu, release_build):
    """The Mod Menu version to compile against, and whether a release has no Mod Menu build.

    A snapshot, pre-release or release candidate compiles against the line's pinned Mod Menu, as
    Mod Menu publishes builds only for releases. release_build is the newest build Modrinth lists
    for a release, or None.
    """
    if not is_full_release(version):
        return line_mod_menu, False
    return release_build or line_mod_menu, release_build is None


def java_error_files(build_log):
    """The file name of each source file javac reports an error in."""
    files = []
    for line in build_log.splitlines():
        match = JAVA_ERROR_PATTERN.match(line)
        if match:
            files.append(Path(match.group(1)).name)
    return files


def mod_menu_failed(build_log):
    """Whether the build failed in the class that compiles against Mod Menu, or could not get it."""
    if MOD_MENU_UNRESOLVED_PATTERN.search(build_log):
        return True
    return MOD_MENU_SOURCE in java_error_files(build_log)


def failed_besides_mod_menu(build_log):
    """Whether javac reports an error in any class but the one that compiles against Mod Menu."""
    return any(name != MOD_MENU_SOURCE for name in java_error_files(build_log))


def mod_menu_problem(is_missing, build_log):
    """"fails" when Mod Menu stopped the build, "missing" when a release has no build, else None."""
    if mod_menu_failed(build_log):
        return "fails"
    if is_missing:
        return "missing"
    return None


def game_test_failure(game_test_log):
    """Names the test that failed. The game stops at the first one, so there is never a second."""
    match = GAME_TEST_PATTERN.search(game_test_log)
    if match is None:
        return "game tests: the game stopped and its log names no test"
    return f"game tests: {match.group(1)} failed, and the tests after it did not run"


def failures(build_outcome, game_test_outcome, mixin_outcome, build_log, game_test_log):
    """The failed checks, from the outcomes GitHub gives each step: success, failure or skipped.

    A build stopped by Mod Menu alone is a Mod Menu issue, not a break.
    """
    if mod_menu_failed(build_log) and not failed_besides_mod_menu(build_log):
        build_outcome = "skipped"
    named = [
        (build_outcome, "build or unit tests"),
        (game_test_outcome, game_test_failure(game_test_log)),
        (mixin_outcome, "mixin errors in the game's log"),
    ]
    return tuple(name for outcome, name in named if outcome == "failure")


def mixin_errors(log_text):
    return [line for line in log_text.splitlines() if MIXIN_ERROR_PATTERN.search(line)]


# Command line. Everything below talks to GitHub, mcbi.ai, Modrinth or the file system.


def gh(*arguments):
    return subprocess.run(["gh", *arguments], check=True, capture_output=True, text=True).stdout


def git(*arguments, cwd):
    subprocess.run(["git", *arguments], check=True, cwd=cwd)


def fetch(url):
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(request, timeout=REQUEST_TIMEOUT_SECONDS) as response:
        return response.read().decode("utf-8")


def supported_lines(repository):
    return sorted(path.name for path in (repository / "versions").iterdir() if path.is_dir())


# Listed rather than searched: GitHub's search finds a new issue only some seconds after it opens.
def open_issue_number(title):
    issues = json.loads(gh("issue", "list", "--state", "open", "--limit", OPEN_ITEMS_LIMIT,
                           "--json", "number,title"))
    return next((issue["number"] for issue in issues if issue["title"] == title), None)


def open_pull_request_number(title):
    pull_requests = json.loads(gh("pr", "list", "--state", "open", "--limit", OPEN_ITEMS_LIMIT,
                                  "--json", "number,title"))
    return next((pr["number"] for pr in pull_requests if pr["title"] == title), None)


def has_text(issue_number, text):
    issue = json.loads(gh("issue", "view", str(issue_number), "--json", "body,comments"))
    return text in issue["body"] or any(text in comment["body"] for comment in issue["comments"])


def mod_menu_build(version):
    query = urllib.parse.urlencode(
        {"game_versions": json.dumps([version]), "loaders": json.dumps(["fabric"])}
    )
    return newest_build(fetch(f"{MOD_MENU_VERSIONS_URL}?{query}"))


def read_check(arguments):
    return Check(
        version=check_version(arguments.version),
        loader_version=check_dependency_version(arguments.loader_version),
        fabric_api_version=check_dependency_version(arguments.fabric_api_version),
        build_line=arguments.build_line,
        failures=failures(
            arguments.build_outcome,
            arguments.game_test_outcome,
            arguments.mixin_outcome,
            read_log(arguments.build_log),
            read_log(arguments.game_test_log),
        ),
        run_url=arguments.run_url,
    )


def read_log(path):
    log = Path(path)
    return log.read_text(errors="replace") if log.exists() else ""


def write_outputs(values):
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        for key, value in values.items():
            output.write(f"{key}={value}\n")


def command_plan(arguments):
    check_dependency_version(arguments.loader_version)
    check_dependency_version(arguments.fabric_api_version)
    repository = Path(arguments.repository)
    lines = supported_lines(repository)
    decided = plan(arguments.version, arguments.kind, lines)
    properties = (repository / "versions" / decided.build_line / "gradle.properties").read_text()
    line_mod_menu = re.search(r"(?m)^modmenu_version=(.*)$", properties).group(1)
    release_build = release_mod_menu_build(arguments.version, line_mod_menu)
    mod_menu, is_missing = choose_mod_menu(arguments.version, line_mod_menu, release_build)
    write_outputs({
        "mode": decided.mode,
        "line": decided.line,
        "build_line": decided.build_line,
        "opens_pull_request": str(decided.opens_pull_request).lower(),
        "mod_menu_missing": str(is_missing).lower(),
        "mod_menu_version": mod_menu,
    })


# Only a release is looked up. When Modrinth cannot be asked, the pinned version stands in for a
# build, so no issue opens for a missing one.
def release_mod_menu_build(version, line_mod_menu):
    if not is_full_release(version):
        return None
    try:
        return mod_menu_build(version)
    except (urllib.error.URLError, ValueError) as error:
        print(f"::warning::Could not ask Modrinth for Mod Menu builds: {error}")
        return line_mod_menu


def command_mixin_errors(arguments):
    log = Path(arguments.log)
    errors = mixin_errors(log.read_text(errors="replace")) if log.exists() else []
    for error in errors:
        print(error)
    return 1 if errors else 0


def command_report(arguments):
    check = read_check(arguments)
    if check.failures:
        report_failures(check)
    problem = mod_menu_problem(
        arguments.mod_menu_missing == "true", read_log(arguments.build_log)
    )
    if problem is not None:
        report_mod_menu(problem, check, arguments.mod_menu_version)


def report_failures(check):
    title = breaks_title(check.version)
    number = open_issue_number(title)
    if number is None:
        gh("issue", "create", "--title", title, "--body", failure_text(check))
        return
    if has_text(number, failure_marker(check)):
        return
    gh("issue", "comment", str(number), "--body", failure_text(check))


def report_mod_menu(problem, check, mod_menu_version):
    title = mod_menu_title(check.version)
    if open_issue_number(title) is None:
        body = mod_menu_text(problem, check.version, mod_menu_version, check.run_url)
        gh("issue", "create", "--title", title, "--body", body)


def command_add_line(arguments):
    check = read_check(arguments)
    line = release_line(check.version)
    title = add_line_title(line)
    if open_pull_request_number(title) is not None:
        return
    repository = Path(arguments.repository)
    newest = newest_line(supported_lines(repository))
    scaffold_line(repository, newest, line, check, arguments.mod_menu_version)
    branch = ADD_LINE_BRANCH_PREFIX + line
    git("switch", "--create", branch, cwd=repository)
    git("add", "gradle.properties", "README.md", "CLAUDE.md", f"versions/{line}", cwd=repository)
    git("-c", f"user.name={BOT_NAME}", "-c", f"user.email={BOT_EMAIL}",
        "commit", "--message", f"build: add the {line} release line", cwd=repository)
    git("push", "--force", "origin", branch, cwd=repository)
    gh("pr", "create", "--draft", "--base", arguments.base, "--head", branch,
       "--title", title, "--body", add_line_body(check))


def scaffold_line(repository, newest, line, check, mod_menu_version):
    source = repository / "versions" / newest
    target = repository / "versions" / line
    shutil.copytree(source, target, ignore=shutil.ignore_patterns("build", ".gradle", "run"))
    properties = target / "gradle.properties"
    properties.write_text(line_properties(properties.read_text(), check, mod_menu_version))
    root_properties = repository / "gradle.properties"
    root_properties.write_text(with_newest_line(root_properties.read_text(), line))
    for name in ("README.md", "CLAUDE.md"):
        path = repository / name
        path.write_text(with_line_range(path.read_text(), newest, line))


def command_mark_ready(arguments):
    try:
        versions = parse_mcbi_versions(fetch(MCBI_VERSIONS_URL))
    except (urllib.error.URLError, ValueError) as error:
        print(f"::warning::Could not read {MCBI_VERSIONS_URL}: {error}")
        return
    pull_requests = json.loads(gh("pr", "list", "--state", "open", "--draft",
                                  "--limit", OPEN_ITEMS_LIMIT, "--json", "number,title,isDraft"))
    for number, line in pull_requests_to_mark_ready(pull_requests, versions):
        gh("pr", "ready", str(number))
        gh("pr", "comment", str(number), "--body", f"mcbi.ai supports Minecraft {line} now.")


def parse_arguments(argv):
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)

    plan_command = commands.add_parser("plan")
    plan_command.add_argument("--repository", required=True)
    plan_command.add_argument("--version", required=True)
    plan_command.add_argument("--kind", required=True)
    plan_command.add_argument("--loader-version", required=True)
    plan_command.add_argument("--fabric-api-version", required=True)

    mixin_command = commands.add_parser("mixin-errors")
    mixin_command.add_argument("--log", required=True)

    for name in ("report", "add-line"):
        command = commands.add_parser(name)
        command.add_argument("--version", required=True)
        command.add_argument("--loader-version", required=True)
        command.add_argument("--fabric-api-version", required=True)
        command.add_argument("--build-line", required=True)
        command.add_argument("--build-outcome", required=True)
        command.add_argument("--game-test-outcome", required=True)
        command.add_argument("--mixin-outcome", required=True)
        command.add_argument("--run-url", required=True)
        command.add_argument("--mod-menu-version", required=True)
        command.add_argument("--build-log", required=True)
        command.add_argument("--game-test-log", required=True)
    commands.choices["report"].add_argument("--mod-menu-missing", required=True)
    commands.choices["add-line"].add_argument("--repository", required=True)
    commands.choices["add-line"].add_argument("--base", required=True)

    commands.add_parser("mark-ready")
    return parser.parse_args(argv)


def main(argv):
    arguments = parse_arguments(argv)
    handlers = {
        "plan": command_plan,
        "mixin-errors": command_mixin_errors,
        "report": command_report,
        "add-line": command_add_line,
        "mark-ready": command_mark_ready,
    }
    return handlers[arguments.command](arguments) or 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
