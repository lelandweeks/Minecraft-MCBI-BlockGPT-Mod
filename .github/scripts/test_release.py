import unittest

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


if __name__ == "__main__":
    unittest.main()
