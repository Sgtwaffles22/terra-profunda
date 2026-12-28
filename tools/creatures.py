"""Source for The Long Descent's four articulated rigs and pixel atlases. Python 3.10+."""
import json
import math
import random
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/descent'
SIZE = 256
# Shadow, midtone and highlight. Emissive colors are split into a separate mask.
PALETTE = dict(
    midnight='101127 252944 464e71', shell='142446 2e5280 579ac0',
    glacier='306db1 73cafd e4ffff', ice='5cafd9 afe8fc f4ffff', polar='52bfff 86faff efffff',
    basalt='130e1c 302134 554152', glass='230f21 571c31 a13537',
    fire='ff5011 ffab1e fff595', sun='ffc032 fff18a ffffe3',
    ember='bd180d f94b0d ffa132', bronze='5d3222 b2692f f4bd63',
    brass='864221 d99431 ffea89', leather='311b21 683625 a45a31',
    iron='323446 636e80 aebfca', steel='171b29 353d50 65778b',
    denim='152537 275065 4a8090', canvas='695443 b79161 f3d790',
    garnet='300e21 6d182d b83632', cloth='481227 93253a cd4b36',
    soot='090b17 151825 292637', bone='9b7860 eac298 fff4c5',
    cyan='1dbcd9 61f7ff eeffff', coal='110e17 251826 43304b')
GLOW = {'fire', 'sun', 'polar', 'cyan', 'ember'}


def png(path, pixels):
    def chunk(tag, data):
        return struct.pack('>I', len(data)) + tag + data + struct.pack('>I', zlib.crc32(tag + data))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b'\x89PNG\r\n\x1a\n' +
                     chunk(b'IHDR', struct.pack('>IIBBBBB', SIZE, SIZE, 8, 6, 0, 0, 0)) +
                     chunk(b'IDAT', zlib.compress(b''.join(b'\0' + row for row in pixels), 9)) +
                     chunk(b'IEND', b''))


def image():
    return [bytearray(SIZE * 4) for _ in range(SIZE)]


def part(name, parent='', pivot=(0, 0, 0), angles=(0, 0, 0)):
    assert name not in parts and (not parent or parent in parts)
    parts[name] = dict(name=name, parent=parent, pivot=pivot, angles=angles, boxes=[])
    return name


def box(node, color, x, y, z, w, h, d, detail=''):
    # Center coordinates in the local joint frame. UV layout matches CubeListBuilder.
    assert color in PALETTE
    parts[node]['boxes'].append(dict(origin=[x-w/2, y-h/2, z-d/2], size=[w, h, d],
                                     paint=(color, detail)))


