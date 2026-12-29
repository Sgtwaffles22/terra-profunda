"""Original pixel designs, relief meshes, UV maps and animation strips for The Long Descent.
Run with Python 3 and Pillow. Coordinates are texture pixels in a 32 × 32 working grid.
Letters are physical surfaces shared with the matching armour and cache designs.
"""
from math import sin,cos,pi,floor
from pathlib import Path
from PIL import Image,ImageDraw,ImageColor
import json
import weapon_rigs as rigs
from gear import ASSETS,ROOT,RELICS,FAMILIES,GEAR,PARTS,TAGS,write

# D shell edge, S main plate, L bevel, H polish, T trim, Y reflection,
# G crystal, M crystal rim, A flare, W haft, B bindings, N recess and K silhouette.
PALETTE={
 'verdite':   '344351 748a91 b7c7c1 e8eee1 c06436 ffba6c 55ea96 12866c e7ffaf 704033 c07a42 1c2935 0d141e',
 'rimeguard': '374769 8296b8 d1e6f1 f9fcff 7353b0 cc9bff 50daff 2276bd dfffff 3c345a 9185b2 232940 0e132a',
 'abyssal':   '30264b 50436a 8675a5 c5a9cf c68230 ffe18c df58ff 7c32c2 ffe0ff 432345 916484 1e1734 0e0b20',
 'verdigris': '29424a 517278 97c9ad e9fff1 c77938 ffda82 54e7cb 138d91 e4ffe7 673a26 b96c37 182c3b 0b141c',
 'amber':     '502d2b 945535 d78342 ffd68b bd702c feda69 f55841 9e2931 fff4bf 573427 a56c3e 282133 100e1a',
 'prism':     '34355c 61698c b4b2dd f4f7ff 6d56c9 c09bf8 6cfbe7 168cb4 e8ffff 392c54 7d72a1 1b2144 0d1023',
 'pike':      '393b52 756391 d7e9f6 f9ffff 4977a0 87c9fe b091ff 6249cc fff7ff 393655 8b6ba6 232139 100e22',
 'seam':      '3a3051 574a68 9a8691 e4ccc3 cf5a2a f9bb53 f578ac a93271 fff0b3 542a38 965958 261d33 110d20'
}
COLOURS={f:dict(zip('DSLHTYGM AWBNK'.replace(' ',''),[ImageColor.getrgb('#'+s) for s in row.split()])) for f,row in PALETTE.items()}
DEPTH=dict(zip('DSLHTYGMAWBNK',[2,3,3,3,4,4,5,5,5,2,3,1,1]))
UNIQUE=dict(zip(RELICS,['verdigris','pike','prism','seam']),depth_gauge='amber')
def palette_for(name):
    if name in UNIQUE:return UNIQUE[name]
    if name.endswith('_pattern') and name[:-8] in UNIQUE:return UNIQUE[name[:-8]]
    return {'rime':'rimeguard','ghostglass':'prism','echo':'abyssal','inlay':'amber'}.get(name.split('_')[0],name.split('_')[0])
def mix(a,b,t):return tuple(max(0,min(255,round(x+(y-x)*t))) for x,y in zip(a,b))
def brighten(c,x):return mix(c,(255,251,232) if x>0 else (4,6,24),abs(x))
def rgb(c):return '#%02x%02x%02x'%c

