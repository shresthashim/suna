"""Check upgrade controls against synthetic accessibility data from the disposable emulator."""
import unittest
from unittest.mock import call, patch

from upgrade_test import center, verify_autoplay_preference, verify_discovery_preferences, verify_offline_start, wait_for


class UpgradeControlTest(unittest.TestCase):
    def test_nested_switch_state_is_checked_only_on_the_labeled_row(self):
        xml = """<hierarchy>
          <node package="com.suna.player" checkable="true" checked="true">
            <node package="com.suna.player" text="Others" enabled="true" bounds="[60,12][100,22]"/>
          </node>
          <node package="com.suna.player" checkable="true" checked="false">
            <node package="com.suna.player" text="Infinite autoplay" enabled="true" bounds="[20,40][120,60]"/>
          </node></hierarchy>"""
        self.assertEqual((70, 50), center(xml, "Infinite autoplay", checked=False))
        self.assertIsNone(center(xml, "Infinite autoplay", checked=True))

    @patch("upgrade_test.verify_install")
    @patch("upgrade_test.wait_for")
    @patch("upgrade_test.adb")
    def test_autoplay_is_opt_in_and_survives_a_cold_start(self, adb, wait, install):
        with patch("builtins.print"):
            verify_autoplay_preference("1.4.0", 10)
        self.assertEqual(2, install.call_count)
        self.assertEqual(2, adb.call_count)
        taps = [call.kwargs["checked"] for call in wait.call_args_list
                if call.args == ("Infinite autoplay",) and call.kwargs.get("tap")]
        self.assertEqual([False, True], taps)

    @patch("upgrade_test.verify_install")
    @patch("upgrade_test.wait_for")
    @patch("upgrade_test.adb")
    def test_language_check_verifies_the_selection_after_restart_and_disables_online(self, adb, wait, install):
        adb.return_value = "1"
        with patch("builtins.print"):
            verify_discovery_preferences("1.4.0", 10)
        self.assertEqual(install.call_args_list, [call("1.4.0", 10)] * 2)
        self.assertEqual(wait.call_args_list.count(call("Enable online music", tap=True)), 1)
        self.assertEqual(wait.call_args_list.count(call("Search", tap=True)), 1)
        self.assertEqual(wait.call_args_list.count(call("Online", tap=True)), 2)
        self.assertEqual(wait.call_args_list.count(call("Download manager", tap=True)), 2)
        for state in (True, False):
            wait.assert_any_call("Download on Wi-Fi only", checked=state, tap=True)
        wait.assert_any_call("Try again")
        wait.assert_any_call("Hindi", checked=False, tap=True)
        self.assertEqual(wait.call_args_list.count(call("Nepali · English · Hindi")), 2)
        self.assertEqual(wait.call_args_list[-2:], [call("Online music", checked=True, tap=True),
                                                    call("Online music", checked=False)])

    @patch("upgrade_test.wait_for")
    @patch("upgrade_test.adb", return_value="0")
    def test_failed_airplane_mode_stops_before_the_online_screen(self, adb, wait):
        with self.assertRaisesRegex(SystemExit, "isolate"):
            verify_discovery_preferences("1.4.0", 10)
        wait.assert_not_called()

    @patch("upgrade_test.wait_for")
    @patch("upgrade_test.adb")
    def test_signed_upgrade_observes_consent_without_enabling_online_music(self, adb, wait):
        with patch("builtins.print"):
            verify_offline_start()
        wait.assert_called_with("Beyond your library")
        adb.assert_called_once_with("shell", "input", "keyevent", "KEYCODE_BACK")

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
