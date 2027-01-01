"""Summarize one connected debug suite without exporting logcat or device identifiers."""
import argparse
import json
from pathlib import Path
import re
import subprocess
from xml.etree import ElementTree

from junit_report import gradle_cases

APP = Path(__file__).resolve().parents[1] / "app"
TESTS = APP / "src/androidTest"
REPORTS = APP / "build/outputs/androidTest-results/connected/debug"


def check(condition, message):
    if not condition:
        raise ValueError(message)


def one(pattern, text):
    matches = re.findall(pattern, text)
    check(len(matches) == 1, f"Expected one match for {pattern}, found {len(matches)}")
    return matches[0]


def expected_cases():
    return {
        f"{name}(com.suna.player.{source.stem})"
        for source in (TESTS / "java/com/suna/player").glob("*Test.kt")
        for name in re.findall(r"@Test\s+fun\s+(\w+)\(", source.read_text())
    }


def direct_cases(report):
    """Validate raw am instrument -w -r output. Exit code -1 alone can include failed tests."""
    count = int(one(r"(?m)^OK \((\d+) tests\)$", report))
    check(report.rstrip().endswith("INSTRUMENTATION_CODE: -1"), "Incomplete instrumentation run")
    cases, fields = [], {}
    started = None
    for line in report.splitlines():
        if line.startswith("INSTRUMENTATION_STATUS: "):
            field, _, value = line.split(": ", 1)[1].partition("=")
            check(field not in fields and field != "stack", "Invalid or failed instrumentation case")
            fields[field] = value
        elif line.startswith("INSTRUMENTATION_STATUS_CODE: "):
            check(fields.get("id") == "AndroidJUnitRunner" and fields.get("numtests") == str(count)
                  and fields.get("current") == str(len(cases) + 1), "Wrong runner or missing status event")
            case = f"{fields.get('test')}({fields.get('class')})"
            code = line.split(": ", 1)[1]
            if started is None:
                check(code == "1", "Missing start event")
                started = case
            else:
                check(code == "0" and case == started, "Mismatched or unsuccessful test")
                cases.append(case)
                started = None
            fields.clear()
    check(not fields and started is None and count == len(cases), "Incomplete instrumentation output")
    return cases


def runner_blocks(report, log):
    cases = direct_cases(report) if isinstance(report, str) else gradle_cases(report)
    check(cases and len(cases) == len(set(cases)), "Empty or duplicate test cases")
    # Only read the last invocation, even if an earlier run was complete.
    _, marker, run = log.rpartition("TestRunner: run started: ")
    check(marker and run.startswith(f"{len(cases)} tests"), "Missing or partial runner log")
    check(one(r"TestRunner: run finished: (\d+) tests, 0 failed, 0 ignored", run) == str(len(cases)),
          "Runner and report disagree")
    for event in ("started", "finished"):
        recorded = re.findall(r"TestRunner: " + event + r": (\S+)", run)
        check(sorted(cases) == sorted(recorded), f"Mismatched {event} events")
    blocks = re.findall(r"TestRunner: started: (\S+)\s+(.*?)TestRunner: finished: \1(?=\s|$)", run, re.S)
    check(sorted(key for key, _ in blocks) == sorted(cases), "Incomplete or interleaved case logs")
    return dict(blocks)


def complete_run(report, log, stress=None):
    blocks = runner_blocks(report, log)
    methods = expected_cases()
    if stress is not None:
        isolated = runner_blocks(*stress)
        required = {case for case in methods if case.endswith(("(com.suna.player.LargeLibraryTest)",
                                                               "(com.suna.player.RecoveryTest)"))}
        check(isolated.keys() == required and not blocks.keys() & required, "Wrong stress suite or repeated cases")
        blocks.update(isolated)
    check(methods and blocks.keys() == methods, "Incomplete or duplicate test cases")
    return blocks


