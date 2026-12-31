from contextlib import redirect_stdout
import io
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

from import_profiles import DEST, check_profiles, import_profiles


class ImportProfilesTest(unittest.TestCase):
    def setUp(self):
        root = TemporaryDirectory()
        self.addCleanup(root.cleanup)
        self.captures = Path(root.name) / "captures"
        self.captures.mkdir()
        self.dest = Path(root.name) / "profiles"
        self.startup = self.captures / "GenerateProfiles_launch-startup-prof.txt"
        self.listen = self.captures / "GenerateProfiles_listen-baseline-prof.txt"
        self.startup.write_text("SLcom/suna/player/Suna;->onCreate()V\nLcom/suna/player/Suna;\n")
        self.listen.write_text("HLcom/suna/player/Suna;->onCreate()V\nLandroidx/library/View;\n")

    def test_merges_flags_by_descriptor_and_keeps_startup_separate(self):
        with redirect_stdout(io.StringIO()):
            import_profiles(self.captures, self.dest)
        baseline = (self.dest / "baseline-prof.txt").read_text()
        startup = (self.dest / "startup-prof.txt").read_text()
        self.assertEqual("Lcom/suna/player/Suna;\nHSLcom/suna/player/Suna;->onCreate()V\n", baseline)
        self.assertEqual(baseline.replace("HSL", "SL"), startup)

    def test_committed_pair_contains_only_merged_suna_rules(self):
        counts = check_profiles(DEST)
        self.assertGreater(counts["baseline"], counts["startup"])

    def test_check_rejects_duplicate_rules_and_lost_startup_flags(self):
        self.dest.mkdir()
        startup = self.dest / "startup-prof.txt"
        baseline = self.dest / "baseline-prof.txt"
        rule = "SLcom/suna/player/Suna;->onCreate()V\n"
        startup.write_text(rule)
        baseline.write_text(rule * 2)
        with self.assertRaisesRegex(ValueError, "unique"):
            check_profiles(self.dest)
        baseline.write_text(rule.replace("SL", "HL"))
        with self.assertRaisesRegex(ValueError, "startup rules or flags"):
            check_profiles(self.dest)

    def test_rejects_ambiguous_capture_and_no_app_rules(self):
        other = self.captures / "other-startup-prof.txt"
        other.write_text(self.startup.read_text())
        with self.assertRaisesRegex(ValueError, "Expected one startup"):
            import_profiles(self.captures, self.dest)
        other.unlink()
        self.listen.write_text("Landroidx/library/View;\n")
        with self.assertRaisesRegex(ValueError, "No Suna rules"):
            import_profiles(self.captures, self.dest)
        self.assertFalse(self.dest.exists())

    def test_missing_method_in_second_profile_preserves_both_old_files(self):
        self.dest.mkdir()
        for name in ("baseline", "startup"):
            (self.dest / f"{name}-prof.txt").write_text("prior")
        with patch("import_profiles.subprocess.run"), patch(
            "import_profiles.subprocess.check_output",
            side_effect=[self.startup.read_text(), "Lcom/suna/player/Suna;\n"],
        ):
            with self.assertRaisesRegex(ValueError, "baseline-prof.txt has 1 unmatched"):
                import_profiles(self.captures, self.dest, Path("app-profile.apk"))
        self.assertEqual([p.read_text() for p in self.dest.iterdir()], ["prior", "prior"])
