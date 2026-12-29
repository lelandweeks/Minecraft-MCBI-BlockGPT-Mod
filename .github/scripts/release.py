"""Attaches each release line's jar to the GitHub release and uploads it to Modrinth, one Modrinth
version per line. No jar is published unless it is the one the release workflow attested.

The functions above the command line section are pure and unit tested in test_release.py.
"""

import argparse
import hashlib
import http.client
import json
import os
import re
import subprocess
import sys
import tempfile
import urllib.error
import urllib.request
import uuid
from pathlib import Path

# 26.4, 26.4.1, 26.4.1-rc-2, 27.1-pre-1, 26.1-snapshot-1, and the old 1.21.11.
VERSION_PATTERN = re.compile(r"^(\d+)\.(\d+)(?:\.(\d+))?(?:-([a-z]+)-(\d+))?$")

MODRINTH_API = "https://api.modrinth.com/v2"
USER_AGENT = "mcbi-mod-release"
# Chosen: Modrinth answers in well under a second; 30 s allows a slow runner.
REQUEST_TIMEOUT_SECONDS = 30
# Chosen: a jar is under 1 MB; 120 s allows Modrinth a slow check of it before it answers.
UPLOAD_TIMEOUT_SECONDS = 120
# What each version depends on: the project's slug on Modrinth, and how.
DEPENDENCIES = {"fabric-api": "required", "modmenu": "optional"}
# The attested jars' SHA-512, in sha512sum's format, beside the jars.
CHECKSUMS_FILE = "SHA512SUMS"


def parse_version(version):
    match = VERSION_PATTERN.match(version)
    if match is None:
        raise ValueError(f"Not a Minecraft version: {version!r}")
    return match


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


def jar_name(number):
    return f"mcbi-{number}.jar"


def existing_version_numbers(modrinth_versions):
    return {entry["version_number"] for entry in modrinth_versions}


def parse_checksums(text):
    """Each file's SHA-512 by its name, from the output of sha512sum."""
    checksums = {}
    for line in text.splitlines():
        checksum, name = line.split(maxsplit=1)
        checksums[name] = checksum
    return checksums


def modrinth_sha512(modrinth_versions, number):
    """The SHA-512 Modrinth reports for a version's jar, or None when it has no such jar."""
    for entry in modrinth_versions:
        if entry["version_number"] == number:
            for file in entry["files"]:
                if file["filename"] == jar_name(number):
                    return file["hashes"]["sha512"]
    return None


def mismatch(actual_place, actual, expected_place, expected):
    """What to report when two SHA-512 values differ or one is missing, or None when they match."""
    if actual is not None and actual == expected:
        return None
    return (
        f"{actual_place} has SHA-512 {actual or 'none'},"
        f" but {expected_place} has {expected or 'none'}"
    )


def version_fields(project, number, changelog, channel, versions, dependencies):
    """What Modrinth is told about a version. Its one jar is the form part named after the file."""
    return {
        "project_id": project,
        "version_number": number,
        "name": number,
        "changelog": changelog.replace("\r\n", "\n"),
        "version_type": channel,
        "game_versions": versions,
        "loaders": ["fabric"],
        "featured": False,
        "dependencies": dependencies,
        "file_parts": [jar_name(number)],
    }


def multipart_form(fields, jar):
    """The Content-Type and body of an upload: the fields as JSON in the part data, then the jar."""
    boundary = uuid.uuid4().hex
    [name] = fields["file_parts"]
    before_jar = (
        f"--{boundary}\r\n"
        'Content-Disposition: form-data; name="data"\r\n'
        "Content-Type: application/json\r\n\r\n"
        f"{json.dumps(fields)}\r\n"
        f"--{boundary}\r\n"
        f'Content-Disposition: form-data; name="{name}"; filename="{name}"\r\n'
        "Content-Type: application/java-archive\r\n\r\n"
    )
    body = before_jar.encode("utf-8") + jar + f"\r\n--{boundary}--\r\n".encode("utf-8")
    return f"multipart/form-data; boundary={boundary}", body


def summary(uploaded, skipped, failed, dry_run):
    return "\n".join([
        f"{'Would upload' if dry_run else 'Uploaded'}: {', '.join(uploaded) or 'none'}",
        f"Already on Modrinth, skipped: {', '.join(skipped) or 'none'}",
        f"Failed: {', '.join(failed) or 'none'}",
    ])


