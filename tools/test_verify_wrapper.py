"""The build must stop if a reviewed wrapper input no longer matches its pin."""
from pathlib import Path
import shutil
import tempfile
import unittest

from verify_wrapper import ROOT, verify


class WrapperTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.folder = self.root / "gradle/wrapper"
        shutil.copytree(ROOT / "gradle/wrapper", self.folder)
        for name in ("gradlew", "gradlew.bat"):
            shutil.copyfile(ROOT / name, self.root / name)

    def test_checked_in_wrapper_and_platform_line_endings(self):
        verify(self.root)
        path = self.root / "gradlew.bat"
        path.write_bytes(path.read_bytes().replace(b"\r\n", b"\n"))
        verify(self.root)

    def test_changed_executables(self):
        for name in ("gradlew", "gradlew.bat", "gradle/wrapper/gradle-wrapper.jar"):
            path = self.root / name
            original = path.read_bytes()
            with self.subTest(name=name), self.assertRaises(ValueError):
                path.write_bytes(original + b"x")
                verify(self.root)
            path.write_bytes(original)

    def test_missing_checksum_changed_url_and_duplicate_property(self):
        path = self.folder / "gradle-wrapper.properties"
        original = path.read_text()
        for modified in (original.replace("distributionSha256Sum=", "#"),
                         original.replace("services.gradle.org", "example.org"),
                         original + "validateDistributionUrl=false\n"):
            with self.subTest(value=modified), self.assertRaises(ValueError):
                path.write_text(modified)
                verify(self.root)
