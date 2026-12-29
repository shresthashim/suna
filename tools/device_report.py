"""Summarize one connected debug suite without exporting logcat or device identifiers."""
import json
from pathlib import Path
import re
import subprocess
from xml.etree import ElementTree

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


def complete_run(xml, log):
    methods = expected_cases()
    cases = [f"{t.get('name')}({t.get('classname')})" for t in xml.iter("testcase")]
    check(methods and len(cases) == len(methods) and set(cases) == methods, "Incomplete or duplicate test cases")
    check(xml.get("tests") == str(len(cases)), "Incorrect XML test count")
    for key in ("failures", "errors", "skipped"):
        check(xml.get(key) == "0", f"Nonzero or missing {key} count")
    check(all(xml.find(".//" + tag) is None for tag in ("failure", "error", "skipped")), "Unsuccessful case")

    # Only read the last invocation, even if an earlier run was complete.
    _, marker, run = log.rpartition("TestRunner: run started: ")
    check(marker and run.startswith(f"{len(cases)} tests"), "Missing or partial runner log")
    check(one(r"TestRunner: run finished: (\d+) tests, 0 failed, 0 ignored", run) == str(len(cases)),
          "Runner and XML disagree")
    for event in ("started", "finished"):
        recorded = re.findall(r"TestRunner: " + event + r": (\S+)", run)
        check(sorted(cases) == sorted(recorded), f"Mismatched {event} events")
    blocks = re.findall(r"TestRunner: started: (\S+)\s+(.*?)TestRunner: finished: \1(?=\s|$)", run, re.S)
    check(sorted(key for key, _ in blocks) == sorted(cases), "Incomplete or interleaved case logs")
    return dict(blocks)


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


def device_report(xml, log, api, version, page):
    check(re.fullmatch(r"\d{2,3}", api) and re.fullmatch(r"\d+(?:\.\d+)*", version), "Unexpected Android version")
    if page.startswith("KernelPageSize:"):
        page = str(1024 * int(one(r"KernelPageSize:\s+(\d+) kB", page)))
    check(page in {"4096", "16384", "65536"}, "Unknown page size")
    blocks = complete_run(xml, log)
    return {"android": version, "api": int(api), "pageBytes": int(page), "tests": int(xml.get("tests")),
            **measurements(blocks)}


def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, encoding="utf-8", errors="replace").strip()


def main():
    reports = list(REPORTS.glob("TEST-*.xml"))
    check(len(reports) == 1, "Run connectedDebugAndroidTest on a single disposable test device first")
    xml = ElementTree.parse(reports[0]).getroot()
    devices = {p.get("value") for p in xml.iter("property") if p.get("name") == "device"}
    check(devices == {adb("get-serialno")}, "The Gradle result is from a different device")
    log = adb("logcat", "-d", "-v", "threadtime", "-s", "TestRunner:I", "SunaCodec:I",
              "SunaWatch:I", "SunaQueue:I", "TransitionTest:I")
    print(json.dumps(device_report(
        xml, log, adb("shell", "getprop", "ro.build.version.sdk"),
        adb("shell", "getprop", "ro.build.version.release"),
        adb("shell", "getconf PAGE_SIZE 2>/dev/null || grep -m1 KernelPageSize /proc/self/smaps"),
    ), indent=2))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, subprocess.CalledProcessError) as error:
        raise SystemExit(str(error)) from error
