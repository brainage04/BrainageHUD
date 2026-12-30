#!/usr/bin/env python3
"""Build a synchronised visual review of the HUD panels from real client captures."""
import bisect
import csv
import json
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFont

CLIENTS = {'26.3': 'Fabric 26.3', '1.8.9': 'Forge 1.8.9', '1.7.10': 'Forge 1.7.10', 'neoforge': 'NeoForge 26.3'}
SCENES = {
    'position': 'Position', 'performance': 'Performance', 'network': 'Network', 'dateTime': 'Date and time',
    'motion': 'Motion', 'entity': 'Entities', 'keystrokes': 'Keystrokes', 'food': 'Food', 'projectile': 'Projectiles',
    'armourInfo': 'Armour', 'enchantInfo': 'Enchantments', 'statusEffect': 'Status effects', 'itemLog': 'Item log',
    'reach': 'Reach', 'fishing': 'Fishing', 'subtitles': 'Subtitles', 'waypoints-world': 'World waypoints'
}
SIZE = (1920, 1080)
OFFSETS = range(-300, 0, 50)
FF = ['ffmpeg', '-nostdin', '-v', 'error', '-threads', '2']


def rows(path):
    with path.open() as src:
        yield from csv.DictReader(src, delimiter='\t')


def bounds(folder):
    boxes = {}
    for row in rows(folder / 'element-bounds.tsv'):
        name = row['event']
        x, y, w, h = [int(row[k]) for k in ['left', 'top', 'width', 'height']]
        if name in boxes or min(x, y) < 0 or min(w, h) < 1 or x+w > SIZE[0] or y+h > SIZE[1]:
            raise ValueError(f'{folder}: duplicate or invalid {name} bounds')
        boxes[name] = (x, y, w, h)
    if boxes.keys() != SCENES.keys():
        raise ValueError(f'{folder}: panel list differs: {boxes.keys() ^ SCENES.keys()}')
    return boxes


def viewport(rects):
    # Never move one client's panel independently to hide a layout shift.
    x, y, w, h = zip(*rects)
    return max(0, min(x)-15), max(0, min(y)-15), min(SIZE[0], max(a+b for a,b in zip(x,w))+15), min(SIZE[1], max(a+b for a,b in zip(y,h))+15)


def samples(folder, regions):
    movie = folder / 'movement.mkv'
    info = json.loads(subprocess.check_output(['ffprobe','-v','error','-select_streams','v:0',
        '-show_entries','stream=width,height:packet=pts_time','-of','json',movie]))
    stream = info['streams'][0]
    if (stream['width'],stream['height']) != SIZE:
        raise ValueError(f'{folder}: wrong client resolution')
    pts = [round(float(p['pts_time'])*1000) for p in info['packets']]
    if pts != sorted(pts):
        raise ValueError(f'{movie}: expected presentation order')
    selected = {}
    for row in rows(folder / 'events.tsv'):
        name = row['event']
        if name not in SCENES: continue
        for delta in OFFSETS:
            goal = int(row['epoch_ms']) + delta
            i = bisect.bisect_left(pts,goal)
            if i and (i == len(pts) or goal-pts[i-1] < pts[i]-goal): i -= 1
            if i in selected or abs(pts[i]-goal) > 40:
                raise ValueError(f'{folder}: missing {name} at {delta} ms')
            selected[i] = (name,delta)
    if len(selected) != len(SCENES)*len(OFFSETS) or len(set(selected.values())) != len(selected):
        raise ValueError(f'{folder}: missing or duplicate event')
    # Keep the filter shallow enough for the FFmpeg expression parser.
    ranges = []
    for i in sorted(selected):
        if ranges and ranges[-1][1] + 1 == i:
            ranges[-1][1] = i
        else:
            ranges.append([i,i])
    expr = '+'.join(f'between(n\\,{a}\\,{b})' for a,b in ranges)
    result = {}
    with subprocess.Popen(FF+['-i',movie,'-vf','select='+expr,'-fps_mode','passthrough','-pix_fmt','rgb24','-f','rawvideo','-'], stdout=subprocess.PIPE) as proc:
        for i in sorted(selected):
            name,delta = selected[i]
            image = Image.frombytes('RGB', SIZE, proc.stdout.read(SIZE[0]*SIZE[1]*3))
            # Keep hotbar, off-hand and attack indicator visible when comparing
            # armour placement. The stills and metrics retain the shared crop.
            result[name,delta] = image if name == 'armourInfo' else image.crop(regions[name])
    if proc.returncode: raise RuntimeError(f'{movie}: decode failed')
    for name in SCENES:
        with Image.open(folder / (name+'.png')) as image:
            if image.size != SIZE: raise ValueError(f'{folder}/{name}: wrong still size')
            crop = image.crop(regions[name]).convert('RGB')
            if crop.convert('L').getextrema()[1] < 70: raise ValueError(f'{name}: empty capture')
            result[name,0] = crop
            crop.save(folder / (name+'-detail.png'))
    return result