# Command line section


def gh(*arguments):
    return subprocess.run(["gh", *arguments], check=True, capture_output=True, text=True).stdout


def supported_lines(repository):
    return sorted(path.name for path in (repository / "versions").iterdir() if path.is_dir())


def fetch_json(path, token):
    request = urllib.request.Request(
        f"{MODRINTH_API}{path}", headers={"User-Agent": USER_AGENT, "Authorization": token}
    )
    with urllib.request.urlopen(request, timeout=REQUEST_TIMEOUT_SECONDS) as response:
        return json.loads(response.read().decode("utf-8"))


def file_sha512(path):
    return hashlib.sha512(path.read_bytes()).hexdigest()


def artifact_problems(jars, names):
    """What is wrong with the build job's artifact, which must hold the named jars and their sums."""
    expected = {*names, CHECKSUMS_FILE}
    found = {path.name for path in jars.iterdir()}
    problems = [f"{name} is missing" for name in sorted(expected - found)]
    problems += [f"{name} does not belong in the artifact" for name in sorted(found - expected)]
    if problems:
        return problems
    checksums = parse_checksums((jars / CHECKSUMS_FILE).read_text())
    problems = [
        f"{CHECKSUMS_FILE} lists {name}, which is not in the artifact"
        for name in sorted(checksums.keys() - set(names))
    ]
    for name in names:
        problem = mismatch(name, file_sha512(jars / name), CHECKSUMS_FILE, checksums.get(name))
        if problem:
            problems.append(problem)
    return problems


def release_sha512(tag, name):
    """The SHA-512 of a jar attached to the GitHub release, or None when it cannot be downloaded."""
    with tempfile.TemporaryDirectory() as folder:
        try:
            gh("release", "download", tag, "--pattern", name, "--dir", folder)
        except subprocess.CalledProcessError as error:
            print(f"Could not download {name} from the release {tag}: {error.stderr}")
            return None
        return file_sha512(Path(folder) / name)


def is_match(actual_place, actual, expected_place, expected):
    problem = mismatch(actual_place, actual, expected_place, expected)
    if problem:
        print(f"::error::{problem}")
    return problem is None


def command_check(arguments):
    repository = Path(arguments.repository)
    mod_version = property_value((repository / "gradle.properties").read_text(), "mod_version")
    names = [jar_name(version_number(mod_version, line)) for line in supported_lines(repository)]
    problems = artifact_problems(Path(arguments.jars), names)
    for problem in problems:
        print(f"::error::{problem}")
    if problems:
        return 1
    print(f"The artifact holds {', '.join(names)}, and each matches {CHECKSUMS_FILE}")
    return 0


def command_attach(arguments):
    """Attaches the jars. One already attached stays, and stops the run when it differs."""
    properties = (Path(arguments.repository) / "gradle.properties").read_text()
    tag = f"v{property_value(properties, 'mod_version')}"
    jars = Path(arguments.jars)
    checksums = parse_checksums((jars / CHECKSUMS_FILE).read_text())
    assets = json.loads(gh("release", "view", tag, "--json", "assets"))["assets"]
    attached = checksums.keys() & {asset["name"] for asset in assets}
    matches = [
        is_match(
            f"{name} on the GitHub release",
            release_sha512(tag, name),
            "the attested jar",
            checksums[name],
        )
        for name in sorted(attached)
    ]
    if not all(matches):
        return 1
    for name in sorted(checksums.keys() - attached):
        gh("release", "upload", tag, str(jars / name))
        print(f"{name}: attached to {tag}")
    return 0


def project_dependencies(token):
    return [
        {"project_id": fetch_json(f"/project/{slug}/check", token)["id"], "dependency_type": kind}
        for slug, kind in DEPENDENCIES.items()
    ]


def upload(fields, jar, token):
    """Sends a version once. After a failure Modrinth may still have it, which a re-run finds."""
    number = fields["version_number"]
    content_type, body = multipart_form(fields, jar)
    request = urllib.request.Request(
        f"{MODRINTH_API}/version",
        data=body,
        headers={"User-Agent": USER_AGENT, "Authorization": token, "Content-Type": content_type},
    )
    try:
        with urllib.request.urlopen(request, timeout=UPLOAD_TIMEOUT_SECONDS):
            return True
    except urllib.error.HTTPError as error:
        # On one line, since an annotation ends at the first line break.
        text = " ".join(error.read().decode("utf-8", "replace").split()).replace(token, "***")
        print(f"::error::{number}: Modrinth answered {error.code}: {text}")
        return False


