"""Generate settlement lanterns, trade stationery and original articulated character rigs."""
import json, random, struct,zlib
from pathlib import Path
from creatures import ROOT, PALETTE, GLOW, part, box, paint
from lifts import element,save,model
DATA=ROOT.parents[1]/'data/descent'
TOWNS="miners_outpost crystal_haven ironforge_city frosthold ember_citadel forgotten_capital".split()
JOBS="miner engineer blacksmith cartographer settlement_guard deep_merchant".split()
RAID="hollowed ironbound_raider ashen_legion iron_sovereign".split()
INK=['f5b844','d580ff','fa8138','72deff','ff5133','58f5c9']
ACC=['fdc255','4fdec4','ff7942','bada69','83bfff','d49cff','51e6c7','ffc04e','f34c2e','ff800a']
def pixels(path,w,h,func,frames=1):
    def chunk(k,v):
        return struct.pack('>I',len(v))+k+v+struct.pack('>I',zlib.crc32(k+v))
    out=bytearray()
    for t in range(frames):
        for y in range(h):
            out.append(0)
            for x in range(w):
                c=func(x,y,t)
                out.extend(bytes.fromhex(c+'ff' if c else '00000000'))
    path=ROOT/'textures'/(path+'.png')
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h*frames,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(out))+chunk(b'IEND',b''))
    if frames>1:Path(str(path)+'.mcmeta').write_text('{"animation":{"frametime":5}}\n')
def item(name,func,frames=1):
    pixels('item/'+name,16,16,func,frames)
    save(ROOT,'models/item/'+name,{'parent':'minecraft:item/generated','textures':{'layer0':'descent:item/'+name}})
def egg(name,tint,pattern):
    def draw(x,y,t):
        r=((x-7.5)/(5.4+.11*(y-7)))**2+((y-8)/7.4)**2
        if r>1:return None
        if r>.73:return '17202d'
        if abs(y-10)<2 or (x*5+y*3+pattern)%11<3:return '795038' if y>11 else '29394a'
        if x+y==10 or x==5 and y<=6:return 'fff5cf'
        if y==9 and x in (6,9):return 'ffffff'
        return tint
    item(name+'_spawn_egg',draw)
def lantern(name,tint,i):
    def face(x,y,t):
        u,v=abs(x-7.5),abs(y-7.5)
        if max(u,v)>6:return 'a97540' if min(u,v)>5 else '263745'
        line=[u+v,u*1.4+v*.72,max(u,v),min(u,v)+.4*max(u,v),abs(u-v)+v*.7,u*.65+v*1.2][i]
        if 4<=line<=5 or max(u,v)<2:return 'fff9c8' if (t+y)%6<2 else tint
        return '18323c' if x%3 else '14232b'
    pixels('block/'+name,16,16,face,6)
    e=element
    parts=[e([.5,.5,.5],[15.5,15.5,15.5],'crest'),e([0,0,0],[16,1,16],'band'),e([0,15,0],[16,16,16],'band')]
    for x in [0,14]:
        for z in [0,14]:parts.append(e([x,1,z],[x+2,15,z+2],'band'))
    save(ROOT,'models/block/'+name,dict(parent='minecraft:block/block',textures=dict(crest='descent:block/'+name,band='descent:block/lift_gold',particle='descent:block/'+name),elements=parts))
    save(ROOT,'blockstates/'+name,{'variants':{'':{'model':'descent:block/'+name}}})
    save(ROOT,'models/item/'+name,{'parent':'descent:block/'+name})
    save(DATA,'loot_table/blocks/'+name,json.loads((DATA/'loot_table/blocks/lift_station.json').read_text().replace('lift_station',name)))
def trade(name,color):
    def screen(x,y,t):
        edge=min(x,y,275-x,165-y)
        if edge<0:return None
        if edge<5:return ['101824','935531','f7cc78','74442a','12242a'][edge]
        if x in (99,100):return 'ad7044'
        if y<17:return '162128'
        if x<100 and y>128:
            if abs(x-50)+abs(y-144)<10:return color
            if y==144:return '996739'
        if x>=107 and x<=269 and (83<=y<=136 or 141<=y<=158):
            v=(y-(83 if y<140 else 141))%18
            return '536775' if v==0 or (x-107)%18==0 else '16222c'
        for sx in [136,162,220]:
            if max(abs(x-sx-7.5),abs(y-44.5))<10:
                return '172129' if max(abs(x-sx-7.5),abs(y-44.5))<9 else color
        if 188<=x<=207 and (y in (44,45) or 206-x==abs(y-45) and x>=200):return color
        return '243342' if x>100 else '192632'
    pixels('gui/shop_'+name,276,166,screen)
