"""Pixel designs for 17 edged, hafted and impact tools.

The faces share a 32-texel canvas, with the grip on x+y=31. Mirror across the
haft, not the screen, so guards and sockets fit the blade in both hands.
Material letters select the same swatches as the platework in suit_icons.py.
"""
def _opposite(points):
    return [(31-y,31-x) for x,y in points]


class _Smith:
    def __init__(self, sprite):
        self.tier = sprite.family
        self.poly, self.line = sprite.poly, sprite.line
        self.box, self.dot = sprite.box, sprite.dot

    def twin(self, color, points):
        self.poly(color, points)
        self.poly(color, _opposite(points))

    def rails(self, color, points):
        self.line(color, points)
        self.line(color, _opposite(points))

    def collar(self, x, outer='T', inner='Y'):
        y=31-x
        self.line(outer,[(x-1,y-2),(x+2,y+1)],2)
        self.line(inner,[(x-1,y-2),(x,y-1)])

    def grip(self, kind):
        # Wrapped grips. Squared ferrules on the industrial tools, a taper
        # on the ice tools and an angular crystal counterweight on the last tier.
        ore=self.tier=='verdite'
        frost=self.tier in ('rimeguard','pike')
        p,l,b=self.poly,self.line,self.box
        limit=13 if kind=='sword' else (21 if kind=='rift_pike' else 20)
        length=31-limit
        p('N',[(2,27),(limit-1,length-1),(limit+1,length+1),(4,29)])
        l('B',[(3,27),(limit-1,length)])
        l('W',[(3,28),(limit,length)])
        l('D',[(4,28),(limit,length+1)])
        for x in (5,8,11):
            if x+1>limit:break
            y=31-x
            l('B' if ore else 'S',[(x-1,y-1),(x+1,y)])
            self.dot('T' if ore else 'Y',x-1,y-1)
        if ore:
            p('T',[(2,26),(4,25),(6,27),(5,29),(2,29)])
            l('Y',[(2,28),(2,26),(4,26)])
            l('D',[(3,29),(5,29),(6,27)])
            b('M',3,27,4,28);self.dot('G',3,27)
        elif frost:
            p('T',[(2,29),(2,27),(3,25),(6,28),(4,29)])
            l('L',[(2,28),(3,26),(5,28)])
            l('G' if self.tier=='rimeguard' else 'Y',[(2,29),(3,28)])
            self.dot('H',3,27)
        else:
            p('T',[(2,29),(2,26),(4,25),(6,27),(5,29)])
            l('Y',[(2,28),(2,26),(4,25)])
            b('M',3,26,5,28);self.dot('G',4,27);self.dot('A',3,27)
        if kind=='sword':return
        # Reinforced upper haft. The bright strip stays on the lit bevel.
        l('D',[(11,21),(limit+1,length)])
        l('H' if frost else 'L',[(10,19),(limit-1,length-1)])
        l('T' if frost else 'W',[(11,20),(limit,length)])
        l('M',[(12,19),(limit-2,length+2)])
        l('G',[(13,18),(limit-3,length+3)])
        self.collar(10)
        self.collar(12,'D','L')

    def lamp(self, x, y):
        # Square copper bezel and two exposed brass fasteners.
        b=self.box
        b('N',x-3,y-3,x+3,y+3)
        b('T',x-2,y-2,x+2,y+2)
        b('Y',x-2,y-2,x+2,y-2)
        b('Y',x-2,y-2,x-2,y+1)
        b('M',x-1,y-1,x+1,y+1)
        b('G',x-1,y-1,x,y);self.dot('A',x-1,y-1)
        self.dot('Y',x+2,y+2)

    def crystal(self, x, y):
        # Faceted ice or Echo Opal set in the eye of the tool.
        for i,c in enumerate('NTMG'):
            r=4-i
            self.poly(c,[(x,y-r),(x+r,y),(x,y+r),(x-r,y)])
        self.line('Y',[(x-3,y),(x,y-3),(x+1,y-2)])
        self.dot('G',x-1,y-1)
        self.dot('A',x,y-1)

    def verdite_sword(self):
        # Clipped steel point, copper bolster and rectangular arc lamp.
        p,l=self.poly,self.line
        p('D',[(8,18),(24,2),(29,2),(29,7),(13,23)])
        p('S',[(8,18),(24,2),(28,2),(11,20)])
        p('L',[(8,18),(24,2),(26,2),(11,18)])
        l('H',[(9,17),(24,2),(27,2)])
        l('L',[(29,4),(29,7),(14,22)])
        l('S',[(28,5),(28,7),(24,11)])
        p('N',[(11,19),(25,5),(26,5),(26,7),(12,21)])
        l('M',[(12,19),(25,6)],3)
        l('G',[(12,19),(24,7)])
        l('A',[(15,16),(18,13)])
        l('Y',[(22,6),(25,3),(27,3)])
        self.twin('D',[(12,21),(5,14),(5,11),(8,11),(11,14),(14,14)])
        self.twin('T',[(12,19),(6,14),(6,11),(8,11),(8,13),(13,16)])
        self.rails('Y',[(6,13),(6,11),(8,11),(11,14)])
        self.rails('L',[(5,13),(5,11),(6,10),(8,10)])
        self.rails('N',[(7,13),(9,15)])
        self.lamp(13,18)

    def rimeguard_sword(self):
        # A barbed crystal rapier with swept wing quillons.
        p,l=self.poly,self.line
        self.twin('S',[(10,21),(9,16),(10,13),(12,14),(13,9),(15,11),(21,5),(29,2)])
        p('L',[(11,19),(11,14),(13,16),(14,11),(15,12),(21,5),(29,2)])
        self.rails('H',[(13,10),(15,11),(21,5),(28,2)])
        self.rails('L',[(10,13),(11,17),(14,15)])
        self.rails('T',[(12,16),(17,11),(17,13)])
        self.rails('G',[(14,15),(21,8),(27,4)])
        self.rails('A',[(16,13),(21,8)])
        p('M',[(11,19),(24,6),(27,4),(25,7),(12,20)])
        l('L',[(13,18),(25,6)])
        l('A',[(19,12),(28,3)])
        self.twin('T',[(13,20),(8,19),(5,16),(4,10),(9,14),(9,11),(14,15)])
        self.twin('S',[(12,18),(8,18),(5,15),(4,10),(10,16),(12,15)])
        self.rails('G',[(5,12),(6,16),(9,18)])
        self.rails('H',[(4,10),(10,16),(12,16)])
        self.rails('Y',[(9,11),(12,14)])
        self.dot('H',20,27)
        self.crystal(13,18)

    def abyssal_sword(self):
        # A notched obsidian greatsword. Twin opal channels enclose a dark fuller.
        p,l=self.poly,self.line
        self.twin('D',[(10,21),(8,16),(11,13),(11,15),(13,13),(13,9),
                       (18,4),(19,6),(22,3),(29,2)])
        self.twin('S',[(12,19),(10,16),(13,16),(14,10),(18,5),(18,8),(22,4),(28,2)])
        self.rails('L',[(13,12),(13,9),(18,4)])
        self.rails('H',[(14,8),(16,6)])
        self.rails('T',[(18,7),(22,3),(29,2)])
        self.rails('Y',[(21,5),(23,3),(28,2)])
        self.rails('N',[(11,18),(23,6),(25,5)])
        self.rails('G',[(12,17),(16,13),(16,11),(22,5)])
        self.rails('M',[(17,13),(23,7)])
        self.rails('A',[(18,9),(20,7)])
        l('N',[(13,18),(27,4)])
        l('Y',[(24,7),(28,3)])
        self.twin('D',[(11,21),(6,19),(4,12),(8,15),(9,9),(13,15),(17,15)])
        self.twin('T',[(12,20),(7,19),(4,12),(8,16),(9,9),(13,15),(16,16)])
        self.twin('N',[(11,19),(7,17),(9,17),(10,13),(13,17)])
        self.rails('Y',[(5,13),(8,16),(9,9),(12,14)])
        self.rails('G',[(9,15),(10,17)])
        self.dot('T',18,27)
        self.crystal(13,18)

    def verdite_pickaxe(self):
        # Bolted socket and replaceable straight steel tips.
        self.twin('D',[(5,3),(18,3),(22,6),(23,11),(20,14),(16,9),(12,8)])
        self.twin('S',[(5,4),(7,3),(16,3),(21,7),(19,11),(14,7),(8,6)])
        self.rails('L',[(5,4),(8,3),(15,3),(19,6)])
        self.rails('H',[(6,4),(13,4)])
        self.rails('N',[(6,5),(12,5),(15,7)])
        self.rails('G',[(7,5),(12,5)])
        self.twin('T',[(14,4),(17,4),(20,7),(17,11),(15,9)])
        self.rails('Y',[(14,4),(17,4),(19,6)])
        self.rails('D',[(15,5),(16,9)])
        self.rails('L',[(16,6),(16,7)])
        self.poly('S',[(19,6),(22,4),(26,8),(24,11)])
        self.line('L',[(20,5),(22,4),(25,7)])
        self.lamp(20,11)

    def rimeguard_pickaxe(self):
        # Reverse barbs shoulder the faceted ice teeth.
        self.twin('T',[(3,7),(10,3),(16,3),(21,6),(22,11),(19,13),
                       (14,10),(15,8),(11,9),(11,7)])
        self.twin('L',[(3,7),(11,3),(15,3),(20,6),(18,9),(14,6),(8,7)])
        self.twin('G',[(4,7),(11,5),(15,5),(17,7),(11,6)])
        self.rails('H',[(3,7),(10,3),(14,3)])
        self.rails('A',[(5,6),(11,5)])
        self.rails('M',[(8,7),(12,6),(15,8)])
        self.twin('S',[(11,8),(15,7),(18,10),(15,11)])
        self.rails('G',[(12,8),(15,9),(16,10)])
        self.twin('L',[(15,2),(21,5),(20,10),(17,8)])
        self.rails('H',[(15,2),(18,4),(20,6)])
        self.rails('T',[(17,5),(19,9)])
        self.twin('Y',[(19,7),(24,4),(21,10)])
        self.dot('T',24,5)
        self.dot('T',26,7)
        self.crystal(20,11)

    def abyssal_pickaxe(self):
        self.twin('D',[(3,8),(9,4),(14,3),(17,5),(18,2),(20,7),(23,10),(19,14),
                       (14,9),(11,10),(12,8),(8,7)])
        self.twin('S',[(3,8),(8,5),(14,3),(20,7),(19,11),(13,7),(10,6)])
        self.rails('L',[(3,8),(9,4),(14,3)])
        self.rails('M',[(5,8),(10,6),(14,5),(18,9)])
        self.rails('G',[(6,7),(12,5),(14,5)])
        self.rails('A',[(11,5),(13,5)])
        self.twin('T',[(13,3),(17,5),(18,2),(20,8),(18,12),(15,10)])
        self.rails('Y',[(13,3),(17,5),(18,2)])
        self.rails('D',[(14,5),(17,7),(19,7)])
        self.rails('G',[(15,7),(16,8)])
        self.twin('T',[(20,7),(23,4),(22,8),(21,10)])
        self.rails('Y',[(20,7),(23,4)])
        self.poly('M',[(21,9),(26,5),(22,11)])
        self.line('G',[(22,9),(25,6)])
        self.dot('L',4,8)
        self.dot('D',11,9)
        self.dot('M',25,5)
        self.dot('T',26,8)
        self.crystal(20,11)

    def verdite_axe(self):
        # A square poll and a broad, chamfered cutting face.
        p,l=self.poly,self.line
        p('D',[(5,12),(12,3),(19,3),(24,8),(28,10),(24,15),(18,14),(14,12),(9,16)])
        p('T',[(22,11),(25,8),(29,11),(26,15)])
        l('Y',[(25,8),(28,11)])
        l('S',[(25,13),(28,10)],2)
        p('S',[(6,11),(12,3),(18,3),(21,7),(18,11),(15,10),(11,14),(9,16)])
        p('L',[(5,12),(12,3),(17,3),(13,7),(9,14),(9,16)])
        l('H',[(5,12),(11,4),(13,3),(16,3)])
        l('D',[(9,13),(13,6),(17,3)])
        l('N',[(11,13),(14,9),(18,6)],2)
        l('G',[(11,13),(14,9),(17,7)])
        l('Y',[(15,11),(17,7),(18,5)])
        l('T',[(15,11),(19,11),(22,7),(19,4)],2)
        self.dot('H',19,6)
        self.lamp(20,11)

    def rimeguard_axe(self):
        # A clipped crescent and a narrow counter-spike.
        p,l=self.poly,self.line
        p('D',[(5,17),(6,10),(11,4),(16,3),(21,6),(25,12),(29,11),(26,16),
               (21,15),(18,12),(14,10),(10,13),(10,15)])
        p('T',[(19,11),(21,5),(26,12),(29,11),(26,15)])
        l('L',[(21,5),(26,12),(29,11)])
        l('G',[(24,13),(27,13)])
        p('S',[(6,16),(6,11),(11,4),(16,4),(21,6),(18,12),(13,8),(9,13)])
        p('L',[(4,19),(5,10),(9,5),(15,2),(21,2),(16,6),(11,8),(8,14)])
        l('H',[(4,19),(5,10),(9,5),(15,2),(20,2)])
        l('A',[(5,14),(8,7),(15,4)])
        l('G',[(5,17),(7,11),(11,6),(18,3)])
        l('M',[(7,13),(11,7),(16,5)])
        p('H',[(5,18),(10,11),(9,16)])
        l('Y',[(12,9),(15,7),(18,9)])
        p('T',[(15,11),(18,5),(22,6),(20,11)])
        l('L',[(16,10),(19,6),(22,6)])
        self.crystal(20,11)

    def abyssal_axe(self):
        # Gilded rear hook and notched double beard.
        p,l=self.poly,self.line
        p('D',[(4,17),(4,11),(8,6),(13,3),(20,2),(17,5),(22,6),(24,10),
               (29,9),(27,16),(23,18),(24,15),(18,13),(14,11),(12,13),(11,18),(8,14)])
        p('S',[(5,15),(5,10),(10,5),(19,2),(14,6),(18,8),(16,11),(12,11),(11,16),(9,13)])
        l('L',[(4,16),(4,11),(9,5),(13,3),(19,2)])
        l('H',[(5,10),(9,5)])
        l('T',[(7,15),(10,9),(16,5),(19,6)],2)
        l('Y',[(8,12),(10,9),(15,5)])
        l('M',[(5,14),(7,9),(11,5),(17,3)],2)
        l('G',[(5,14),(7,10),(10,6),(14,4)])
        l('A',[(7,9),(10,6)])
        p('T',[(13,8),(21,6),(17,11),(11,15)])
        l('Y',[(12,10),(16,7),(19,7)])
        l('N',[(14,11),(16,9),(18,9)])
        p('T',[(22,9),(26,11),(29,9),(27,15),(23,18),(25,14),(22,13)])
        l('Y',[(23,9),(26,11),(29,9)])
        l('D',[(23,12),(27,12),(25,15)])
        self.dot('G',26,13)
        self.crystal(20,11)

    def verdite_shovel(self):
        # Pressed steel scoop, square lip with two brass wear strips.
        self.twin('D',[(16,15),(13,11),(13,8),(19,2),(22,2),(29,9),(20,11),(18,13)])
        self.twin('S',[(17,14),(14,11),(14,8),(20,2),(22,2),(26,6)])
        self.twin('L',[(14,9),(14,8),(20,2),(22,2),(25,5),(24,7),(21,4)])
        self.rails('H',[(14,9),(20,3),(22,3),(25,6)])
        self.rails('N',[(15,11),(15,10),(21,4)])
        self.rails('Y',[(16,11),(21,6)])
        self.twin('D',[(17,14),(17,11),(23,6),(25,6)])
        self.line('M',[(18,13),(23,8)],3)
        self.line('G',[(18,13),(24,7)])
        self.lamp(17,14)

    def rimeguard_shovel(self):
        # Fluted frost spade, split shoulder, bright pointed taper.
        self.twin('S',[(16,15),(13,12),(12,7),(16,8),(18,4),(23,3),(29,2)])
        self.twin('L',[(14,11),(17,8),(18,4),(23,3),(29,2),(25,6)])
        self.rails('H',[(16,8),(18,4),(23,3),(28,3)])
        self.twin('M',[(15,12),(18,9),(20,5),(23,5),(28,3),(24,7)])
        self.rails('G',[(16,12),(19,8),(20,6),(24,5),(28,3)])
        self.rails('A',[(20,6),(24,5)])
        self.line('H',[(19,12),(29,2)])
        self.twin('T',[(13,8),(17,10),(20,13),(15,13)])
        self.rails('Y',[(12,7),(17,10)])
        self.rails('H',[(13,10),(15,12)])
        self.crystal(17,14)

    def abyssal_shovel(self):
        # Three-point black spade crowned by a hollow gilded rib.
        self.twin('D',[(15,16),(12,11),(14,7),(20,2),(20,5),(23,3),(29,2)])
        self.twin('S',[(16,15),(13,11),(15,7),(20,2),(17,8),(24,4),(28,3)])
        self.rails('L',[(13,10),(15,7),(20,2),(20,5)])
        self.rails('T',[(15,13),(15,10),(18,7),(20,8),(23,4),(27,3)])
        self.rails('Y',[(15,11),(18,7),(20,8),(23,4)])
        self.rails('M',[(17,12),(19,9),(21,9),(27,3)])
        self.rails('G',[(18,12),(20,10),(22,9),(27,4)])
        self.line('N',[(17,14),(26,5)])
        self.line('H',[(26,5),(29,2)])
        self.crystal(17,14)

    def verdite_hoe(self):
        # An engineer's grub hoe with a bent draw blade and capped heel.
        p,l=self.poly,self.line
        p('D',[(4,9),(8,4),(13,3),(19,4),(25,10),(22,14),(14,9),(9,8)])
        p('S',[(4,9),(8,4),(13,3),(19,4),(21,7),(16,10),(12,7),(9,7)])
        p('L',[(4,9),(8,4),(13,3),(16,4),(10,5),(7,8)])
        l('H',[(4,8),(8,4),(13,3)])
        l('M',[(7,7),(10,6),(14,6),(16,8)],2)
        l('G',[(7,7),(10,6),(13,6)])
        p('T',[(13,3),(19,4),(20,7),(17,10),(14,8)])
        l('Y',[(13,3),(18,4),(20,6)])
        l('D',[(14,5),(15,8)])
        self.dot('H',16,6)
        p('S',[(19,7),(22,4),(27,9),(24,12)])
        l('L',[(20,6),(22,4),(26,8)])
        l('T',[(24,11),(27,8)],2)
        self.lamp(20,11)

    def rimeguard_hoe(self):
        # Sickle arc. Split the cold edge into three graduating facets.
        p,l=self.poly,self.line
        p('S',[(3,14),(4,9),(8,5),(14,3),(19,5),(24,10),(19,13),(15,11),(16,9),
               (11,10),(12,8),(8,9)])
        p('L',[(3,14),(4,9),(8,5),(14,3),(19,5),(15,6),(9,7),(6,10)])
        l('H',[(3,14),(4,9),(8,5),(14,3)])
        l('G',[(4,12),(8,7),(15,5),(18,6)])
        l('A',[(5,10),(9,6)])
        l('M',[(6,11),(9,8),(15,6),(17,8)])
        l('Y',[(11,10),(15,8),(18,10)])
        p('T',[(16,5),(15,2),(20,5),(22,9),(25,8),(23,13),(20,11)])
        l('H',[(15,2),(20,5),(22,9)])
        l('Y',[(19,8),(24,5),(22,9)])
        self.dot('S',11,9)
        self.dot('T',24,6)
        self.dot('T',22,7)
        self.crystal(20,11)

    def abyssal_hoe(self):
        # A double-fanged reaping hook with a recurved talon.
        p,l=self.poly,self.line
        p('D',[(2,16),(3,9),(7,5),(14,3),(19,5),(22,8),(26,7),(24,13),
               (19,14),(15,9),(9,12),(11,8),(7,10)])
        p('S',[(2,16),(4,9),(8,5),(14,3),(17,5),(14,7),(9,7),(5,11)])
        l('L',[(2,16),(3,9),(7,5),(13,3)])
        l('H',[(3,10),(6,6)])
        l('M',[(3,14),(6,9),(10,6),(15,5)],2)
        l('G',[(3,14),(6,9),(11,5),(14,5)])
        l('A',[(5,10),(8,7)])
        p('T',[(9,12),(12,7),(16,6),(13,3),(18,4),(19,2),(21,8),(18,12),(15,9)])
        l('Y',[(10,11),(12,7),(16,6),(14,3),(18,4),(19,2)])
        l('D',[(13,8),(17,7),(19,9)])
        self.dot('G',17,8)
        p('T',[(19,9),(23,6),(22,9),(26,7),(24,12),(20,13)])
        l('Y',[(20,8),(23,6),(22,9),(26,7)])
        self.dot('T',9,11)
        self.crystal(20,11)

    def rift_pike(self):
        # The sliding socket starts at x-y=9. Leave a straight neck up
        # through x-y=11 so the head can travel along the shaft.
        p,l=self.poly,self.line
        self.collar(16,'T','H')
        l('Y',[(16,13),(18,15)])
        l('N',[(17,13),(18,14)])
        self.twin('T',[(21,10),(21,6),(24,3),(29,2)])
        p('L',[(21,9),(21,6),(24,3),(29,2)])
        self.rails('H',[(21,7),(24,3),(29,2)])
        self.rails('Y',[(22,8),(25,5),(28,3)])
        l('M',[(21,10),(26,5)],3)
        l('G',[(21,10),(28,3)])
        l('A',[(23,8),(26,5)])
        # Crescent barbs wrap a light-catching collar.
        self.twin('S',[(22,9),(18,4),(18,2),(20,5),(24,8)])
        self.rails('L',[(18,4),(18,2),(20,5),(23,7)])
        self.rails('Y',[(18,4),(20,7),(22,8)])
        self.rails('G',[(19,3),(20,6)])
        self.twin('T',[(20,9),(21,7),(23,8),(22,10)])
        self.rails('H',[(20,9),(21,7),(23,8)])
        self.box('M',21,8,23,10)
        self.dot('A',22,9)
        self.dot('G',21,9)

    def seam_hammer(self):
        # Dropped-forge sledge with a replaceable striking shoe and
        # a hot seam running from the centre bearing to the peen.
        p,l=self.poly,self.line
        p('D',[(6,11),(15,2),(19,2),(29,12),(29,17),(23,23),(17,22),(7,14)])
        p('S',[(7,11),(16,2),(18,2),(29,13),(27,17),(22,21),(18,21),(7,13)])
        p('L',[(9,9),(16,2),(19,2),(29,12),(28,15),(18,5),(12,11)])
        l('H',[(15,3),(19,3),(28,12)])
        p('N',[(9,11),(17,4),(27,14),(20,21)])
        p('D',[(10,11),(17,5),(26,14),(20,20)])
        p('S',[(11,11),(17,5),(26,14),(24,16),(17,9),(13,13)])
        # Eight-sided bearing with inset bolts.
        p('T',[(14,9),(18,5),(22,5),(26,9),(26,13),(22,17),(18,17),(14,13)])
        l('Y',[(14,13),(14,9),(18,5),(22,5),(26,9)])
        p('N',[(15,10),(19,6),(21,6),(25,10),(25,12),(21,16),(19,16),(15,12)])
        l('M',[(11,8),(15,12),(21,10),(23,14),(28,15)],3)
        l('G',[(11,8),(15,12),(21,10),(23,14),(28,15)])
        l('A',[(13,10),(15,12),(18,11)])
        self.crystal(20,11)
        # Steel impact shoe crosses the lit seam at the striking end.
        p('D',[(5,10),(13,2),(16,2),(18,4),(8,14),(5,12)])
        p('L',[(5,10),(13,2),(15,2),(5,12)])
        l('H',[(5,10),(13,2),(15,2)])
        l('Y',[(7,13),(17,3)])
        l('T',[(8,14),(18,4)])
        l('N',[(9,14),(18,5)])
        l('G',[(8,10),(14,4)])
        l('A',[(9,9),(11,7)])
        # Stepped counterweight.
        p('D',[(19,20),(28,11),(29,12),(29,17),(23,23),(21,23),(19,21)])
        l('T',[(19,20),(28,11)],2)
        l('Y',[(23,16),(28,11)])
        l('L',[(22,21),(28,15)])
        l('G',[(23,21),(28,16)])
        for x,y in ((11,14),(17,8),(18,16),(24,10),(22,19),(27,14)):
            self.dot('Y',x,y)

def tool(self,kind):
    smith=_Smith(self)
    smith.grip(kind)
    getattr(smith,self.name)()
