"""Make a fully local guide, reading the item meshes, texture strips and recipes directly."""
import base64
import json
from collections import Counter
from gear import GEAR, PARTS, SHARDS, ASSETS, DATA, ROOT, FAMILIES, TAGS, RELICS

def read(p):
    return json.loads(p.read_text(encoding='utf-8'))

def pack():
    art={}
    lang=read(ASSETS/'lang/en_us.json')
    for key in [*GEAR,*PARTS,*(k+'_shard' for k in SHARDS)]:
        tex=ASSETS/'textures/item'/(key+'.png')
        item=art[key]=dict(name=lang['item.descent.'+key],
               image=base64.b64encode(tex.read_bytes()).decode())
        if key in GEAR or key in PARTS:
            item['delay']=50*read(tex.with_suffix('.png.mcmeta'))['animation']['frametime']
            model=read(ASSETS/'models/item/rig'/(key+'.json'))
            boxes=[]
            for part in model['elements']:
                a,b,z0=part['from']
                c,d,z1=part['to']
                assert abs((8-z0)-(z1-8))<.002
                boxes.append([round(a*2),round(32-d*2),round(c*2),round(32-b*2),round((z1-8)*2,3)])
            item['boxes']=boxes
    crafts,smith={},{}
    for f in sorted((DATA/'recipe').glob('*.json')):
        recipe=read(f)
        key=recipe.get('result',{}).get('id','').split(':')[-1]
        if key not in art:continue
        if 'template' in recipe:
            smith[key]=[recipe[i]['item'].split(':')[1] for i in ['template','base','addition']]
        else:
            crafts[key]=[recipe['result']['count'],dict(Counter(i['item'].split(':')[1] for i in recipe['ingredients']))]
    assert len(smith)==31 and len(crafts)==10
    return dict(items=art,sets=list(FAMILIES),kinds=list(TAGS),finds=list(RELICS),smith=smith,craft=crafts)

if __name__=='__main__':
    template=(ROOT/'tools/field_guide.html').read_text(encoding='utf-8')
    data=pack()
    page=template.replace('__GEAR_DATA__',json.dumps(data,separators=(',',':')).replace('<','\\u003c'))
    (ROOT/'build').mkdir(exist_ok=True)
    (ROOT/'build/equipment.html').write_text(page,encoding='utf-8')
    print('Guide includes',len(data['items']),'textures and',sum(len(i.get('boxes',[])) for i in data['items'].values()),'cuboids')
