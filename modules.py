"""Partition the shared 2.x asset namespace while preserving registry and recipe IDs."""
import json
import shutil

VERSION = '3.5.0'
ADDONS = ('industry', 'inhabitants', 'creatures', 'exploration')
DESCRIPTIONS = {
    'industry': 'Physical lifts, tunnel borers, railways, freight and optional Create power.',
    'inhabitants': 'Underground towns, residents, trade and contracts.',
    'creatures': 'Wildlife, raiders, champions and bosses of the depths.',
    'exploration': 'Field guide, journal, mineral effects, equipment and Abyss vaults.',
}
RESIDENTS = set('miner engineer blacksmith cartographer settlement_guard deep_merchant machinist mining_foreman train_conductor station_master quartermaster construction_worker industrial_engineer railway_guard'.split())
TOWNS = set('miners_outpost crystal_haven ironforge_city frosthold ember_citadel forgotten_capital miners_rest lost_depot'.split())
CREATURES = set('hollowed ironbound_raider ashen_legion iron_sovereign tunnel_crawler scrap_golem rail_stalker iron_colossus frost_weaver ember_wisp lost_foreman cinder_king lantern_moth shale_grazer gloam_stalker machine_plate sovereign_core cinder_crown resonance_bell foreman_seal lumen_pod'.split())
GEAR = set('field_guide deepsteel_ingot foreman_pick cinder_blade descent_boots drill_lance sovereign_plate abyss_vault abyss_heart resonant_heart'.split())


def owner(name):
    name = name.removesuffix('_spawn_egg').removesuffix('_glow')
    if name.endswith(('_ore', '_shard')) or name in ('opal_prism', 'lift_gold'):
        return 'core'
    if name in RESIDENTS | TOWNS or name == 'survey_chart' or name.endswith('_lantern') or name.startswith('shop_'):
        return 'inhabitants'
    if name in CREATURES or name.startswith('lantern_bloom'):
        return 'creatures'
    if name in GEAR or name.startswith(('abyss_seal', 'sovereign_layer')):
        return 'exploration'
    return 'industry'


def language(key):
    if key.startswith(('block.', 'item.', 'entity.')):
        return owner(key.split('.')[2])
    if key.startswith('descent.'):
        group = key.split('.')[1]
        if group in ('guide', 'heart', 'seal'):
            return 'exploration'
        if group in ('bell', 'champion'):
            return 'creatures'
        if group == 'lift':
            return 'industry'
        if group not in ('locked', 'unlocked', 'blocked', 'view'):
            return 'inhabitants'
    return 'core'


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')


# Substitute ingredients only when their provider is absent. With all companions
# active the original ingredients and recipe IDs remain unchanged.
SUBSTITUTES = {
    'deepsteel_ingot': 'diamond', 'machine_plate': 'iron_block',
    'foreman_seal': 'netherite_scrap', 'cinder_crown': 'nether_star',
    'sovereign_core': 'nether_star',
}


def recipe(dest, path, data):
    text = json.dumps(data)
    needs = {k: v for k, v in SUBSTITUTES.items()
             if f'"item": "descent:{k}"' in text and owner(k) != dest.name}
    providers = sorted({owner(k) for k in needs})
    for mask in range(1 << len(providers)):
        current, suffix, conditions = text, '', []
        for n, provider in enumerate(providers):
            check = {'type': 'neoforge:mod_loaded', 'modid': 'descent_' + provider}
            if mask & (1 << n):
                suffix += '_without_' + provider
                check = {'type': 'neoforge:not', 'value': check}
                for k, v in needs.items():
                    if owner(k) == provider:
                        current = current.replace('descent:' + k, 'minecraft:' + v)
            conditions.append(check)
        result = json.loads(current)
        if conditions:
            result.setdefault('neoforge:conditions', []).extend(conditions)
        write(dest / path.with_stem(path.stem + suffix), result)


