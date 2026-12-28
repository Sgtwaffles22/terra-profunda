"""Build against a locally installed NeoForge server, optionally run an isolated GameTest."""
from pathlib import Path
import argparse
import json
import os
import shutil
import subprocess
import tempfile
import zipfile
from modules import ADDONS, VERSION as RELEASE, partition

ROOT = Path(__file__).resolve().parent
BUILD = ROOT / 'build'
MOD = BUILD / f'the-long-descent-1.21.1-{RELEASE}.jar'
JARS = {m: BUILD / f'the-long-descent-{m}-1.21.1-{RELEASE}.jar' for m in ADDONS}
VERSION = '21.1.269'


def compile_jar(target, source, classpath, resources=None, service=False):
    with tempfile.TemporaryDirectory(dir=BUILD) as tmp:
        javac = ['javac', '--release', '21', '-encoding', 'UTF-8', '-proc:none',
                 '-cp', os.pathsep.join(map(str, classpath)), '-d', tmp]
        subprocess.run(javac + sorted(map(str, source.rglob('*.java'))), check=True)
        if resources:
            shutil.copytree(resources, tmp, dirs_exist_ok=True)
        if service:
            service_dir = Path(tmp) / 'META-INF/services'
            service_dir.mkdir(parents=True)
            (service_dir / 'cpw.mods.modlauncher.api.ILaunchHandlerService').write_text(
                'harness.ProbeLaunch\n', encoding='utf-8')
        with zipfile.ZipFile(target, 'w', zipfile.ZIP_DEFLATED) as archive:
            for f in sorted(Path(tmp).rglob('*')):
                if f.is_file():
                    if f.suffix == '.json':
                        json.loads(f.read_text(encoding='utf-8'))
                    path = f.relative_to(tmp).as_posix()
                    archive.writestr(zipfile.ZipInfo(path), f.read_bytes(), zipfile.ZIP_DEFLATED)


def biome_fixture(work, resources):
    """Provide tagged, untagged and excluded test biomes without third-party downloads."""
    dest = work / 'fixture'
    shutil.copytree(resources, dest)
    sample = ROOT / 'src/main/resources/data/descent/worldgen/biome/crimson_rift.json'
    base = dest / 'data/descentprobe/worldgen/biome'
    base.mkdir(parents=True)
    for name in ['auto', 'ignored', 'manual']:
        shutil.copy(sample, base / f'{name}.json')
    # Reverse a pair of Nether features. Importing this biome would cause a cycle.
    cycle = json.loads(sample.read_text())
    cycle['features'] = [[] for _ in range(7)] + [['minecraft:patch_fire', 'minecraft:spring_open']]
    (base / 'cycle.json').write_text(json.dumps(cycle))
    shutil.copy(ROOT/'src/main/resources/data/descent/worldgen/biome/moss_hollows.json',base/'grotto.json')
    tags = {
        'c/tags/worldgen/biome/is_cave': ['descentprobe:grotto'],
        'descent/tags/worldgen/biome/nether_biomes': ['descentprobe:cycle'],
        'c/tags/worldgen/biome/is_nether': ['descentprobe:auto', 'descentprobe:ignored'],
        'minecraft/tags/worldgen/biome/has_structure/nether_fortress':
            ['descentprobe:auto', 'descentprobe:manual']
    }
    for name, values in tags.items():
        tag = dest / 'data' / f'{name}.json'
        tag.parent.mkdir(parents=True, exist_ok=True)
        tag.write_text(json.dumps({'values': values}))
    settings = {
        'exclude': ['descentprobe:ignored'],
        'extra': [{'biome': 'descentprobe:manual', 'minY': -1659, 'maxY': -1320,
                   'weight': 3, 'floor': 'minecraft:red_concrete'},
                  {'biome': 'descentprobe:ignored'}, {'biome': 'absent:missing'}]
    }
    (work / 'config/long-descent-biomes.json').write_text(json.dumps(settings))
    return dest


