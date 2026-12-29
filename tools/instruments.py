"""Brass survey gauge and copper hand winch, drawn on the 32-pixel item grid.

The moving details stay on an uninterrupted disc. This keeps the grip and
mounting points fixed and lets all action frames share one relief mesh.
"""
from math import cos, radians, sin


def _polar(x, y, r, degrees):
    a = radians(degrees)
    return round(x + r * cos(a)), round(y + r * sin(a))


def _reel(s):
    x, y = 14, 13
    # The grip has a copper heel and a wrapped hardwood palm.
    s.poly('D', [(2, 24), (9, 17), (16, 22), (9, 29), (6, 29), (2, 26)])
    s.poly('W', [(3, 24), (9, 18), (14, 23), (9, 28), (7, 28)])
    s.line('B', [(3, 24), (8, 19), (10, 20)], 2)
    for i in (0, 3):
        s.line('N', [(4 + i, 23 - i), (9 + i, 27 - i)], 2)
        s.line('T', [(4 + i, 22 - i), (10 + i, 27 - i)])
    s.line('T', [(2, 24), (2, 26), (6, 29), (8, 29), (9, 28)])
    s.line('Y', [(2, 24), (3, 24), (7, 28)])
    s.box('G', 6, 24, 7, 25)
    s.dot('A', 6, 24)

    # A steel hook and exposed line exit through the right fairlead.
    s.line('D', [(22, 7), (27, 12), (27, 24)], 4)
    s.line('B', [(22, 7), (27, 12), (27, 24)], 2)
    s.line('Y', [(23, 8), (28, 12), (28, 21)])
    for i in (15, 19):
        s.line('W', [(26, i), (28, i + 1)])
        s.dot('H', 27, i - 1)
    s.poly('D', [(25, 21), (29, 21), (29, 26), (26, 29), (22, 29),
                 (19, 26), (19, 24), (22, 24), (23, 26), (25, 26)])
    s.line('L', [(20, 25), (21, 27), (23, 28), (26, 28), (28, 26), (28, 23)], 2)
    s.line('H', [(20, 24), (21, 26), (23, 27), (25, 27), (27, 25)])
    s.box('T', 25, 21, 29, 23)
    s.box('Y', 25, 21, 29, 21)
    s.dot('G', 27, 22)

    # Fixed case and offset brake above the two copper winding rails.
    s.orb('D', x, y, 11)
    s.box('S', 3, 9, 7, 17)
    s.box('T', 3, 10, 5, 16)
    s.line('Y', [(3, 11), (3, 15)])
    s.box('N', 21, 10, 26, 15)
    s.box('T', 23, 11, 26, 14)
    s.box('Y', 23, 11, 26, 11)
    s.box('G', 24, 12, 25, 13)
    s.orb('S', x, y, 10)
    s.line('L', [(4, 12), (5, 9), (10, 4), (13, 3), (17, 3)], 2)
    s.line('H', [(6, 8), (10, 4), (13, 3)])
    s.line('L', [(13, 23), (17, 23), (22, 19), (24, 15)], 2)
    # Copper anchor plates pick up the metalwork on the Verdite armour.
    for u, v in ((7, 6), (21, 6), (7, 20), (21, 20)):
        s.dot('T', u, v, 2)
        s.dot('Y', u, v, 1)
        s.dot('N', u, v)
        s.dot('A', u - 1, v - 1)
    s.orb('N', x, y, 9)
    # Exposed turns of thick flax cord and the inner steel bearing.
    s.orb('T', x, y, 8)
    s.orb('Y', x, y, 7)
    for i in range(12):
        angle = i * 30 + s.frame * (30 / 8)
        s.line('W', [_polar(x, y, 6, angle), _polar(x, y, 8, angle + 8)])
        u, v = _polar(x, y, 8, angle - 2)
        s.dot('H' if u + v < x + y - 5 else 'Y', u, v)
    s.orb('N', x, y, 6)
    for i in range(8):
        a = i * 45 + s.frame * (45 / 8)
        s.dot('S', *_polar(x, y, 5, a))
    # A cyan-handled crank and shorter copper counterweight make a full turn.
    a = 315 + s.frame * 45
    end = _polar(x, y, 6, a)
    tail = _polar(x, y, -5, a)
    s.line('N', [tail, end], 5)
    s.line('L', [tail, end], 4)
    s.line('H', [tail, end])
    s.dot('T', *tail, 1)
    s.dot('Y', tail[0], tail[1] - 1)
    s.orb('N', *end, 2)
    s.dot('G', *end, 1)
    s.dot('A', end[0] - 1, end[1] - 1)
    s.dot('M', end[0] + 1, end[1] + 1)
    s.dot('M', x, y, 1)
    s.box('G', x - 1, y - 1, x, y)
    s.dot('A', x - 1, y - 1)


