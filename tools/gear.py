"""Generate 3.8.2 gear data. Run with Python 3 from any directory."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'src/main/resources'
DATA = RES / 'data/descent'
ASSETS = RES / 'assets/descent'
FAMILIES = {
    'verdite': ('iron', 'inlay_pattern', 'verdite_plate'),
    'rimeguard': ('diamond', 'inlay_pattern', 'rime_plate'),
    'abyssal': ('netherite', 'echo_pattern', 'abyssal_core')
}
TAGS = dict(helmet='head_armor', chestplate='chest_armor', leggings='leg_armor',
            boots='foot_armor', sword='swords', pickaxe='pickaxes', axe='axes',
            shovel='shovels', hoe='hoes')
RELICS = {
    'belay_reel': ('verdite', 'fishing_rod', 'verdite_plate', 'enchantable/durability'),
    'rift_pike': ('rime', 'diamond_sword', 'rime_plate', 'swords'),
    'ghostglass_visor': ('ghostglass', 'diamond_helmet', 'ghostglass_lens', 'head_armor'),
    'seam_hammer': ('echo_opal', 'netherite_pickaxe', 'abyssal_core', 'pickaxes')
}
GEAR = [f'{f}_{k}' for f in FAMILIES for k in TAGS] + list(RELICS) + ['depth_gauge']
PARTS = ['inlay_pattern','echo_pattern','verdite_plate','rime_plate','abyssal_core',
         'ghostglass_lens'] + [k+'_pattern' for k in RELICS]
SHARDS = ['verdite','violet_opal','rime','bloodstone','ghostglass','sunheart','echo_opal']

def write(path, obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')

def local(s): return 'descent:'+s
def vanilla(s): return 'minecraft:'+s
def title(s): return s.replace('_',' ').title()

def recipe(name, obj, unlock):
    write(DATA/'recipe'/(name+'.json'),obj)
    write(DATA/'advancement/recipes/gear'/(name+'.json'),{
        'parent':'minecraft:recipes/root',
        'criteria': {
            'has_material':{'trigger':'minecraft:inventory_changed',
                            'conditions':{'items':[{'items':unlock}]}},
            'has_recipe':{'trigger':'minecraft:recipe_unlocked','conditions':{'recipe':local(name)}}
        },
        'requirements':[['has_recipe','has_material']],
        'rewards':{'recipes':[local(name)]}
    })

def craft(result, ingredients, count=1, name=None):
    assert 1<=len(ingredients)<=9
    recipe(name or result, {
        'type':'minecraft:crafting_shapeless','category':'equipment' if result in GEAR else 'misc',
        'ingredients':[{'item':i} for i in ingredients],
        'result':{'id':local(result),'count':count}
    },ingredients[0])

def smith(name, pattern, base, material, result):
    recipe(name, {'type':'descent:equipment_upgrade',
        'template':{'item':pattern},'base':{'item':base},'addition':{'item':material},
        'result':{'count':1,'id':result}},pattern if result in [local(k) for k in RELICS] else material)

def generate():
    tags={}
    for family,(base,pattern,material) in FAMILIES.items():
        for part,tag in TAGS.items():
            piece=family+'_'+part
            tags.setdefault(tag,[]).append(local(piece))
            smith(piece,local(pattern),vanilla(base+'_'+part),local(material),local(piece))
            if family=='rimeguard':
                smith('netherite_'+part+'_from_rimeguard',vanilla('netherite_upgrade_smithing_template'),
                      local(piece),vanilla('netherite_ingot'),vanilla('netherite_'+part))
    copper,paper,redstone,gold,iron,string=map(vanilla,['copper_ingot','paper','redstone','gold_ingot','iron_ingot','string'])
    def shard(s):return local(s+'_shard')
    craft('inlay_pattern',[copper,paper,redstone],4)
    craft('depth_gauge',[iron,iron,redstone,string,string])
    craft('verdite_plate',[shard('verdite')]*3+[copper])
    craft('rime_plate',[shard('rime')]*2+[shard('violet_opal')]*2+[gold])
    craft('abyssal_core',[shard('echo_opal')]*4+[shard('bloodstone'),shard('ghostglass'),
                                                        shard('sunheart'),vanilla('obsidian')])
    craft('ghostglass_lens',[shard('ghostglass')]*4)
    for relic,(mineral,base,material,tag) in RELICS.items():
        tags.setdefault(tag,[]).append(local(relic))
        pattern=relic+'_pattern'
        craft(pattern,[local(pattern),paper,copper,shard(mineral)],2,'copy_'+pattern)
        smith('restore_'+relic,local(pattern),vanilla(base),local(material),local(relic))
        cache=relic+'_cache'
        write(DATA/'loot_table/blocks'/(cache+'.json'),{
            'type':'minecraft:block',
            'pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':local(item)}]}
                     for item in (relic,pattern)]
        })
        write(ASSETS/'blockstates'/(cache+'.json'),{'variants':{'':{'model':local('block/'+cache)}}})
    for tag,entries in tags.items():
        write(RES/'data/minecraft/tags/item'/(tag+'.json'),{'replace':False,'values':entries})
    lang=ASSETS/'lang/en_us.json'
    data=json.loads(lang.read_text())
    for item in GEAR+PARTS+[s+'_shard' for s in SHARDS]:
        data['item.descent.'+item]=title(item)
    for name,cache in zip(RELICS,['Rigger’s Cache','Vanguard Cache','Wayfinder’s Cache','Mason’s Cache']):
        data['block.descent.'+name+'_cache']=cache
    data['key.categories.descent']='The Long Descent'
    data['key.descent.equipment']='Use equipment ability or check cooldown'
    data['key.descent.gear_motion']='Toggle equipment motion'
    data.update({'descent.gear.'+k:v for k,v in {
      'reading.solid':'First solid · %s blocks down at X %s, Z %s',
      'reading.fluid':'First fluid · %s blocks down at X %s, Z %s',
      'reading.deeper':'Deeper than %s blocks at X %s, Z %s',
      'reading.unknown':'Unknown · column unavailable',
      'deeper':'Use on an Opal Prism at Y −2002 or lower in the deep Overworld',
      'full':'Make room for the charged patterns',
      'charged':'Charged %s Echo Pattern(s)',
      'marked':'Ledge marked at %s, %s, %s',
      'direction':'%s · %s blocks away · height difference %s',
      'unmarked':'Sneak and use the held visor on a solid ledge in this dimension',
      'need_set':'Equip four matching armour pieces or the Ghostglass Visor',
      'cooldown':'Ability ready in %s s',
      'shield_ready':'Heat Shield ready · activates on fire damage',
      'echo_ready':'Echo Guard ready · activates on a critical hostile hit',
      'already_lit':'Night Vision is already active',
      'lamplight':'Lamplight · 20 s of Night Vision',
      'heat_shield':'Heat Shield · 6 s of Fire Resistance',
      'echo_guard':'Echo Guard · hostile hit softened',
      'anchor':'Aim at a solid face within 8 blocks',
      'string':'One string needed to anchor the reel',
      'latched':'Anchored · hold Use to descend, sneak to brake',
      'six':'Only 6 blocks of line left',
      'end':'End of line · released',
      'motion_on':'Equipment motion enabled',
      'motion_off':'Equipment motion reduced',
      'tip.verdite':'Lamplight · four pieces',
      'tip.verdite.2':'%s grants 20 s of Night Vision · 60 s cooldown',
      'tip.rimeguard':'Heat Shield · four pieces',
      'tip.rimeguard.2':'Blocks up to 6 fire damage, then resists fire for 6 s · 90 s cooldown',
      'tip.abyssal':'Echo Guard · four pieces',
      'tip.abyssal.2':'At 8 health or less after a hostile strike, absorb up to 8 damage · 90 s cooldown',
      'tip.belay_reel':'Hold Use on a solid face within 8 blocks · 1 string',
      'tip.belay_reel.2':'32 blocks of line · sneak to brake, release to drop',
      'tip.rift_pike':'Straight thrust · +1 entity reach, no sweep',
      'tip.rift_pike.2':'Requires a clear line of sight',
      'tip.ghostglass_visor':'Sneak and use on a ledge to mark it',
      'tip.ghostglass_visor.2':'Wear and press %s for a bearing in this dimension',
      'tip.seam_hammer':'Mines up to 3 matching rock blocks in a row',
      'tip.seam_hammer.2':'Sneak for precision · stops at fluids and protected blocks',
      'tip.depth_gauge':'Use over an edge to measure up to 256 blocks down',
      'tip.depth_gauge.2':'Detects solids and fluids · check your landing',
      'tip.inlay_pattern':'Smith Iron with Verdite or Diamond with Rime',
      'tip.inlay_pattern.2':'Use on an Opal Prism at Y −2002 or lower to charge up to 4',
      'tip.echo_pattern':'Smith Netherite with an Abyssal Core',
      'tip.pattern':'Restore %s at a smithing table',
      'tip.copy':'Copy with paper, a copper ingot and a %s',
      'tip.verdite_plate':'Inlay Pattern + Iron gear → Verdite',
      'tip.rime_plate':'Inlay Pattern + Diamond gear → Rimeguard',
      'tip.abyssal_core':'Echo Pattern + Netherite gear → Abyssal',
      'tip.ghostglass_lens':'Visor Pattern + Diamond Helmet → Ghostglass Visor',
      'tip.trade':'Converting to Netherite removes this piece from the Heat Shield set',
      'tip.upgrade':'Rimeguard can be upgraded to Netherite',
      'tip.found':'Found in caches near Y %s to %s'
    }.items()})
    write(lang,data)

if __name__=='__main__': generate()
