"""Relief profiles, articulated parts and grip transforms for held equipment.

The art grid is 32 pixels square. Coordinates are in pixels except for the
half-thickness and display transforms, which use Minecraft model units.
"""
from math import hypot
from gear import FAMILIES

INSTRUMENTS = {'depth_gauge', 'belay_reel'}
TOOLS = {f'{tier}_{kind}' for tier in FAMILIES
         for kind in ('pickaxe','axe','hoe','shovel','sword')} | {
             'seam_hammer','rift_pike'} | INSTRUMENTS

def thickness(s, x, y, material):
    if s.name in INSTRUMENTS:
        reel = s.name == 'belay_reel'
        r = hypot(x - (14 if reel else 15), y - (13 if reel else 17))
        if r <= 9:
            if reel:
                # Expose the reel handle above the coils and winding rails.
                if material in 'GMA':
                    return 1.52 if r > 3 else 1.26
                if material in 'LHSTY' and r < 6.5: return 1.07
                return .9 if r >= 6 else .72
            if r <= 2: return 1.03
            if r < 6.5 and material in 'GMA': return .85
            return .66
        if material == 'K': return .48 if r < 13 else .24
        if r < 12.5: return 1.19 if reel else .97
        return .82 if material in 'TYGMA' else .56

    kind = s.name.split('_')[1]
    axis, side = x-y, x+y-31
    edge, gem = material == 'K', material in 'GMA'
    if kind == 'hammer' and axis >= -6 and (axis > 0 or abs(side) > 5):
        # A solid forging, stepped steel impact shoes and an inset bearing.
        if edge: return .95
        if abs(side) >= 11: return 1.84
        if abs(side) >= 8: return 1.54
        if gem: return 1.72
        return 1.45 if material in 'TY' else 1.28
    if kind == 'sword' and axis >= -1 or kind == 'pike' and axis >= 11:
        if edge: return .17
        if abs(side) <= 1: return .53 if gem else .44
        return .37 if abs(side) <= 3 else .25
    if kind == 'sword' and -12 <= axis < -1:
        return .38 if edge else .98 if abs(side) <= 3 else .68
    if kind == 'pike' and axis >= 8:
        return .33 if edge else .59
    if axis < 1 or kind == 'pike':
        # Rounded shaft, binding, end cap and metal collars.
        if edge: return .34
        if material in 'TY' or gem: return .78
        return .66 if abs(side) < 2 else .52
    if edge: return .21
    if kind == 'shovel':
        if axis < 5: return .84 if gem else .65
        return .31 if abs(side) < 3 else .54
    if abs(side) <= 4:
        return 1.03 if gem else .84
    if kind == 'axe':
        return .38 if material in 'LH' or side < -12 else .69
    if kind == 'hoe': return .34 if side < -7 else .49
    return .33 if abs(side) >= 12 else .61

def articulated(sprite, extension):
    """Map model pixels to texture pixels, duplicating two neck rows per step."""
    texels = sprite.pixels()
    if not extension:
        return {p:p for p in texels}
    assert sprite.name == 'rift_pike' and 1 <= extension <= 3
    surface = {}
    for (x,y) in texels:
        slide = extension if x-y >= 9 else 0
        surface[x+slide,y-slide] = (x,y)
    for i in range(extension):
        for x,y in ((19,10),(20,11),(21,12),(20,10),(21,11)):
            surface[x+i,y-i] = (x,y)
    return surface

def display(name, pose):
    # The left-hand display transform is mirrored a second time by ItemTransform.
    kind=name.split('_')[1]
    pike=kind=='pike'
    large=kind in ('axe','hammer')
    pose('fixed',[0,180,0],[0,0,0],.95 if name not in INSTRUMENTS else .88)
    pose('ground',[0,0,-8 if name not in INSTRUMENTS else 0],[0,2.2,0],
         .59 if pike else .51 if name in INSTRUMENTS else .55)
    for hand,sign in [('righthand',1),('lefthand',-1)]:
        if name in INSTRUMENTS:
            reel = kind=='reel'
            pose('thirdperson_'+hand,[0,-67 if sign>0 else 113,sign*(19 if reel else 5)],
                 [0,2.65 if reel else 1.22,.56],.63 if reel else .57)
            pose('firstperson_'+hand,[0,-20,0],[-1.55,4.55,-1.45],.54 if reel else .55)
            continue
        third=1.49 if pike else 1.09 if kind=='hammer' else 1.0 if kind=='sword' else .96
        angle=115 if pike else 52 if kind=='sword' else 58 if large else 55
        # Offset from the wrapped part of the handle, not the centre of the head.
        pose('thirdperson_'+hand,[0,-90*sign,angle*sign],
             [0,2.4 if pike else 4.5*third,-6.12 if pike else .65],third)
        lean=66 if pike else 61 if kind=='sword' else 64 if large else 60
        # Keep the tips in frame even during the backstroke.
        offset={'pickaxe':[-2.33,3.72,-3.94],'sword':[-1.69,3.72,-2.95],
                'hammer':[-1.28,3.72,-2.54], 'pike':[-1.55,3.72,-3.15]}.get(kind,[-1.08,3.72,-2.24])
        pose('firstperson_'+hand,[0,-56 if sign>0 else 124,sign*lean],
             offset,1.01 if pike else .76 if large else .75)