def _gauge(s):
    x, y = 15, 17
    # Machined brass bow, crown and a pair of knurled handles.
    s.box('S', 11, 3, 19, 7)
    s.box('L', 12, 2, 18, 5)
    s.box('Y', 12, 2, 18, 2)
    s.box('D', 10, 6, 20, 9)
    for start in (2, 24):
        s.box('S', start, 13, start + 4, 22)
        s.box('H', start, 21, start + 4, 21)
    # Thick stepped housing. The lower ferrule protects the case.
    s.orb('D', x, y, 12)
    s.orb('S', x, y, 11)
    s.line('L', [(4, 16), (6, 11), (10, 8), (14, 6), (18, 6), (22, 9)], 2)
    s.line('Y', [(5, 13), (9, 9), (13, 7), (17, 7)])
    s.orb('S', x, y, 10)
    s.orb('N', x, y, 9)
    s.line('A', [(5, 14), (7, 11), (10, 9), (12, 8)])
    s.line('Y', [(17, 7), (20, 8), (23, 10)])
    s.line('L', [(23, 23), (21, 25), (17, 27)])
    s.line('L', [(7, 23), (9, 25), (13, 27)])
    for u in (3, 27):
        s.box('D', u - 1, 13, u + 1, 21)
        s.box('T', u - 1, 13, u + 1, 14)
        s.box('A', u - 1, 13, u + 1, 13)
        s.box('B', u - 1, 20, u + 1, 21)
        s.box('L', u, 15, u, 19)
        s.dot('Y', u, 20)
    s.box('D', 11, 4, 19, 6)
    s.box('', 13, 4, 17, 6)
    s.line('Y', [(11, 4), (12, 3), (13, 3)])
    s.line('A', [(10, 7), (13, 7)])
    s.line('L', [(14, 7), (20, 7)])
    s.box('S', 10, 27, 20, 28)
    s.box('L', 11, 27, 19, 27)
    s.box('T', 13, 27, 17, 29)
    s.box('Y', 14, 27, 16, 28)
    # Engraved marks stay still while the tip crosses the inner arc.
    for i in range(11):
        a = 145 + i * 25
        c = 'G' if i > 8 else 'A' if i % 2 == 0 else 'H'
        s.line(c, [_polar(x, y, 6 if i in (0, 5, 10) else 7, a), _polar(x, y, 8, a)])
    # The counterweight sweeps opposite the illuminated needle.
    a = (145, 180, 217, 252, 288, 323, 360, 395)[s.frame]
    end = _polar(x, y, 6, a)
    tail = _polar(x, y, -3, a)
    s.line('M', [tail, end], 3)
    s.line('G', [tail, end], 2)
    s.line('A', [_polar(x, y, 2, a), end])
    s.orb('S', x, y, 2)
    s.dot('Y', x, y, 1)
    s.dot('N', x, y)
    s.box('W', 11, 22, 19, 24)
    s.box('N', 12, 22, 18, 23)
    for i in range(3):
        s.box('A' if s.frame >= 1 + 3 * i else 'B', 13 + i * 2, 22, 13 + i * 2, 23)


def dial(self):
    """Use frame zero at rest and phases one through seven while active."""
    if self.name == 'belay_reel':
        _reel(self)
    else:
        _gauge(self)