def measurements(blocks):
    codecs = blocks["localContainersReportAudioAndVideoIndependently(com.suna.player.CodecTest)"]
    navigation = blocks["onboardingSearchPlaybackAndPlaylist(com.suna.player.NavigationTest)"]
    recovery = blocks["largeQueueRetainsTheCurrentRecordingAfterReorder(com.suna.player.RecoveryTest)"]
    samples = {}
    for name, audio, video, pcm in re.findall(
            r"SunaCodec: (\S+) sound=(true|false) picture=(true|false) clock=\d+ pcm16=(true|false)", codecs):
        check(name not in samples, "Duplicate sample")
        samples[name] = {"audio": audio == "true", "picture": video == "true"}
        if audio == "true":
            samples[name]["pcm16Stage"] = pcm == "true"
    expected = {p.name for p in (TESTS / "assets/codecs").iterdir() if p.is_file()}
    check(expected and set(samples) == expected, "Missing or unexpected decoder samples")
    watch = one(r"SunaWatch: firstFrame=(\d+) ms, clock=(\d+) ms, elapsed=(\d+) ms, "
                r"rebuffer=(\d+), underruns=(\d+)", navigation)
    queue = one(r"SunaQueue: First playback for 2,000 entries took (\d+) ms", recovery)
    overlaps = {}
    for label, method in (("wav", "overlapUsesOnePlayerAndFallsBackForDifferentRates"),
                          ("mp3", "compressedAudioUsesTheSameTransitionPath")):
        case = blocks[method + "(com.suna.player.TransitionTest)"]
        frames, elapsed = one(r"TransitionTest: Mixed (\d+) frames. Third item reached in (\d+) ms", case)
        overlaps[label] = {"mixedFrames": int(frames), "thirdItemMs": int(elapsed)}
    return {
        "samples": dict(sorted(samples.items())),
        "watch": dict(zip(("firstFrameMs", "progressMs", "elapsedMs", "rebuffers", "underruns"), map(int, watch))),
        "queue2000Ms": int(queue),
        "overlap": overlaps,
    }


def device_report(report, log, api, version, page, stress=None):
    check(re.fullmatch(r"\d{2,3}", api) and re.fullmatch(r"\d+(?:\.\d+)*", version), "Unexpected Android version")
    if page.startswith("KernelPageSize:"):
        page = str(1024 * int(one(r"KernelPageSize:\s+(\d+) kB", page)))
    check(page in {"4096", "16384", "65536"}, "Unknown page size")
    check(stress is None or api == "29" and isinstance(report, str), "Unexpected split run")
    blocks = complete_run(report, log, stress)
    return {"android": version, "api": int(api), "pageBytes": int(page), "tests": len(blocks),
            **measurements(blocks)}


def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, encoding="utf-8", errors="replace").strip()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--instrumentation", type=Path, help="Raw am instrument -w -r output instead of Gradle XML")
    parser.add_argument("--stress", nargs=2, type=Path, metavar=("REPORT", "LOG"),
                        help="Separate API 29 library and recovery run from the same emulator job")
    args = parser.parse_args()
    if args.instrumentation:
        report = args.instrumentation.read_text()
    else:
        reports = list(REPORTS.glob("TEST-*.xml"))
        check(len(reports) == 1, "Run connectedDebugAndroidTest on a single disposable test device first")
        report = ElementTree.parse(reports[0]).getroot()
        devices = {p.get("value") for p in report.iter("property") if p.get("name") == "device"}
        check(devices == {adb("get-serialno")}, "The Gradle result is from a different device")
    log = adb("logcat", "-d", "-v", "threadtime", "-s", "TestRunner:I", "SunaCodec:I",
              "SunaWatch:I", "SunaQueue:I", "TransitionTest:I")
    print(json.dumps(device_report(
        report, log, adb("shell", "getprop", "ro.build.version.sdk"),
        adb("shell", "getprop", "ro.build.version.release"),
        adb("shell", "getconf PAGE_SIZE 2>/dev/null || grep -m1 KernelPageSize /proc/self/smaps"),
        stress=tuple(p.read_text() for p in args.stress) if args.stress else None,
    ), indent=2))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, subprocess.CalledProcessError) as error:
        raise SystemExit(str(error)) from error
