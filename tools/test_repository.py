"""Offline checks for paths published on GitHub and the Android download page."""
from functools import cache
from pathlib import Path
import re
import subprocess
import unittest
from urllib.parse import unquote, urlsplit
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
LATEST = "https://github.com/shresthashim/suna/releases/latest"
APK = LATEST + "/download/suna.apk"


def project_files():
    if (ROOT / ".git").exists():
        # A local-only screenshot can hide a broken link in a developer's checkout.
        tracked = subprocess.check_output(["git", "ls-files", "-z"], cwd=ROOT)
        return {ROOT / name for name in tracked.decode().split("\0") if name}
    # Source archives contain the tracked tree without Git metadata.
    return {p for p in ROOT.rglob("*") if p.is_file() and not
            {"build", "node_modules", ".venv", ".gradle"}.intersection(p.relative_to(ROOT).parts)}


@cache
def prose(path):
    return re.sub(r"(?ms)^```.*?^```[ \t]*$", "", path.read_text(encoding="utf-8"))


@cache
def headings(path):
    # The project uses ATX headings. GitHub removes punctuation but keeps adjacent spaces.
    titles = re.findall(r"(?m)^#{1,6} (.+)$", prose(path))
    return {re.sub(r"[^\w -]", "", title.lower().strip()).replace(" ", "-") for title in titles}


class RepositoryTest(unittest.TestCase):
    def test_local_markdown_links_and_images(self):
        files = project_files()
        targets = files | {parent for path in files for parent in path.parents if parent.is_relative_to(ROOT)}
        for source in sorted(path for path in files if path.suffix == ".md"):
            for link in re.findall(r'(?:\]\(|\b(?:href|src)=")([^\s)"]+)', prose(source)):
                url = urlsplit(link)
                if url.scheme or url.netloc:
                    continue
                with self.subTest(source=str(source.relative_to(ROOT)), link=link):
                    target = (source.parent / unquote(url.path)).resolve() if url.path else source
                    self.assertIn(target, targets, "Link points outside the published file tree")
                    if url.fragment and target.suffix == ".md":
                        self.assertIn(unquote(url.fragment), headings(target), "Missing Markdown heading")

    def test_download_page_agrees_with_readme(self):
        readme = prose(ROOT / "README.md")
        page = (ROOT / "site/index.html").read_text(encoding="utf-8")
        # A development build can be newer than the public release.
        version = re.search(r"\[[^\]]*?\b(\d+\.\d+\.\d+)\b[^\]]*\]\(" + re.escape(LATEST) + r"\)", readme)
        self.assertIsNotNone(version, "Expected a stable release link in README.md")
        self.assertIn(f'href="{LATEST}">v{version[1]}</a>', page)
        size = re.search(r"Download APK · (\d+(?:\.\d+)? MB)", readme)
        self.assertIsNotNone(size, "Expected the APK download size in README.md")
        self.assertIn(size[1], page)
        template = (ROOT / ".github/ISSUE_TEMPLATE/bug-report.yml").read_text(encoding="utf-8")
        self.assertIn(f"placeholder: {version[1]}\n", template)
        self.assertEqual((ROOT / "docs/releases/latest.png").read_bytes(),
                         (ROOT / "site/assets/release-qr.png").read_bytes())
        self.assertEqual((ROOT / "docs/screenshots/library.webp").read_bytes(),
                         (ROOT / "site/assets/library.webp").read_bytes())
        for name in ("youtube-offer", "online-search", "discover", "languages", "autoplay",
                     "fast-offer", "download-progress", "online-nav", "made-for-you", "downloads",
                     "waveform", "lyrics"):
            with self.subTest(capture=name):
                self.assertIn(f'src="assets/{name}.png"', page)
                self.assertEqual((ROOT / f"docs/screenshots/{name}.png").read_bytes(),
                                 (ROOT / f"site/assets/{name}.png").read_bytes())

    def test_landing_page_icon_links(self):
        # A missing SVG fragment returns HTTP 200 and leaves a blank control.
        page = (ROOT / "site/index.html").read_text(encoding="utf-8")
        controls = ElementTree.parse(ROOT / "site/assets/controls.svg")
        ids = {element.get("id") for element in controls.iter() if element.get("id")}
        icons = re.findall(r'<use href="assets/controls\.svg#([^"]+)"', page)
        self.assertIn("download", icons)
        self.assertEqual(set(icons) - ids, set(), "Unresolved control icons")

    def test_current_installation_links_use_the_stable_apk(self):
        # The test report separately links each historical APK to the measurements for that version.
        for path in ("README.md", "site/index.html", "docs/README.md", "docs/RELEASE.md",
                     "docs/PROGRESS.md", "docs/TASKS.md", "docs/WEBSITE.md"):
            with self.subTest(path=path):
                downloads = re.findall(r'https://github\.com/[^"\s)]+\.apk\b', prose(ROOT / path))
                self.assertEqual(set(downloads), {APK})


if __name__ == "__main__":
    unittest.main()