def structure_fixture(work, resources):
    """Exercise discovery and limits with test registry entries and Minecraft's own builder."""
    dest = work / 'structure-fixture'
    shutil.copytree(resources, dest)
    base = dest / 'data/descentprobe/worldgen'
    (base / 'structure').mkdir(parents=True)
    (base / 'structure_set').mkdir()
    for salt, name in enumerate(['keep', 'excluded', 'surface', 'automatic', 'off', 'vault']):
        biome = 'minecraft:plains' if name == 'surface' else '#minecraft:has_structure/nether_fortress'
        if name == 'vault':
            biome = '#descent:caves'
        structure = {'type': 'minecraft:fortress', 'biomes': biome, 'spawn_overrides': {},
                     'step': 'underground_decoration'}
        placement = {'type': 'minecraft:random_spread', 'spacing': 72, 'separation': 32,
                     'salt': 58309 + salt}
        group = {'structures': [{'structure': 'descentprobe:' + name, 'weight': 1}],
                 'placement': placement}
        (base / 'structure' / f'{name}.json').write_text(json.dumps(structure))
        (base / 'structure_set' / f'{name}.json').write_text(json.dumps(group))
    settings = {
        'exclude': ['descentprobe:excluded'],
        'extra': [{'structure': 'descentprobe:keep', 'minY': -1550, 'maxY': -1300},
                  {'structure': 'descentprobe:off', 'chancePercent': 0},
                  {'structure': 'descentprobe:excluded'}, {'structure': 'absent:missing'}]
    }
    (work / 'config/long-descent-structures.json').write_text(json.dumps(settings))
    return dest


def mob_fixture(work, resources):
    dest = work / 'mob-fixture'
    shutil.copytree(resources, dest)
    path = dest / 'data/descent/tags/entity_type/nether_mobs.json'
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({'values': ['descentprobe:cavern_zombie']}))
    settings = {
        'exclude': ['minecraft:hoglin'],
        'extra': [{'entity': 'minecraft:husk', 'minY': -1659, 'maxY': -1320,
                   'weight': 37, 'minCount': 2, 'maxCount': 3,
                   'biomes': ['descent:soul_catacombs']},
                  {'entity': 'minecraft:hoglin'}, {'entity': 'absent:missing'},
                  {'entity': 'minecraft:arrow'}, {'entity': 'minecraft:wither'},
                  {'entity': 'minecraft:vex', 'minY': -2300}]
    }
    (work / 'config/long-descent-mobs.json').write_text(json.dumps(settings))
    return dest


def feature_fixture(work, resources):
    dest = work / 'feature-fixture'
    shutil.copytree(resources, dest)
    data = dest / 'data/descentprobe'
    def write(name, obj):
        path = data / (name + '.json')
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(obj))
    for name in ['auto', 'shared', 'manual', 'tagged', 'excluded', 'disabled', 'cave_plant']:
        height = 90 if name == 'shared' else 55
        write('worldgen/placed_feature/' + name, {
            'feature': {'type': 'descentprobe:' + name, 'config': {}},
            'placement': [{'type': 'minecraft:in_square'},
                          {'type': 'minecraft:height_range', 'height': {'absolute': height}}]})
    for name in ['auto', 'shared', 'disabled']:
        write('neoforge/biome_modifier/' + name, {
            'type': 'neoforge:add_features', 'biomes': '#minecraft:has_structure/nether_fortress',
            'features': 'descentprobe:' + name, 'step': 'vegetal_decoration'})
    write('neoforge/biome_modifier/cave_plant', {
        'type': 'neoforge:add_features', 'biomes': '#descent:caves',
        'features': ['descentprobe:cave_plant'], 'step': 'vegetal_decoration'})
    write('neoforge/biome_modifier/surface', {
        'type': 'neoforge:add_features', 'biomes': '#minecraft:is_overworld',
        'features': 'descentprobe:shared', 'step': 'vegetal_decoration'})
    write('../descent/tags/worldgen/placed_feature/nether_features', {
        'values': ['descentprobe:tagged', 'descentprobe:excluded']})
    settings = {
        'exclude': ['descentprobe:excluded'],
        'extra': [{'feature': 'descentprobe:manual', 'placement': 'ceiling',
                   'minY': -1610, 'maxY': -1350, 'attempts': 24, 'biomes': ['descent:soul_catacombs']},
                  {'feature': 'descentprobe:disabled', 'attempts': 0},
                  {'feature': 'descentprobe:excluded'}, {'feature': 'absent:missing'}]
    }
    (work / 'config/long-descent-features.json').write_text(json.dumps(settings))
    return dest


