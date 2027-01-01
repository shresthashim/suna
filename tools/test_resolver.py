"""Exercise the packaged Python boundary without installing yt-dlp or opening a socket."""
import importlib.util
import json
from pathlib import Path
import sys
import types
import unittest
from unittest.mock import Mock, patch

SOURCE = Path(__file__).resolve().parents[1] / "resolver/src/main/python/suna_resolver.py"
KEY = "onlineSong1"
FORMAT = dict(vcodec="none", acodec="mp4a.40.2", protocol="https", ext="m4a", abr=129.5,
              url="https://example.googlevideo.com/videoplayback?item=song", filesize=456789)
RECORDING = dict(id=KEY, title="Amber light", duration=182, artist="Mira", availability="public", formats=[FORMAT])


class ResolverBoundary(unittest.TestCase):
    def setUp(self):
        client = types.ModuleType("yt_dlp")
        version = types.ModuleType("yt_dlp.version")
        version.__version__ = "fixture"
        self.extract = Mock(return_value=RECORDING)
        self.options = []

        class Local:
            def __init__(inner, options):
                self.options.append(options)
                inner.extract_info = self.extract

            def __enter__(inner):
                return inner

            def __exit__(inner, *_):
                return False

        client.YoutubeDL = Local
        spec = importlib.util.spec_from_file_location("suna_resolver", SOURCE)
        self.resolver = importlib.util.module_from_spec(spec)
        with patch.dict(sys.modules, {"yt_dlp": client, "yt_dlp.version": version}):
            spec.loader.exec_module(self.resolver)

    def test_no_arbitrary_url_path_command_or_oversized_search(self):
        self.assertEqual(self.resolver.resolve("version", ""), "fixture")
        for action, arg in (("audio", "file:///etc/hosts"), ("audio", "https://example.org"),
                            ("search", "a\nb"), ("search", "x" * 121), ("save", KEY)):
            self.assertEqual(self.resolver.resolve(action, arg), "")
        self.assertEqual(self.options, [])

    def test_metadata_only_with_no_local_side_effects(self):
        data = json.loads(self.resolver.resolve("audio", KEY))
        self.extract.assert_called_once_with("https://www.youtube.com/watch?v=" + KEY, download=False)
        opts = self.options[0]
        self.assertFalse(opts["cachedir"])
        self.assertTrue(opts["skip_download"])
        self.assertFalse(opts["remote_components"])
        self.assertFalse(opts["js_runtimes"])
        self.assertEqual(data["formats"][0]["bitrate"], 129500)
        self.assertEqual(data["formats"][0]["bytes"], 456789)
        self.assertNotIn("http_headers", data["formats"][0])

    def test_skip_video_unrelated_results_and_unavailable_tracks(self):
        for changes in (dict(id="otherSong01"), dict(availability="private"), dict(is_live=True),
                        dict(availability="needs_auth"), dict(age_limit=18), dict(duration=0),
                        dict(formats=[dict(FORMAT, vcodec="avc")]), dict(formats=[dict(FORMAT, has_drm=True)])):
            self.extract.return_value = dict(RECORDING, **changes)
            self.assertEqual(self.resolver.resolve("audio", KEY), "")

    def test_keep_original_opus_and_aac_above_alternate_editions(self):
        opus = dict(FORMAT, ext="webm", acodec="opus", abr=132.4, language_preference=10)
        self.extract.return_value = dict(RECORDING, formats=[
            dict(opus, format_note="DRC", abr=190), dict(opus, format_note="dubbed", abr=191),
            dict(opus, audio_channels=6, abr=320), dict(opus, language_preference=5, abr=200),
            dict(opus, language_preference=-10), dict(FORMAT, language_preference=10), opus,
        ])
        data = json.loads(self.resolver.resolve("audio", KEY))
        self.assertEqual([(f["kind"], f["bitrate"]) for f in data["formats"]],
                         [("opus", 132400), ("m4a", 129500)])

    def test_search_returns_bounded_public_labels_without_urls(self):
        self.extract.return_value = dict(entries=[None, dict(RECORDING, is_live=True)] + [RECORDING] * 24)
        rows = json.loads(self.resolver.resolve("search", "Amber light"))
        self.extract.assert_called_once_with("ytsearch12:Amber light", download=False)
        self.assertEqual(len(rows), 10)
        self.assertEqual(set(rows[0]), {"id", "title", "seconds", "artist"})

    def test_errors_are_redacted(self):
        self.extract.side_effect = ValueError("private service response")
        self.assertEqual(self.resolver.resolve("audio", KEY), "")
