"""Art source for the lift. All geometry is in sixteenths of a block."""
from creatures import ROOT, PALETTE, part, box, paint, png, image
import json
from itertools import product
from pathlib import Path
import random
import struct
import zlib

PALETTE.update(teal='08232b 16636a 3fcbb0', enamel='0d202a 233c4f 537487',
               oak='472718 905435 eabd72', amber='a05713 f1aa37 fff8a1')


def cabin():
    hull = part('hull')
    box(hull, 'enamel', 0, -1, 0, 16, 2, 16)
    box(hull, 'bronze', 0, -2.5, 0, 16, 1, 16)
    box(hull, 'iron', 0, -3.5, 0, 16, 1, 16)
    box(hull, 'teal', 0, -34.5, 0, 16, 2, 16)
    box(hull, 'brass', 0, -33, 0, 16, 1, 16)
    box(hull, 'sun', 0, -32.3, 0, 8, 1, 6)
    # Ribbed back, brass rails and lit destination marker
    box(hull, 'enamel', 0, -18, 7.4, 15, 29, 1)
    for x in [-5, -3, 3, 5]:
        box(hull, 'steel', x, -18, 6.7, 1, 26, 1)
    for y in [-6, -14, -29]:
        box(hull, 'brass', 0, y, 6, 14, 1, 1)
    box(hull, 'teal', 0, -20, 6, 7, 10, 1)
    box(hull, 'brass', 0, -21, 5.5, 5, 5, 1, 'chevron')
    box(hull, 'cyan', 0, -21, 4.9, 3, 3, 1)
    for name, s in [('L', -1), ('R', 1)]:
        wall = part('wall'+name)
        for z in [-6.35, 6.35]:
            box(wall, 'bronze', s*7, -18, z, 2, 29, 2)
            for y in [-6, -28]:
                box(wall, 'brass', s*6.5, y, z, 3, 3, 3)
        for z in [-3.5, 0, 3.5]:
            box(wall, 'steel', s*7.4, -18, z, 1, 29, 1)
        box(wall, 'teal', s*7, -8, 0, 2, 8, 12)
        for y in [-12, -18]:
            box(wall, 'brass', s*7, y, 0, 2, 1, 12)
        box(wall, 'cyan', s*7.4, -25, 0, 1, 2, 10)
        wheel = part('wheel'+name, 'hull', (s*5.3, -30.6, -7.1))
        box(wheel, 'iron', 0, 0, 0, 3, 3, 1)
        box(wheel, 'brass', 0, 0, -.44, 4, 1, 1)
        box(wheel, 'brass', 0, 0, -.45, 1, 4, 1)
        box(wheel, 'coal', 0, 0, -.74, 1, 1, 1)
        gate = part('gate'+name)
        for x in [.5, 3.5, 6]:
            box(gate, 'iron', x*s, -16.4, -7.4, 1, 25, 1)
        box(gate, 'teal', 3.5*s, -7.4, -7.14, 7, 6, 1)
        for y in [-5, -16, -28]:
            box(gate, 'brass', 3.5*s, y, -7.55, 7, 1, 1)
        box(gate, 'amber', 3.5*s, -10, -7.6, 7, 2, 1, 'hazard')
        box(gate, 'cyan', s, -16, -7.7, 1, 3, 1)
    brake = part('brake')
    box(brake, 'coal', 0, -31, -6.8, 7, 3, 2)
    box(brake, 'sun', 0, -31, -7.5, 5, 1, 1)
    coupler = part('coupler')
    box(coupler, 'brass', 8, -2, -7.18, 3, 2, 2)
    crate = part('cargo')
    for y in [-9, -19]:
        box(crate, 'oak', 0, y, 0, 11, 10, 11)
        for x in [-4, 4]:
            box(crate, 'bronze', x, y, 0, 1, 10, 12)
        for edge in [-4, 4]:
            box(crate, 'brass', 0, y+edge, 0, 12, 1, 12)
        box(crate, 'teal', 0, y, -5.5, 5, 4, 1)
        box(crate, 'sun', 0, y, -5.8, 3, 1, 1)
    paint('cabin')
    spindle = part('drum')
    box(spindle, 'iron', 0, -8, 0, 7, 16, 7)
    for y in [-4, -12]:
        box(spindle, 'bronze', 0, y, 0, 10, 2, 10)
        for x in [-5, 5]:
            box(spindle, 'brass', x, y, 0, 2, 2, 3)
            box(spindle, 'brass', 0, y, x, 3, 2, 2)
    for y in range(-10, -5):
        box(spindle, 'steel' if y % 2 else 'iron', 0, y, 0, 8, 1, 8)
    box(spindle, 'cyan', 4, -8, 0, 1, 4, 2)
    paint('spindle')