class Sprite:
    def __init__(self,name,frame=0):
        self.name=name;self.frame=frame
        self.family=palette_for(name)
        self.colors=COLOURS[self.family]
        self.mask=Image.new('L',(32,32))
        self.draw=ImageDraw.Draw(self.mask)
        self.artist()
    def sym(self,points):
        return points+[(31-x,y) for x,y in reversed(points)]
    def poly(self,col,pts,mirror=False):
        if mirror:pts=self.sym(pts)
        self.draw.polygon([(round(x),round(y)) for x,y in pts],fill=ord(col) if col else 0)
    def line(self,col,pts,w=1):
        self.draw.line([(round(x),round(y)) for x,y in pts],fill=ord(col),width=w,joint='curve')
    def box(self,col,x,y,r,b):
        self.draw.rectangle((x,y,r,b),fill=ord(col) if col else 0)
    def dot(self,col,x,y,r=0):
        self.box(col,x-r,y-r,x+r,y+r)
    def orb(self,col,x,y,r):
        self.draw.ellipse((x-r,y-r,x+r,y+r),fill=ord(col) if col else 0)
    def gem(self,x,y,r=2,frame='T'):
        for rr,c in [(r+1,frame),(r,'M'),(r-1,'G')]:
            self.poly(c,[(x,y-rr),(x+rr,y),(x,y+rr),(x-rr,y)])
        self.dot('A',x,y-max(0,r-1))
    def artist(self):
        if self.name in GEAR[:27]:
           what=self.name.split('_',1)[1]
           if what in ['boots','helmet','chestplate','leggings']:self.armor(what)
           else:self.tool(what)
        elif self.name=='ghostglass_visor':self.visor()
        elif self.name in ['belay_reel','depth_gauge']:self.dial()
        elif self.name in ('seam_hammer','rift_pike'):self.tool(self.name)
        else:self.component()
    from weapon_icons import tool
    from suit_icons import armor, visor
    from instruments import dial

    def component(self):
        if 'pattern' in self.name:
            self.poly('D',[(5,4),(23,4),(27,8),(27,27),(8,27),(5,24)])
            self.poly('S',[(6,5),(22,5),(26,9),(26,25),(8,25),(6,23)])
            self.box('N',8,7,23,22);self.box('T',4,3,23,6);self.box('Y',5,3,22,3)
            self.box('T',7,24,27,27);self.box('Y',8,24,26,24)
            self.line('T',[(7,7),(7,22),(11,22)])
            self.line('L',[(19,8),(23,8),(23,13)])
            self.line('Y',[(24,24),(24,27)],2)
            if self.name=='inlay_pattern':
                self.gem(15,15,5);self.dot('N',15,15,2);self.dot('A',15,15,1)
            elif self.name=='echo_pattern':
                self.gem(15,15,5)
                self.line('A',[(10,10),(15,15),(20,10)],2)
            elif self.name.startswith('belay'):
                self.orb('Y',15,14,5);self.orb('N',15,14,3);self.dot('G',15,14,1)
                self.line('G',[(20,14),(20,20),(17,20)],2)
            elif self.name.startswith('rift'):
                self.poly('G',[(11,16),(21,9),(17,16),(14,17)])
                self.line('A',[(10,20),(20,10)],2)
            elif self.name.startswith('ghost'):
                self.poly('G',[(9,15),(16,11),(22,15),(16,19)])
                self.dot('N',16,15,2);self.dot('A',16,15,1)
            else:
                self.line('L',[(11,20),(17,14)],3)
                self.line('G',[(13,10),(21,18)],5)
                self.line('Y',[(12,12),(19,19)])
            return
        if self.name=='abyssal_core':
            for i in range(4):
                a=i*pi/2
                self.poly('T',[(15+cos(a+u)*r,15+sin(a+u)*r) for u,r in [(0,14),(.5,9),(.3,4),(-.6,9)]])
                self.line('Y',[(15+cos(a)*13,15+sin(a)*13),(15+cos(a+.45)*9,15+sin(a+.45)*9)],2)
            self.gem(15,15,9,'D');self.gem(15,15,6,'S');self.gem(15,15,3,'T')
        elif self.name=='ghostglass_lens':
            for k,c in enumerate(['D','T','L','M','G']):self.orb(c,15,15,12-k)
            self.poly('M',[(7,15),(15,23),(21,20),(23,13),(18,16),(11,18)])
            self.line('A',[(9,15),(13,10),(17,9)],2);self.line('A',[(18,21),(21,18)])
            self.dot('A',15,14,1)
        else:
            for b in (3,0):
                self.poly('D',[(3,14+b),(15,6+b),(28,12+b),(28,17+b),(16,24+b),(3,18+b)])
                self.poly('T',[(3,16+b),(15,22+b),(28,14+b),(28,16+b),(16,23+b),(3,18+b)])
                self.poly('L',[(3,14+b),(15,5+b),(28,12+b),(16,21+b)])
                self.poly('S',[(7,14+b),(15,8+b),(25,12+b),(16,18+b)])
            self.line('H',[(5,13),(15,6),(24,10)])
            self.line('G',[(8,13),(16,17),(23,12)],2);self.gem(16,12,3)
    def pixels(self):
        data={(x,y):chr(self.mask.getpixel((x,y))) for y in range(32) for x in range(32) if self.mask.getpixel((x,y))}
        marked=dict(data)
        for x,y in data:
            for px,py in ((x-1,y),(x+1,y),(x,y-1),(x,y+1)):
                if 0<=px<32 and 0<=py<32:marked.setdefault((px,py),'K')
        return marked
    def shade(self,frame=0):
        image=Image.new('RGBA',(32,32))
        d=self.pixels()
        phase=sum(map(ord,self.name))%8
        for (x,y),surface in d.items():
            c=self.colors[surface]
            a=d.get((x,y-1),'K');b=d.get((x-1,y),'K')
            f=d.get((x+1,y),'K');g=d.get((x,y+1),'K')
            val=0
            if surface!='K':
                val+=.11*(a!=surface)+.06*(b!=surface)-.17*(f!=surface)-.13*(g!=surface)
                val+=.036*(((x*71+y*23+x*y*19)%7-3)/2)
                val+=(31-x-y)*.004
                if surface in 'GMA':
                    t=sin(2*pi*(frame+phase)/8+.22*(x+y))
                    val+=t*.19+.12
                elif self.name in rigs.TOOLS and surface in 'YTLHS':
                    # One slim reflection along the cutting edge per cycle.
                    wave=(x-y-9*frame+phase*9+36)%72-36
                    val+=.31*max(0,1-abs(wave)/6)
                elif surface in 'YTLHS' and abs((x*2+y+3*phase-frame*10)%80-4)<4:
                    val+=.27*(1-abs((x*2+y+3*phase-frame*10)%80-4)/6)
            image.putpixel((x,y),brighten(c,val)+(255,))
        return image

