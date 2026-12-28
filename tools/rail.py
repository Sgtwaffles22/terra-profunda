"""Generate the railway expansion from the settlement rig and original pixel palettes."""
from market import ROOT,DATA,worker,egg,trade,part,box,paint,item,pixels,element,save
from creatures import parts
import json
jobs='train_conductor station_master quartermaster construction_worker industrial_engineer railway_guard'.split()
foes='tunnel_crawler scrap_golem rail_stalker iron_colossus'.split()
blocks='horizontal_borer track_layer crusher industrial_smelter depot builders_yard rail_signal rail_switch call_button warehouse freight_platform tunnel_lining tunnel_lamp'.split()
colors='59ede0 ffb562 76e0fe ff6e29 52efda f9ba4a ff3923 85c9eb 68ffc8 f5cd71 ff8e54 b5c8be ffe779'.split()
def outfit(id):
    i=(jobs+foes).index(id)
    color=['royal','teal','moss','amber','rust','shell','steel','iron','garnet','bronze'][i]
    lit=['cyan','sun','sun','polar','cyan','polar','fire','ember','fire','fire'][i]
    for b in parts['body']['boxes']:
        if b['paint'][1]=='chevron':b['paint']=(color,'chevron')
    face,body,tool,token='face','body','tool','token'
    if i<9:
        for key in (tool,token):parts[key]['boxes'].clear()
    if i<6:
        box(face,color,0,-8,0,10,3,10)
        box(face,'brass',0,-7,-4,10,1,6)
        box(face,lit,0,-8,-5,3,2,1)
        for s in [-1,1]:box(body,'brass',s*2,-5,-3.6,1,6,1)
        if i in (0,1):
            box(face,color,0,-10,0,9,2 if i==0 else 4,9)
            box(body,'cloth',0,-6,-4,2,4,1)
            box(tool,'canvas' if i==0 else 'steel',0,0,-1,5,6,1)
            box(tool,lit,0,-1,-2,3,1,1)
            box(token,'bronze',0,0,0,2,7,2)
            box(token,lit,0,-4,0,4,4,4)
            box(token,'steel',0,-6,0,5,1,5)
        elif i==2:
            box(tool,'moss',0,0,-1,7,9,2)
            box(tool,'brass',0,0,-2,7,1,1)
            box(token,'oak',0,0,-2,7,7,7)
            box(token,'brass',0,0,-2,2,8,8)
        elif i in (3,4):
            for x in [-3,3]:box(body,'amber',x,-4,-4,2,8,1,'hazard')
            box(tool,'oak',0,0,0,2,10,2)
            box(tool,'iron',0,-5,0,4,4,7 if i==3 else 4)
            box(token,'steel',0,0,-1,5,5,4)
            box(token,lit,0,0,-3,3,2,1)
        else:
            box(tool,'steel',0,-2,0,2,13,2)
            box(tool,'polar',0,-9,0,3,4,3)
            box(token,color,0,0,-2,8,12,2)
            box(token,'amber',0,1,-3,7,4,1,'hazard')
    elif i==7:
        for s in (-1,1):
            box(body,'steel',s*5,-6,0,5,11,9)
            box(body,'amber',s*5,-6,-5,4,4,1,'hazard')
        box(body,'bronze',0,-4,-4,8,7,3)
        box(body,'fire',0,-4,-6,4,3,1)
        for a in [token,tool]:
            box(a,'iron',0,0,0,7,7,7)
            box(a,'bronze',0,0,-4,6,4,2)
    elif i==8:
        for s in (-1,1):
            box(face,'garnet',s*3,-9,1,3,6,3)
            box(face,'fire',s*3,-10,-1,1,3,1)
        for a in [token,tool]:
            for x in [-2,0,2]:box(a,'iron',x,2,-2,1,6,1)
    else:
        box(face,'bronze',0,-9,0,12,4,11)
        box(face,'amber',0,-10,-6,10,2,1,'hazard')
        box(body,'steel',0,-6,5,11,13,4)
        wheel=part('turbine',body,(0,-6,-5))
        box(wheel,'fire',0,0,0,5,5,2)
        for s in (-1,1):
            box(wheel,'brass',s*4,0,0,3,2,1)
            box(wheel,'brass',0,s*4,0,2,3,1)
            box(body,'iron',s*8,-9,0,6,5,9)
            box(body,'amber',s*8,-9,-5,6,3,1,'hazard')