def paint(name):
    pixels, glow = image(), image()
    rand = random.Random(name)
    all_boxes = [b for p in parts.values() for b in p['boxes']]
    u = v = row = 0
    for b in sorted(all_boxes, key=lambda b: -sum(b['size'][1:])):
        w, h, d = b['size']
        color, motif = b.pop('paint')
        tones = [bytes.fromhex(c) for c in PALETTE[color].split()]
        if u + 2*(w+d) > SIZE:
            u, v, row = 0, v+row+1, 0
        assert v+h+d <= SIZE
        b['uv'] = [u, v]
        # Face-by-face bevels, hammered metal, cracks and fabric seams.
        for face, (ox, oy, width, height) in enumerate([
                (d, 0, w, d), (d+w, 0, w, d), (0, d, d, h),
                (d, d, w, h), (d+w, d, d, h), (d+w+d, d, w, h)]):
            for j in range(height):
                for i in range(width):
                    edge = min(i, width-1-i)
                    f = rand.uniform(-.17, .17) + .13 - .3*j/max(1, height-1)
                    if j == 0:
                        f += .45
                    if j == height-1 and j:
                        f -= .35
                    if i == 0 and width > 2:
                        f += .27
                    if i == width-1 and width > 2:
                        f -= .36
                    if color in ('ice', 'glacier', 'polar'):
                        f += .38 if (i+j) % 5 == 1 else -.08
                    if color in ('cloth', 'denim', 'garnet'):
                        f += .09 if i % 3 else -.18
                    if color in ('iron', 'brass', 'steel', 'bronze') and width > 4 and height > 3:
                        if edge == 1 and j in (1, height-2):
                            f = .78
                    if motif == 'chevron' and abs(j-2-edge//2) < 1:
                        f = .95
                    if motif == 'hazard':
                        f = .78 if ((i+j)//2) % 2 else -.97
                    f = max(-1, min(1, f))
                    rgb = bytes(round(a*(1-abs(f))+c*abs(f))
                                for a, c in zip(tones[1], tones[2 if f >= 0 else 0]))
                    ix = 4*(u+ox+i)
                    iy = v+oy+j
                    pixels[iy][ix:ix+4] = rgb+b'\xff'
                    if color in GLOW:
                        glow[iy][ix:ix+4] = bytes(int(c*.72) for c in rgb)+b'\xff'
        u += 2*(w+d)+1
        row = max(row, h+d)
    folder = ROOT/'textures/entity'
    png(folder/(name+'.png'), pixels)
    png(folder/(name+'_glow.png'), glow)
    (ROOT/'rigs').mkdir(exist_ok=True)
    data = dict(size=SIZE, parts=list(parts.values()))
    (ROOT/'rigs'/(name+'.json')).write_text(json.dumps(data, indent=2)+'\n')
    print(name, len(parts), 'joints,', len(all_boxes), 'cubes')
    parts.clear()


parts = {}
SIDES = [(-1, 'r'), (1, 'l')]


def weaver():
    body = part('body', pivot=(0, 17, 0))
    box(body, 'midnight', 0, 0, 0, 7, 5, 8)
    sac = part('sac', body, (0, -.6, 3), (-.2, 0, 0))
    box(sac, 'shell', 0, -1, 3, 9, 7, 8, 'chevron')
    box(sac, 'glacier', 0, -4.6, 3, 6, 2, 6)
    box(sac, 'ice', 0, -6, 3, 2, 3, 3)
    head = part('head', body, (0, -.3, -3))
    box(head, 'shell', 0, -.4, -2, 8, 6, 5)
    box(head, 'midnight', 0, .1, -4.5, 7, 4, 1)
    box(head, 'glacier', 0, -3.4, -2, 4, 1, 5)
    for s, k in SIDES:
        box(head, 'cyan', 1.25*s, .2, -5.1, 2, 2, 1)
        for j in (-1, 1):
            box(head, 'polar', 3.05*s, j*1.2, -5, 1, 1, 1)
        jaw = part('fang'+k, head, (s*2, 1.7, -3.6), (-.38, 0, -s*.3))
        box(jaw, 'glacier', 0, 1, -.5, 2, 3, 2)
        box(jaw, 'ice', -.4*s, 3, -.65, 1, 2, 1)
        shard = part('shard'+k, sac, (s*2.7, -3, 4), (-.52, 0, s*.45))
        box(shard, 'glacier', 0, -1, 0, 3, 5, 3)
        box(shard, 'polar', 0, -4, 0, 1, 2, 1)
        for i in range(4):
            suffix = k+str(i)
            hip = part('hip'+suffix, body, (s*2.65, 0, 2*i-3),
                       (0, s*(1.03-.685*i), -s*.55))
            box(hip, 'shell', s*2.6, 0, 0, 6, 2, 2)
            knee = part('knee'+suffix, hip, (s*5.4, 0, 0), (0, 0, s*1.86))
            box(knee, 'glacier', 0, 0, 0, 3, 3, 3)
            box(knee, 'midnight', s*3.5, 0, 0, 6, 2, 2)
            box(knee, 'ice', s*7.7, 0, 0, 3, 1, 1)
    paint('frost_weaver')


def wisp():
    core = part('core', pivot=(0, 7.8, 0))
    box(core, 'ember', 0, 0, 0, 7, 8, 6)
    box(core, 'sun', 0, 0, 0, 6, 6, 7)
    face = part('mask', core, (0, 0, -2))
    box(face, 'basalt', 0, .5, -1.5, 6, 6, 2)
    box(face, 'bronze', 0, -2.5, -1.7, 8, 1, 2)
    box(face, 'fire', 0, -3.5, -1.7, 2, 2, 2)
    box(face, 'ember', 0, 2.5, -2.1, 2, 1, 1)
    for s, k in SIDES:
        eye = part('eye'+k, face, (1.55*s, -.5, -2.55), (0, 0, -.32*s))
        box(eye, 'sun', 0, 0, 0, 2, 1, 1)
        flame = part('flame'+k, core, (s*1.5, -3, 0), (-.24, 0, s*.22))
        box(flame, 'fire', 0, -2, 0, 3, 5, 3)
        box(flame, 'ember', .45*s, -5, 0, 2, 2, 2)
        box(flame, 'sun', -.35*s, -2.3, -1.2, 1, 4, 1)
    for i in range(4):
        orbit = part('orbit'+str(i), core, angles=(0, i*math.pi/2, 0))
        fin = part('fin'+str(i), orbit, (6, 1.6, 0), (0, 0, .36))
        box(fin, 'glass', 0, 0, 0, 2, 7, 3)
        box(fin, 'brass', 0, -2, 0, 3, 2, 4)
        box(fin, 'fire', 1.1, 0, 0, 1, 5, 1)
        box(fin, 'ember', 0, 4, 0, 1, 2, 2)
    last = core
    for i in range(4):
        last = part('tail'+str(i), last, (0, 4 if i == 0 else 3, 0))
        box(last, ['fire', 'ember', 'fire', 'sun'][i], 0, 1, 0, 5-i, 3, 5-i)
    paint('ember_wisp')


def boss(king):
    # Feet at Y=24, head above zero. Armor is part of the rig, avoiding duplicate layers.
    hips = part('hips', pivot=(0, 13, 0))
    chest = part('chest', hips, (0, -1, 0))
    head = part('head', chest, (0, -10, 0))
    metal = 'basalt' if king else 'steel'
    trim = 'brass' if king else 'bronze'
    fabric = 'garnet' if king else 'denim'
    light = 'fire' if king else 'cyan'
    box(hips, 'leather', 0, -.3, 0, 10, 3, 6)
    box(hips, trim, 0, -.3, -3.1, 3, 2, 1)
    box(chest, fabric, 0, -5, 0, 10, 10, 6, 'chevron')
    if king:
        box(chest, 'basalt', 0, -6.5, -.3, 12, 6, 7, 'chevron')
        box(chest, 'brass', 0, -9.5, 0, 13, 2, 8)
        box(chest, 'glass', 0, -6.6, -4, 6, 6, 1)
        heart = part('heart', chest, (0, -6.5, -4.4), (0, 0, .785))
        box(heart, 'ember', 0, 0, 0, 4, 4, 1)
        box(heart, 'sun', 0, 0, -.55, 2, 2, 1)
        box(head, 'soot', 0, -3.5, 0, 8, 8, 7)
        box(head, 'glass', 0, -6, 0, 9, 3, 8)
        box(head, 'brass', 0, -7.5, 0, 10, 2, 9)
        box(head, 'bronze', 0, -4.5, -3.7, 1, 5, 2)
        crown = part('crown', head, (0, -8, 0))
        box(crown, 'brass', 0, -1.5, -3.5, 2, 4, 2)
        box(crown, 'fire', 0, .15, -4.4, 2, 2, 1)
        box(hips, 'cloth', 0, 2, -3.2, 4, 6, 1)
        box(hips, 'brass', 0, 5.25, -3.2, 4, 1, 1)
    else:
        box(chest, 'leather', 0, -4, -3, 7, 7, 1)
        box(chest, 'bronze', 0, -5, -3.7, 4, 1, 1, 'hazard')
        box(chest, 'leather', 0, -5, 4, 9, 10, 4)
        box(chest, 'canvas', 0, -9, 5, 11, 3, 3)
        box(head, 'steel', 0, -3.4, -.6, 8, 7, 7)
        box(head, 'soot', 0, -3.6, -4.1, 8, 3, 1)
        box(head, 'bronze', 0, -7, -.5, 10, 4, 9)
        box(head, 'brass', 0, -5.5, -1, 11, 1, 11)
        box(head, 'iron', 0, -7, -.4, 2, 5, 9)
        box(head, 'steel', 0, -7.3, -5.8, 4, 4, 2)
        box(head, 'sun', 0, -7.3, -6.95, 2, 2, 1)
        box(head, 'iron', 0, -1, -4.3, 4, 3, 2)
        box(head, 'soot', 0, -1, -5, 2, 1, 1)
    for s, k in SIDES:
        eye = part('eye'+k, head, (s*2, -3.45, -3.65 if king else -4.7), (0, 0, -.20*s))
        box(eye, light, 0, 0, 0, 2, 1, 1)
        if king:
            box(head, 'basalt', s*3.65, -1.3, -2.8, 2, 4, 3)
            box(head, 'ember', s*2, -1.6, -3.2, 1, 2, 1)
            for i in range(2):
                horn = part('horn'+k+str(i), crown, (s*3.7, .5, 3-6*i), (-.27, 0, .32*s))
                box(horn, 'brass', 0, -2, 0, 2, 5, 2)
                box(horn, 'fire', 0, -5, 0, 1, 2, 1)
            cape = part('cape'+k, chest, (s*3, -9, 4), (.28, 0, -s*.08))
            box(cape, 'garnet', 0, 5, 0, 6, 11, 1)
            hem = part('hem'+k, cape, (0, 10, 0))
            box(hem, 'cloth', 0, 4, 0, 6, 9, 1, 'chevron')
            box(hem, 'brass', 0, 8.5, -.1, 6, 1, 1)
        else:
            box(head, 'bronze', s*3.1, -1, -4, 2, 3, 3)
            box(head, 'soot', s*3.1, -1, -5.4, 1, 2, 1)
            box(chest, 'canvas', s*3.55, -6, -3.2, 1, 8, 1)
            box(chest, 'iron', s*3.55, -6, -3.6, 2, 2, 1)
        leg = part('leg'+k, hips, (s*2.45, 0, 0))
        box(leg, fabric, 0, 2.6, 0, 4, 6, 5)
        shin = part('boot'+k, leg, (0, 5, 0))
        box(shin, metal, 0, 2.5, 0, 5, 5, 5)
        box(shin, 'soot', 0, 5, -.55, 5, 2, 6)
        box(shin, trim, 0, .7, -2.1, 4, 2, 2)
        arm = part('arm'+k, chest, (s*7, -8.5, 0))
        box(arm, fabric, 0, 2.2, 0, 4, 6, 4)
        box(arm, metal, 0, .15, 0, 6, 5, 7, 'chevron')
        box(arm, trim, 0, 2.3, 0, 6, 1, 7)
        if king:
            spike = part('spike'+k, arm, (s, -2, 0), (0, 0, s*.53))
            box(spike, 'glass', 0, -.7, 0, 3, 4, 4)
            box(spike, 'ember', 0, -3, 0, 1, 2, 2)
            box(arm, 'fire', 0, 0, -3.3, 3, 1, 1)
        else:
            box(arm, 'iron', 0, -.65, 0, 6, 3, 7)
            box(arm, 'brass', 0, 1, -3.6, 5, 2, 1, 'hazard')
        hand = part('hand'+k, arm, (0, 5, 0), (-.28, 0, 0))
        box(hand, metal, 0, 3, 0, 4, 6, 5)
        box(hand, trim, 0, 2, 0, 5, 2, 5)
        box(hand, 'soot', 0, 6, -.4, 4, 3, 4)
        if king:
            box(hand, 'ember', 0, 4, -2.2, 2, 1, 1)
    weapon = part('weapon', 'handr', (-.35, 6, -1), (.17, 0, 0))
    if king:
        box(weapon, 'soot', 0, 0, 0, 2, 2, 9)
        box(weapon, 'brass', 0, 0, -4, 3, 8, 2)
        box(weapon, 'glass', 0, 0, -11, 2, 5, 13)
        box(weapon, 'ember', 0, -2.6, -11, 2, 1, 13)
        box(weapon, 'fire', -1, 0, -10, 1, 1, 11)
        box(weapon, 'fire', 1, 0, -10, 1, 1, 11)
        box(weapon, 'brass', 0, 0, -18, 2, 3, 2)
    else:
        box(weapon, 'leather', 0, 0, -2, 2, 2, 15)
        box(weapon, 'bronze', 0, 0, -9, 3, 4, 3)
        for s, k in SIDES:
            box(weapon, 'iron', 0, s*3.4, -9, 2, 4, 2)
            box(weapon, 'ice', 0, s*6, -8, 2, 2, 2)
            box(weapon, 'cyan', 0, s*7, -7, 1, 1, 2)
        lamp = part('lantern', 'handl', (0, 6.8, -.5))
        box(lamp, 'soot', 0, 1, 0, 1, 2, 1)
        box(lamp, 'brass', 0, 2, 0, 4, 1, 4)
        box(lamp, 'fire', 0, 4, 0, 3, 3, 3)
        box(lamp, 'bronze', 0, 6, 0, 4, 1, 4)
    paint('cinder_king' if king else 'lost_foreman')


if __name__ == '__main__':
    weaver()
    wisp()
    boss(False)
    boss(True)
