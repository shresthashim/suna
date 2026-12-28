"""Inspect Suna's packaged artifacts after the Gradle build. No signing or uploads."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
from xml.etree import ElementTree
import zipfile

OUTPUT = Path(__file__).resolve().parents[1] / "app/build/outputs"
PACKAGE = "com.suna.player"
ANDROID = "{http://schemas.android.com/apk/res/android}"
ALLOWED = {
    "android.permission." + name for name in (
        "READ_EXTERNAL_STORAGE", "READ_MEDIA_AUDIO", "READ_MEDIA_VIDEO",
        "READ_MEDIA_VISUAL_USER_SELECTED", "FOREGROUND_SERVICE",
        "FOREGROUND_SERVICE_MEDIA_PLAYBACK", "WAKE_LOCK", "MODIFY_AUDIO_SETTINGS",
    )
} | {PACKAGE + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"}


def check(condition, message):
    if not condition:
        raise SystemExit(message)


def run(*args):
    return subprocess.check_output([str(x) for x in args], text=True)


def check_manifest(xml, debug):
    root = ElementTree.fromstring(xml)
    check(root.get("package") == PACKAGE, "Unexpected package ID")
    permissions = {tag.get(ANDROID + "name") for tag in root if tag.tag.startswith("uses-permission")}
    check(permissions == ALLOWED, f"Review changed permissions {permissions ^ ALLOWED}")
    for permission in root.findall("uses-permission"):
        if permission.get(ANDROID + "name") == "android.permission.READ_EXTERNAL_STORAGE":
            check(permission.get(ANDROID + "maxSdkVersion") == "32", "Legacy read permission must end at Android 12L")
    application = root.find("application")
    check(application is not None, "Missing application")
    for flag in ("allowBackup", "usesCleartextTraffic"):
        check(application.get(ANDROID + flag) == "false", f"Check {flag}")
    if not debug:
        check(application.get(ANDROID + "debuggable") != "true", "Debuggable release")
        check(application.find("profileable") is None, "Profileable release")
    for component in application:
        if component.get(ANDROID + "exported") != "true":
            continue
        name = component.get(ANDROID + "name")
        if name == PACKAGE + ".MainActivity":
            continue
        permission = component.get(ANDROID + "permission")
        check(permission in {"android.permission.DUMP", "android.permission.BLUETOOTH_PRIVILEGED"},
              f"Unexpected exported component {name}")


def verify_archive(path, bundle=False, debug=False):
    prefix = "base/" if bundle else ""
    with zipfile.ZipFile(path) as archive, tempfile.TemporaryDirectory() as directory:
        check(archive.testzip() is None, f"Bad ZIP entry in {path}")
        files = archive.namelist()
        profile = ("BUNDLE-METADATA/com.android.tools.build.profiles/" if bundle else "assets/dexopt/")
        # AGP compiles profiles only for non-debuggable variants.
        if not debug:
            for item in ("baseline.prof", "baseline.profm"):
                check(profile + item in files and archive.getinfo(profile + item).file_size > 0,
                      f"Missing or empty {item} in {path}")
        if bundle:
            r8 = json.loads(archive.read("BUNDLE-METADATA/com.android.tools/r8.json"))
            check(any(dex.get("startup") for dex in r8["dexFiles"]),
                  "R8 didn't apply the startup profile to any DEX file")
        media = (".mp4", ".mp3", ".wav", ".flac", ".m4a", ".aac", ".ogg", ".opus",
                 ".wma", ".mkv", ".mov", ".webm", ".avi", ".mpg")
        check(not any(name.startswith(prefix + "assets/") and name.lower().endswith(media)
                      for name in files), "Unexpected audio or video fixture")
        native = [name for name in files if name.startswith(prefix + "lib/") and name.endswith(".so")]
        for name in native:
            local = Path(directory) / "lib.so"
            local.write_bytes(archive.read(name))
            segments = [line for line in run("readelf", "-lW", local).splitlines()
                        if line.lstrip().startswith("LOAD ")]
            check(segments and all(int(line.split()[-1], 16) >= 16384 for line in segments),
                  f"ELF page alignment needs review for {name}")
    print(path.name, path.stat().st_size, "bytes", hashlib.sha256(path.read_bytes()).hexdigest())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bundletool", required=True, type=Path, help="Path to the bundletool all-in-one JAR")
    jar = parser.parse_args().bundletool
    for name in ("debug/app-debug.apk", "release/app-release-unsigned.apk"):
        apk = OUTPUT / "apk" / name
        debug = name.startswith("debug/")
        check_manifest(run("apkanalyzer", "manifest", "print", apk), debug)
        run("zipalign", "-c", "-P", 16, 4, apk)
        if debug:
            run("apksigner", "verify", apk)
        verify_archive(apk, debug=debug)

    bundle = OUTPUT / "bundle/release/app-release.aab"
    command = ("java", "-Xmx256m", "-jar", jar)
    run(*command, "validate", f"--bundle={bundle}")
    check_manifest(run(*command, "dump", "manifest", f"--bundle={bundle}"), False)
    verify_archive(bundle, bundle=True)


if __name__ == "__main__":
    main()
