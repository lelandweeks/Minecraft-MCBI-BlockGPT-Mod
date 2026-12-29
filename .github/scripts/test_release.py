import contextlib
import email.parser
import email.policy
import hashlib
import http.server
import io
import json
import os
import tempfile
import threading
import unittest
from pathlib import Path
from unittest import mock

import release

MODRINTH_GAME_VERSIONS = [
    {"version": "26.2", "version_type": "release"},
    {"version": "26.1.2", "version_type": "release"},
    {"version": "26.1.1-rc-1", "version_type": "release"},
    {"version": "26.1.1", "version_type": "release"},
    {"version": "26.1-snapshot-3", "version_type": "snapshot"},
    {"version": "26.1", "version_type": "release"},
    {"version": "1.21.11", "version_type": "release"},
    {"version": "1.21.1", "version_type": "release"},
    {"version": "b1.7.3", "version_type": "beta"},
]


class ReleaseLineTest(unittest.TestCase):
    def test_real_ids_are_on_the_line_of_their_first_two_parts(self):
        self.assertEqual("26.4", release.release_line("26.4.1"))
        self.assertEqual("26.4", release.release_line("26.4.1-rc-2"))
        self.assertEqual("27.1", release.release_line("27.1-pre-1"))
        self.assertEqual("26.1", release.release_line("26.1-snapshot-1"))
        self.assertEqual("26.4", release.release_line("26.4"))

    def test_an_old_version_keeps_all_three_parts(self):
        self.assertEqual("1.21.11", release.release_line("1.21.11"))

    def test_anything_else_is_refused(self):
        for version in ("25w14a", "26", "26.4.1-rc", "26.4; rm -rf /", ""):
            with self.subTest(version=version):
                with self.assertRaises(ValueError):
                    release.release_line(version)

    def test_only_a_version_without_a_suffix_is_a_full_release(self):
        self.assertTrue(release.is_full_release("26.4.1"))
        self.assertFalse(release.is_full_release("26.4.1-rc-2"))
        self.assertFalse(release.is_full_release("26.1-snapshot-1"))


class GameVersionsTest(unittest.TestCase):
    def test_a_line_lists_its_full_releases_oldest_first(self):
        self.assertEqual(
            ["26.1", "26.1.1", "26.1.2"], release.game_versions("26.1", MODRINTH_GAME_VERSIONS)
        )

    def test_an_old_line_lists_only_its_own_release(self):
        self.assertEqual(["1.21.11"], release.game_versions("1.21.11", MODRINTH_GAME_VERSIONS))


class ChecksumTest(unittest.TestCase):
    MODRINTH_VERSIONS = [
        {
            "version_number": "0.3.0+26.4",
            "files": [
                {"filename": "mcbi-0.3.0+26.4-sources.jar", "hashes": {"sha512": "cc33"}},
                {"filename": "mcbi-0.3.0+26.4.jar", "hashes": {"sha512": "aa11"}},
            ],
        },
        {
            "version_number": "0.3.0+26.3",
            "files": [{"filename": "mcbi-0.3.0+26.3.jar", "hashes": {"sha512": "bb22"}}],
        },
    ]

    def test_sha512sum_output_is_read_by_file_name(self):
        self.assertEqual(
            {"mcbi-0.3.0+26.3.jar": "bb22", "mcbi-0.3.0+26.4.jar": "aa11"},
            release.parse_checksums("bb22  mcbi-0.3.0+26.3.jar\naa11  mcbi-0.3.0+26.4.jar\n"),
        )

    def test_modrinths_sha512_is_the_one_of_the_versions_jar(self):
        self.assertEqual("aa11", release.modrinth_sha512(self.MODRINTH_VERSIONS, "0.3.0+26.4"))

    def test_a_version_modrinth_does_not_have_has_no_sha512(self):
        self.assertIsNone(release.modrinth_sha512(self.MODRINTH_VERSIONS, "0.3.0+26.2"))

    def test_the_same_sha512_is_no_mismatch(self):
        self.assertIsNone(release.mismatch("the upload", "aa11", "the attested jar", "aa11"))

    def test_a_different_sha512_is_a_mismatch(self):
        self.assertEqual(
            "the upload has SHA-512 bb22, but the attested jar has aa11",
            release.mismatch("the upload", "bb22", "the attested jar", "aa11"),
        )

    def test_a_missing_sha512_is_a_mismatch(self):
        self.assertIsNotNone(release.mismatch("the upload", None, "the attested jar", "aa11"))
        self.assertIsNotNone(release.mismatch("the upload", "aa11", "the release", None))
        self.assertIsNotNone(release.mismatch("the upload", None, "the release", None))


