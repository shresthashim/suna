import os
from pathlib import Path
import struct
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

from capture_library import capture, main


class GalleryTest(unittest.TestCase):
    @patch.dict(os.environ, {"GITHUB_ACTIONS": "true", "ANDROID_SERIAL": "emulator-5554"})
    @patch("capture_library.adb")
    def test_rejects_a_real_phone_or_an_existing_install_before_writing(self, adb):
        for replies in (["34", "0", "0"], ["34", "1", "package:com.suna.player"]):
            adb.reset_mock()
            adb.side_effect = replies
            with self.assertRaisesRegex(SystemExit, "fresh Android 14"):
                main()
            self.assertEqual(len(replies), adb.call_count)

    @patch("capture_library.subprocess.check_output")
    @patch("capture_library.adb", return_value="mCurrentFocus=Window{u0 com.android.launcher/.Launcher}")
    @patch("capture_library.wait_for")
    def test_requires_the_suna_window_before_taking_a_screenshot(self, wait, adb, camera):
        with TemporaryDirectory() as tmp:
            with self.assertRaisesRegex(SystemExit, "Suna window"):
                capture(Path(tmp), "library", ["Juniper"])
            wait.assert_called_once_with("Juniper")
            camera.assert_not_called()
            self.assertEqual([], list(Path(tmp).iterdir()))

    @patch("capture_library.subprocess.check_output")
    @patch("capture_library.adb", return_value="mCurrentFocus=Window{u0 com.suna.player/.MainActivity}")
    def test_wrong_image_size_cannot_replace_a_gallery_capture(self, adb, camera):
        camera.return_value = b"\x89PNG\r\n\x1a\n" + bytes(8) + struct.pack(">II", 900, 1216)
        with TemporaryDirectory() as tmp:
            with self.assertRaisesRegex(SystemExit, "900 by 1950"):
                capture(Path(tmp), "library", [])
            self.assertEqual([], list(Path(tmp).iterdir()))
