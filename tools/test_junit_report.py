from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from junit_report import count_tests


class JUnitReportTest(unittest.TestCase):
    def setUp(self):
        scratch = TemporaryDirectory()
        self.addCleanup(scratch.cleanup)
        self.folder = Path(scratch.name)

    def write(self, filename, owner, status=""):
        (self.folder / f"TEST-{filename}.xml").write_text(
            f'<testsuite tests="1" skipped="0" failures="0" errors="0">'
            f'<testcase name="plays" classname="{owner}">{status}</testcase></testsuite>',
            encoding="utf-8",
        )

    def test_distinct_classes_can_share_a_method_name(self):
        self.write("a", "Sound")
        self.write("b", "Video")
        self.assertEqual(count_tests(self.folder), 2)

    def test_rejects_missing_or_duplicated_results(self):
        with self.assertRaisesRegex(ValueError, "No JVM tests"):
            count_tests(self.folder)
        self.write("a", "Sound")
        self.write("b", "Sound")
        with self.assertRaisesRegex(ValueError, "Duplicate"):
            count_tests(self.folder)

    def test_rejects_anonymous_cases(self):
        self.write("a", "")
        with self.assertRaisesRegex(ValueError, "Missing test name or class"):
            count_tests(self.folder)

    def test_rejects_unsuccessful_cases_even_if_the_totals_claim_success(self):
        for status in ("<skipped/>", "<failure/>", "<error/>"):
            with self.subTest(status=status):
                self.write("a", "Sound", status)
                with self.assertRaisesRegex(ValueError, "TEST-a.xml"):
                    count_tests(self.folder)


if __name__ == "__main__":
    unittest.main()