class ArtifactTest(unittest.TestCase):
    NAMES = ["mcbi-0.3.0+26.3.jar", "mcbi-0.3.0+26.4.jar"]

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.jars = Path(folder.name)
        checksums = []
        for name in self.NAMES:
            (self.jars / name).write_bytes(name.encode())
            checksums.append(f"{hashlib.sha512(name.encode()).hexdigest()}  {name}\n")
        (self.jars / "SHA512SUMS").write_text("".join(checksums))

    def problems(self):
        return release.artifact_problems(self.jars, self.NAMES)

    def test_a_correct_set_has_no_problem(self):
        self.assertEqual([], self.problems())

    def test_a_missing_jar_is_a_problem(self):
        (self.jars / "mcbi-0.3.0+26.4.jar").unlink()
        self.assertEqual(["mcbi-0.3.0+26.4.jar is missing"], self.problems())

    def test_missing_checksums_are_a_problem(self):
        (self.jars / "SHA512SUMS").unlink()
        self.assertEqual(["SHA512SUMS is missing"], self.problems())

    def test_an_extra_file_is_a_problem(self):
        (self.jars / "mcbi-0.3.0+26.5.jar").write_bytes(b"")
        self.assertEqual(
            ["mcbi-0.3.0+26.5.jar does not belong in the artifact"], self.problems()
        )

    def test_a_changed_jar_is_a_problem(self):
        (self.jars / "mcbi-0.3.0+26.4.jar").write_bytes(b"changed")
        [problem] = self.problems()
        self.assertTrue(problem.startswith("mcbi-0.3.0+26.4.jar has SHA-512 "), problem)

    def test_a_checksum_without_a_jar_is_a_problem(self):
        with (self.jars / "SHA512SUMS").open("a") as checksums:
            checksums.write("aa11  mcbi-0.3.0+26.5.jar\n")
        self.assertEqual(
            ["SHA512SUMS lists mcbi-0.3.0+26.5.jar, which is not in the artifact"],
            self.problems(),
        )


# Line breaks of every kind, bytes that are not text, and what looks like the end of a form.
JAR = b"PK\x03\x04\r\n\n\r\x00\xff\xfe\r\n--\r\n--boundary--\r\n"
DEPENDENCIES = [
    {"project_id": "P7dR8mSH", "dependency_type": "required"},
    {"project_id": "mOgUt4GM", "dependency_type": "optional"},
]


def fields_for(channel):
    return release.version_fields(
        "1thgUngo", "0.3.0+26.1", "One\r\nTwo\n", channel, ["26.1", "26.1.1"], DEPENDENCIES
    )


def read_form(content_type, body):
    """Each part of a multipart form by its name, with its file name and exact bytes."""
    message = email.parser.BytesParser(policy=email.policy.HTTP).parsebytes(
        f"Content-Type: {content_type}\r\n\r\n".encode() + body
    )
    return {
        part.get_param("name", header="Content-Disposition"): (
            part.get_filename(),
            part.get_payload(decode=True),
        )
        for part in message.iter_parts()
    }