def partition(root, tmp):
    source = root / 'src/main/resources'
    for file in source.rglob('*'):
        if not file.is_file():
            continue
        path = file.relative_to(source)
        name = file.name.split('.')[0]
        module = 'core'
        if 'lang' in path.parts:
            entries = json.loads(file.read_text())
            for part in ('core', *ADDONS):
                write(tmp / part / path, {k: v for k, v in entries.items() if language(k) == part})
            continue
        if 'tags' in path.parts and 'worldgen' not in path.parts:
            entries = json.loads(file.read_text())
            for part in ('core', *ADDONS):
                values = [v for v in entries['values']
                          if owner((v if isinstance(v, str) else v['id']).split(':')[1]) == part]
                if values:
                    write(tmp / part / path, dict(entries, values=values))
            continue
        if path.parent.name == 'biome' and 'tags' not in path.parts:
            data = json.loads(file.read_text())
            monsters = data['spawners']['monster']
            for mob in monsters.copy():
                if mob['type'].startswith('descent:'):
                    monsters.remove(mob)
                    write(tmp / 'creatures/data/descent/neoforge/biome_modifier' / path.name,
                          {'type': 'neoforge:add_spawns', 'biomes': 'descent:' + name, 'spawners': [mob]})
            write(tmp / 'core' / path, data)
            continue
        if path.parts[0] == 'assets' or path.parts[2:3] in [('recipe',), ('advancement',), ('loot_table',)] or path.parent.name in ('structure', 'structure_set'):
            module = 'core' if name == 'below' else owner(name)
        if path.parent.name == 'recipe':
            recipe(tmp / module, path, json.loads(file.read_text()))
            continue
        if path.parent.name == 'recipes' and name in ('foreman_pick','cinder_blade','drill_lance','sovereign_plate'):
            data = json.loads(file.read_text())
            data['neoforge:conditions'] = [{'type':'neoforge:mod_loaded', 'modid':'descent_creatures'}]
            write(tmp / module / path, data)
            continue
        if name == 'iron_colossus' and 'advancement' in path.parts:
            data = json.loads(file.read_text())
            data['display']['icon']['id'] = 'descent:machine_plate'
            write(tmp / module / path, data)
            continue
        dest = tmp / module / path
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(file, dest)
    check_assets(tmp)
    for part in ADDONS:
        dest = tmp / part
        meta = dest / 'META-INF/neoforge.mods.toml'
        meta.parent.mkdir(exist_ok=True)
        meta.write_text(f'''modLoader="javafml"
loaderVersion="[4,)"
license="All Rights Reserved"
[[mods]]
modId="descent_{part}"
version="{VERSION}"
displayName="The Long Descent: {part.title()}"
description="{DESCRIPTIONS[part]}"
[[dependencies.descent_{part}]]
modId="descent"
type="required"
versionRange="[{VERSION}]"
ordering="AFTER"
side="BOTH"
''')


def check_assets(tmp):
    """A companion must resolve its models with only the core enabled."""
    for part in ('core', *ADDONS):
        assets = tmp / part / 'assets/descent'

        def require(ref, where):
            if not any((tmp / mod / 'assets/descent' / ref).is_file() for mod in ('core', part)):
                raise ValueError(f'{where} depends on missing {ref} in {part}')

        for file in assets.rglob('*.json'):
            path = file.relative_to(assets)
            data = json.loads(file.read_text())
            if path.parts[0] == 'rigs':
                for suffix in ('', '_glow'):
                    require(f'textures/entity/{file.stem}{suffix}.png', path)
            elif path.parts[0] == 'models':
                for name in data.get('textures', {}).values():
                    if name.startswith('descent:'):
                        require('textures/' + name[8:] + '.png', path)
                parent = data.get('parent', '')
                if parent.startswith('descent:'):
                    require('models/' + parent[8:] + '.json', path)
            elif path.parts[0] == 'blockstates':
                for variant in data['variants'].values():
                    for model in variant if isinstance(variant, list) else [variant]:
                        name = model['model']
                        if name.startswith('descent:'):
                            require('models/' + name[8:] + '.json', path)
