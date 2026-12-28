"""Abyss vault runes. The bars on each outer key count its place in the chord."""
from market import ROOT, DATA, pixels, item, element, save
import json

def vault():
    n='abyss_seal'
    for i in range(8):
        def face(x,y,t):
            rim=min(x,y,15-x,15-y)
            if rim==0:return '161327'
            if rim==1:return 'ae7138' if i!=4 else '524560'
            u,v=abs(x-7.5),abs(y-7.5)
            if i<4:
                on=5<u+v<7 or u+v<1+i
            else:
                on=x in ([7,8] if i==5 else [5,6,9,10] if i==6 else [4,5,7,8,10,11] if i==7 else []) and 4<=y<=11
            if on:return 'fffbce' if (y+t)%8<2 else ['7e73bf','4edade','ffb03a','fa71a5','352745','4edade','ffb03a','fa71a5'][i]
            return ['241739','30244c','272040'][(x*y+x)%3]
        key=n+str(i)
        pixels('block/'+key,16,16,face,8)
        slab=element
        pieces=[slab([1,1,1],[15,15,15],'stone'),slab([0,0,0],[16,1,16],'rim')]
        for x in [0,14]:
            for z in [0,14]:pieces.append(slab([x,1,z],[x+2,16,z+2],'rim'))
        save(ROOT,'models/block/'+key,dict(parent='minecraft:block/block',textures=dict(stone='descent:block/'+key,rim='descent:block/lift_gold',particle='descent:block/'+key),elements=pieces))
    save(ROOT,'blockstates/'+n,{'variants':{'mark='+str(i):{'model':'descent:block/'+n+str(i)} for i in range(8)}})
    save(ROOT,'models/item/'+n,{'parent':'descent:block/'+n+'4'})
    def gem(x,y,t):
        d=abs(x-7.5)+abs(y-7.5)*.74
        if d>6.1:return None
        if d>4.6:return 'e9b955' if x<9 else '74404a'
        if d>3.4:return '342448'
        if (x+y+t)%8<2:return 'fffad3'
        return ['e34b96','fc87bf','8c4385'][int(d)%3]
    item('abyss_heart',gem,8)
    for kind in ['structure','structure_set']:
        path=DATA/'worldgen'/kind
        spec=json.loads((path/'forgotten_capital.json').read_text().replace('forgotten_capital','abyss_vault'))
        if kind=='structure':
            del spec['district']
            spec['type']='descent:abyss_vault'
        else:
            spec['placement'].update(spacing=23,separation=10,salt=1570301)
        save(path,'abyss_vault',spec)

if __name__=='__main__':vault()
