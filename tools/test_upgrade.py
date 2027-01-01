"""Check upgrade controls against synthetic accessibility data from the disposable emulator."""
import unittest
from unittest.mock import patch

from upgrade_test import PACKAGE, center, verify_offline_start, wait_for


class UpgradeControlTest(unittest.TestCase):
    @patch("upgrade_test.wait_for")
    @patch("upgrade_test.adb")
    def test_signed_upgrade_checks_the_welcome_screen_before_starting_the_resolver(self, adb, wait):
        for names in ("", PACKAGE + "\n" + PACKAGE + ":youtube_resolver"):
            adb.return_value = names
            with self.assertRaises(SystemExit):
                verify_offline_start()
        adb.return_value = "USER PID NAME\napp 142 " + PACKAGE
        with patch("builtins.print"):
            verify_offline_start()
        wait.assert_called_with("Beyond your library")
        adb.assert_called_with("shell", "input", "keyevent", "KEYCODE_BACK")

    def test_matches_suna_labels_and_tappable_bounds(self):
        xml = """<hierarchy>
          <node package="com.suna.player" text="Playlists" enabled="true" bounds="[20,80][120,110]"/>
          <node package="com.suna.player" content-desc="Create playlist" enabled="true" bounds="[10,1][30,25]"/>
          <node package="com.suna.player" class="android.widget.EditText" enabled="true" bounds="[0,0][10,12]"/>
        </hierarchy>"""
        self.assertEqual(center(xml, "Playlists"), (70, 95))
        self.assertEqual(center(xml, "Create playlist"), (20, 13))
        self.assertEqual(center(xml, "EditText"), (5, 6))
        self.assertIsNone(center(xml, "playlist"))

    def test_ignores_unavailable_controls_and_other_applications(self):
        xml = """<hierarchy>
          <node package="keyboard" text="Create" enabled="true" bounds="[0,0][4,8]"/>
          <node package="com.suna.player" text="Create" enabled="false" bounds="[0,0][4,8]"/>
          <node package="com.suna.player" text="Create" enabled="true" bounds="[8,0][8,90]"/>
        </hierarchy>"""
        self.assertIsNone(center(xml, "Create"))

    @patch("upgrade_test.time.sleep")
    @patch("upgrade_test.adb")
    def test_only_retries_a_visible_welcome_action_before_the_update(self, adb, _sleep):
        welcome = ('<hierarchy><node package="com.suna.player" text="Skip for now" '
                   'enabled="true" bounds="[0,0][20,30]"/></hierarchy>')
        ready = welcome.replace("Skip for now", "Playlists").replace("[20,30]", "[40,50]")
        for before in (True, False):
            frames = iter([welcome, ready])
            taps = []

            def run(*args):
                if args[:2] == ("exec-out", "cat"):
                    return next(frames)
                if args[:3] == ("shell", "input", "tap"):
                    taps.append(args[3:])
                return "dumped"

            adb.side_effect = run
            with patch("builtins.print"):
                wait_for("Playlists", tap=True, retry_skip=before)
            self.assertEqual([(10, 15), (20, 25)] if before else [(20, 25)], taps)
