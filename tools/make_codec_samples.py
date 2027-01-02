"""Re-create the small, synthetic decoder samples used only by Android instrumentation."""
from pathlib import Path
import subprocess

OUT = Path(__file__).resolve().parents[1] / "app/src/androidTest/assets/codecs"
SOUND = "sine=frequency=329.63:sample_rate=44100:duration=2.4,volume=0.2"
PICTURE = "color=c=0x92273b:s=192x108:d=2.4:r=25,drawbox=x=28:y=23:w=100:h=62:c=0xff7845:t=fill"


def encode(name, audio, video=None, *extra):
    inputs = ["-f", "lavfi", "-i", SOUND]
    if video:
        inputs += ["-f", "lavfi", "-i", PICTURE, "-map", "1:v", "-map", "0:a",
                   "-c:v", video, "-pix_fmt", "yuv420p", "-threads:v", "1"]
    cmd = ["ffmpeg", "-nostdin", "-hide_banner", "-loglevel", "error", "-y",
           *inputs, "-c:a", audio, "-threads:a", "1", *extra, str(OUT / name)]
    subprocess.run(cmd, check=True)


def make_transfer_sample():
    # Reuse the exact encoded packets for a round trip through the download writer.
    transfer = OUT.parent / "transfer"
    transfer.mkdir(exist_ok=True)
    subprocess.run(["ffmpeg", "-nostdin", "-v", "error", "-y", "-i", str(OUT / "opus.opus"),
                    "-map", "0:a", "-c:a", "copy", "-fflags", "+bitexact",
                    str(transfer / "opus.webm")], check=True)


def make_player_sample():
    # Synthetic amplitude test with the project's existing cover copied byte for byte.
    cover = Path(__file__).resolve().parents[1] / "site/assets/amber.jpg"
    pulse = "aevalsrc=0.5*sin(2*PI*320*t)*(0.54+0.46*sin(2*PI*0.72*t)):s=22050:d=22"
    subprocess.run(["ffmpeg", "-nostdin", "-v", "error", "-y", "-f", "lavfi", "-i", pulse,
                    "-i", str(cover), "-map", "0:a", "-map", "1:v", "-c:a", "aac", "-b:a", "32k",
                    "-c:v", "copy", "-disposition:v", "attached_pic", "-fflags", "+bitexact",
                    str(OUT.parent / "player.m4a")], check=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    tags = ["-metadata", "title=Switchback", "-metadata", "REPLAYGAIN_ALBUM_GAIN=-4.0 dB",
            "-metadata", "REPLAYGAIN_TRACK_GAIN=-3.5 dB", "-metadata", "LYRICS=Across the hills"]
    encode("mpeg.mp3", "libmp3lame", None, "-b:a", "80k", "-id3v2_version", "3", "-metadata", "genre=Jazz", *tags)
    encode("lossless.flac", "flac", None, "-sample_fmt", "s16", *tags)
    encode("high-resolution.flac", "flac", None, "-sample_fmt", "s32", "-ar", "96000")
    encode("linear.wav", "pcm_s16le", None, "-ar", "22050")
    encode("adts.aac", "aac")
    encode("aac.m4a", "aac")
    encode("vorbis.ogg", "libvorbis")
    encode("opus.opus", "libopus", None, "-ac", "2", "-b:a", "128k", "-vbr", "off")
    make_transfer_sample()
    make_player_sample()
    encode("apple.m4a", "alac")
    encode("windows.wma", "wmav2", None, "-b:a", "64k")
    for name in ("avc.mp4", "matroska.mkv", "quicktime.mov"):
        encode(name, "aac", "libx264", "-preset", "veryfast", "-g", "25")
    encode("webm.webm", "libopus", "libvpx-vp9")
    encode("divx.avi", "libmp3lame", "mpeg4")
    encode("program.mpg", "mp2", "mpeg2video", "-b:a", "96k")
    print("Wrote", len(list(OUT.iterdir())), "samples to", OUT)


if __name__ == "__main__":
    main()