def probe(args, libs, cp, neo):
    # Run the GameTest framework without starting a network listener.
    with tempfile.TemporaryDirectory(dir=BUILD) as tmp:
        work = Path(tmp)
        (work / 'libraries').symlink_to(libs, target_is_directory=True)
        (work / 'mods').mkdir()
        (work / 'config').mkdir()
        (work / 'config/fml.toml').write_text('versionCheck = false\n')
        shutil.copy(MOD, work / 'mods')
        for part in args.modules:
            shutil.copy(JARS[part], work / 'mods')
        if args.create:
            shutil.copy(args.create, work / 'mods/create.jar')
        for jar in args.mod:
            shutil.copy(jar, work / 'mods' / jar.name)
        test = ROOT / 'tests'
        resources = test / 'probe/resources'
        if args.test_biomes:
            resources = biome_fixture(work, resources)
        if args.test_structures:
            resources = structure_fixture(work, resources)
        if args.test_mobs:
            resources = mob_fixture(work, resources)
        if args.test_features:
            resources = feature_fixture(work, resources)
        if args.terrain_test:
            # Disposable data pack only. No test presets ship in the mod.
            isolated = work / 'test-terrain'
            shutil.copytree(resources, isolated)
            resources = isolated
            preset = json.loads((ROOT / 'src/main/resources/data/descent/worldgen/world_preset/hadal.json').read_text())
            stem = preset['dimensions']['minecraft:overworld']
            strata = stem['generator']['biome_source']
            if args.terrain_test == 'legacy':
                del strata['terrain']
            elif args.terrain_test == 'massive':
                stem['type'] = 'descent:hadal_512'
                strata['large_oceans'] = 'descent:massive_seas'
                strata['terrain'].update(cave_size=2, cave_frequency=145, nether_steps=4)
            elif args.terrain_test == 'deep':
                stem['type'] = 'descent:hadal_384'
                strata['terrain'].update(ocean_depth=1, cave_size=1, cave_frequency=55,
                                         rivers=False, volcanic_islands=False, nether_steps=2,
                                         modded_ores=False, modded_biomes=False)
            else:
                stem['type'] = 'descent:hadal_vanilla'
                strata.update(integrated_nether=False,terrain=dict(ocean_depth=0,volcanic_islands=False))
            path = isolated/'data/descentprobe/worldgen/world_preset/custom.json'
            path.parent.mkdir(parents=True,exist_ok=True)
            path.write_text(json.dumps(preset))
        compile_jar(work / 'launchprobe.jar', test / 'launcher', cp, service=True)
        compile_jar(work / 'mods/probe.jar', test / 'probe/java', cp + [MOD, *JARS.values()],
                    resources)
        launch = (neo / 'unix_args.txt').read_text()
        launch = '-Ddescentprobe.modules=' + ','.join(args.modules) + '\n' + launch
        if args.runtime_benchmark:
            launch = '-Ddescentprobe.runtime=true\n' + launch
        if args.render_client:
            # Keep the CPU renderer fixtures confined to the ephemeral probe.
            fixture = work / 'render-fixtures'
            asm = [f for f in cp if f.name.startswith(('asm-9.', 'asm-tree-9.'))]
            asm.sort(key=lambda p: tuple(map(int, p.parent.name.split('.'))), reverse=True)
            subprocess.run(['javac', '--release', '21', '-proc:none', '-cp', os.pathsep.join(map(str, asm)),
                            '-d', work, test / 'renderer/RenderFixture.java'], check=True)
            cmd = [args.java, '-cp', os.pathsep.join(map(str, [work] + asm)),
                   'RenderFixture', fixture, args.render_client]
            if args.sodium_renderer:
                cmd.append(args.sodium_renderer)
                launch = '-Ddescentprobe.sodium=true\n' + launch
            subprocess.run(cmd, check=True)
            name = 'net/minecraft/client/renderer/chunk/RenderChunk.class'
            with zipfile.ZipFile(args.render_client) as client, zipfile.ZipFile(
                    work / 'mods/probe.jar', 'a') as jar:
                # Keep the class in a separate test package. JPMS rejects split packages.
                old, new = 'net/minecraft/client', 'testmod/probe/client'
                assert len(old) == len(new)
                for f in fixture.rglob('*.class'):
                    jar.writestr(f.relative_to(fixture).as_posix().replace(old, new),
                                 f.read_bytes().replace(old.encode(), new.encode()))
                jar.writestr(name.replace(old, new), client.read(name).replace(old.encode(), new.encode()))
            with zipfile.ZipFile(MOD) as source, zipfile.ZipFile(
                    work / 'mods' / MOD.name, 'w', zipfile.ZIP_DEFLATED) as local:
                for path in source.namelist():
                    data = source.read(path)
                    if path.startswith('descent/mixin/') and path != 'descent/mixin/SodiumWindowMixin.class':
                        data = data.replace(old.encode(), new.encode())
                        data = data.replace(b'net.minecraft.client', b'testmod.probe.client')
                    if path == 'descent/mixin/SodiumWindowMixin.class' and args.sodium_renderer:
                        # The fixture receives a real server Level in place of ClientLevel.
                        pos = data.index(b'<init>(Lnet/minecraft/client/multiplayer/ClientLevel;')
                        size = int.from_bytes(data[pos-2:pos], 'big')
                        desc = data[pos:pos+size].replace(b'net/minecraft/client/multiplayer/ClientLevel',
                                                         b'net/minecraft/world/level/Level')
                        data = data[:pos-2] + len(desc).to_bytes(2, 'big') + desc + data[pos+size:]
                    if path == 'descent.mixins.json':
                        config = json.loads(data)
                        config['mixins'].extend(config.pop('client'))
                        data = json.dumps(config).encode()
                    local.writestr(path, data)
            launch = '-Ddescentprobe.render=true\n' + launch
        if args.disable_runtime:
            launch = '-Ddescent.lightSnapshots=false\n-Ddescent.renderSnapshots=0\n-Ddescent.repeatLookups=false\n' + launch
        if args.benchmark:
            launch = '-Ddescentprobe.benchmark=true\n' + launch
        if args.ocean_survey:
            launch = "-Ddescentprobe.survey=true\n" + launch
        if args.terrain_test:
            launch = '-Ddescentprobe.terrain=' + args.terrain_test + '\n' + launch
        if args.large_oceans:
            launch = "-Ddescentprobe.large=true\n" + launch
        if args.vanilla_nether:
            launch = "-Ddescentprobe.separate=true\n" + launch
        if args.hadal:
            launch = "-Ddescentprobe.hadal=true\n" + launch
        if args.beyond:
            launch = '-Ddescentprobe.beyond=true\n' + launch
        if args.test_mobs:
            launch = '-Ddescentprobe.mobs=true\n' + launch
        if args.test_features:
            launch = '-Ddescentprobe.features=true\n' + launch
        launch = launch.replace('--launchTarget forgeserver', '--launchTarget descenttest')
        launch = launch.replace('-DlegacyClassPath=', '-DlegacyClassPath=launchprobe.jar:')
        (work / 'probe.args').write_text(launch)
        log = BUILD / ('probe-' + ('-'.join(args.modules) or 'core') + '.log')
        if args.upgrade_from:
            original = work / 'mods'
            args_file = work / 'probe.args'
            current = work / 'new'
            original.rename(current)
            original.mkdir()
            for f in current.glob('*.jar'):
                if f.name not in {j.name for j in [MOD, *JARS.values()]}:
                    shutil.copy(f, original)
            shutil.copy(args.upgrade_from, original)
            launch = '-Ddescentprobe.migrate=true\n' + launch
            args_file.write_text('-Ddescentprobe.capture=true\n' + launch)
            run_probe(args, work, BUILD / 'legacy-write.log')
            original.rename(work / 'old')
            current.rename(original)
            args_file.write_text(launch)
            log = BUILD / 'legacy-read.log'
        run_probe(args, work, log)