def art():
    for i,city in enumerate(TOWNS):lantern(city+'_lantern',INK[i],i)
    for i,job in enumerate(JOBS+RAID):
        egg(job,ACC[i],i)
        if i<6:trade(job,ACC[i])
    def relic(n):
        def pixel(x,y,t):
            u,v=abs(x-7.5),abs(y-7.5)
            if n==0:
                if not 1<=x<=14 or not 2<=y<=13:return None
                if x in (1,14,5,10) or y in (2,13):return '905034'
                if abs(x-9)==abs(y-7) and u<4 and v<3:return 'bd3c26'
                return 'ffdc96' if x<6 or x>10 else 'dbb174'
            if n==3:
                if abs(x+y-15)>1+(2 if x>=8 else 0):return None
                if x<=7:return 'a66333' if x%3 else 'ffcb67'
                return 'ff8930' if (x*2+y+t)%5==0 else '94abbe' if y%2 else '343d51'
            if n==4 and (v>6 or u>5 and y>6 or u<2 and y<5):return None
            if n==1 and u+v>7 or n==2 and max(u,v)>6:return None
            if n!=2 and u+v<4:return 'fff8b4' if (x+y+t)%4==0 else 'ff7d23'
            return 'ecaa42' if int(u+v)%5==1 else '536073' if x+y<14 else '242d42'
        return pixel
    for i,n in enumerate(['survey_chart','sovereign_core','machine_plate','drill_lance','sovereign_plate']):
        item(n,relic(i),4 if i in (1,3,4) else 1)

if __name__=='__main__':art()

PALETTE.update(sand='73392b ca7953 f9c693',umber='39141c 8e4534 d78753',lime='344733 719853 edce74',
               moss='152d24 314e3d 719466',royal='271647 653e95 b777d4',azure='163260 305999 83adc8',
               rust='52132d a63826 fa8c44',wax='90602c eabb78 fff2ba',whisker='272433 6b5a62 a28d77')

