"""Uploads each release line's jar to Modrinth, one Modrinth version per line.

The functions above the command line section are pure and unit tested in test_release.py.
"""

import argparse
import json
import os
import re
import subprocess
import sys
import urllib.error
import urllib.request
from pathlib import Path

MODRINTH_API = "https://api.modrinth.com/v2"
USER_AGENT = "mcbi-mod-release"
# Chosen: Modrinth answers in well under a second; 30 s allows a slow runner.
REQUEST_TIMEOUT_SECONDS = 30

# 26.4, 26.4.1, 26.4.1-rc-2, 27.1-pre-1, 26.1-snapshot-1, and the old 1.21.11.
VERSION_PATTERN = re.compile(r"^(\d+)\.(\d+)(?:\.(\d+))?(?:-([a-z]+)-(\d+))?$")


def release_line(version):
    """The release number's first two parts: 26.4.1-rc-2 is on 26.4.

    Before 26.1 the first number was always 1 and the second named the release, so 1.21.11 keeps
    all three parts, as its folder does.
    """
    major, minor, patch = VERSION_PATTERN.match(version).group(1, 2, 3)
    if major == "1" and patch is not None:
        return f"{major}.{minor}.{patch}"
    return f"{major}.{minor}"


def is_full_release(version):
    """A version with no -pre-, -rc- or -snapshot- part."""
    return VERSION_PATTERN.match(version).group(4) is None


def property_value(properties, name):
    return re.search(rf"(?m)^{name}=(.*)$", properties).group(1).strip()


def game_versions(line, modrinth_game_versions):
    """Every full release Modrinth lists on the line, oldest first: 26.1, 26.1.1, 26.1.2."""
    versions = [
        entry["version"]
        for entry in modrinth_game_versions
        if entry["version_type"] == "release"
        and VERSION_PATTERN.match(entry["version"])
        and is_full_release(entry["version"])
        and release_line(entry["version"]) == line
    ]
    return sorted(versions, key=lambda version: tuple(int(part) for part in version.split(".")))


def version_number(mod_version, line):
    return f"{mod_version}+{line}"


def existing_version_numbers(modrinth_versions):
    return {entry["version_number"] for entry in modrinth_versions}


def summary(uploaded, skipped, failed, dry_run):
    return "\n".join([
        f"{'Would upload' if dry_run else 'Uploaded'}: {', '.join(uploaded) or 'none'}",
        f"Already on Modrinth, skipped: {', '.join(skipped) or 'none'}",
        f"Failed: {', '.join(failed) or 'none'}",
    ])


# Command line section


def supported_lines(repository):
    return sorted(path.name for path in (repository / "versions").iterdir() if path.is_dir())


def fetch_json(path, token):
    request = urllib.request.Request(
        f"{MODRINTH_API}{path}", headers={"User-Agent": USER_AGENT, "Authorization": token}
    )
    with urllib.request.urlopen(request, timeout=REQUEST_TIMEOUT_SECONDS) as response:
        return json.loads(response.read().decode("utf-8"))


def upload(line, gradle_arguments):
    result = subprocess.run(["./gradlew", f"-Pline={line}", f":{line}:modrinth", *gradle_arguments])
    return result.returncode == 0


def upload_lines(arguments):
    token = os.environ["MODRINTH_TOKEN"]
    repository = Path(arguments.repository)
    properties = (repository / "gradle.properties").read_text()
    mod_version = property_value(properties, "mod_version")
    project = property_value(properties, "modrinth_project")

    modrinth_game_versions = fetch_json("/tag/game_version", token)
    existing = existing_version_numbers(fetch_json(f"/project/{project}/version", token))

    uploaded, skipped, failed = [], [], []
    for line in supported_lines(repository):
        number = version_number(mod_version, line)
        if number in existing:
            print(f"{number}: already on Modrinth, skipped")
            skipped.append(number)
            continue
        versions = game_versions(line, modrinth_game_versions)
        print(
            f"{number}: versions/{line}/build/libs/mcbi-{number}.jar,"
            f" game versions {', '.join(versions)}, channel {arguments.channel}"
        )
        gradle_arguments = [
            f"-Pmodrinth_game_versions={','.join(versions)}",
            f"-Pmodrinth_channel={arguments.channel}",
            f"-Pmodrinth_changelog={arguments.changelog_file}",
        ]
        if arguments.dry_run:
            gradle_arguments.append("-Pmodrinth_dry_run=true")
        (uploaded if upload(line, gradle_arguments) else failed).append(number)

    print(summary(uploaded, skipped, failed, arguments.dry_run))
    return 1 if failed else 0


def parse_arguments(argv):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repository", required=True)
    parser.add_argument("--channel", choices=["release", "beta"], required=True)
    parser.add_argument("--changelog-file", required=True)
    # Minotaur prints each version it would upload and uploads nothing.
    parser.add_argument("--dry-run", action="store_true")
    return parser.parse_args(argv)


def main(argv):
    # Each line's plan prints before Gradle's output for it.
    sys.stdout.reconfigure(line_buffering=True)
    arguments = parse_arguments(argv)
    try:
        return upload_lines(arguments)
    except urllib.error.URLError as error:
        print(f"::error::Could not read from Modrinth, nothing was uploaded: {error}")
        return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