class VersionFieldsTest(unittest.TestCase):
    def test_a_release_has_every_field_modrinth_needs(self):
        self.assertEqual(
            {
                "project_id": "1thgUngo",
                "version_number": "0.3.0+26.1",
                "name": "0.3.0+26.1",
                "changelog": "One\nTwo\n",
                "version_type": "release",
                "game_versions": ["26.1", "26.1.1"],
                "loaders": ["fabric"],
                "featured": False,
                "dependencies": DEPENDENCIES,
                "file_parts": ["mcbi-0.3.0+26.1.jar"],
            },
            fields_for("release"),
        )

    def test_a_beta_differs_only_in_its_type(self):
        self.assertEqual({**fields_for("release"), "version_type": "beta"}, fields_for("beta"))

    def test_the_form_holds_the_fields_and_the_exact_jar(self):
        parts = read_form(*release.multipart_form(fields_for("release"), JAR))
        self.assertEqual(["data", "mcbi-0.3.0+26.1.jar"], list(parts))
        self.assertEqual(fields_for("release"), json.loads(parts["data"][1]))
        self.assertEqual(("mcbi-0.3.0+26.1.jar", JAR), parts["mcbi-0.3.0+26.1.jar"])


class ModrinthStandIn(http.server.BaseHTTPRequestHandler):
    """Answers as Modrinth does. The server it runs on holds what a test set and what arrived."""

    def do_GET(self):
        answers = {
            "/tag/game_version": MODRINTH_GAME_VERSIONS,
            "/project/1thgUngo/version": self.server.versions,
            "/project/fabric-api/check": {"id": "P7dR8mSH"},
            "/project/modmenu/check": {"id": "mOgUt4GM"},
        }
        self.answer(200, answers[self.path])

    def do_POST(self):
        body = self.rfile.read(int(self.headers["Content-Length"]))
        parts = read_form(self.headers["Content-Type"], body)
        fields = json.loads(parts["data"][1])
        number = fields["version_number"]
        self.server.posts.append((self.path, self.headers["Authorization"], number))
        if number == self.server.slow_number:
            self.server.test_is_over.wait()
            return
        if number == self.server.refused_number:
            self.answer(400, self.server.refusal)
            return
        [name] = fields["file_parts"]
        file_name, jar = parts[name]
        sha512 = hashlib.sha512(jar).hexdigest()
        version = {
            "version_number": number,
            "files": [{"filename": file_name, "hashes": {"sha512": sha512}}],
        }
        self.server.versions.append(version)
        self.answer(200, version)

    def answer(self, status, content):
        body = json.dumps(content, indent=2).encode()
        self.send_response(status)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *arguments):
        pass