def worker(id,i,customize=None):
    gear=['denim','teal','rust','moss','azure','royal','soot','steel','garnet','iron','teal','umber'][i]
    trim=['bronze','brass','steel','leather','iron','brass','iron','bronze','brass','brass','steel','brass'][i]
    gem=['sun','cyan','fire','sun','polar','cyan','cyan','ember','fire','fire','cyan','sun'][i]
    wide=i in (2,4,7,9,11)
    w=12 if i==9 else 10 if wide else 8
    hips=part('hips',pivot=(0,13,0))
    body=part('body',hips,(0,-1,0))
    face=part('face',body,(0,-9,0))
    box(hips,'leather',0,-.5,0,w,3,6)
    box(hips,trim,0,-.4,-3.1,3,2,1)
    box(body,gear,0,-5,0,w,9,6,'chevron')
    box(body,trim,0,-8,0,w+1,2,7)
    box(body,trim,-w/4,-4,-3,2,6,1)
    box(body,gem,w/4,-6,-3.3,2,2,1)
    for name,s in [('l',1),('r',-1)]:
        leg=part('leg'+name,hips,(2.22*s,0,0))
        box(leg,'steel' if wide else 'denim',0,4,0,4,8,4)
        box(leg,trim,0,6,-1.8,4,3,2)
        box(leg,'leather' if i<6 else 'coal',0,9,-.5,4,4,6)
        box(leg,trim,0,9,-3.1,4,1,1)
        arm=part('arm'+name,body,((w/2+2.1)*s,-8,0))
        box(arm,gear,0,2.5,0,4,6,4)
        box(arm,trim,0,.5,0,5,3,5)
        hand=part('hand'+name,arm,(0,5,0),(-.24,0,0))
        box(hand,'leather',0,2,0,4,5,4)
        box(hand,trim,0,.7,0,4,1,5)
        box(hand,'coal',0,4,0,4,2,4)
    tool=part('tool','handr',(0,3,-2))
    token=part('token','handl',(0,4,-2))
    box(face,'sand' if i in (0,3) else 'umber' if i in (1,2) else 'coal',0,-3.8,0,8,8,7)
    for s in [-1,1]:
        box(face,'soot',2*s,-4,-3.3,3,2,1)
        box(face,gem if i>=4 else 'bone',s*1.6,-3.8,-3.9,1,1,1)
        box(face,trim,s*4,-3,.5,1,3,3)
    if i<4:
        box(face,'umber',0,-2.5,-3.5,2,2,2)
        box(face,'whisker' if i in (0,3) else 'coal',0,-.7,-3.4,6,2,1)
    if i in (0,1,3,6):
        box(body,'leather',0,-4.5,4,8,9,4)
        box(body,trim,0,-6,6,8,2,1)
        for x in (-3,3):box(body,trim,x,-4.5,6,1,9,1)
    if i in (0,6):
        box(face,'bronze' if i==0 else 'iron',0,-7,0,9,3,8)
        box(face,trim,0,-5.6,-1,10,1,10)
        box(face,'steel',0,-7,-4,4,3,2)
        box(face,gem,0,-7,-5,2,2,1)
        if i==6:
            for s in [-1,1]:box(body,'glacier',s*3,-10,4,2,9 if s==1 else 6,2)
            box(face,'basalt',0,-1.7,-3.4,8,3,2)
    if i==1:
        box(face,'teal',0,-7,.6,9,3,8)
        for s in [-1,1]:
            box(face,'brass',2*s,-5,-4.1,4,3,2)
            box(face,'cyan',2*s,-5,-5,2,2,1)
        box(body,'bronze',3,-8,5,2,10,2)
    if i==2:
        box(body,'leather',0,-2,-3.5,8,12,1)
        box(body,'brass',0,-1,-4.1,6,2,1)
        box(face,'coal',0,-7,0,9,2,8)
        box(face,'rust',0,-6,0,9,1,8)
        box(face,'coal',0,-.3,-3,6,3,2)
        box(face,'coal',0,1,-3,4,2,2)
    if i==3:
        box(face,'moss',0,-7,0,8,3,8)
        box(face,'lime',0,-6,0,12,1,11)
        box(face,'wax',4,-9,.4,1,6,2)
        box(face,'brass',-2,-3.6,-4.1,3,3,1)
        box(face,'ice',-2,-3.6,-4.6,2,2,1)
        for x in (-3,0,3):box(body,'wax',x,-7,5,2,9,2)
    if i in (4,7,8):
        box(face,trim,0,-7,0,9,4,8)
        box(face,trim,0,-1,-3,8,3,2)
        box(face,'steel',0,-3,-4,1,5,1)
        if i==4:
            box(face,'azure',0,-10,1,2,3,7)
            box(face,'polar',0,-10,-3,2,2,1)
        else:
            for s in [-1,1]:
                horn=part('horn'+str(s),face,(s*4,-6,0),(0,0,s*.42))
                box(horn,trim,0,-2,0,2,5,2)
                box(horn,gem,0,-5,0,1,2,1)
    if i==5:
        box(face,gear,0,-7,-.5,10,4,10)
        for s in [-1,1]:box(face,gear,4*s,-3,0,2,7,9)
        box(face,'royal',0,-1,-4,8,3,2)
        box(face,'brass',0,-6.3,-5.3,4,2,1)
        box(face,gem,0,-6.3,-5.86,2,2,1)
    if i in (4,5,8):
        cape=part('cape',body,(0,-8,3.7),(.15,0,0))
        box(cape,gear,0,9,0,w+1,18,1)
        box(cape,trim,0,17,0,w+1,2,2)
    if i==9:
        box(face,'iron',0,-7,0,10,3,9)
        box(face,'fire',0,-3.7,-4,7,1,1)
        for x in range(-3,4,2):box(face,'steel',x,-1.3,-4,1,3,1)
        for s in (-1,1):
            box(body,'bronze',s*4,-10,4,3,13,3)
            box(body,'coal',s*4,-16,4,4,2,4)
        for j in range(3):
            plate=part('plate'+str(j),body)
            box(plate,'bronze' if j==2 else 'steel',0,-2.4-2.6*j,-3.6,12,3,2,'hazard' if j==2 else 'chevron')
            box(plate,'fire',0,-2.4-2.6*j,-4.2,4,1,1)
        for drill in [tool,token]:
            for depth in range(5):
                d=7-depth
                box(drill,'brass' if depth%2 else 'iron',0,depth*2,0,d,2,d)
                box(drill,'ember',0,depth*2,-d/2,2,1,1)
    elif i==10:
        box(face,'steel',0,-8,0,9,2,9)
        box(face,'bronze',0,-9,0,7,1,7)
        box(face,'teal',0,-4,-4,9,3,2)
        for s in (-1,1):
            box(face,'cyan',s*2,-4,-5,2,1,1)
            box(body,'bronze',s*3,-6,4,2,9,3)
            box(body,'cyan',s*3,-10,4,2,2,2)
        box(body,'leather',0,-3,-3,7,10,2)
        box(tool,'bronze',0,0,0,2,10,2)
        for s in (-1,1):box(tool,'steel',s*2,-6,0,2,5,2)
        box(tool,'brass',0,-5,0,5,2,2)
        cog=part('ratchet',token)
        for s in (-1,1):
            box(cog,'brass',s*3,0,0,2,3,2)
            box(cog,'brass',0,s*3,0,3,2,2)
        box(cog,'bronze',0,0,0,6,6,2)
        box(cog,'cyan',0,0,-1,2,2,1)
    elif i==11:
        box(face,'brass',0,-7,0,11,3,10)
        box(face,'rust',0,-9,0,9,2,8)
        box(face,'iron',0,-7,-5,5,4,2)
        box(face,'sun',0,-7,-6.5,3,2,1)
        box(face,'whisker',0,-1,-4,8,4,3)
        box(face,'umber',0,1,-4,6,3,2)
        for s in (-1,1):box(body,'amber',s*3,-5,-3.5,2,9,1,'hazard')
        box(tool,'bronze',0,0,0,2,15,2)
        box(tool,'steel',0,-7,0,4,4,11)
        box(tool,'brass',0,-7,-6,4,4,2)
        box(token,'leather',0,0,0,6,8,2)
        box(token,'canvas',0,0,-1,5,6,1)
        box(token,'sun',0,-3,-2,3,1,1)
    elif i==3:
        box(tool,'wax',0,0,-1,7,8,1)
        box(tool,'moss',0,0,-1.55,4,4,1)
        for s in [-1,1]:box(tool,'canvas',0,4*s,-1,8,2,2)
        box(token,'bronze',0,0,0,3,5,3)
    elif i==5:
        box(tool,'brass',0,-2,0,1,17,1)
        box(tool,'royal',0,-10,0,4,4,4)
        box(tool,'cyan',0,-11,-1,2,4,2)
    else:
        box(tool,'leather',0,0,0,1,11 if i!=4 else 21,1)
        if i in (0,6):
            box(tool,trim,0,-5,0,2,2,10)
            for s in [-1,1]:box(tool,'bone',0,-4,5*s,2,2,2)
        elif i==1:
            box(tool,trim,0,-4,0,2,2,5)
            for s in (-1,1):box(tool,trim,0,-6,2*s,2,3,1)
        elif i in (2,7):box(tool,'iron',0,-5,0,4,4,8,'hazard' if i==7 else '')
        else:
            box(tool,trim,0,-5,0,2,1,6)
            box(tool,'ice' if i==4 else 'fire',0,-9,0,1,8,2)
    if i in (0,5,6):
        box(token,'brass',0,1,0,1,3,1)
        box(token,gem,0,4,0,3,4,3)
        for y in (2,6):box(token,trim,0,y,0,4,1,4)
    if i in (4,7,8):
        box(token,gear,0,0,-2,7,12,2,'chevron')
        box(token,trim,0,0,-3,2,12,1)
        box(token,gem,0,0,-3.5,4,3,1)
    if i in (1,2):
        box(token,'brass',0,1,0,5,2,3)
        box(token,gem,0,0,0,3,1,2)
    if customize:customize(id)
    paint(id)

if __name__=='__main__':
    for i,id in enumerate(JOBS+RAID):worker(id,i)

def plate(x,y,t):
    if y<16:return None
    if (x<16 or x>55):return None
    if 20<=x<=27 and 20<=y<=31:
        v=abs(x-23.5)+abs(y-24.5)
        if v<2:return 'ffe092'
        if v<4:return 'e26426'
    if y in (20,21,30) or x in (19,28,44,47):return 'c88639'
    return '26354b' if (y+x//4)%4 else '526683'
if __name__=='__main__':pixels('models/armor/sovereign_layer_1',64,32,plate)
