"""Create original QA recordings and covers outside the app. Requires numpy and ffmpeg."""
import argparse
import math
from pathlib import Path
import subprocess
import tempfile
import numpy as np

parser = argparse.ArgumentParser()
parser.add_argument('out', type=Path)
out = parser.parse_args().out
out.mkdir(parents=True, exist_ok=True)


def ff(*params, data=None):
    subprocess.run(['ffmpeg', '-nostdin', '-hide_banner', '-loglevel', 'error', '-y',
                    *map(str, params)], check=True, input=data)


def artwork(i, dest):
    palette = [
        ('131A22', 'E04B27', 'FFC083'), ('1C2445', '56659D', 'F9B6A9'),
        ('012C30', '28675D', 'F7E8AC'), ('260F17', 'A62747', 'F59F71'),
        ('162232', '6DA3B3', 'FDE2CF'), ('38143E', '93588A', 'F6BE92'),
        ('101A22', '37467B', 'D2D9E4'), ('212515', '9BA35B', 'FEBC63')]
    colors = np.array([list(bytes.fromhex(c)) for c in palette[i]])
    y, x = np.mgrid[-1:1:640j, -1:1:640j]
    radius = np.hypot(x - .32 * math.sin(i), y + .28)
    mask = radius < .42
    if i % 3 == 0:
        field = .7 - y * .26 + mask * .6
        for k in range(7):
            layer = -.32 + k * .17 + .16 * np.sin(3 * x + k * 1.7) + .022 * np.sin(x * 18 + k)
            field = np.where(y > layer, .53 - k * .077, field)
    elif i % 3 == 1:
        line = .5 + .45 * np.cos(11 * (radius - .14 * np.cos(5 * y + i)))
        field = line * (.65 + .35 * np.cos(6 * x + i)) + .1 - y * .12
    else:
        field = .5 + .22 * (x - y) + .28 * np.sin(3 * x - 4 * y + i)
        field = np.where(((x + .17 * np.cos(y * 3 + i)) * 16 % 1) > .5, field, 1 - field)
        field = np.where(mask, .85 - .25 * y, field)
    rng = np.random.default_rng(700 + i)
    pixels = np.stack([np.interp(field, [0, .6, 1], col) for col in colors.T], axis=2)
    pixels += rng.normal(0, 6, size=(640, 640, 1))
    ff('-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', '640x640', '-i', '-', '-frames:v', 1,
       '-q:v', 2, dest, data=pixels.clip(0, 255).astype(np.uint8).tobytes())


def audio(i, dest):
    t = np.arange(44100 * 8) / 44100
    song = np.zeros((len(t), 2))
    for j, note in enumerate([0, 7, 12, 16, 14, 7, 9, 4, 5, 12, 16, 19, 17, 14, 12, 7]):
        u = (t - j * .5) % 8
        wave = math.tau * 146.83 * 2 ** ((note + i % 7) / 12) * u
        env = .12 * (1 - np.exp(-120 * u)) * np.exp(-2.9 * u)
        signal = env * (np.sin(wave) + .3 * np.sin(2.01 * wave) + .08 * np.sin(4 * wave))
        song[:, 0] += signal * (.68 if j % 2 else 1)
        song[:, 1] += signal * (1 if j % 2 else .68)
    ff('-f', 'f32le', '-ar', 44100, '-ac', 2, '-i', '-', dest, data=song.astype('<f4').tobytes())


songs = [
    ('Amber Light', 'Mira', 'Horizon', 'Ambient'), ('After Rain', 'Juniper', 'Still Water', 'Jazz'),
    ('Northbound', 'Asha', 'Parallel Lines', 'Electronic'), ('Sajha', 'Mira', 'Sajha', 'Folk'),
    ('Quiet Hours', 'Tara', 'Quiet Hours', 'Ambient'), ('Kathmandu at Dawn', 'Juniper', 'Moonrise', 'Jazz'),
    ('Cloud Atlas', 'Anil', 'Skyline', 'Indie'), ('साँझ', 'आरव', 'पहाड', 'Folk'),
]
with tempfile.TemporaryDirectory() as tmp:
    folder = Path(tmp)
    for i, (title, artist, album, genre) in enumerate(songs):
        cover, music = folder / 'art.jpg', folder / 'sound.wav'
        artwork(i, cover)
        audio(i, music)
        tags = ['-metadata', 'title=' + title, '-metadata', 'artist=' + artist,
                '-metadata', 'album=' + album, '-metadata', 'genre=' + genre, '-metadata', 'track=1']
        ff('-stream_loop', -1, '-i', music, '-i', cover, '-t', 130 + i * 9, '-map', '0:a',
           '-map', '1:v', '-c:a', 'libmp3lame', '-b:a', '96k', '-c:v', 'copy',
           '-disposition:v', 'attached_pic', '-id3v2_version', '3', *tags, out / (title + '.mp3'))
        if i in (3, 6):
            subs = folder / 'captions.srt'
            subs.write_text('1\n00:00:00,100 --> 00:00:07,500\n' + title + '\n')
            suffix = ' (Live Session)' if i == 3 else ' (Short Film)'
            ff('-loop', 1, '-framerate', 12, '-i', cover, '-stream_loop', -1, '-i', music, '-i', subs,
               '-map', '0:v', '-map', '1:a', '-map', '2:s', '-t', 38, '-vf',
               'scale=960:960,crop=960:540:0:210+180*sin(t/8),format=yuv420p',
               '-c:v', 'libx264', '-preset', 'veryfast', '-crf', 23, '-threads', 2,
               '-c:a', 'aac', '-c:s', 'mov_text', '-metadata:s:s:0', 'language=eng',
               *tags, '-metadata', 'title=' + title + suffix, out / (title + suffix + '.mp4'))
    ff('-i', music, '-c:a', 'flac', '-metadata', 'title=Unframed', out / 'Unframed.flac')
    (out / 'Amber Light.lrc').write_text('[00:00.50]Amber light\n[00:04.00]Across the hills\n[00:08.00]Morning arrives\n')
    (out / 'Trail.m3u8').write_text('#EXTM3U\nAmber Light.mp3\nSajha (Live Session).mp4\nAfter Rain.mp3\n')