def save(root, path, obj):
    f = root / (path+'.json')
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps(obj, indent=2)+'\n')


def texture(name, colors, frames=1):
    w = 16
    h = frames*w
    rnd = random.Random(name)
    pixels = []
    for t in range(frames):
        for y in range(w):
            line = bytearray()
            for x in range(w):
                c = bytes.fromhex(colors(x, y, t))
                fade = (1.25 if y == 0 else .62 if y == 15 else 1)*rnd.uniform(.94, 1.06)
                line += bytes(min(255, round(a*fade)) for a in c)+b'\xff'
            pixels.append(b'\0'+line)
    def chunk(k, v):
        return struct.pack('>I', len(v))+k+v+struct.pack('>I', zlib.crc32(k+v))
    path = ROOT/'textures/block'/('lift_'+name+'.png')
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0))+
                     chunk(b'IDAT', zlib.compress(b''.join(pixels)))+chunk(b'IEND', b''))
    if frames > 1:
        Path(str(path)+'.mcmeta').write_text(json.dumps({'animation': {'frametime': 4}})+'\n')


def art():
    def panel(x, y, t):
        if x in (1, 14) and y in (1, 14):
            return 'ffe096'
        if min(x, y, 15-x, 15-y) < 2:
            return 'ab632d' if (x+y) % 5 else 'd89043'
        if y in (5, 10):
            return 'f6ae48' if (x+y+t) % 6 < 3 else '192733'
        return '226065' if y < 5 or y > 10 else '172438'
    def deck(x, y, t):
        if x in (0, 15):
            return 'edb14b'
        if y in (0, 1):
            return 'df442d' if x % 4 != 0 else '831b20'
        if x in (1, 14):
            return 'ffe489' if (y+t*2) % 8 < 2 else '654b33'
        if abs(x-7.5) < 5 and abs(y-(5 if y < 8 else 11)) < 3:
            if (y < 8 and int(abs(x-7.5))+y in (5, 6)) or (y >= 8 and y-int(abs(x-7.5)) in (10, 11)):
                return 'ff5744' if y < 8 else '98fff4'
        return '172833' if y != 8 else '446071'
    texture('side', panel)
    texture('plate', deck, 4)
    texture('iron', lambda x, y, t: '4d6774' if x % 4 == 0 else '334653')
    texture('gold', lambda x, y, t: 'edb357' if x in (0, 15) else 'b96d31')
    texture('dark', lambda x, y, t: '091d24')
    texture('idle', lambda x, y, t: '5cded3' if (x+t*2) % 8 < 3 else '205e63', 4)
    texture('on', lambda x, y, t: 'fff3a6' if t % 2 else 'ffbe44', 2)
    texture('button', lambda x, y, t: 'ec7842' if 3<x<12 and 3<y<12 else 'be4426')
    texture('crate', lambda x, y, t: '744124' if x % 4 == 0 else 'ae683b')
    texture('hazard', lambda x, y, t: 'ffd168' if (x+y+t*2) % 8 < 4 else '18212c', 4)
    # Pixel frame for the dispatch screen
    pixels = image()
    for y in range(198):
        for x in range(248):
            d = min(x, y, 247-x, 197-y)
            if min(x, 247-x)+min(y, 197-y)<5:
                continue
            col = ['081216', '6b3927', 'ecaf58', 'ab6337', '52372d', '13212b'][min(d, 5)]
            if d > 6:
                col = '1b4245' if y < 28 else '101b21'
            if x in (6, 7, 240, 241) and y in (6, 7, 190, 191):
                col = 'ffdf8f'
            if y in (31, 32) and 13 < x < 234:
                col = '2e6665'
            pixels[y][x*4:x*4+4] = bytes.fromhex(col)+b'\xff'
    png(ROOT/'textures/gui/dispatch.png', pixels)


