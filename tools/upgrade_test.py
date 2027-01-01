"""Install a signed in-place update on an empty Android emulator and check a local playlist."""
import os
from pathlib import Path
import re
import subprocess
import time
from xml.etree import ElementTree

PACKAGE = "com.suna.player"
MARKER = "SunaUpgrade"


def adb(*args):
    return subprocess.check_output(["adb", *map(str, args)], text=True, timeout=90).strip()


def center(xml, label):
    root = ElementTree.fromstring(xml)
    for node in root.iter("node"):
        if node.get("package") != PACKAGE or node.get("enabled") != "true":
            continue
        if label == "EditText":
            if node.get("class") != "android.widget.EditText":
                continue
        elif label not in (node.get("text"), node.get("content-desc")):
            continue
        box = re.fullmatch(r"\[(\d+),(\d+)]\[(\d+),(\d+)]", node.get("bounds", ""))
        if box:
            left, top, right, bottom = map(int, box.groups())
            if left < right and top < bottom:
                return (left + right) // 2, (top + bottom) // 2
    return None


def wait_for(label, tap=False):
    deadline = time.monotonic() + 45
    path = "/data/local/tmp/suna-upgrade.xml"
    snapshots = 0
    while time.monotonic() < deadline:
        adb("shell", "rm", "-f", path)
        result = adb("shell", "uiautomator", "dump", path)
        if "dumped" in result:
            snapshots += 1
            point = center(adb("exec-out", "cat", path), label)
            if point:
                if tap:
                    adb("shell", "input", "tap", *point)
                print(f"Found {label}")
                return
        time.sleep(0.6)
    raise SystemExit(f"Timed out waiting for Suna control {label} after {snapshots} UI snapshots")


def verify_install(version, code):
    details = adb("shell", "dumpsys", "package", PACKAGE)
    uid = re.search(r"^\s*(?:userId|appId)=(\d+)", details, re.M)
    if (not uid or not re.search(rf"\bversionCode={int(code)}\b", details)
            or f"versionName={version}" not in (line.strip() for line in details.splitlines())):
        raise SystemExit(f"Expected Suna {version} ({code})")
    if "Status: ok" not in adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.MainActivity"):
        raise SystemExit("Suna did not start")
    return uid.group(1)


def main():
    folder = Path(os.environ["RUNNER_TEMP"])
    version, code = os.environ["CANDIDATE_VERSION"], int(os.environ["CANDIDATE_CODE"])
    emulator = any(adb("shell", "getprop", name) == "1" for name in ("ro.boot.qemu", "ro.kernel.qemu"))
    if not emulator or adb("shell", "pm", "list", "packages", PACKAGE):
        raise SystemExit("Run on a new emulator without Suna installed")
    if code <= 4:
        raise SystemExit("Expected a newer build than the 1.0.0 baseline")
    adb("install", folder / "installed.apk")
    uid = verify_install("1.0.0", 4)
    wait_for("Skip for now", tap=True)
    wait_for("Playlists", tap=True)
    wait_for("Create playlist", tap=True)
    wait_for("EditText", tap=True)
    adb("shell", "input", "text", MARKER)
    # API 28 may never report an idle accessibility tree with a focused text field.
    # Move focus, then locate the enabled action by label as on the other images.
    adb("shell", "input", "keyevent", "KEYCODE_TAB")
    wait_for("Create", tap=True)
    wait_for("Playlist options")
    wait_for(MARKER)
    adb("shell", "am", "force-stop", PACKAGE)
    adb("install", "-r", folder / "candidate.apk")
    if uid != verify_install(version, code):
        raise SystemExit("Android changed the installed UID")
    wait_for("Playlists", tap=True)
    wait_for(MARKER, tap=True)
    wait_for("Playlist options")
    wait_for(MARKER)
    print(f"Verified signed update from 1.0.0 to {version} ({code}) with onboarding and playlist intact")


if __name__ == "__main__":
    main()