def run_probe(args, work, log):
    with log.open('w') as out:
        proc = subprocess.run([args.java, '-XX:ActiveProcessorCount=6', '-Xmx4G', '-Duser.home=' + str(work),
                               '@probe.args'], cwd=work, timeout=180,
                              stdout=out, stderr=subprocess.STDOUT)
    lines = log.read_text(errors='replace').splitlines()
    # ModernFix can route println through Minecraft's tagged STDOUT logger.
    lines = [line[line.index('PROBE '):] if '[STDOUT/]' in line and ']: PROBE ' in line
             else line for line in lines]
    for line in lines:
        if line.startswith('PROBE') or any(text in line for text in
                ('Long Descent ore pools', 'Long Descent Nether biome pool', 'Long Descent Nether structures', 'Long Descent Nether mobs', 'Long Descent Nether features')):
            print(line)
    if proc.returncode or 'PROBE PASSED' not in lines:
        raise SystemExit(f'GameTest failed. See {log}')


def build_addons(cp, client, create_api, data):
    if not create_api or not Path(create_api).is_file():
        raise SystemExit('Supply --create-api or DESCENT_CREATE to build Industry')
    with tempfile.TemporaryDirectory(dir=BUILD) as tmp, zipfile.ZipFile(create_api) as create:
        extra = [Path(client), Path(create_api)]
        for index, name in enumerate(create.namelist()):
            if name.startswith('META-INF/jarjar/') and name.endswith('.jar'):
                dep = Path(tmp) / f'dep-{index}.jar'
                dep.write_bytes(create.read(name))
                extra.append(dep)
        for part, target in JARS.items():
            source = Path(tmp) / part
            shutil.copytree(ROOT / 'companions' / part / 'java', source)
            if part != 'exploration':
                rig = (ROOT / 'companions/shared/Rig.java').read_text()
                (source / 'Rig.java').write_text(rig.replace('package descent.client;',
                                                             f'package descent.{part}.client;'))
            deps = extra if part == 'industry' else [client]
            compile_jar(target, source, cp + [MOD, *deps], data / part)
            print(target, flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('libraries', type=Path, help='NeoForge server libraries directory')
    parser.add_argument('--client', type=Path, help='Mapped 1.21.1 client JAR for compilation (or set DESCENT_CLIENT)')
    parser.add_argument('--test-models', action='store_true', help='Bake and animate the creature meshes headlessly')
    parser.add_argument('--test', action='store_true', help='Run the Linux integration test')
    parser.add_argument('--benchmark', action='store_true', help='Time biome and terrain generation instead of running the integration checks')
    parser.add_argument('--create-api', type=Path, help='Local Create 6.0.10 JAR to compile the optional drive (or set DESCENT_CREATE)')
    parser.add_argument('--create', type=Path, help='Optional Create jar for --test')
    parser.add_argument('--mod', action='append', type=Path, default=[], help='Extra mod for --test (repeatable)')
    parser.add_argument('--test-biomes', action='store_true', help='Include test biome tags and overrides')
    parser.add_argument('--test-structures', action='store_true', help='Add test structures and overrides')
    parser.add_argument('--vanilla-nether', action='store_true', help='Test Hadal with the separate vanilla Nether')
    parser.add_argument('--ocean-survey', action='store_true', help='Sample five seeded climate maps without generating the sampled chunks')
    parser.add_argument('--large-oceans', action='store_true', help='Test the Large Oceans preset')
    parser.add_argument('--terrain-test',choices=['massive','deep','vanilla','legacy'],help='Exercise an isolated custom Hadal preset')
    parser.add_argument('--hadal', action='store_true', help='Test the Hadal Depths preset')
    parser.add_argument('--beyond', action='store_true', help='Run probes in the expanded Overworld')
    parser.add_argument('--test-mobs', action='store_true', help='Add a tagged mob and spawn overrides')
    parser.add_argument('--test-features', action='store_true', help='Add placement and depth tests')
    parser.add_argument('--java', default='java', help='Java 21 executable for --test')
    parser.add_argument('--runtime-benchmark', action='store_true', help='Time server ticks and repeated chunk reads')
    parser.add_argument('--render-client', type=Path, help='Mapped Minecraft 1.21.1 client JAR for the optional CPU snapshot benchmark')
    parser.add_argument('--sodium-renderer', type=Path, help='Optional Sodium implementation JAR for the headless renderer test')
    parser.add_argument('--disable-runtime', action='store_true', help='Run with the runtime caches disabled')
    parser.add_argument('--modules', nargs='*', choices=ADDONS, default=ADDONS,
                        help='Companions to load in the test world, empty for just core')
    parser.add_argument('--core-only', action='store_true', help='Compile only terrain, without Create')
    parser.add_argument('--reuse', action='store_true', help='Run tests with previously built JARs')
    parser.add_argument('--upgrade-from', type=Path, help='Test legacy NBT from a local 2.3.4 JAR')
    args = parser.parse_args()
    if args.upgrade_from:
        args.test = True
        if set(args.modules) != set(ADDONS) or args.render_client:
            parser.error('Migration requires all four companions and an unmodified server fixture')
    if args.core_only and (args.test or args.test_models or args.runtime_benchmark or args.benchmark):
        parser.error("Use --test --modules for terrain-only integration tests")
    if args.sodium_renderer and not args.render_client:
        parser.error('--sodium-renderer requires --render-client')
    if args.terrain_test:
        args.test = args.hadal = True
    if args.ocean_survey:
        args.test = True
        args.hadal = True
    if args.large_oceans or args.vanilla_nether:
        args.hadal = True
    if args.hadal:
        args.beyond = True
    if args.render_client and not args.runtime_benchmark:
        parser.error('--render-client requires --runtime-benchmark')
    libs = args.libraries.resolve()
    neo = libs / 'net/neoforged/neoforge' / VERSION
    patched = neo / f'neoforge-{VERSION}-server.jar'
    if not patched.is_file():
        parser.error(f'Missing {patched}. Install the NeoForge {VERSION} server files first.')
    cp = [patched] + sorted(p for p in libs.rglob('*.jar') if p != patched
                            and not p.name.endswith('fatjar.jar') and p.name != 'server-1.21.1.jar')
    BUILD.mkdir(exist_ok=True)
    # Client classes are compile-time dependencies only. Never put them on the dedicated server.
    client = args.client or args.render_client or os.environ.get("DESCENT_CLIENT")
    if not client:
        client = next((libs / 'net/minecraft/client').glob('1.21.1-*/client-1.21.1-*-srg.jar'), None)
    if not client or not Path(client).is_file():
        parser.error("Supply --client with the installed mapped Minecraft 1.21.1 client JAR")
    with zipfile.ZipFile(client) as jar:
        if 'net/minecraft/client/model/EntityModel.class' not in jar.namelist():
            parser.error("Expected the mapped 1.21.1 client JAR with EntityModel")
    create_api = args.create_api or args.create or os.environ.get('DESCENT_CREATE')
    if not args.reuse:
        with tempfile.TemporaryDirectory(dir=BUILD) as tmp:
            data = Path(tmp)
            partition(ROOT, data)
            compile_jar(MOD, ROOT / 'src/main/java', cp + [client], data / 'core')
            print(MOD, flush=True)
            if args.core_only:
                return
            build_addons(cp, client, create_api, data)
    if args.test_models:
        # The installer also includes Guava 20 for its own tools.
        model_cp = [Path(client).resolve(), MOD, *JARS.values()] + [p for p in cp if p.name != 'guava-20.0.jar']
        # The menu fixture constructs real Checkboxes. Minecraft's Font class uses ICU4J,
        # which ships with the client but can be absent from the server libraries.
        client_libs = next((p for p in Path(client).resolve().parents if p.name == 'libraries'), libs)
        icu = sorted((client_libs / 'com/ibm/icu/icu4j').glob('*/icu4j-*.jar'))
        if icu:
            model_cp.append(icu[-1])
        with tempfile.TemporaryDirectory(dir=BUILD) as tmp:
            test = Path(tmp) / 'models.jar'
            fixtures = Path(tmp) / 'fixtures'
            shutil.copytree(ROOT / 'tests/creatures', fixtures)
            shutil.copy(ROOT / 'companions/shared/Rig.java', fixtures)
            compile_jar(test, fixtures, model_cp)
            subprocess.run([args.java, '-Djava.awt.headless=true', '-cp',
                            os.pathsep.join(map(str, [test, *model_cp])),
                            'descent.client.RigProbe'], cwd=ROOT, check=True)
            subprocess.run([args.java, '-Djava.awt.headless=true', '-cp',
                            os.pathsep.join(map(str, [test, *model_cp])),
                            'descent.client.GuideLayout'], cwd=ROOT, check=True)
            subprocess.run([args.java, '-Djava.awt.headless=true', '-cp',
                            os.pathsep.join(map(str, [test, *model_cp])),
                            'descent.client.ViewProbe'], cwd=ROOT, check=True)
            subprocess.run([args.java, '-Djava.awt.headless=true', '-cp',
                            os.pathsep.join(map(str, [test, *model_cp])),
                            'descent.client.WorldMenuProbe'], cwd=ROOT, check=True)
            subprocess.run([args.java, '-Djava.awt.headless=true', '-cp',
                            os.pathsep.join(map(str, [test, *model_cp])),
                            'descent.client.PitMeshProbe'], cwd=ROOT, check=True)
    if args.test or args.benchmark or args.runtime_benchmark:
        probe(args, libs, cp, neo)


if __name__ == '__main__':
    main()
