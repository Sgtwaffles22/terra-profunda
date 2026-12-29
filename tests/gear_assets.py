"""Validate shipped equipment assets and textures. Run with Python 3 and Pillow."""
import io
import json
from pathlib import Path
import sys
import zipfile
from PIL import Image

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
from gear import GEAR,PARTS,RELICS,FAMILIES
ASSETS='assets/descent/'
DATA='data/descent/'
DIALS={'belay_reel','depth_gauge'}
ACTIONS={'rift_pike':3,'seam_hammer':2,'belay_reel':7,'depth_gauge':7}
HELD=set(ACTIONS)|{tier+'_'+kind for tier in FAMILIES
                   for kind in ('sword','pickaxe','axe','shovel','hoe')}
SIDES={'west':(-1,0),'east':(1,0),'up':(0,-1),'down':(0,1)}
DISPLAYS={'gui','ground','head','fixed'}|{f'{v}person_{h}hand'
            for v in ['first','third'] for h in ['left','right']}


def connected(label,cells):
    # Every relief spans z=8. A shared pixel edge gives real face contact,
    # unlike touching corners or separated pieces with overlapping bounds.
    unseen=set(cells)
    todo=[unseen.pop()]
    while todo:
        x,y=todo.pop()
        for dx,dy in SIDES.values():
            p=x+dx,y+dy
            if p in unseen:
                unseen.remove(p)
                todo.append(p)
    assert not unseen,(label,'detached pixels',len(unseen))


def relief(label,rig,ink,extension=0):
    # Reconstruct the exported relief from its actual front UVs. One depth
    # per projected cell rules out overlapping cuboids and coincident fronts.
    assert set(rig['display'])==DISPLAYS,label
    height,uv,faces={},{},{}
    limit=16+max(0,extension-1)*.5
    for e in rig['elements']:
        x,y,z0=e['from']
        a,b,z1=e['to']
        assert 0<=x<a<=limit and 0<=y<b<=limit and 0<=z0<8<z1<=16,label
        assert 'rotation' not in e and abs(z0+z1-16)<1e-5,label
        f=e['faces']
        assert {'north','south'}<=set(f)<=set(SIDES)|{'north','south'},label
        u,v,U,V=f['south']['uv']
        assert (U-u,V-v)==(a-x,b-y),label
        assert f['north']['uv']==[U,v,u,V],label
        assert all((t*2)%1==0 for t in (x,y,a,b,u,v)),label
        edges={'west':[u,v,u+.5,V], 'east':[U-.5,v,U,V],
               'up':[u,v,U,v+.5], 'down':[u,V-.5,U,V]}
        for side,face in f.items():
            if side in edges:
                assert face['uv']==edges[side],(label,'misaligned edge',side)
            assert face['texture']=='#surface' and not face.get('rotation'),label
            assert all(0<=t<=16 for t in face['uv']),label
        for i in range(int(2*x),int(2*a)):
            for j in range(32-int(2*b),32-int(2*y)):
                p=i,j
                assert p not in height,(label,'overlap',p)
                height[p]=z1-8
                uv[p]=int(2*(u-x))+i,int(2*(v+b))-32+j
                faces[p]=f.keys()
    assert set(uv.values())==ink,(label,'texture coverage')
    if not extension:
        assert all(p==q for p,q in uv.items()),(label,'UV offset')
    # A taller pixel must close the exposed edge, including at the socket.
    for (x,y),h in height.items():
        for side,(dx,dy) in SIDES.items():
            if height.get((x+dx,y+dy),0)<h:
                assert side in faces[x,y],(label,'open edge',x,y,side)
    return height,uv


def check_pike(base,moving,uv,step):
    # The grip stays fixed. The head advances on both axes, with the two
    # narrow neck rows repeated once per step to keep solid face contact.
    joint={(19,10),(20,11),(21,12),(20,10),(21,11)}
    expected={}
    for x,y in base:
        delta=step if x-y>=9 else 0
        expected[x+delta,y-delta]=x,y
    for k in range(step):
        for x,y in joint:
            expected[x+k,y-k]=x,y
    assert uv==expected,('rift_pike','incorrect head or grip travel',step)
    assert moving=={p:base[q] for p,q in expected.items()},('rift_pike','relief changed',step)
    connected('rift_pike_'+str(step),moving)