def publish(fields, jar_path, checksum, versions_path, token):
    """Uploads one version and checks that Modrinth has the attested jar."""
    number = fields["version_number"]
    name = jar_path.name
    try:
        return upload(fields, jar_path.read_bytes(), token) and is_match(
            f"{name} on Modrinth",
            modrinth_sha512(fetch_json(versions_path, token), number),
            "the attested jar",
            checksum,
        )
    # A timeout while waiting for the answer is an OSError but no URLError.
    except (OSError, http.client.HTTPException) as error:
        print(f"::error::{number}: no complete answer from Modrinth: {error!r}")
        return False


def command_upload(arguments):
    # A line break in a header value is an error that prints the value.
    token = os.environ["MODRINTH_TOKEN"].strip()
    repository = Path(arguments.repository)
    properties = (repository / "gradle.properties").read_text()
    mod_version = property_value(properties, "mod_version")
    project = property_value(properties, "modrinth_project")
    versions_path = f"/project/{project}/version"
    jars = Path(arguments.jars).resolve()
    checksums = parse_checksums((jars / CHECKSUMS_FILE).read_text())
    changelog = Path(arguments.changelog_file).read_bytes().decode("utf-8")

    modrinth_game_versions = fetch_json("/tag/game_version", token)
    modrinth_versions = fetch_json(versions_path, token)
    existing = existing_version_numbers(modrinth_versions)
    dependencies = project_dependencies(token)

    uploaded, skipped, failed = [], [], []
    for line in supported_lines(repository):
        number = version_number(mod_version, line)
        name = jar_name(number)
        fields = version_fields(
            project,
            number,
            changelog,
            arguments.channel,
            game_versions(line, modrinth_game_versions),
            dependencies,
        )
        if arguments.dry_run:
            print(f"{number}: the fields for {name}: {json.dumps(fields, indent=2)}")
        if number in existing:
            print(f"{number}: already on Modrinth, skipped")
            matches = is_match(
                f"{name} on Modrinth",
                modrinth_sha512(modrinth_versions, number),
                "the one on the GitHub release",
                release_sha512(f"v{mod_version}", name),
            )
            (skipped if matches else failed).append(number)
            continue
        is_published = is_match(
            name, file_sha512(jars / name), "the attested jar", checksums[name]
        ) and (
            arguments.dry_run
            or publish(fields, jars / name, checksums[name], versions_path, token)
        )
        (uploaded if is_published else failed).append(number)

    print(summary(uploaded, skipped, failed, arguments.dry_run))
    return 1 if failed else 0


def parse_arguments(argv):
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(required=True)
    check_parser = commands.add_parser("check")
    check_parser.set_defaults(run=command_check)
    attach_parser = commands.add_parser("attach")
    attach_parser.set_defaults(run=command_attach)
    upload_parser = commands.add_parser("upload")
    upload_parser.set_defaults(run=command_upload)
    for command_parser in (check_parser, attach_parser, upload_parser):
        command_parser.add_argument("--repository", required=True)
        # The folder with the build job's jars and their SHA512SUMS.
        command_parser.add_argument("--jars", required=True)
    upload_parser.add_argument("--channel", choices=["release", "beta"], required=True)
    upload_parser.add_argument("--changelog-file", required=True)
    # Prints the fields of every line's version, those already on Modrinth too, and uploads nothing.
    upload_parser.add_argument("--dry-run", action="store_true")
    return parser.parse_args(argv)


def main(argv):
    # A canceled run's log still shows what was uploaded.
    sys.stdout.reconfigure(line_buffering=True)
    arguments = parse_arguments(argv)
    try:
        return arguments.run(arguments)
    except urllib.error.URLError as error:
        print(f"::error::Could not read from Modrinth: {error}")
        return 1
    except subprocess.CalledProcessError as error:
        print(f"::error::Could not read or change the GitHub release: {error.stderr}")
        return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
