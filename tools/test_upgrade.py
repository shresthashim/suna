"""Check upgrade controls against synthetic accessibility data from the disposable emulator."""
import unittest

from upgrade_test import center


class UpgradeControlTest(unittest.TestCase):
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
