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


def center(xml, label, checked=None):
    root = ElementTree.fromstring(xml)
    if checked is not None:
        # Compose exposes the switch at the row level and its label on a child.
        for row in root.iter("node"):
            if (row.get("package") == PACKAGE and row.get("checkable") == "true"
                    and row.get("checked") == str(checked).lower()):
                point = center(ElementTree.tostring(row), label)
                if point:
                    return point
        return None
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


def wait_for(label, tap=False, retry_skip=False, checked=None):
    deadline = time.monotonic() + 45
    path = "/data/local/tmp/suna-upgrade.xml"
    snapshots = 0
    retries = 0
    visible = []
    while time.monotonic() < deadline:
        adb("shell", "rm", "-f", path)
        result = adb("shell", "uiautomator", "dump", path)
        if "dumped" in result:
            snapshots += 1
            xml = adb("exec-out", "cat", path)
            point = center(xml, label, checked)
            if point:
                if tap:
                    adb("shell", "input", "tap", *point)
                print(f"Found {label}" + (f" checked={checked}" if checked is not None else ""))
                return
            # Boot animations or a late inset change can consume the first tap.
            # Only retry the initial welcome action while it is still visible on 1.3.0.
            if retry_skip and retries < 2 and (skip := center(xml, "Skip for now")):
                retries += 1
                print("Welcome still visible on 1.3.0, tapping Skip for now again")
                adb("shell", "input", "tap", *skip)
            visible = [name for name in ("Skip for now", "Home", "Search", "Online", "Beyond your library",
                                         "Playlists", "Create playlist", "Settings", "Playback", "Infinite autoplay",
                                         "Enable online music", "Discover", "Languages", "Hindi", "Apply", "Try again",
                                         "EditText", "Create", "Playlist options", MARKER)
                       if center(xml, name)]
        time.sleep(0.6)
    raise SystemExit(f"Timed out waiting for {label} after {snapshots} snapshots. Visible controls {visible}")


def verify_install(version, code):
    details = adb("shell", "dumpsys", "package", PACKAGE)
    uid = re.search(r"^\s*(?:userId|appId)=(\d+)", details, re.M)
    if (not uid or not re.search(rf"\bversionCode={int(code)}\b", details)
            or f"versionName={version}" not in (line.strip() for line in details.splitlines())):
        raise SystemExit(f"Expected Suna {version} ({code})")
    if "Status: ok" not in adb("shell", "am", "start", "-W", "-n", PACKAGE + "/.MainActivity"):
        raise SystemExit("Suna did not start")
    return uid.group(1)


def verify_offline_start():
    """The signed update must still ask for consent before contacting a provider."""
    wait_for("Search", tap=True)
    wait_for("Online", tap=True)
    wait_for("Beyond your library")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    print("Confirmed online music is still off after the update")


def verify_autoplay_preference(version, code):
    """Exercise the real release preference across a process restart, without using a provider."""
    for expected in (False, True):
        adb("shell", "am", "force-stop", PACKAGE)
        verify_install(version, code)
        wait_for("Settings", tap=True)
        wait_for("Playback", tap=True)
        wait_for("Infinite autoplay", checked=expected, tap=True)
        wait_for("Infinite autoplay", checked=not expected)
    print("Verified autoplay starts off, persists after restart and switches off again")


def verify_discovery_preferences(version, code):
    """Exercise the optimized language picker on an isolated API 34 or 37 emulator."""
    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    adb("shell", "svc", "wifi", "disable")
    if adb("shell", "settings", "get", "global", "airplane_mode_on") != "1":
        raise SystemExit("Could not isolate the disposable emulator")
    for first in (True, False):
        adb("shell", "am", "force-stop", PACKAGE)
        verify_install(version, code)
        if first:
            wait_for("Search", tap=True)
        # After opt-in Online is a primary navigation destination.
        wait_for("Online", tap=True)
        if first:
            wait_for("Enable online music", tap=True)
            wait_for("Nepali · English")
            wait_for("Discover", tap=True)
            wait_for("Try again")
            wait_for("Languages", tap=True)
            wait_for("Hindi", checked=False, tap=True)
            wait_for("Hindi", checked=True)
            wait_for("Apply", tap=True)
            wait_for("Languages")
            wait_for("Hindi")
            adb("shell", "input", "keyevent", "KEYCODE_BACK")
        wait_for("Nepali · English · Hindi")
        wait_for("Made for You")
        wait_for("Download manager", tap=True)
        wait_for("Download on Wi-Fi only", checked=not first, tap=True)
        wait_for("Download on Wi-Fi only", checked=first)
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
    wait_for("Privacy settings", tap=True)
    wait_for("Online music", checked=True, tap=True)
    wait_for("Online music", checked=False)
    print("Verified offline retry, saved languages, Wi-Fi preference across restart and online opt-out")


def main():
    folder = Path(os.environ["RUNNER_TEMP"])
    version, code = os.environ["CANDIDATE_VERSION"], int(os.environ["CANDIDATE_CODE"])
    emulator = any(adb("shell", "getprop", name) == "1" for name in ("ro.boot.qemu", "ro.kernel.qemu"))
    if not emulator or adb("shell", "pm", "list", "packages", PACKAGE):
        raise SystemExit("Run on a new emulator without Suna installed")
    if code <= 9:
        raise SystemExit("Expected a newer build than the 1.3.0 baseline")
    adb("install", folder / "installed.apk")
    uid = verify_install("1.3.0", 9)
    wait_for("Skip for now", tap=True)
    wait_for("Playlists", tap=True, retry_skip=True)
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
    verify_offline_start()
    wait_for("Playlists", tap=True)
    wait_for(MARKER, tap=True)
    wait_for("Playlist options")
    wait_for(MARKER)
    verify_autoplay_preference(version, code)
    if os.environ.get("API_LEVEL") in ("34", "37"):
        verify_discovery_preferences(version, code)
    print(f"Verified signed update from 1.3.0 to {version} ({code}) with onboarding and playlist intact")


if __name__ == "__main__":
    main()
