"""Industrial Depths. Procedural pixel plates, moving assemblies, residents and recipes."""
from market import ROOT,DATA,worker,egg,trade,part,box,paint,item,pixels,element,save
import json

def machinery():
    rotor=part('rotor')
    for y,span in enumerate([11,10,9,7,5,3]):
        box(rotor,'steel' if y%2 else 'bronze',0,-13+2*y,0,span,2,span)
        for side in [-1,1]:
            box(rotor,'brass',side*span/2,-13+2*y,0,2,2,3)
            box(rotor,'cyan' if y==1 else 'iron',0,-13+2*y,side*span/2,2,2,2)
    box(rotor,'polar',0,-1,0,2,2,2)
    paint('cutter')
    for name in ['crown','flywheel']:
        wheel=part('rotor')
        box(wheel,'steel',0,-8,0,5,16,5)
        for i in [-1,1]:
            box(wheel,'brass',i*5,-11,0,2,4,4)
            box(wheel,'teal',0,-11,i*5,4,4,2)
            box(wheel,'cyan',0,-11,i*6,2,2,1)
        box(wheel,'bronze',0,-9,0,9,3,9)
        if name=='crown':box(wheel,'iron',0,-14,0,6,4,6)
        else:box(wheel,'amber',0,-15,0,10,1,2,'hazard')
        paint(name)

def plate(name,color,index):
    def tex(x,y,t):
        d=min(x,y,15-x,15-y)
        if d<1:return '16202e'
        if x in (2,13) and y in (2,13):return 'e9ce99'
        if d==1:return 'ad7041' if y<11 else '634344'
        if name=='roller_belt':
            if x<3 or x>12:return 'be8544'
            v=(y+t*2-int(abs(x-7.5)))%8
            return color if v==0 else '456676' if v<3 else '223545'
        a,b=abs(x-7.5),abs(y-7.5)
        line=[max(a,b),a+b,min(a,b),a+b*.5,abs(a-b),max(a*.75,b),min(a,b)+.4*max(a,b),max(a,b)][index]
        if 3<=line<4.3 or max(a,b)<1.6:return 'fff6bc' if (x+y+t*2)%8<2 else color
        return ['253244','253b4a','334455','224552'][(x*x+y+index)%4]
    pixels('block/'+name,16,16,tex,4)
    e=element
    parts=[e([1,2,1],[15,14,15],'body'),e([0,0,0],[16,2,16],'trim'),e([0,14,0],[16,16,16],'trim')]
    if name in ('drill_rig','tunnel_borer','crown_drive','rotary_head'):
        parts=[e([0,0,0],[16,3,16],'trim'),e([1,3,1],[15,9,15],'body')]
        if name=='rotary_head':parts=[e([1,14,1],[15,16,15],'trim')]
        elif name!='crown_drive':
            for x in [0,13]:
                for z in [0,13]:parts.append(e([x,2,z],[x+3,15,z+3],'trim'))
            if name=='tunnel_borer':
                for z in [0,14]:parts.append(e([1,11,z],[15,14,z+2],'body'))
    if name=='roller_belt':
        parts=[e([0,0,0],[16,5,16],'body'),e([0,0,0],[2,7,16],'trim'),e([14,0,0],[16,7,16],'trim')]
        for y in [3,11]:parts.append(e([2,5,y],[14,6,y+1],'trim'))
    if name=='workshop':
        for x in (0,13):parts.append(e([x,1,0],[x+3,15,3],'trim'))
        parts.append(e([4,4,0],[12,11,1],'body'))
    if name=='shaft_brace':
        parts.append(e([0,2,5],[16,14,11],'body'))
    if name=='landing_gate':
        parts=[e([0,0,14],[2,16,16],'trim'),e([14,0,14],[16,16,16],'trim')]
    for mode in [0,1]:
        suffix='_active' if mode else ''
        texname=name+suffix
        if not mode:pixels('block/'+name+'_idle',16,16,lambda x,y,t:tex(x,y,0))
        shapes=list(parts)
        if name=='landing_gate' and not mode:
            for y in [2,11]:shapes.append(e([2,y,14],[14,y+3,16],'body'))
            for x in [4,7,10]:shapes.append(e([x,4,14.4],[x+1,11,15.6],'trim'))
        elif name=='landing_gate':
            for x in (2,12):shapes.append(e([x,0,14],[x+2,16,16],'body'))
        if name in ('drill_rig','tunnel_borer','crown_drive') and not mode:
            shapes.append(e([5,9,5],[11,16,11],'body'))
        ref='descent:block/'+name+('' if mode or name in ('landing_gate','shaft_brace','crown_drive') else '_idle')
        save(ROOT,'models/block/'+texname,dict(parent='minecraft:block/block',textures=dict(body=ref,particle=ref,trim='descent:block/lift_gold'),elements=shapes))
    state={}
    if name in ('shaft_brace','crown_drive'):state['']={'model':'descent:block/'+name}
    else:
        for rot,d in enumerate(['north','east','south','west']):
            for on,v in enumerate(['false','true']):
                key='facing='+d+(','+('open' if name=='landing_gate' else 'lit')+'='+v)
                state[key]={'model':'descent:block/'+name+('_active' if on else ''),'y':90*rot}
    save(ROOT,'blockstates/'+name,{'variants':state})
    if name!='rotary_head':
        save(ROOT,'models/item/'+name,{'parent':'descent:block/'+name})
        template='lift_winch' if name=='crown_drive' else 'lift_station'
        save(DATA,'loot_table/blocks/'+name,json.loads((DATA/('loot_table/blocks/'+template+'.json')).read_text().replace(template,name)))

