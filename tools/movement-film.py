#!/usr/bin/env python3
"""Compare real lossless X11 recordings; align clients by events, not startup time."""
import argparse
import bisect
import csv
import subprocess
from pathlib import Path

STATES = ('standing', 'walking', 'sprinting', 'sneaking', 'sprint-toggled', 'sneak-toggled')
FFMPEG = ['ffmpeg', '-nostdin', '-hide_banner', '-loglevel', 'error', '-y']


def capture(folder):
    with (folder / 'events.tsv').open() as stream:
        events = [row for row in csv.DictReader(stream, delimiter='\t') if row['event'] in STATES]
    if tuple(e['event'] for e in events) != STATES:
        raise ValueError(f'{folder}: incomplete or out-of-order movement events')
    moments = [int(row['epoch_ms']) for row in events]
    if any(b - a < 200 for a, b in zip(moments, moments[1:])):
        raise ValueError(f'{folder}: movement was not held long enough')
    movie = folder / 'movement.mkv'
    # The recorder uses -copyts, a millisecond Matroska timebase and no B-frames.
    raw = subprocess.check_output(['ffprobe', '-v', 'error', '-select_streams', 'v:0',
        '-show_entries', 'packet=pts_time', '-of', 'csv=p=0', movie], text=True)
    pts = [round(float(s) * 1000) for s in raw.splitlines()]
    if not pts or not (pts[0] <= moments[0] - 350 < moments[-1] <= pts[-1]) or pts != sorted(pts):
        raise ValueError(f'{movie}: wrong recording or missing wall-clock timestamps')
    # Hold the same three 20 Hz samples before each checkpoint. Never search by appearance.
    samples = []
    for name, moment in zip(STATES, moments):
        dest = folder / 'frames' / name
        dest.mkdir(parents=True, exist_ok=True)
        for offset in (-150, -100, -50):
            target = moment + offset
            idx = bisect.bisect_left(pts, target)
            if target - pts[idx-1] < pts[idx] - target:
                idx -= 1
            if abs(pts[idx] - target) > 40 or (samples and idx <= samples[-1][0]):
                raise ValueError(f'{movie}: missing frame at {name} {offset} ms')
            samples.append((idx, dest / f'{offset}ms.png'))
    expr = '+'.join(f'eq(n\\,{idx})' for idx, _ in samples)
    subprocess.run(FFMPEG + ['-threads', '2', '-i', movie, '-vf', 'select=' + expr,
        '-fps_mode', 'passthrough', '-threads', '2', '-start_number', '0', folder / 'sample-%d.png'], check=True)
    for number, (_, filename) in enumerate(samples):
        (folder / f'sample-{number}.png').replace(filename)
    return movie, [m - pts[0] for m in [moments[0] - 350, *moments]]


def timeline(times):
    # Keep every phase, including transitions. Retime to one second per checkpoint for review.
    expr = '0'
    for i, (start, end) in enumerate(zip(times, times[1:])):
        expr = f'if(gte(PTS,{start}),{i}+(PTS-{start})/{end-start},{expr})'
    return f"settb=1/1000,trim=start_pts={times[0]}:end_pts={times[-1]},setpts='({expr})/TB',fps=30"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('root', type=Path)
    parser.add_argument('targets', nargs='+', choices=('26.3', 'neoforge', '1.8.9', '1.7.10'))
    args = parser.parse_args()
    if len(args.targets) < 2:
        parser.error('supply at least two clients')
    inputs, filters = [], []
    for i, name in enumerate(args.targets):
        movie, times = capture(args.root / name)
        inputs.extend(['-threads', '2', '-i', movie])
        caption = {'26.3': 'Fabric 26.3', 'neoforge': 'NeoForge 26.3'}.get(name, 'Forge ' + name)
        filters.extend([f'[{i}:v]{timeline(times)},split=2[a{i}][b{i}]',
            f'[a{i}]scale=480:270:flags=area[top{i}]',
            f'[b{i}]crop=480:108:0:972[detail{i}]',
            f'[detail{i}][top{i}]vstack,pad=480:426:0:48:color=0x122032,'
            f"drawtext=text='{caption}':fontsize=22:fontcolor=white:x=(w-tw)/2:y=12[out{i}]"])
    filters.append(''.join(f'[out{i}]' for i in range(len(args.targets))) + f'hstack=inputs={len(args.targets)}:shortest=1')
    subprocess.run(FFMPEG + inputs + ['-filter_complex_threads', '3', '-filter_complex', ';'.join(filters),
        '-an', '-c:v', 'libx264', '-threads', '3', '-crf', '14', '-pix_fmt', 'yuv420p',
        '-movflags', '+faststart', args.root / 'movement-comparison.mp4'], check=True)


if __name__ == '__main__':
    main()
