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


if __name__ == "__main__":
    unittest.main()