class UploadTest(unittest.TestCase):
    TOKEN = "mrp_secret"

    def setUp(self):
        self.server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), ModrinthStandIn)
        self.server.versions = []
        self.server.posts = []
        self.server.slow_number = None
        self.server.refused_number = None
        self.server.refusal = None
        self.server.test_is_over = threading.Event()
        threading.Thread(target=self.server.serve_forever).start()
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.server.shutdown)
        self.addCleanup(self.server.test_is_over.set)

        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.repository = Path(folder.name)
        (self.repository / "gradle.properties").write_text(
            "mod_version=0.3.0\nmodrinth_project=1thgUngo\n"
        )
        (self.repository / "changelog.md").write_bytes(b"One\r\nTwo\n")
        self.jars = self.repository / "jars"
        self.jars.mkdir()
        checksums = []
        for line in ("26.1", "26.2"):
            (self.repository / "versions" / line).mkdir(parents=True)
            name = f"mcbi-0.3.0+{line}.jar"
            jar = JAR + line.encode()
            (self.jars / name).write_bytes(jar)
            checksums.append(f"{hashlib.sha512(jar).hexdigest()}  {name}\n")
        (self.jars / "SHA512SUMS").write_text("".join(checksums))

        address = f"http://127.0.0.1:{self.server.server_port}"
        for patch in (
            mock.patch.object(release, "MODRINTH_API", address),
            mock.patch.dict(os.environ, {"MODRINTH_TOKEN": self.TOKEN}),
        ):
            patch.start()
            self.addCleanup(patch.stop)

    def upload(self, *options):
        """Runs the upload command. Returns its exit code and output, which never has the token."""
        output = io.StringIO()
        arguments = release.parse_arguments([
            "upload", "--repository", str(self.repository), "--jars", str(self.jars),
            "--channel", "release", "--changelog-file", str(self.repository / "changelog.md"),
            *options,
        ])
        with contextlib.redirect_stdout(output), contextlib.redirect_stderr(output):
            code = arguments.run(arguments)
        self.assertNotIn(self.TOKEN, output.getvalue())
        return code, output.getvalue()

    def assert_each_line_was_sent_once(self):
        self.assertEqual(
            [
                ("/version", self.TOKEN, "0.3.0+26.1"),
                ("/version", self.TOKEN, "0.3.0+26.2"),
            ],
            self.server.posts,
        )

    def test_every_line_is_uploaded(self):
        code, output = self.upload()
        self.assertEqual(0, code)
        self.assertIn("Uploaded: 0.3.0+26.1, 0.3.0+26.2\n", output)
        self.assert_each_line_was_sent_once()

    def test_a_refused_line_shows_modrinths_error_and_does_not_stop_the_others(self):
        self.server.refused_number = "0.3.0+26.1"
        self.server.refusal = {"error": "invalid_input", "description": f"Bad {self.TOKEN}"}
        code, output = self.upload()
        self.assertEqual(1, code)
        self.assertIn(
            '::error::0.3.0+26.1: Modrinth answered 400:'
            ' { "error": "invalid_input", "description": "Bad ***" }\n',
            output,
        )
        self.assertIn("Uploaded: 0.3.0+26.2\n", output)
        self.assertIn("Failed: 0.3.0+26.1", output)
        self.assert_each_line_was_sent_once()

    def test_a_timed_out_line_fails_and_is_not_sent_again(self):
        self.server.slow_number = "0.3.0+26.1"
        with mock.patch.object(release, "UPLOAD_TIMEOUT_SECONDS", 0.5):
            code, output = self.upload()
        self.assertEqual(1, code)
        self.assertIn("Uploaded: 0.3.0+26.2\n", output)
        self.assertIn("Failed: 0.3.0+26.1", output)
        self.assert_each_line_was_sent_once()

    def test_a_jar_that_differs_from_its_checksum_is_not_sent(self):
        (self.jars / "mcbi-0.3.0+26.1.jar").write_bytes(b"changed")
        code, output = self.upload()
        self.assertEqual(1, code)
        self.assertIn("Failed: 0.3.0+26.1", output)
        self.assertEqual([("/version", self.TOKEN, "0.3.0+26.2")], self.server.posts)

    def test_a_dry_run_prints_every_lines_fields_and_sends_nothing(self):
        # Already on Modrinth, so a real run would skip it.
        name = "mcbi-0.3.0+26.1.jar"
        sha512 = release.file_sha512(self.jars / name)
        self.server.versions.append({
            "version_number": "0.3.0+26.1",
            "files": [{"filename": name, "hashes": {"sha512": sha512}}],
        })
        with mock.patch.object(release, "release_sha512", return_value=sha512):
            code, output = self.upload("--dry-run")
        self.assertEqual(0, code)
        self.assertIn(json.dumps(fields_for("release") | {
            "game_versions": ["26.1", "26.1.1", "26.1.2"],
        }, indent=2), output)
        self.assertIn('"version_number": "0.3.0+26.2"', output)
        self.assertIn("Would upload: 0.3.0+26.2\n", output)
        self.assertIn("skipped: 0.3.0+26.1\n", output)
        self.assertEqual([], self.server.posts)


if __name__ == "__main__":
    unittest.main()
