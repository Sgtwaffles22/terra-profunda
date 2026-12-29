"""Small, naturally lit treasure cases. One baked block model and one animated atlas per find.
All coordinates use the existing Reliquary shape, 1..15 by 0..12 by 2..14.
The outer panels are readable from either side of a ledge.
"""
from math import pi, sin
from PIL import Image, ImageDraw
from gear import write, ASSETS, RELICS

# Each 8x8 swatch supplies one material. Larger inlays share a consistent pixel pitch.
SWATCHES='KND SLHTY MWBG A'.replace(' ','')
FACES=(('west','east'),('down','up'),('north','south'))
TILES={key:((i%8)*8,(i//8)*8,8,8) for i,key in enumerate(SWATCHES)}
TILES.update(case=(0,16,32,16),side=(32,16,24,16),plate=(0,32,16,16),
             glass=(16,32,16,16),drum=(32,32,24,16),cap=(0,48,32,16),vent=(32,48,24,16),
             bolt=(56,16,8,8),catch=(56,24,8,8))
def atlas(name,c,brighten,k):
    belay=name=='belay_reel';pike=name=='rift_pike';seer=name=='ghostglass_visor'
    top='W' if belay else 'S' if pike else 'D'
    img=Image.new('RGB',(64,64),c['K'])
    phase=k*pi/4
    for key,(u,v,w,h) in TILES.items():
        grid=Image.new('L',(w,h),ord(key if len(key)==1 else 'D'))
        p=ImageDraw.Draw(grid)
        def r(t,x,y,a,b):p.rectangle((x,y,a,b),fill=ord(t))
        def ln(t,pts,weight=1):p.line(pts,fill=ord(t),width=weight)
        def border(cols):
            for i,t in enumerate(cols):
                r(t,i,i,w-i-1,h-i-1)
        def rivet(x,y):
            r('K',x-1,y-1,x+1,y+1);r('L' if pike else 'Y',x-1,y-1,x,y)
        if key=='case' or key=='side':
            border('KSN'+top)
            if belay:
                for y in [6,10]:
                    r('N',3,y,w-4,y);r('B',3,y+1,w-4,y+1)
            elif pike:
                for x in range(4,w-3,5):
                    ln('D',[(x-2,12),(x+3,3)],2)
                    ln('L',[(x-1,12),(x+4,3)])
            elif seer:
                for x in range(4,w-3,4):
                    r('K',x,3,x+2,12);r('M',x+1,5,x+1,10);r('G',x+1,5,x+1,6)
            else:
                r('K',2,7,w-3,10);r('M',2,8,w-3,9)
                for x in range(4,w-4,5):r('D',x,6,x+1,11)
            for x in [2,w-3]:
                for y in [2,h-3]:rivet(x,y)
        elif key=='plate':
            border('KSTN')
            r('T',3,1,12,1)
            if belay:
                r('Y',5,3,10,12);r('T',3,5,12,10);r('M',4,4,11,11)
                r('G',5,5,10,10);r('N',7,7,8,8);r('A',5,5,7,6)
            elif pike:
                for i in range(5):r('L' if i>2 else 'G',7-i,3+i,8+i,4+i)
                r('G',7,6,8,12);r('A',7,4,8,7)
            elif seer:
                r('M',3,5,12,10);r('G',4,6,11,9);r('A',6,5,9,10);r('N',7,6,8,9)
            else:
                r('G',3,4,12,7);r('A',4,4,11,5);r('Y',7,8,8,12)
        elif key=='glass':
            border('NSM')
            for y in range(2,14):
                for x in range(2,14):
                    dx=x-7.5;dy=y-7.5
                    if dx*dx+dy*dy<=32:r('A' if x+y<12 else 'G',x,y,x,y)
            if belay:
                r('D',5,5,10,10);r('T',6,6,9,9);r('N',7,7,8,8)
            if seer:
                r('N',6,4,9,11);r('K',7,3,8,12)
            r('A',4,5,7,6)
        elif key=='drum':
            r('T',0,0,23,15)
            for x in range(0,24,4):
                r('N',x,0,x,15);r('Y',x+1,0,x+1,15)
                for y in range(0,16,4):
                    ln('B',[(x+1,y+2),(x+3,y)])
        elif key=='cap':
            border('KSTN')
            for s in [0,1]:
                for i in range(4):
                    x=5+i*2 if s==0 else 26-i*2
                    r('L' if i<2 else 'M',x,3+i,x,12-i)
        elif key=='vent':
            border('KSDN')
            for x in range(4,21,4):
                r('K',x,3,x+2,12);r('M',x,4,x+1,11);r('G',x,5,x+1,8)
        elif key=='bolt':
            border('DSTY');r('H',2,2,4,3)
        elif key=='catch':
            border('NKTM');r('G',3,2,4,5);r('A',3,2,4,3)
        for y in range(h):
            for x in range(w):
                t=chr(grid.getpixel((x,y)))
                value=((x*31+y*73+x*y*17+v)%13-6)*.008
                if len(key)>1:
                    def diff(i,j):return not (0<=i<w and 0<=j<h) or grid.getpixel((i,j))!=ord(t)
                    value+=.11*diff(x,y-1)+.08*diff(x-1,y)-.11*diff(x,y+1)-.07*diff(x+1,y)
                else:
                    value+=.13*(x==0)+.16*(y==0)-.16*(y==h-1)-.11*(x==w-1)
                    value+=.095*(x+y<6)-.08*(x+y>9)
                if t in 'GMA':
                    value+=.27+.23*sin(phase-.25*x+.14*y)
                    if name=='seam_hammer':value+=.10*sin(phase*2+.52*x)
                elif t in 'YTLH':
                    value+=.09*max(0,sin(phase-.36*x-.19*y))**6
                img.putpixel((u+x,v+y),brighten(c[t],value))
    return img

def cases(name):
    pieces=[]
    # All exterior panels use the same local axes. Front and back read the same way round.
    def block(bounds,side,top=None,front=None):
        x,y,z,X,Y,Z=bounds
        assert 1<=x<X<=15 and 0<=y<Y<=12 and 2<=z<Z<=14,bounds
        pieces.append(((x,y,z),(X,Y,Z),(side,top or side,front or side)))
    def pair(bounds,*textures,axis=0):
        block(bounds,*textures)
        mirror=list(bounds)
        mirror[axis]=round(16-bounds[axis+3],4);mirror[axis+3]=round(16-bounds[axis],4)
        block(tuple(mirror),*textures)
    def band(y,Y,mat,inset=.25,top=None):
        block((1+inset,y,2+inset,15-inset,Y,14-inset),mat,top)
    if name=='belay_reel':
        # Copper winding drum spanning a pair of tall bearings, in a strapped hardwood case.
        band(0,1.15,'D',.42,'B')
        block((1.6,1.15,2.65,14.4,6.55,13.35),'side','W','case')
        band(6.55,7.35,'T',.39,'Y')
        band(7.35,7.79,'N',.62,'case')
        for x in (1.18,12.8):
            block((x,.42,2.25,x+2.02,6.5,13.75),'D','S')
            block((x-.1,5.5,2.16,x+2.12,6.42,13.84),'T','Y')
            block((x-.08,.10,2.1,x+2.1,1.65,13.90),'S','L')
            for y in [2.01,4.1]:
                pair((x+.54,y,2.08,x+1.46,y+.94,2.29),'N','Y','bolt',axis=2)
        pair((1.76,7.46,4.18,4.30,9.04,11.82),'S','L')
        pair((2.08,9.04,5.28,3.94,11.35,10.72),'D','T')
        pair((1.49,8.51,6.23,2.13,10.96,9.77),'plate','Y','T')
        pair((3.94,7.82,5.1,4.77,11.5,10.9),'S','Y','T')
        pair((4.0,11.5,5.83,4.71,12,10.17),'Y')
        block((4.77,7.84,5.92,11.23,11.29,10.08),'D','drum','drum')
        block((4.79,8.59,5.49,11.21,10.56,10.51),'T','drum','drum')
        block((4.78,11.29,6.76,11.22,11.8,9.24),'T','drum')
        block((7.47,8.78,5.33,8.53,11.93,10.67),'M','G','G')
        pair((5.43,2.61,2.26,10.57,7.67,2.84),'T','Y','plate',axis=2)
        pair((6.38,3.6,2,9.62,6.75,2.26),'D','T','glass',axis=2)
        pair((1,2.33,5.9,1.50,5.19,10.1),'vent','L','D')
    elif name=='rift_pike':
        # Recessed belly and high bevels. A long crystal spear sits in the channel along the ridge.
        band(0,1,'N',.57,'S')
        band(1,1.57,'T',.07,'L')
        block((1.88,1.57,2.78,14.12,6.39,13.22),'side','D','case')
        band(6.39,6.89,'M',.44,'G')
        band(6.89,7.74,'S',.34,'L')
        band(7.74,8.48,'T',.63,'Y')
        block((2.10,8.48,4.02,13.90,9.34,11.98),'S','D','cap')
        block((2.6,9.34,5.25,13.4,9.92,10.75),'T','cap','S')
        for x in (1.29,12.05):
            block((x,1.49,2.41,x+2.66,6.71,13.59),'vent','L','S')
            block((x+.76,1.59,2.05,x+1.9,5.82,13.95),'D','Y','L')
            block((x+.91,2.77,2,x+1.75,5.34,14),'T','Y','G')
            block((x+.12,7.67,3.04,x+2.54,9.11,12.96),'L','H','L')
            block((x+.44,9.11,3.75,x+2.22,10.33,5.2),'T','H','L')
            block((x+.44,9.11,10.8,x+2.22,10.33,12.25),'T','H','L')
        pair((5.52,3.64,2,10.48,8.6,2.92),'D','Y','plate',axis=2)
        pair((7.22,2.21,2.33,8.78,3.64,3.12),'S','T','M',axis=2)
        block((2,9.9,7.24,13.96,10.81,8.76),'Y','T','L')
        block((2.34,10.81,6.82,3.34,11.44,9.18),'D','H','L')
        block((3.34,10.81,7.59,8.21,11.26,8.41),'L','G')
        block((8.21,9.92,5.53,9.52,11.30,10.47),'S','H','L')
        block((9.52,9.94,6.32,11.18,11.56,9.68),'T','L')
        block((11.18,9.97,7.02,12.85,11.68,8.98),'S','G')
        block((8.26,11.28,7.52,11.9,12,8.48),'G','A')
    elif name=='ghostglass_visor':
        # Dark optical instrument housing, four pale pillars and a stepped double lens.
        band(0,.98,'D',.59,'L')
        band(.98,1.6,'T',.19,'Y')
        block((1.94,1.6,3.02,14.06,7.81,12.98),'vent','T','case')
        for x in (1.16,12.91):
            for z in (2.27,11.6):
                block((x,.45,z,x+1.93,8.42,z+2.13),'S','L','L')
                block((x+.28,2.21,z-.14,x+1.65,7.47,z+2.27),'M','Y','G')
                block((x+.18,8.42,z+.3,x+1.75,9.64,z+1.83),'L','G')
                block((x+.52,9.64,z+.65,x+1.41,10.5,z+1.48),'M','A')
        band(7.81,8.47,'T',.7,'Y')
        block((3.4,8.47,3.24,12.6,9.29,12.76),'D','T')
        block((4.05,9.29,4.03,11.95,10.02,11.97),'M','G')
        block((4.55,10.02,4.6,11.45,10.76,11.4),'S','L')
        block((5.2,10.76,5.4,10.8,11.53,10.6),'D','glass')
        block((6.1,11.53,6.36,9.9,12,9.64),'M','glass')
        pair((3.41,3.04,2.67,12.59,7.65,3.12),'T','L','S',axis=2)
        pair((4.71,2.1,2.4,11.29,8.7,3.11),'D','Y','plate',axis=2)
        pair((5.37,2.75,2,10.63,8.04,2.4),'M','G','glass',axis=2)
        pair((1.49,2.16,4.22,2.14,7.04,11.78),'vent','Y','T')
        pair((1.0,3.0,6.62,1.49,6.14,9.38),'glass','L','M')
    else:
        # Broad steel hammer vault with a furnace glow below the lip, inset anvil and thick feet.
        assert name=='seam_hammer'
        band(0,1.1,'N',.38,'T')
        band(1.1,1.86,'T',.76,'Y')
        block((2.62,1.86,3.11,13.38,6.16,12.89),'vent','N','case')
        pair((1.28,.11,2.24,4.73,3.19,13.76),'D','S','bolt')
        pair((1.98,3.19,2.78,4.19,6.67,13.22),'S','T','vent')
        band(6.16,6.79,'M',1.24,'G')
        band(6.79,7.84,'K',.67,'T')
        band(7.84,9.62,'S',.24,'D')
        pair((1,6.98,2,4,10.54,14),'side','L','T')
        pair((1.32,10.54,2.57,3.64,11.27,13.43),'T','Y')
        pair((1.46,7.26,3.14,3.45,10.55,12.86),'D','S')
        pair((5.6,3.66,2.04,10.4,8.54,3.16),'T','Y','plate',axis=2)
        pair((6.76,1.41,2.09,9.24,3.66,3.23),'S','L','catch',axis=2)
        pair((1.68,3.61,4.33,2.28,6.32,11.67),'vent','T','D')
        block((4,9.62,3.0,12,10.16,13),'D','cap')
        block((7.18,10.12,5.9,8.82,11.05,12.29),'T','Y','D')
        block((7.52,11.05,6.85,8.48,11.49,12.18),'M','G')
        block((4.48,10.16,4.11,11.52,11.84,7.29),'L','T','M')
        pair((4.22,10.32,3.89,5.37,12,7.53),'T','Y','S')
        block((6,11.84,4.7,10,12,6.69),'G','A')
    return pieces

def emit(name,palette,brighten,strip):
    key=name+'_cache'
    strip('block/'+key,[atlas(name,palette,brighten,k) for k in range(8)],tick=4)
    boxes=cases(name)
    elements=[]
    for i,(lo,hi,tex) in enumerate(boxes):
        faces={}
        for axis,pair in enumerate(FACES):
            uv_axes=[j for j in range(3) if j!=axis]
            for sign,side in enumerate(pair):
                plane=(lo,hi)[sign][axis]
                # Remove faces fully inside another piece and smaller coplanar patches.
                hidden=False
                for j,(a,b,_) in enumerate(boxes):
                    if i==j:continue
                    if not all(a[t]<=lo[t] and b[t]>=hi[t] for t in uv_axes):continue
                    if (a[axis]<=plane<b[axis] if sign else a[axis]<plane<=b[axis]):
                        hidden=True
                        break
                if hidden:continue
                u,v,w,h=TILES[tex[axis]]
                faces[side]={'texture':'#stone','uv':[u/4,v/4,(u+w)/4,(v+h)/4]}
        if faces:
            element={'from':[round(x,4) for x in lo],'to':[round(x,4) for x in hi],'faces':faces}
            if tex[2] in ('plate','glass','catch','G') or tex[0]=='glass':element['shade']=False
            elements.append(element)
    tex='descent:block/'+key
    write(ASSETS/'models/block'/(key+'.json'),{'textures':{'stone':tex,'particle':tex},'elements':elements})
    print(name,len(elements),'boxes',sum(len(e['faces']) for e in elements),'faces')