def sheet():
    sheet=Image.new('RGB',(9*36,5*36),'#252936')
    for i,name in enumerate(GEAR+PARTS):
        x=i%9*36+2;y=i//9*36+2
        img=Sprite(name).shade()
        sheet.paste(img,(x,y),img)
    sheet.resize((sheet.width*4,sheet.height*4),Image.Resampling.NEAREST).save(ROOT/'build/study.png')

def clean(x):
    return int(x) if x==int(x) else round(x,4)
def numbers(*v):return [clean(a) for a in v]
def shape_depth(s,x,y,c):
    if s.name in rigs.TOOLS: return rigs.thickness(s,x,y,c)
    if s.name.endswith('_pattern'):return (.27 if c not in 'GMA' else .582)*.6
    return .27 if DEPTH[c]==1 else .35+DEPTH[c]*.116
def mesh(sprite,extension=0):
    pixels=sprite.pixels()
    source=rigs.articulated(sprite,extension)
    depths={p:shape_depth(sprite,*q,pixels[q]) for p,q in source.items()}
    rects=[]; done=set()
    for p,depth in sorted(depths.items(),key=lambda e:e[0][::-1]):
        if p in done:continue
        x,y=p;x1=x+1;y1=y+1
        u,v=source[p]
        def fits(i,j):
            return ((i,j) not in done and depths.get((i,j))==depth
                    and source[i,j]==(u+i-x,v+j-y))
        while fits(x1,y):x1+=1
        while all(fits(i,y1) for i in range(x,x1)):y1+=1
        done.update((i,j) for i in range(x,x1) for j in range(y,y1))
        d=depth
        # Merge coplanar pixels. Omit fully occluded side faces, including
        # those inside the sliding pike joint. The original UVs travel with it.
        a,b,c,e=u/2,v/2,(u+x1-x)/2,(v+y1-y)/2
        uv={'north':[c,b,a,e],'south':[a,b,c,e]}
        if any(depths.get((x-1,j),0)<depth for j in range(y,y1)):uv['west']=[a,b,a+.5,e]
        if any(depths.get((x1,j),0)<depth for j in range(y,y1)):uv['east']=[c-.5,b,c,e]
        if any(depths.get((i,y-1),0)<depth for i in range(x,x1)):uv['up']=[a,b,c,b+.5]
        if any(depths.get((i,y1),0)<depth for i in range(x,x1)):uv['down']=[a,e-.5,c,e]
        rects.append({'from':numbers(x/2,16-y1/2,8-d),'to':numbers(x1/2,16-y/2,8+d),
               'faces':{side:{'texture':'#surface','uv':numbers(*v)} for side,v in uv.items()}})
    return rects