def check_dial(name,step,heights,texture):
    # The tip must move in both the texture and the solid model, in order.
    reel=name=='belay_reel'
    positions=([(18,9),(20,13),(18,17),(14,19),(10,17),(8,13),(10,9),(14,7)] if reel
               else [(10,20),(9,17),(10,13),(13,11),(17,11),(20,13),(21,17),(20,20)])
    threshold=1.4 if reel else .8
    for i,(x,y) in enumerate(positions):
        raised=sum(heights[a,b]>threshold for a in range(x-1,x+2) for b in range(y-1,y+2))
        assert (raised>=(9 if reel else 5))==(i==step),(name,'incorrect relief',step,i)
    r,g,b,_=texture.getpixel(positions[step])
    assert (g>r and b>r if reel else r>g>b and r>=180),(name,'unlit tip',step)


def check_hammer(cold,warm,hot,ink):
    # Heat should progress toward yellow along the head, leaving the grip alone.
    def distance(pixel):
        return sum(abs(a-b) for a,b in zip(pixel,(255,238,145)))
    changes=0
    for p in ink:
        pixels=[im.getpixel(p) for im in (cold,warm,hot)]
        if len(set(pixels))==1:continue
        a,b,c=map(distance,pixels)
        assert p[0]-p[1]>=-6 and a>b>c,('seam_hammer','bad heating sequence',p)
        changes+=1
    assert changes>=50,'seam_hammer missing heat'


def check_model(model,label,rig,texture):
    tex='descent:item/'+texture
    assert model['loader']=='neoforge:separate_transforms',label
    assert model['base']['parent']=='descent:item/rig/'+rig,label
    assert model['base']['textures']['surface']==model['textures']['particle']==tex,label
    gui=model['perspectives']['gui']
    assert gui['textures']['art']==tex,label
    quad,=gui['elements']
    assert quad['faces']=={'south':{'texture':'#art','uv':[0,0,16,16]}},label