def element(lo, hi, mat, **overrides):
    return {'from': lo, 'to': hi, 'faces': {side: {'texture': '#'+overrides.get(side, mat), 'uv': [0, 0, 16, 16]}
        for side in ['up','down','east','west','north','south']}}


def model(id, items, particle='iron'):
    names = set(f['texture'][1:] for obj in items for f in obj['faces'].values())
    tex = {k:'descent:block/lift_'+k for k in sorted(names)}
    tex['particle']='descent:block/lift_'+particle
    save(ROOT, 'models/block/'+id, {'parent':'minecraft:block/block','textures':tex,'elements':items})


def blocks():
    e=element
    model('lift_station', [e([0,0,0],[16,3,16],'iron'), e([0,3,0],[16,13,16],'side'),
        e([0,13,0],[16,15,16],'gold'),e([0,15,0],[16,16,16],'iron',up='plate',north='button')])
    for lit in [False,True]:
        light='on' if lit else 'idle'
        thick=1 if lit else .15
        panel=[e([0,0,2],[16,16,16],'side'),e([.5,5,1],[15.5,16,2],'gold'),
               e([1,6,.6],[15,15,1],'dark'),e([1,5,.5],[15,6,1],light),
               e([4,1,thick],[12,4.8,2],'on' if lit else 'button')]
        for x in (1,13):
            panel.append(e([x,1,1],[x+2,4,2],'iron'))
        model('lift_panel'+('_lit' if lit else ''),panel)
        dock=[e([0,0,0],[16,2,16],'iron'),e([0,2,0],[16,14,16],'crate' if lit else 'dark'),
              e([0,14,0],[16,16,16],'gold',up='hazard' if lit else 'iron')]
        for x in (2,12):
            dock.extend([e([x,2,0],[x+2,14,16],'iron'), e([0,2,x],[16,14,x+2],'iron')])
        dock.append(e([0,9,0],[16,10,16],light))
        # Offset metal straps to avoid coplanar faces.
        dock[1]['from']=[.25,2,.25]
        dock[1]['to']=[15.75,14,15.75]
        dock[-1]['from']=[-.04,9,-.04]
        dock[-1]['to']=[16.04,10,16.04]
        model('freight_dock'+('_full' if lit else ''),dock)
    drum=[e([0,0,0],[16,3,16],'iron',up='gold'),e([0,13,0],[16,16,16],'gold',up='side')]
    for x,z in product([0,14],repeat=2):
        drum.append(e([x,3,z],[x+2,13,z+2],'gold'))
    model('lift_winch',drum)
    model('lift_winch_item',drum+[e([3,3,3],[13,13,13],'side')])
    for id in ('lift_station','lift_panel','freight_dock','lift_winch'):
        states={}
        if id.startswith('lift_') and id!='lift_winch':
            for rot,face in enumerate(('north','east','south','west')):
                for extra,suffix in ([(',lit=true','_lit'),(',lit=false','')] if id=='lift_panel' else [('','')]):
                    states['facing='+face+extra]=dict(model='descent:block/'+id+suffix,y=rot*90)
        elif id=='freight_dock':
            for flag in ['true','false']:
                states['occupied='+flag]=dict(model='descent:block/'+id+('_full' if flag=='true' else ''))
        else:
            states['']=dict(model='descent:block/'+id)
        save(ROOT,'blockstates/'+id,dict(variants=states))
        save(ROOT,'models/item/'+id,dict(parent='descent:block/'+id+('_item' if id=='lift_winch' else '')))


if __name__=='__main__':
    cabin()
    art()
    blocks()