def transforms(name):
    data={}
    def pose(slot,rot,offset,scale):
        data[slot]={'rotation':rot,'translation':offset,'scale':[scale]*3}
    pose('gui',[0,0,0],[0,0,0],1)
    pose('ground',[0,0,0],[0,2,0],.52)
    pose('fixed',[0,180,0],[0,0,0],.92)
    pose('head',[0,180,0],[0,12,0],.88)
    if name in rigs.TOOLS:
        rigs.display(name,pose)
    else:
        for arm in ['righthand','lefthand']:
            pose('thirdperson_'+arm,[0,-60,0],[0,1.6,0],.53)
            pose('firstperson_'+arm,[0,-28,0],[-1,4,-1.6],.55)
    return data
def strip(name,frames,tick=4):
    path=ASSETS/'textures'/f'{name}.png'
    path.parent.mkdir(parents=True,exist_ok=True)
    img=Image.new('RGBA',(frames[0].width,sum(f.height for f in frames)))
    for i,f in enumerate(frames):img.paste(f,(0,i*f.height))
    img.save(path,optimize=True)
    if len(frames)>1:
        write(path.with_suffix('.png.mcmeta'),{'animation':{'frametime':tick}})
def item_model(name):
    sprite=Sprite(name)
    frames=[sprite.shade(i) for i in range(8)]
    strip('item/'+name,frames,tick=4+sum(map(ord,name))%3)
    strip('item/rest/'+name,[frames[0]])
    parent={'gui_light':'front','ambientocclusion':False,'display':transforms(name),
            'textures':{'particle':'#surface','surface':'descent:item/'+name},'elements':mesh(sprite)}
    base=ASSETS/'models/item'
    (base/'rig').mkdir(parents=True,exist_ok=True)
    (base/'rig'/f'{name}.json').write_text(json.dumps(parent,separators=(',',':'))+'\n')
    prop='descent:motion'
    # A GUI icon takes one quad, including its alpha cutouts. The same art wraps a 3D
    # relief in hand, on the ground and in item frames. Preserve the normal foil pass.
    def wrap(texture,rig=name):
        tex='descent:item/'+texture
        icon={'gui_light':'front','textures':{'particle':tex,'art':tex},'elements':[
             {'from':[0,0,7.99],'to':[16,16,8.01],
              'faces':{'south':{'texture':'#art','uv':[0,0,16,16]}}}]}
        return {'loader':'neoforge:separate_transforms','gui_light':'front',
           'textures':{'particle':tex},
           'base':{'parent':f'descent:item/rig/{rig}','textures':{'surface':tex}},
           'perspectives':{'gui':icon}}
    model=wrap(name)
    model['overrides']=[]
    def variant(label,value,img=None,elements=None):
        rig=name
        if elements:
            rig=label.split('/')[-1]
            child=dict(parent,elements=elements)
            (base/'rig'/f'{rig}.json').write_text(json.dumps(child,separators=(',',':'))+'\n')
        if img:strip('item/'+label,[img])
        write(base/(label+'.json'),wrap(name if not img and elements else label,rig))
        model['overrides'].append({'predicate':{prop:value},'model':'descent:item/'+label})
    if name in rigs.INSTRUMENTS:
        for i in range(1,8):
            stage=Sprite(name,i)
            variant(f'action/{name}_{i}',i/8,stage.shade(i),mesh(stage))
    elif name=='rift_pike':
        for i in range(1,4):
            variant(f'action/{name}_{i}',i/8,elements=mesh(sprite,i))
    elif name=='seam_hammer':
        for i in (1,2):
            hot=frames[0].copy()
            for (x,y),c in sprite.pixels().items():
                if x-y>=-6 and c in 'GMATY':
                    t=(.44 if c in 'GMA' else .19)*i
                    hot.putpixel((x,y),mix(hot.getpixel((x,y))[:3],(255,238,145),t)+(255,))
            variant(f'action/{name}_{i}',i/8,hot)
    variant('rest/'+name,1)
    write(base/(name+'.json'),model)

def cache(name):
    from cache_models import emit
    emit(name,COLOURS[palette_for(name)],brighten,strip)

if __name__=='__main__':
    for name in GEAR+PARTS:item_model(name)
    for n in RELICS:cache(n)
    if (ROOT/'build').is_dir():sheet()