def supplies():
    def dial(x,y,t):
        u,v=x-7,y-6;r=u*u+v*v
        if r<36:
            if r>25:return 'c98848'
            if abs([u,v,u-v,u+v][t])<1:return '96fff8'
            return '245060' if r<14 else '17283b'
        if x in range(6,9) and y>10:return 'f8bb4b' if y in (11,14) else '543042'
    def bill(x,y,t):
        if 2<x<13 and 0<y<15:
            if (x-10)**2+(y-11)**2<6:return 'f8c25a' if t==1 else 'ac3c39'
            if x in (3,12) or y in (1,14):return '744432'
            if 4<x<11 and y in (4,6,8):return '294956'
            return 'ffe1a5'
    item('ore_scanner',dial,4);item('waybill',bill,4)
    keys=dict(I='iron_ingot',C='copper_ingot',P='piston',D='diamond_pickaxe',B='barrel',R='redstone',H='hopper',A='andesite',S='string',L='leather',T='torch',K='compass',G='gold_ingot',F='blast_furnace',W='paper',E='emerald',X='descent:deepsteel_ingot',M='descent:machine_plate',U='descent:drill_rig',Q='create:shaft',O='create:cogwheel')
    for name,count,pattern in [
        ('shaft_brace',16,['ICI','ATA','ICI']),('landing_gate',2,['ICI','IRI']),
        ('roller_belt',6,['LLL','IRI','CCC']),('drill_rig',1,['IPI','CBC','IDI']),
        ('tunnel_borer',1,['XMX','PUP','XHX']),('ore_scanner',1,[' R ','CKC',' G ']),
        ('workshop',1,['IHI','CFC','IBI']),('waybill',1,['WEW',' S ']),
        ('crown_drive',1,['IQI','COC','IXI'])]:
        defs={c:{'item':keys[c] if ':' in keys[c] else 'minecraft:'+keys[c]} for c in sorted(set(''.join(pattern))-{' '})}
        recipe=dict(type='minecraft:crafting_shaped',category='misc',pattern=pattern,key=defs,result=dict(id='descent:'+name,count=count))
        if name=='crown_drive':recipe['neoforge:conditions']=[dict(type='neoforge:mod_loaded',modid='create')]
        save(DATA,'recipe/'+name,recipe)

if __name__=='__main__':
    for i,(n,c) in enumerate(zip(['machinist','mining_foreman'],['73fcdd','ffb241'])):
        worker(n,10+i);trade(n,c);egg(n,c,i+3)
    machinery()
    for i,(name,color) in enumerate(zip('drill_rig tunnel_borer roller_belt workshop landing_gate shaft_brace crown_drive rotary_head'.split(),'8adeef ff7932 55f6df ffc364 fd8c34 ffce67 77ffed ffea73'.split())):plate(name,color,i)
    supplies()
