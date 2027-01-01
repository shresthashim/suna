"""Permission, licensing and preview distribution checks without an Android SDK."""
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import verify_artifacts as audit


def manifest():
    permissions = []
    for name in sorted(audit.ALLOWED):
        limit = ' android:maxSdkVersion="32"' if name.endswith('READ_EXTERNAL_STORAGE') else ''
        permissions.append(f'<uses-permission android:name="{name}"{limit}/>')
    widgets = "".join(
        f'<receiver android:name="com.suna.player.launcher.{name}Widget" android:exported="false">'
        '<meta-data android:name="android.appwidget.provider" android:resource="@xml/widget"/>'
        '<intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE"/></intent-filter>'
        '</receiver>'
        for name in ("Player", "Artwork", "Vinyl", "Lyrics", "QuickMix", "Amoled")
    )
    return f"""<manifest xmlns:android="http://schemas.android.com/apk/res/android"
        package="com.suna.player" android:versionCode="2" android:versionName="0.1.0-preview.1">
      <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="37"/>
      <permission android:name="com.suna.player.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
          android:protectionLevel="signature"/>
      {''.join(permissions)}
      <application android:allowBackup="false" android:usesCleartextTraffic="false">
        <activity android:name="com.suna.player.MainActivity" android:exported="true"
            android:supportsPictureInPicture="true">
          <intent-filter>
            <action android:name="android.intent.action.MAIN"/>
            <category android:name="android.intent.category.LAUNCHER"/>
          </intent-filter>
        </activity>
        <service android:name="com.suna.player.playback.PlaybackService" android:exported="false"
            android:foregroundServiceType="mediaPlayback"/>
        {widgets}
      </application>
    </manifest>"""


class PackageChecks(unittest.TestCase):
    def test_only_legacy_runtime_bridges_may_use_four_kibibyte_pages(self):
        for abi in audit.ABIS:
            self.assertEqual(16384, audit.minimum_alignment(abi, "libother.so"))
            for name in ("libchaquopy_java.so", "chaquopy.so"):
                expected = 4096 if abi in ("armeabi-v7a", "x86") else 16384
                self.assertEqual(expected, audit.minimum_alignment(abi, name))

    def test_resolver_must_be_private_and_separate_from_playback(self):
        current = manifest().replace('versionCode="2"', 'versionCode="6"')
        service = ('<service android:name="com.suna.resolver.ResolverService" '
                   'android:exported="false" android:process=":youtube_resolver"/>')
        with self.assertRaises(SystemExit):
            audit.check_manifest(current, debug=False)
        complete = current.replace("</application>", service + "</application>")
        audit.check_manifest(complete, debug=False)
        for unsafe in (service.replace(":youtube_resolver", "com.suna.player"),
                       service.replace("false", "true"), service.replace("/>", "><intent-filter/></service>")):
            with self.assertRaises(SystemExit):
                audit.check_manifest(complete.replace(service, unsafe), debug=False)

    def test_supports_binary_and_symbolic_manifest_rendering(self):
        for flag in ("mediaPlayback", "0x00000002", "0x2", "2"):
            with self.subTest(flag=flag):
                version = audit.check_manifest(manifest().replace("mediaPlayback", flag), debug=False)
                self.assertEqual(version, ("0.1.0-preview.1", "2"))

    def test_signature_permission_must_survive_updates(self):
        for value in ("signature", "0x2", "0x00000002", "2"):
            audit.check_manifest(manifest().replace('"signature"', f'"{value}"'), debug=False)
        for value in ("normal", "dangerous", "0x1", ""):
            with self.subTest(level=value), self.assertRaises(SystemExit):
                audit.check_manifest(manifest().replace('"signature"', f'"{value}"'), debug=False)

    def test_rejects_accidental_access_and_qa_builds(self):
        for old, new in [
            ('<uses-permission android:name="android.permission.INTERNET"/>', ''),
            ('<uses-sdk', '<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE"/><uses-sdk'),
            ('<uses-sdk', '<uses-permission-sdk-23 android:name="android.permission.RECORD_AUDIO"/><uses-sdk'),
            ('android:maxSdkVersion="32"', ''),
            ('<application ', '<application android:debuggable="true" '),
            ('<application ', '<application android:testOnly="true" '),
            ('<uses-sdk', '<uses-split android:name="another.apk"/><uses-sdk'),
            ('android.intent.category.LAUNCHER', 'android.intent.category.DEFAULT'),
            ('android:allowBackup="false"', 'android:allowBackup="true"'),
            ('</application>', '<profileable android:shell="true"/></application>'),
            ('android:exported="false"', 'android:exported="true"'),
            ('android:supportsPictureInPicture="true"', ''),
            ('mediaPlayback', 'location'),
            ('QuickMixWidget', 'OtherWidget'),
            ('android.appwidget.provider', 'unknown'),
            ('android.appwidget.action.APPWIDGET_UPDATE', 'unknown'),
            ('com.suna.player"', 'com.suna.player.benchmark"'),
            ('</application>', '<service android:exported="true" android:name="test"/></application>'),
        ]:
            with self.subTest(change=(old, new)), self.assertRaises(SystemExit):
                audit.check_manifest(manifest().replace(old, new, 1), debug=False)

    def test_preview_must_match_development_key_and_build(self):
        debug = (("0.1.0", "2"), "a" * 64)
        with patch("builtins.print"):
            audit.compare_preview(debug, (("0.1.0-preview.1", "2"), "a" * 64))
        for name, code, key in [
            ("0.1.0", "2", "a"), ("0.1.0-preview.1", "3", "a"),
            ("0.1.0-preview.1", "2", "b"), ("0.1.0-preview.01", "2", "a"),
            ("0x1x0-preview.1", "2", "a"), ("0.1.0-preview.1", "2", ""),
        ]:
            with self.subTest(name=name, code=code, key=key), self.assertRaises(SystemExit):
                audit.compare_preview(debug, ((name, code), key * 64))

    def test_signature_requires_one_verified_v2_signer(self):
        verified = "Verified using v2 scheme (APK Signature Scheme v2): true\n"
        cert = "Signer #1 certificate SHA-256 digest: " + "a" * 64 + "\n"
        with patch.object(audit, "run", return_value=verified + cert):
            self.assertEqual("a" * 64, audit.signer_digest("test.apk"))
        for result in (cert, verified, verified + cert * 2, verified.replace("true", "false") + cert):
            with patch.object(audit, "run", return_value=result), self.assertRaises(SystemExit):
                audit.signer_digest("test.apk")

    def test_renamed_notices_must_retain_their_contents(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "test.zip"
            for corrupt in (None, *audit.NOTICES):
                with zipfile.ZipFile(path, "w") as archive:
                    for index, name in enumerate(audit.NOTICES):
                        data = (audit.APP / "src/main/res/raw" / name).read_bytes()
                        archive.writestr(f"base/res/{index}.txt", data if name != corrupt else data[:-1])
                with zipfile.ZipFile(path) as archive:
                    if corrupt is None:
                        audit.check_notices(archive, "base/")
                    else:
                        with self.assertRaisesRegex(SystemExit, "Missing or changed notice"):
                            audit.check_notices(archive, "base/")


if __name__ == "__main__":
    unittest.main()
