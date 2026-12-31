import unittest

import verify_github as audit


class GitHubReleaseTest(unittest.TestCase):
    def test_stable_version_requires_a_match_and_newer_code(self):
        audit.check_version("1.0.0", "4", "1.0.0", 4)
        for name, code in (("1.0.0-preview.1", 4), ("1.0.0", 3), ("1.0", 4)):
            with self.subTest(name=name, code=code), self.assertRaises(SystemExit):
                audit.check_version(name, str(code), name, code)
        with self.assertRaises(SystemExit):
            audit.check_version("1.0.0", "4", "1.0.1", 5)

    def test_certificate_and_scheme_change_at_api_28(self):
        def message(scheme, digest):
            return (f"Verified using v{scheme} scheme (APK Signature Scheme v{scheme}): true\n"
                    f"Signer #1 certificate SHA-256 digest: {digest}\n")
        old = message(2, audit.LEGACY)
        new = message(3, audit.RELEASE)
        audit.check_signer(old, 26)
        audit.check_signer(old, 27)
        audit.check_signer(new, 28)
        audit.check_signer(new, 37)
        for info, api in [(old, 28), (new, 27), (message(3, audit.LEGACY), 29), (old + new, 31),
                          (message(2, audit.RELEASE), 35)]:
            with self.subTest(api=api), self.assertRaises(SystemExit):
                audit.check_signer(info, api)

    def test_lineage_keeps_installed_data_and_the_apps_receiver_permission(self):
        info = (f"Signer #1 in lineage certificate SHA-256 digest: {audit.LEGACY}\n"
                "Has installed data capability: true\nHas shared UID capability    : false\n"
                "Has permission capability    : true\nHas rollback capability      : false\n"
                "Has auth capability          : false\n"
                f"Signer #2 in lineage certificate SHA-256 digest: {audit.RELEASE}\n")
        audit.check_lineage(info)
        for bad in [info.replace("permission capability    : true", "permission capability    : false"),
                    info.replace("data capability: true", "data capability: false"), info.replace("false", "true"),
                    info.replace(audit.LEGACY, audit.RELEASE), info.replace("auth", "unknown")]:
            with self.assertRaises(SystemExit):
                audit.check_lineage(bad)

    def test_full_embedded_revision_is_unique(self):
        revision = "0123456789" * 4
        data = f'repositories {{\n  revision: "{revision}"\n}}\n'
        audit.check_revision(data, revision)
        for source, commit in ((data, revision[:7]), (data, "a" * 40), (data + data, revision), ("", revision)):
            with self.assertRaises(SystemExit):
                audit.check_revision(source, commit)
