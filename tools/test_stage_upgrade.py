"""Exercise draft staging without credentials or network requests."""
from datetime import datetime, timezone
import json
import unittest
from unittest.mock import patch

from stage_upgrade import check_link, stage


class DraftUpgradeTest(unittest.TestCase):
    link = ("https://release-assets.githubusercontent.com/github-production-release-asset/21/fixture"
            "?se=2027-01-01T12%3A30%3A00Z")
    now = datetime(2027, 1, 1, 12, tzinfo=timezone.utc)

    def test_requires_current_link_for_the_same_repository(self):
        self.assertEqual(30, check_link(self.link, "21", self.now).minute)
        for link in (self.link.replace("/21/", "/210/"), self.link.replace("https:", "http:"),
                     self.link.replace(".com/", ".com.example/"), self.link.split("?")[0],
                     self.link + "&se=later", self.link + "\n", self.link.replace("T12", "T10"),
                     self.link.replace("T12", "T16")):
            with self.subTest(link=link), self.assertRaises(ValueError):
                check_link(link, "21", self.now)

    @patch("stage_upgrade.HTTPSConnection")
    @patch("stage_upgrade.gh")
    def test_does_not_replace_an_existing_secret_or_stage_a_different_file(self, gh, connection):
        gh.return_value = "SUNA_UPGRADE_7"
        with self.assertRaisesRegex(ValueError, "overwrite"):
            stage("7", "a" * 64)
        for name, digest in (("other.apk", "a"), ("suna.apk", "b")):
            gh.side_effect = ["", "21", json.dumps({"name": name, "digest": "sha256:" + digest * 64})]
            with self.assertRaisesRegex(ValueError, "digest"):
                stage("7", "a" * 64)
        connection.assert_not_called()

    @patch("stage_upgrade.datetime")
    @patch("stage_upgrade.HTTPSConnection")
    @patch("stage_upgrade.gh")
    @patch("builtins.print")
    def test_redirect_uses_standard_input_and_never_enters_logs(self, log, gh, connection, clock):
        clock.now.return_value = self.now
        clock.fromisoformat.side_effect = datetime.fromisoformat
        gh.side_effect = ["", "21", json.dumps({"name": "suna.apk", "digest": "sha256:" + "a" * 64}),
                          "test-token", ""]
        response = connection.return_value.getresponse.return_value
        response.status = 302
        response.getheader.return_value = self.link
        stage("7", "a" * 64)
        self.assertEqual(("secret", "set", "SUNA_UPGRADE_7"), gh.call_args.args[:3])
        self.assertEqual({"data": self.link}, gh.call_args.kwargs)
        self.assertNotIn("test-token", str(gh.call_args_list))
        self.assertNotIn(self.link, str(log.call_args_list))
        self.assertNotIn("test-token", str(log.call_args_list))
