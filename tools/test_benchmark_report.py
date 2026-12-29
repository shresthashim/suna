"""Regression checks for sharing timing data from a local AndroidX run."""
from copy import deepcopy
import json
from pathlib import Path
import unittest

from benchmark_report import extract


class BenchmarkReportTest(unittest.TestCase):
    def setUp(self):
        samples = Path(__file__).resolve().parents[1] / "docs/measurements/api35-initial.json"
        self.published = json.loads(samples.read_text(encoding="utf-8"))
        self.rows = deepcopy(self.published)
        for name, row in self.rows.items():
            row.update(name=name, className="com.suna.measure.MeasureSuna")
        self.document = {"benchmarks": list(self.rows.values())}

    def test_retains_each_sample_without_identifiers_or_extra_fields(self):
        self.document["context"] = {"build": {"fingerprint": "private"}}
        self.document["benchmarks"].append({"className": "OtherClass", "name": "coldStart"})
        self.rows["coldStart"]["profilerOutputs"] = [{"filename": "private.trace"}]
        self.rows["coldStart"]["metrics"]["timeToFullDisplayMs"]["path"] = "private"
        self.assertEqual(self.published, extract(self.document))

    def test_requires_one_result_per_journey(self):
        self.document["benchmarks"].append(self.rows["warmStart"])
        with self.assertRaisesRegex(ValueError, "Duplicate"):
            extract(self.document)
        self.document["benchmarks"] = self.document["benchmarks"][:-2]
        with self.assertRaisesRegex(ValueError, "complete"):
            extract(self.document)

    def test_rejects_incomplete_runs(self):
        self.rows["coldStart"]["metrics"]["timeToInitialDisplayMs"]["runs"].pop()
        with self.assertRaisesRegex(ValueError, "Incomplete"):
            extract(self.document)

    def test_rejects_nonnumeric_and_unbounded_measurements(self):
        for value in (True, "5", None, float("inf"), float("nan")):
            with self.subTest(value=value), self.assertRaisesRegex(ValueError, "finite"):
                self.rows["warmStart"]["metrics"]["timeToFullDisplayMs"]["runs"][0] = value
                extract(self.document)

    def test_checks_frame_counts_per_swipe(self):
        self.rows["libraryFrames"]["sampledMetrics"]["frameOverrunMs"]["runs"][0].pop()
        with self.assertRaisesRegex(ValueError, "Frame count"):
            extract(self.document)

    def test_rejects_an_empty_swipe_even_if_counts_match(self):
        frames = self.rows["libraryFrames"]
        frames["metrics"]["frameCount"]["runs"][0] = 0
        for metric in frames["sampledMetrics"].values():
            metric["runs"][0] = []
        with self.assertRaisesRegex(ValueError, "empty"):
            extract(self.document)


if __name__ == "__main__":
    unittest.main()