jar=Path(sys.argv[1]) if len(sys.argv)>1 else ROOT/'build/the-long-descent-1.21.1-3.8.2.jar'
with zipfile.ZipFile(jar) as z:
    def obj(name):return json.loads(z.read(ASSETS+name+'.json'))
    def png(name):
        im=Image.open(io.BytesIO(z.read(ASSETS+'textures/'+name+'.png')))
        return im.convert('RGBA')
    def strip(name,size=32):
        im=png(name)
        assert im.size==(size,size*8),name
        meta=json.loads(z.read(ASSETS+'textures/'+name+'.png.mcmeta'))
        assert 1<=meta['animation']['frametime']<=20
        frames=[im.crop((0,y,size,y+size)) for y in range(0,8*size,size)]
        assert len({x.tobytes() for x in frames})==8,name
        return frames
    def occupied(im):
        return {(p%32,p//32) for p,v in enumerate(im.getchannel('A').tobytes()) if v}
    assert len(set(GEAR))==32 and len(set(GEAR+PARTS))==42
    lang=obj('lang/en_us')
    assert len(HELD)==19 and HELD<=set(GEAR)
    art=set()
    silhouettes=set()
    boxes=0
    for name in GEAR+PARTS:
        assert lang['item.descent.'+name]
        full=strip('item/'+name)
        art.add(full[0].tobytes())
        ink=occupied(full[0])
        for frame in full:assert occupied(frame)==ink,name
        mesh=obj('models/item/rig/'+name)
        heights,_=relief(name,mesh,ink)
        boxes+=len(mesh['elements'])
        if name in HELD:
            connected(name,ink)
            assert all(0<x<31 and 0<y<31 for x,y in ink),(name,'clipped edge')
            assert len(set(heights.values()))>=4,(name,'flat relief')
            silhouettes.add(frozenset(ink))
        if name in DIALS:check_dial(name,0,heights,full[0])
        model=obj('models/item/'+name)
        check_model(model,name,name,name)
        actions=[('action/'+name+'_'+str(i),i/8) for i in range(1,ACTIONS.get(name,0)+1)]
        assert model['overrides']==[{'model':'descent:item/'+label,'predicate':{'descent:motion':value}}
                                    for label,value in actions+[('rest/'+name,1)]],name
        rest=obj('models/item/rest/'+name)
        check_model(rest,name,name,'rest/'+name)
        still=png('item/rest/'+name)
        assert still.size==(32,32) and still.tobytes()==full[0].tobytes(),name
        images=[]
        for i,(label,_) in enumerate(actions,1):
            pike=name=='rift_pike'
            rig=name if name=='seam_hammer' else name+'_'+str(i)
            check_model(obj('models/item/'+label),label,rig,name if pike else label)
            if not pike:
                image=png('item/'+label)
                assert image.size==(32,32) and occupied(image)==ink,label
                images.append(image)
            if rig!=name:
                moving=obj('models/item/rig/'+rig)
                assert moving['display']==mesh['display'],label
                stage,uv=relief(label,moving,ink,i if pike else 0)
                boxes+=len(moving['elements'])
                if pike:check_pike(heights,stage,uv,i)
                else:check_dial(name,i,stage,image)
        if images:
            assert len({img.tobytes() for img in [full[0]]+images})==len(images)+1,name
        if name=='seam_hammer':check_hammer(full[0],*images,ink)
    assert len(art)==42 and len(silhouettes)==19
    # Distinct, grounded, non-fighting cuboids, viewed from any side. Checking the
    # final JSON catches errors in the exporter as well as in the source designs.
    profiles=set()
    for key in RELICS:
        strip('block/'+key+'_cache',64)
        model=obj('models/block/'+key+'_cache')
        elements=model['elements']
        assert 20<=len(elements)<=48
        assert sum(len(e['faces']) for e in elements)<=220
        assert DATA+'loot_table/blocks/'+key+'_cache.json' in z.namelist()
        assert model['textures']['stone']=='descent:block/'+key+'_cache'
        shape=obj('blockstates/'+key+'_cache')
        assert shape['variants']['']['model']=='descent:block/'+key+'_cache'
        profile=[]
        links=[set() for _ in elements]
        floor=set()
        for i,e in enumerate(elements):
            a,b=e['from'],e['to']
            assert all(m<=x<y<=n for m,x,y,n in zip([1,0,2],a,b,[15,12,14]))
            if a[1]==0:floor.add(i)
            assert e['faces'] and 'rotation' not in e
            for face in e['faces'].values():
                assert face['texture']=='#stone'
                u,v,U,V=face['uv']
                assert 0<=u<U<=16 and 0<=v<V<=16
            for j,f in enumerate(elements[:i]):
                c,d=f['from'],f['to']
                overlap=[min(b[k],d[k])-max(a[k],c[k]) for k in range(3)]
                if min(overlap)>=0 and sum(t>0 for t in overlap)>=2:
                    links[i].add(j)
                    links[j].add(i)
                if min(overlap)>0:
                    for k,(neg,pos) in enumerate([('west','east'),('down','up'),('north','south')]):
                        for label,x,y in [(neg,a[k],c[k]),(pos,b[k],d[k])]:
                            if label in e['faces'] and label in f['faces']:
                                assert abs(x-y)>.001,(key,label,i,j,'overlapping faces')
        for _ in elements:floor=floor.union(*(links[i] for i in floor))
        assert len(floor)==len(elements),(key,'unattached pieces',set(range(len(elements)))-floor)
        for x in range(2,30):
            profile.append(max([e['to'][1] for e in elements if e['from'][0]<=(x+.5)/2<e['to'][0]],default=0))
        profiles.add(tuple(profile))
    assert len(profiles)==4
    worn=[n for n in z.namelist() if n.startswith(ASSETS+'textures/models/armor/') and n.endswith('.png')]
    assert len(worn)==7
    for path in worn:
        assert Image.open(io.BytesIO(z.read(path))).size==(256,128)
    assert not any(n.startswith(('visual/','harness/','testtiming/','testfield/','testmod/','probe/')) for n in z.namelist())
    print(f'PASS gear art · 42 unique models and sprite strips · 19 held silhouettes and motion checks · {boxes} cuboids · 7 worn layers · 4 caches')