def crawler():
    hull=part('hull',pivot=(0,16,0))
    box(hull,'basalt',0,0,0,11,7,15)
    for z in [-5,0,5]:box(hull,'steel',0,-2,z,12,5,3)
    head=part('jaw',hull,(0,0,-7))
    box(head,'rust',0,1,-1,10,6,5)
    for s in [-1,1]:
        box(head,'fire',3*s,0,-4,3,2,1)
        box(head,'bone',3*s,4,-4,2,5,2)
    for i in range(8):
        s=1 if i%2 else -1
        leg=part('foot'+str(i),hull,(5*s,0,i//2*4-6))
        box(leg,'garnet',3*s,0,0,7,2,2)
        box(leg,'iron',6*s,3,0,2,8,2)
        box(leg,'ember',6*s,7,0,2,2,2)
    paint('tunnel_crawler')
def motor(freight):
    hull=part('hull')
    color='rust' if freight else 'teal'
    box(hull,'steel',0,-5,0,15,4,33)
    box(hull,color,0,-8,0,16,2,33)
    for z in (-11,10):
        axle=part('axle'+str(z),hull,(0,-3,z))
        for s in [-1,1]:
            box(axle,'iron',s*6,0,0,3,6,6)
            box(axle,'brass',s*7,0,0,2,2,7)
    for s in [-1,1]:
        box(hull,color,s*7,-11,0,2,5,30)
        box(hull,'brass',s*7,-14,0,2,1,30)
        box(hull,'bronze',0,-11,15*s,16,7,3)
        box(hull,'amber',0,-9,16*s,15,3,2,'hazard')
        box(hull,'sun',0,-14,17*s,5,3,1)
        if freight:
            box(hull,'oak',0,-15,s*7,12,14,13)
            for v in [-4,4]:box(hull,'iron',v,-15,s*7,2,15,14)
        else:
            for v in [-6,6]:box(hull,'brass',v,-23,s*13,1,26,1)
    if not freight:
        box(hull,'teal',0,-37,0,16,2,30)
        box(hull,'cyan',0,-35,0,4,1,23)
        box(hull,'garnet',0,-14,-9,12,10,3)
    paint('freight_motor' if freight else 'passenger_motor')
def cage(n):
    # Shared one-bay geometry, expanded horizontally by the renderer.
    hull=part('hull')
    color='teal' if n==3 else 'rust'
    box(hull,'steel',0,-2,0,16,4,16)
    box(hull,color,0,-34,0,16,2,16)
    box(hull,'sun',0,-33,0,7,1,8)
    box(hull,'enamel',0,-18,7.5,16,30,1)
    for s in [-1,1]:
        box(hull,'bronze',s*7.5,-18,0,1,30,16)
        for y in (-6,-28):
            box(hull,'brass',s*7,-18+(y+18),0,1,2,15)
            box(hull,'cyan',0,y,6.8,14,1,1)
        gate=part('door'+str(s))
        box(gate,color,s*4,-18,-7.4,8,29,1)
        box(gate,'amber',s*4,-8,-7.6,7,4,1,'hazard')
        for a in (1,4,7):box(gate,'brass',s*a,-19,-7.5,1,27,1)
        box(gate,'cyan',s*2,-19,-7.7,1,4,1)
    cargo=part('pallets')
    for x in (-4,4):
        box(cargo,'oak',x,-14,0,6,20,13)
        box(cargo,'iron',x,-14,0,2,21,14)
    paint('cage'+str(n))
def wheel():
    r=part('disc')
    box(r,'steel',0,0,0,8,8,3)
    box(r,'cyan',0,0,2,3,3,2)
    for s in [-1,1]:
        box(r,'brass',5*s,0,0,5,4,4)
        box(r,'iron',0,5*s,0,4,5,4)
        box(r,'amber',0,6*s,2,3,3,2,'hazard')
        box(r,'amber',6*s,0,2,3,3,2,'hazard')
    paint('roadheader')
def casing(name,i):
    def plate(x,y,t):
        a,b=x-7.5,y-7.5
        if min(x,15-x,y,15-y)<1:return '0e1823'
        if abs(a)==6.5 or abs(b)==6.5:return 'b57d43'
        if abs(a)==5.5 and abs(b)==5.5:return 'ffce87'
        glyph=[abs(a)+abs(b),abs(a),abs(a+b*.6),abs(a)-abs(b)*.45,abs(b),abs(a-b),max(abs(a),abs(b)),abs(a-b*.5),abs(a)+abs(b),abs(a),abs(b),abs(a-b),max(abs(a),abs(b))][i]
        if abs(glyph-3)<1 or abs(a)+abs(b)<2:return 'fffed9' if (x+y+t*2)%8<=1 else colors[i]
        if i==6 and abs(a)<3:return colors[i] if active else '38df93'
        return ['20313f','293f4f','243547','223749'][(x*y+i+y)%4]
    e=element
    shapes=[e([1,1,1],[15,15,15],'plate'),e([0,0,0],[16,2,16],'band'),e([0,14,0],[16,16,16],'band')]
    if name in ('horizontal_borer','track_layer','crusher','industrial_smelter'):
        for x in (0,13):shapes.append(e([x,2,0],[x+3,14,4],'band'))
        shapes.append(e([4,4,0],[12,12,2],'plate'))
        if i==0:
            for x in (3,10):shapes.append(e([x,0,4],[x+3,6,15],'steel'))
        if i==1:shapes.append(e([3,2,0],[13,5,16],'steel'))
        if i==2:
            for x in (3,7,11):shapes.append(e([x,3,0],[x+2,13,2],'steel'))
        if i==3:shapes.append(e([3,6,0],[13,9,1],'band'))
    elif name in ('warehouse','freight_platform','builders_yard'):
        for x in (2,12):shapes.append(e([x,0,0],[x+2,16,16],'band'))
        for y in (3,11):shapes.append(e([0,y,0],[16,y+1,16],'steel'))
        shapes.append(e([5,5,0],[11,11,2],'plate'))
    elif name=='call_button':
        shapes=[e([2,0,10],[14,16,16],'steel'),e([3,1,9],[13,15,11],'band'),e([4,4,6],[12,12,10],'plate')]
    elif i>=11:shapes=[e([0,0,0],[16,16,16],'plate')]
    else:
        for x in (0,14):shapes.append(e([x,1,0],[x+2,15,16],'steel'))
        shapes.append(e([3,3,0],[13,13,2],'plate'))
    variants={}
    for active in range(1 if i>=11 else 2):
        model=name+('_on' if active else '')
        pixels('block/'+model,16,16,plate,4 if active or i==12 else 1)
        ref='descent:block/'+model
        save(ROOT,'models/block/'+model,dict(parent='minecraft:block/block',textures=dict(plate=ref,particle=ref,band='descent:block/lift_gold',steel='descent:block/lift_iron'),elements=shapes))
        if i>=11:variants['']=dict(model='descent:block/'+model)
        else:
            for angle,d in enumerate(['north','east','south','west']):
                variants['facing='+d+',lit='+str(bool(active)).lower()]=dict(model='descent:block/'+model,y=angle*90)
    save(ROOT,'blockstates/'+name,dict(variants=variants))
    save(ROOT,'models/item/'+name,{'parent':'descent:block/'+name})
    if i<11:save(DATA,'loot_table/blocks/'+name,json.loads((DATA/'loot_table/blocks/lift_station.json').read_text().replace('lift_station',name)))
def recipes():
    def icon(x,y,t):
        a,b=abs(x-7.5),abs(y-7.5)
        if max(a,b)<6 or max(a,b)<8 and min(a,b)<2:
            if a+b<3:return '77faf9'
            return 'fac962' if (x+y+t)%4==0 else 'af5724' if min(a,b)>2 else '344654'
    def ticket(x,y,t):
        if 0<x<15 and 3<y<12:
            if x==10 and y%2:return '5d4029'
            return '79eed3' if x==t*3+2 or y==6 else 'c38542' if y in (4,11) else 'ffe3a6'
    item('gearbox_upgrade',icon,4);item('rail_pass',ticket,4)
    keys=dict(I='iron_ingot',C='copper_ingot',G='gold_ingot',S='stone_bricks',H='hopper',R='redstone',P='piston',B='barrel',L='lantern',W='paper',T='rail',Q='quartz',F='blast_furnace',A='andesite',X='descent:deepsteel_ingot',M='descent:machine_plate',D='descent:drill_rig',U='descent:track_layer')
    for name,pattern in zip(blocks[:11]+['gearbox_upgrade','rail_pass'],['XMX/PDP/XUX','ITI/CHC/PRP','IPI/SHS/IBI','XFX/IHI/CBC','ILI/CTC/IRI','SPS/CBC/SIS',' L /CRC/ S ','ITI/PRP/CCC',' C / R / I ','III/HBH/CCC','XIX/HBH/ICI','XGX/GMG/XGX','WTW/ G ']):
        defs={c:{'item':keys[c] if ':' in keys[c] else 'minecraft:'+keys[c]} for c in sorted(set(pattern)-set(' /'))}
        save(DATA,'recipe/'+name,dict(type='minecraft:crafting_shaped',category='misc',pattern=pattern.split('/'),key=defs,result=dict(id='descent:'+name,count=1)))
    tag=DATA.parent/'minecraft/tags/block/mineable/pickaxe.json'
    data=json.loads(tag.read_text())
    for k in blocks:
        if 'descent:'+k not in data['values']:data['values'].append('descent:'+k)
    tag.write_text(json.dumps(data,indent=2)+'\n')
if __name__=='__main__':
    for i,id in enumerate(jobs+foes):
        if i==6:crawler()
        else:worker(id,[0,1,3,2,1,4,6,7,8,9][i],outfit)
        if i<6:trade(id,colors[i])
        egg(id,colors[i],i+5)
    for i,name in enumerate(blocks):casing(name,i)
    recipes();motor(False);motor(True);cage(3);cage(5);wheel()

def words():
    path=ROOT/'lang/en_us.json'
    lang=json.loads(path.read_text())
    for n in jobs+foes+blocks+['gearbox_upgrade','rail_pass','rail_motor']:
        name={'depot':'Rail Depot','builders_yard':"Builder's Yard",'horizontal_borer':'Horizontal Tunnel Borer','rail_motor':'Rail Motor'}.get(n,n.replace('_',' ').title())
        kind='block' if n in blocks else 'entity' if n in jobs+foes+['rail_motor'] else 'item'
        lang[kind+'.descent.'+n]=name
        if n in jobs+foes:lang['item.descent.'+n+'_spawn_egg']=name+' Spawn Egg'
        if n in jobs:lang['descent.shop.'+n]=name+'  •  %s'
    lang['descent.lift.platform']='Provide two freight platforms, cargo and enough space to unload'
    for a,n in zip(['cabin3','cabin5','bulk3','bulk5'],[3,5,3,5]):
        lang['descent.lift.'+a+'.hint']=f'{n} × {n} enclosed '+('passenger cabin' if a.startswith('c') else 'freight lift • up to nine stacks')
    lang['descent.guide.chapter4']='Railways'
    for key,name,body in [
        ('railworks','Railway towns','Follow the rails north of the market. Ride west to a smaller town or clear the collapsed east line to reach a ruined factory. Watch for ambushes.'),
        ('hcut','Borer assembly','Side view\n   Vertical shaft\n   Crown Drive\n   Borer  > > cuts\n\nFace the cut at rail level. Load tracks and braces. Use an empty hand to pick the size and start.'),
        ('tracklay','Track layers','Use Create track with Create. Otherwise use rails and coal. Load one brace per cut in the borer. A Track Layer skips digging and needs a clear, solid bed.'),
        ('motors','Rail depots','Side view\n Store  Depot\n         air\n         air\n         rail\n\nFace the next depot. Use for a ride. Sneak to ship. The journal maps your trips.'),
        ('traffic','Rail traffic','Power a signal under the rail to hold a shuttle. A switch below a junction turns right on power. Face it along the incoming line. Keep the route loaded.'),
        ('linehaul','Freight cycle','Place a Warehouse beside each depot. Freight runs every 600 ticks. Incoming loads stay until restocked. Power the depot to pause automatic runs.'),
        ('pallet','Heavy lifts','Center the door on a station. Clear 3x3 or 5x5 ahead. For Load fit a Freight Platform behind each stop. With Create power a winch under the start.'),
        ('projects','Town projects',"Use a Builder's Yard. Supply 16 stone bricks, 4 iron ingots and 6 bread per stage. Clear space ahead for builders. Supply and demand change prices."),
        ('ruins','Iron Colossus','The east works lie beyond rubble. Avoid the steam ring and dodge the charge when its plates fall. Defeat the guardian before rebuilding the factory.')]:
        lang['descent.guide.'+key]=name;lang['descent.guide.'+key+'.body']=body
    path.write_text(json.dumps(lang,indent=2)+'\n')
    for key,name,desc,icon in [
        ('railway','First Track','Lay track with a powered machine','horizontal_borer'),
        ('train','All Aboard','Reach another depot by train','rail_pass'),
        ('builder','Room to Grow','Complete a settlement building','builders_yard'),
        ('iron_colossus','Last Shift','Defeat the Iron Colossus','gearbox_upgrade')]:
        save(DATA,'advancement/'+key,dict(parent='minecraft:adventure/root',criteria=dict(complete=dict(trigger='minecraft:impossible')),display=dict(icon=dict(id='descent:'+icon),title=name,description=desc,frame='challenge' if key=='iron_colossus' else 'goal')))
if __name__=='__main__':words()
