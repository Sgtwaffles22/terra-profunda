"""Generate the echo opal art, mining data and Resonant Heart upgrade."""
from market import ROOT, DATA, pixels, item, save
import json

def reef():
    for n in ['opal_prism','echo_opal_ore']:
        def face(x,y,t):
            glass=n=='opal_prism'
            d=abs(x-7.5)+abs(y-7.5)
            vein=(x*3+y*7+x*y//2)%29<5
            if (glass and (d<5 or 8<d<10 or min(x,y,15-x,15-y)==0)) or (not glass and vein):
                return ['faeaff','c197ff','9087eb','80ecfa','8fffcf','ffc9ee'][(x+y+t)%6]
            return ['1e2432','2d354a','393858','252838'][(x*11+y*5+y*x)%4]
        pixels('block/'+n,16,16,face,6)
        save(ROOT,'models/block/'+n,dict(parent='minecraft:block/cube_all',textures=dict(all='descent:block/'+n)))
        save(ROOT,'blockstates/'+n,{'variants':{'':{'model':'descent:block/'+n}}})
        save(ROOT,'models/item/'+n,{'parent':'descent:block/'+n})
        src='sunheart' if n=='echo_opal_ore' else 'lift_station'
        data=(DATA/'loot_table/blocks'/('sunheart_ore.json' if src=='sunheart' else src+'.json')).read_text()
        save(DATA,'loot_table/blocks/'+n,json.loads(data.replace(src,'echo_opal' if src=='sunheart' else n)))
    def opal(x,y,t):
        u=abs(x-6-(10-y)*.32)+abs(y-8)*.44
        if u>3.7:return None
        if u>2.7:return '443158'
        return ['b57fea','bd96ff','e2f7ff','80eaff','d077ef','fa8eda'][(x+y+t)%6]
    def heart(x,y,t):
        d=abs(x-7.5)+abs(y-7.5)*.8
        if 6<d<7 or x in [1,14] and 3<y<11:return '59effe'
        if d>5:return None
        if d>3.8:return 'ffe595' if x<9 else 'a9554c'
        return ['d77bff','6e4dc5','ffa8f1','f9fada','70fff5','436399'][(x+y+t)%6]
    item('echo_opal_shard',opal,6)
    item('resonant_heart',heart,6)
    for tag in ['mineable/pickaxe','needs_iron_tool']:
        path=DATA.parent/'minecraft/tags/block'
        d=json.loads((path/(tag+'.json')).read_text())
        for name in (['echo_opal_ore','opal_prism','abyss_seal'] if tag.startswith('mine') else ['echo_opal_ore']):
            key='descent:'+name
            if key not in d['values']:d['values'].append(key)
        save(path,tag,d)
    save(DATA,'recipe/resonant_heart',dict(type='minecraft:crafting_shaped',category='misc',pattern=[' O ','OHO',' O '],key={'O':{'item':'descent:echo_opal_shard'},'H':{'item':'descent:abyss_heart'}},result=dict(id='descent:resonant_heart',count=1)))
if __name__=='__main__':reef()
