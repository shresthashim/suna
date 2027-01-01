"""Inspect Suna's packaged artifacts after the Gradle build. No signing or uploads."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import tempfile
from xml.etree import ElementTree
import zipfile

APP = Path(__file__).resolve().parents[1] / "app"
OUTPUT = APP / "build/outputs"
NOTICES = ("apache_license.txt", "plus_jakarta_license.txt", "protobuf_license.txt")
ABIS = {"arm64-v8a", "armeabi-v7a", "x86", "x86_64"}
PACKAGE = "com.suna.player"
ANDROID = "{http://schemas.android.com/apk/res/android}"
ALLOWED = {
    "android.permission." + name for name in (
        "INTERNET", "READ_EXTERNAL_STORAGE", "READ_MEDIA_AUDIO", "READ_MEDIA_VIDEO",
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
    version = (root.get(ANDROID + "versionName"), root.get(ANDROID + "versionCode"))
    check(all(version), "Missing build version")
    sdk = root.find("uses-sdk")
    check(sdk is not None and sdk.get(ANDROID + "minSdkVersion") == "26"
          and sdk.get(ANDROID + "targetSdkVersion") == "37", "Review supported Android versions")
    permissions = {tag.get(ANDROID + "name") for tag in root if tag.tag.startswith("uses-permission")}
    check(permissions == ALLOWED, f"Review changed permissions {permissions ^ ALLOWED}")
    declared = root.findall("permission")
    check(len(declared) == 1 and
          declared[0].get(ANDROID + "name") == PACKAGE + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" and
          declared[0].get(ANDROID + "protectionLevel") in {"signature", "0x00000002", "0x2", "2"},
          "Review the signature-only AndroidX receiver permission")
    for permission in root:
        if not permission.tag.startswith("uses-permission"):
            continue
        if permission.get(ANDROID + "name") == "android.permission.READ_EXTERNAL_STORAGE":
            check(permission.get(ANDROID + "maxSdkVersion") == "32", "Legacy read permission must end at Android 12L")
    application = root.find("application")
    check(application is not None, "Missing application")
    check(application.get(ANDROID + "testOnly") != "true", "Test-only APK cannot be installed from Files")
    check(not root.get("split") and not root.findall("uses-split"), "Expected a standalone APK")
    for flag in ("allowBackup", "usesCleartextTraffic"):
        check(application.get(ANDROID + flag) == "false", f"Check {flag}")
    check((application.get(ANDROID + "debuggable") == "true") == debug, "Wrong debuggable flag")
    if not debug:
        check(application.find("profileable") is None, "Profileable release")
    components = {(element.tag, element.get(ANDROID + "name")): element for element in application}
    activity = components.get(("activity", PACKAGE + ".MainActivity"))
    check(activity is not None and activity.get(ANDROID + "exported") == "true"
          and activity.get(ANDROID + "supportsPictureInPicture") == "true", "Check main activity and PiP")
    check(any(
        any(a.get(ANDROID + "name") == "android.intent.action.MAIN" for a in intent.findall("action")) and
        any(c.get(ANDROID + "name") == "android.intent.category.LAUNCHER" for c in intent.findall("category"))
        for intent in activity.findall("intent-filter")
    ), "No launcher intent on MainActivity")
    player = components.get(("service", PACKAGE + ".playback.PlaybackService"))
    if int(version[1]) >= 6:
        service = components.get(("service", "com.suna.resolver.ResolverService"))
        check(service is not None and service.get(ANDROID + "exported") == "false" and
              service.get(ANDROID + "process") in {":youtube_resolver", PACKAGE + ":youtube_resolver"} and
              not service.findall("intent-filter"), "Expected the private YouTube resolver process")
    check(player is not None and player.get(ANDROID + "exported") == "false",
          "Expected a private playback service")
    # apkanalyzer and bundletool print this flag with different hex padding.
    service_type = player.get(ANDROID + "foregroundServiceType")
    check(service_type in {"mediaPlayback", "0x2", "0x00000002", "2"}, "Wrong foreground service type")
    for style in ("Player", "Artwork", "Vinyl", "Lyrics", "QuickMix", "Amoled"):
        widget = components.get(("receiver", f"{PACKAGE}.launcher.{style}Widget"))
        check(widget is not None and widget.get(ANDROID + "exported") == "false",
              f"Expected a private {style} widget receiver")
        check(any(tag.get(ANDROID + "name") == "android.appwidget.provider" and
                  tag.get(ANDROID + "resource") for tag in widget.findall("meta-data")),
              f"Missing provider metadata for {style}")
        check(any(tag.get(ANDROID + "name") == "android.appwidget.action.APPWIDGET_UPDATE"
                  for tag in widget.findall("intent-filter/action")), f"Missing update action for {style}")
    exported = {
        ("activity", PACKAGE + ".MainActivity"): None,
        ("activity", "androidx.media3.session.BluetoothValidationActivity"): "android.permission.BLUETOOTH_PRIVILEGED",
        ("receiver", "androidx.profileinstaller.ProfileInstallReceiver"): "android.permission.DUMP",
    }
    for component in application:
        if component.get(ANDROID + "exported") == "true":
            key = (component.tag, component.get(ANDROID + "name"))
            check(key in exported and exported[key] == component.get(ANDROID + "permission"),
                  f"Unexpected exported component or permission for {key}")
    return version


def check_notices(archive, prefix):
    # The resource shrinker can rename res/raw/apache_license.txt to e.g. res/_R.txt.
    texts = {archive.read(name) for name in archive.namelist()
             if name.startswith(prefix + "res/") and name.endswith(".txt")}
    extra = ("resolver_licenses.txt",) if prefix + "assets/chaquopy/app.imy" in archive.namelist() else ()
    for notice in NOTICES + extra:
        check((APP / "src/main/res/raw" / notice).read_bytes() in texts,
              f"Missing or changed notice {notice} in {archive.filename}")


def signer_digest(apk):
    info = run("apksigner", "verify", "--verbose", "--print-certs", apk)
    digests = re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})$", info, re.M)
    check(len(digests) == 1, f"Expected exactly one signer for {apk}")
    check("Verified using v2 scheme (APK Signature Scheme v2): true" in info,
          f"Missing APK v2 signature for Android 8 in {apk}")
    return digests[0].lower()


def check_unsigned(apk):
    result = subprocess.run(["apksigner", "verify", apk], capture_output=True, text=True)
    check(result.returncode != 0 and "Missing META-INF/MANIFEST.MF" in result.stderr + result.stdout,
          f"Expected a Gradle unsigned release APK, review apksigner output for {apk}")


def minimum_alignment(abi, library):
    # These two 32-bit Chaquopy bridges are built for 4 KiB pages. Both 64-bit ABIs,
    # including the Python extensions inside the stdlib archives, must support 16 KiB.
    if abi in {"armeabi-v7a", "x86"} and library in {"libchaquopy_java.so", "chaquopy.so"}:
        return 4096
    return 16384


def verify_library(directory, abi, name, data):
    local = Path(directory) / "lib.so"
    local.write_bytes(data)
    segments = [line for line in run("readelf", "-lW", local).splitlines() if line.lstrip().startswith("LOAD ")]
    minimum = minimum_alignment(abi, Path(name).name)
    check(segments and all(int(line.split()[-1], 16) >= minimum for line in segments),
          f"ELF page alignment needs review for {abi}/{name}")


def verify_resolver(archive, prefix, directory):
    root = prefix + "assets/chaquopy/"
    with zipfile.ZipFile(io.BytesIO(archive.read(root + "app.imy"))) as code:
        path = APP.parent / "resolver/src/main/python/suna_resolver.py"
        check(code.read(path.name) == path.read_bytes(), "Resolver does not match the checkout")
        check(b"2026.12.12" in code.read("yt_dlp/version.py") and
              code.read("yt_dlp-2026.12.12.dist-info/licenses/LICENSE"), "Review the bundled yt-dlp release")
    for abi in ABIS:
        bootstrap = [name for name in archive.namelist()
                     if name.startswith(root + "bootstrap-native/" + abi + "/") and name.endswith(".so")]
        check(bootstrap, f"Missing runtime for {abi}")
        for name in bootstrap:
            verify_library(directory, abi, name, archive.read(name))
        with zipfile.ZipFile(io.BytesIO(archive.read(root + "stdlib-" + abi + ".imy"))) as runtime:
            extensions = [name for name in runtime.namelist() if name.endswith(".so")]
            check(extensions, f"Missing Python extensions for {abi}")
            for name in extensions:
                verify_library(directory, abi, name, runtime.read(name))


def verify_archive(path, bundle=False, debug=False, preview=False, resolver=True):
    prefix = "base/" if bundle else ""
    with zipfile.ZipFile(path) as archive, tempfile.TemporaryDirectory() as directory:
        check(archive.testzip() is None, f"Bad ZIP entry in {path}")
        files = archive.namelist()
        check(len(files) == len(set(files)), f"Duplicate ZIP entries in {path}")
        check_notices(archive, prefix)
        if not (debug or preview):
            check(not any(name.upper().startswith("META-INF/") and
                          name.upper().endswith((".RSA", ".DSA", ".EC", ".SF")) for name in files),
                  f"Unexpected JAR signature in {path}")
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
        check(not any(name.lower().endswith(media) for name in files), "Unexpected audio or video fixture")
        native = [name for name in files if name.startswith(prefix + "lib/") and name.endswith(".so")]
        libraries = {Path(name).name for name in native}
        check(libraries and set(native) == {prefix + f"lib/{abi}/{lib}" for abi in ABIS for lib in libraries},
              f"Check native libraries for the four supported ABIs in {path}")
        for name in native:
            verify_library(directory, Path(name).parent.name, name, archive.read(name))
        if resolver:
            verify_resolver(archive, prefix, directory)
    print(path.name, path.stat().st_size, "bytes", hashlib.sha256(path.read_bytes()).hexdigest())


def verify_apk(apk, *, debug=False, preview=False):
    check(not (debug and preview), "A preview cannot be debuggable")
    version = check_manifest(run("apkanalyzer", "manifest", "print", apk), debug)
    run("zipalign", "-c", "-P", 16, 4, apk)
    if debug or preview:
        signer = signer_digest(apk)
    else:
        check_unsigned(apk)
        signer = None
    verify_archive(apk, debug=debug, preview=preview)
    return version, signer


def compare_preview(debug, preview):
    (name, code), development_key = debug
    (preview_name, preview_code), preview_key = preview
    check(preview_key and preview_key == development_key, "Preview requires the development certificate")
    check(preview_code == code and re.fullmatch(re.escape(name) + r"-preview\.[1-9]\d*", preview_name),
          "Preview name or version code does not match this build")
    print(f"Verified preview {preview_name} ({code}), development certificate SHA-256 {preview_key}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bundletool", required=True, type=Path, help="Path to the bundletool all-in-one JAR")
    parser.add_argument("--skip-preview", action="store_true",
                        help="Verify only debug and unsigned release artifacts for the GitHub release workflow")
    args = parser.parse_args()
    jar = args.bundletool
    debug = verify_apk(OUTPUT / "apk/debug/app-debug.apk", debug=True)
    if not args.skip_preview:
        preview = verify_apk(OUTPUT / "apk/preview/app-preview.apk", preview=True)
        compare_preview(debug, preview)
    release, _ = verify_apk(OUTPUT / "apk/release/app-release-unsigned.apk")
    versions = {debug[0], release}

    bundle = OUTPUT / "bundle/release/app-release.aab"
    command = ("java", "-Xmx256m", "-jar", jar)
    run(*command, "validate", f"--bundle={bundle}")
    versions.add(check_manifest(run(*command, "dump", "manifest", f"--bundle={bundle}"), False))
    check(len(versions) == 1, f"Version mismatch between artifacts {versions}")
    verify_archive(bundle, bundle=True)


if __name__ == "__main__":
    main()
