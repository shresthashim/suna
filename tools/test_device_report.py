"""Regression tests for the connected-suite evidence exporter."""
import json
import unittest
from xml.etree import ElementTree as ET

import device_report as dr


class DeviceReportTest(unittest.TestCase):
    def setUp(self):
        names = sorted(dr.expected_cases())
        self.xml = ET.Element("testsuites", tests=str(len(names)), errors="0", skipped="0", failures="0")
        self.sample = "SunaCodec: mpeg.mp3 sound=true picture=false clock=522 pcm16=true"
        samples = [f"SunaCodec: {f.name} sound=true picture=false clock=522 pcm16=true"
                   for f in (dr.TESTS / "assets/codecs").iterdir() if f.is_file()]
        output = {
            "localContainersReportAudioAndVideoIndependently": "\n".join(samples),
            "onboardingSearchPlaybackAndPlaylist":
                "SunaWatch: firstFrame=66 ms, clock=610 ms, elapsed=611 ms, rebuffer=0, underruns=0",
            "largeQueueRetainsTheCurrentRecordingAfterReorder":
                "SunaQueue: First playback for 2,000 entries took 417 ms",
            "compressedAudioUsesTheSameTransitionPath":
                "TransitionTest: Mixed 44102 frames. Third item reached in 9100 ms",
            "overlapUsesOnePlayerAndFallsBackForDifferentRates":
                "TransitionTest: Mixed 44100 frames. Third item reached in 9089 ms",
        }
        log = [f"TestRunner: run started: {len(names)} tests"]
        for case in names:
            method, owner = case[:-1].split("(")
            ET.SubElement(self.xml, "testcase", name=method, classname=owner)
            log.extend([f"TestRunner: started: {case}", output.get(method, ""), f"TestRunner: finished: {case}"])
        log.append(f"TestRunner: run finished: {len(names)} tests, 0 failed, 0 ignored")
        self.log = "\n".join(log)

    def report(self, log=None):
        return dr.device_report(self.xml, self.log if log is None else log, "27", "8.1.0", "KernelPageSize: 4 kB")

    def test_offsets_and_mixed_frames_are_bound_to_their_case(self):
        data = self.report(self.log + "\n" + self.log)
        self.assertEqual(44102, data["overlap"]["mp3"]["mixedFrames"])
        self.assertEqual(9089, data["overlap"]["wav"]["thirdItemMs"])
        self.assertEqual(417, data["queue2000Ms"])
        self.assertEqual(66, data["watch"]["firstFrameMs"])
        self.assertEqual(4096, data["pageBytes"])

    def test_no_free_text_identifiers_or_unsupported_audio_stage(self):
        self.xml.set("hostname", "private-device")
        missing = self.sample.replace("sound=true", "sound=false") + " error=/private/path"
        data = self.report(self.log.replace(self.sample, missing))
        self.assertEqual({"audio": False, "picture": False}, data["samples"]["mpeg.mp3"])
        self.assertNotIn("private", json.dumps(data))
        with self.assertRaises(ValueError):
            dr.device_report(self.xml, self.log, "27", "private-device", "16384")

    def test_partial_rerun_cannot_use_an_older_success(self):
        with self.assertRaises(ValueError):
            self.report(self.log + "\nTestRunner: run started: 1 tests")

    def test_missing_and_duplicate_sample_are_rejected(self):
        for replacement in ["", self.sample + "\n" + self.sample, self.sample.replace("mpeg.mp3", "secret.mp3")]:
            with self.assertRaises(ValueError):
                self.report(self.log.replace(self.sample, replacement))

    def test_empty_duplicate_and_unsuccessful_reports_are_rejected(self):
        self.xml.set("tests", "0")
        with self.assertRaises(ValueError):
            self.report()
        self.xml.set("tests", str(len(self.xml)))
        for tag in ("error", "failure", "skipped"):
            marker = ET.SubElement(self.xml[0], tag)
            with self.assertRaises(ValueError):
                self.report()
            self.xml[0].remove(marker)
        self.xml[1].attrib.update(self.xml[0].attrib)
        with self.assertRaises(ValueError):
            self.report()

    def test_incomplete_case_log_and_duplicate_timing_are_rejected(self):
        with self.assertRaises(ValueError):
            self.report(self.log.replace("TestRunner: finished:", "", 1))
        with self.assertRaises(ValueError):
            self.report(self.log.replace("SunaQueue:", "SunaQueue: First playback for 2,000 entries took 3 ms\nSunaQueue:"))

    def direct(self, group=None):
        cases = list(self.xml) if group is None else group
        lines = []
        for index, node in enumerate(cases, 1):
            for code in (1, 0):
                lines.extend([
                    f"INSTRUMENTATION_STATUS: class={node.get('classname')}",
                    f"INSTRUMENTATION_STATUS: current={index}",
                    "INSTRUMENTATION_STATUS: id=AndroidJUnitRunner",
                    f"INSTRUMENTATION_STATUS: numtests={len(cases)}",
                    "INSTRUMENTATION_STATUS: stream=.",
                    f"INSTRUMENTATION_STATUS: test={node.get('name')}",
                    f"INSTRUMENTATION_STATUS_CODE: {code}",
                ])
        return "\n".join(lines + [f"OK ({len(cases)} tests)", "", "INSTRUMENTATION_CODE: -1"])

    def group(self, nodes):
        lines = [f"TestRunner: run started: {len(nodes)} tests"]
        for node in nodes:
            case = f"{node.get('name')}({node.get('classname')})"
            start, end = f"TestRunner: started: {case}", f"TestRunner: finished: {case}"
            lines.append(start + self.log.split(start)[1].split(end)[0] + end)
        lines.append(f"TestRunner: run finished: {len(nodes)} tests, 0 failed, 0 ignored")
        return self.direct(nodes), "\n".join(lines)

    def test_split_run_requires_exactly_one_copy_of_each_case_and_both_logs(self):
        stress = [n for n in self.xml if n.get("classname").endswith((".LargeLibraryTest", ".RecoveryTest"))]
        others = [n for n in self.xml if n not in stress]
        regular = self.group(others)
        isolated = self.group(stress)

        def split(first=regular, second=isolated, api="29"):
            return dr.device_report(*first, api, "10", "4096", stress=second)

        self.assertEqual(dr.device_report(self.xml, self.log, "29", "10", "4096"), split())
        for incorrect in (self.group(stress[:-1]), self.group(stress + [others[0]]),
                          (isolated[0], regular[1]), (isolated[0], isolated[1].replace("0 failed", "1 failed"))):
            with self.assertRaises(ValueError):
                split(second=incorrect)
        with self.assertRaises(ValueError):
            split(first=self.group(others + [stress[0]]))
        with self.assertRaises(ValueError):
            split(api="34")

    def test_direct_and_gradle_runs_require_the_same_evidence(self):
        self.assertEqual(self.report(), dr.device_report(self.direct(), self.log, "27", "8.1.0", "4096"))
        with self.assertRaises(ValueError):
            dr.device_report(self.direct(), self.log.replace("TestRunner: finished:", "?", 1), "37", "17", "16384")

    def test_direct_runner_rejects_skips_errors_and_unpaired_results(self):
        run = self.direct()
        for old, new in (("STATUS_CODE: 0", "STATUS_CODE: -2"), ("STATUS_CODE: 0", "STATUS_CODE: -3"),
                         ("STATUS_CODE: 1", "STATUS_CODE: 0"), ("current=1", "current=2"),
                         ("class=", "class=wrong."), ("stream=.", "stack=error"),
                         ("OK (", "FAILURES ("), ("INSTRUMENTATION_CODE: -1", "")):
            with self.subTest(new=new), self.assertRaises(ValueError):
                dr.direct_cases(run.replace(old, new, 1))

    def test_direct_runner_rejects_duplicate_cases_and_concatenated_runs(self):
        run = self.direct()
        with self.assertRaises(ValueError):
            dr.direct_cases(run + "\n" + run)
        self.xml[1].attrib.update(self.xml[0].attrib)
        with self.assertRaises(ValueError):
            dr.device_report(self.direct(), self.log, "37", "17", "16384")
