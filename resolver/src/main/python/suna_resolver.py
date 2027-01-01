"""Small, fixed IPC surface for the optional YouTube resolver. No file downloads here."""

import json
import re

from yt_dlp import YoutubeDL
from yt_dlp.version import __version__


VIDEO = re.compile(r"[A-Za-z0-9_-]{11}")


class Quiet:
    # The default logger can include search terms and temporary URLs.
    def debug(self, *args, **kwargs):
        pass

    info = warning = error = debug


def _labels(info):
    key = info.get("id") or ""
    seconds = info.get("duration") or 0
    title = (info.get("title") or "").strip()[:200]
    if not (VIDEO.fullmatch(key) and title and 1 <= seconds <= 604800):
        return None
    if info.get("is_live") or info.get("live_status") in ("is_live", "is_upcoming", "post_live"):
        return None
    if info.get("availability") not in (None, "public") or info.get("age_limit", 0):
        return None
    artist = info.get("artist") or info.get("channel") or info.get("uploader") or ""
    return dict(id=key, title=title, artist=artist.strip()[:200], seconds=int(seconds))


def _recording(info, key):
    labels = _labels(info)
    if not labels or labels["id"] != key or info.get("availability") != "public":
        return None
    choices = []
    for fmt in info.get("formats") or []:
        if fmt.get("has_drm") or fmt.get("vcodec") != "none":
            continue
        url = fmt.get("url") or ""
        if not url.startswith("https://") or len(url) > 8192:
            continue
        protocol = fmt.get("protocol")
        if protocol == "https" and fmt.get("ext") == "m4a" and (fmt.get("acodec") or "").startswith("mp4a"):
            choices.append(dict(url=url, kind="m4a", bytes=fmt.get("filesize") or -1,
                                bitrate=round((fmt.get("abr") or fmt.get("tbr") or 0) * 1000)))
        elif protocol in ("m3u8", "m3u8_native"):
            full = (fmt.get("format_id") or "").split("-")[0] == "234"
            choices.append(dict(url=url, kind="hls", full=full, bitrate=round((fmt.get("abr") or 0) * 1000)))
        if len(choices) == 12:
            break
    return dict(labels, formats=choices) if choices else None


def resolve(operation, value):
    """Only an 11-character recording ID or an explicit, short online search can cross IPC."""
    if operation == "version":
        return __version__
    if operation == "audio" and VIDEO.fullmatch(value):
        url = "https://www.youtube.com/watch?v=" + value
    elif operation == "search" and 1 <= len(value) <= 120 and value.strip() and value.isprintable():
        url = "ytsearch12:" + value
    else:
        return ""
    options = {
        "quiet": True, "no_warnings": True, "logger": Quiet(), "noprogress": True,
        "cachedir": False, "socket_timeout": 7, "extractor_retries": 0, "retries": 0,
        "skip_download": True, "noplaylist": True, "playlistend": 12,
        "extract_flat": "in_playlist", "check_formats": False,
        "js_runtimes": {}, "remote_components": set(), "plugin_dirs": [],
    }
    try:
        with YoutubeDL(options) as client:
            info = client.extract_info(url, download=False)
        if operation == "audio":
            result = _recording(info, value)
        else:
            result = [row for entry in info["entries"][:12] if entry and (row := _labels(entry))]
        return json.dumps(result, ensure_ascii=False, separators=(",", ":")) if result else ""
    except Exception:
        # No exception text, request URL, provider response or headers go into logcat.
        return ""
