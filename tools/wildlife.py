"""Art source for the three cave species, bloom growth stages and edible fruit."""
from market import ROOT, DATA, part, box, paint, egg, pixels, item, element, save
import json

def insect():
    body=part('body','',(0,20,0))
    box(body,'bronze',0,0,0,3,3,6)
    box(body,'sun',0,0,3,3,3,3)
    face=part('head',body,(0,0,-3))
    box(face,'teal',0,0,0,4,4,3)
    for i,s in enumerate((-1,1)):
        box(face,'cyan',s,-.5,-1.5,1,2,1)
        box(face,'brass',2*s,-3,0,1,3,1)
        wing=part('wing'+str(i),body,(s,0,0))
        box(wing,'teal',s*4,0,-1,8,1,6)
        box(wing,'cyan',s*5,-.35,-1,4,1,3)
        box(wing,'sun',s*6,-.6,-1,1,1,1)
        box(wing,'enamel',s*3,0,4,5,1,4)
        box(wing,'polar',s*4,0,6,2,1,2)
    paint('lantern_moth')

def beast(hunt):
    base,trim,light=('midnight','garnet','ember') if hunt else ('umber','lime','cyan')
    y=14 if hunt else 12
    body=part('body','',(0,y,0))
    box(body,base,0,0,0,10 if hunt else 14,8 if hunt else 11,18)
    head=part('head',body,(0,-1,-8))
    box(head,base,0,0,-3,9,7,7)
    box(head,'soot',0,1,-7,6,4,3)
    for i in range(4):
        w=8-i if hunt else 16
        box(body,trim,0,-4-i%2,-6+4*i,w,3,4)
        box(body,light,0,-5-i%2,-6+4*i,w-3,2,1)
        s=1 if i%2 else -1
        leg=part('leg'+str(i),body,(s*(4 if hunt else 5),1,-6 if i<2 else 6))
        box(leg,base,0,3,0,4,6,5)
        box(leg,trim,0,6,0,3,5,3)
        box(leg,'soot',0,22-y,-1,4,2,5)
    for s in [-1,1]:
        box(head,light,s*3,-1,-6.5,2,1,1)
        if hunt:
            box(head,'bone',s*2,4,-8,1,4,1)
            box(head,trim,s*4,-4,-2,2,5,3)
        else:
            box(head,'bone',s*5,-3,-4,3,6,3)
            box(head,'brass',s*5,-6,-2,3,2,6)
            box(head,light,s*5,-7,1,2,2,2)
    tail=part('tail',body,(0,-2,8),(-.25,0,0))
    box(tail,base,0,0,5 if hunt else 2,3,3,10 if hunt else 4)
    box(tail,light,0,0,10 if hunt else 4,2,2,3)
    paint('gloam_stalker' if hunt else 'shale_grazer')

def garden():
    name='lantern_bloom'
    for age in range(3):
        def face(x,y,t):
            if abs(x-7.5)+abs(y-7.5)<age*2+1:
                return 'ffffad' if (t+y)%5<2 else '7ffadd'
            return ['164144','236257','438963','2e7562'][(x*x+3*y+x*y)%4]
        stem=name+str(age)
        pixels('block/'+stem,16,16,face,5)
        elements=[element([0,0,0],[16,10,16],'leaf'),element([4-age,10,4-age],[12+age,12+2*age,12+age],'leaf')]
        for x in [0,12]:
            for z in [0,12]:elements.append(element([x,10,z],[x+4,15-age,z+4],'leaf'))
        save(ROOT,'models/block/'+stem,dict(parent='minecraft:block/block',textures=dict(leaf='descent:block/'+stem,particle='descent:block/'+stem),elements=elements))
    save(ROOT,'blockstates/'+name,{'variants':{'age='+str(a):{'model':'descent:block/'+name+str(a)} for a in range(3)}})
    save(ROOT,'models/item/'+name,{'parent':'descent:block/'+name+'2'})
    save(DATA,'loot_table/blocks/'+name,json.loads((DATA/'loot_table/blocks/lift_station.json').read_text().replace('lift_station',name)))
    def fruit(x,y,t):
        if 1<y<6 and abs(x-8)<y-1:return '42765b'
        r=(x-7.5)**2+(y-9)**2
        if r<31:return '173a44' if r>21 else ('fff8a1' if (y+t)%6<2 else '61dfbb')
    item('lumen_pod',fruit,6)
    for i,(name,tint) in enumerate(zip(['lantern_moth','shale_grazer','gloam_stalker'],['65eeef','92c665','ef412c'])):
        egg(name,tint,i)

if __name__=='__main__':
    insect()
    beast(False)
    beast(True)
    garden()