def main(root):
    boxes = {k:bounds(root/k) for k in CLIENTS}
    regions = {s:viewport([box[s] for box in boxes.values()]) for s in SCENES}
    frames = {k:samples(root/k,regions) for k in CLIENTS}
    title = ImageFont.load_default(size=25)
    caption = ImageFont.load_default(size=21)
    with (root/'panel-comparison.tsv').open('w') as stats, subprocess.Popen(FF+['-y','-f','rawvideo','-s','1600x900','-r','4','-pix_fmt','rgb24','-i','-',
            '-an','-c:v','libx264','-threads','3','-preset','veryfast','-crf','14','-pix_fmt','yuv420p','-movflags','+faststart',root/'panels.mp4'], stdin=subprocess.PIPE) as encoder:
        out=csv.writer(stats,delimiter='\t')
        out.writerow(['event','client','offset_ms','dx','dy','dWidth','dHeight','raw_mean_abs_rgb'])
        summary = {}
        for idx,(name,label) in enumerate(SCENES.items()):
            summary[name] = dict(label=label,start=idx*len(OFFSETS)/4,bounds={k:b[name] for k,b in boxes.items()})
            for delta in (*OFFSETS,0):
                frame = Image.new('RGB',(1600,900),'#0c141e')
                draw = ImageDraw.Draw(frame)
                draw.text((30,14),label,fill='#91e5cb',font=title)
                draw.text((1570,14),f'{idx+1} / {len(SCENES)}',anchor='ra',fill='#afc5d9',font=caption)
                for j,(key,client) in enumerate(CLIENTS.items()):
                    image = frames[key][name,delta]
                    if j:
                        diff = ImageChops.difference(frames['26.3'][name,delta],image)
                        if name == 'armourInfo' and delta:
                            diff = diff.crop(regions[name])
                        mean = sum((i % 256)*count for i,count in enumerate(diff.histogram())) / (3*diff.width*diff.height)
                        shift = [a-b for a,b in zip(boxes[key][name],boxes['26.3'][name])]
                        out.writerow([name,key,delta,*shift,round(mean,3)])
                        if not delta:
                            diff.save(root/key/(name+'-diff.png'))
                    if not delta: continue
                    x,y = 16+(j%2)*800,60+(j//2)*420
                    draw.rounded_rectangle((x,y,x+768,y+399),radius=10,fill='#172536')
                    draw.text((x+18,y+10),client,font=caption,fill='white')
                    scale = min(740/image.width,343/image.height,3)
                    preview = image.resize((round(image.width*scale),round(image.height*scale)),
                        Image.Resampling.NEAREST if scale >= 1 else Image.Resampling.LANCZOS)
                    frame.paste(preview,(x+384-preview.width//2,y+215-preview.height//2))
                if delta: encoder.stdin.write(frame.tobytes())
    if encoder.returncode: raise RuntimeError('Panel film encoding failed')
    (root/'panels.json').write_text(json.dumps(summary,indent=2)+'\n')
    print(f'{len(SCENES)} panels, {len(frames)} clients, {len(SCENES)*(len(OFFSETS)+1)*(len(frames)-1)} measured frame pairs')


if __name__ == '__main__':
    main(Path(sys.argv[1]))
