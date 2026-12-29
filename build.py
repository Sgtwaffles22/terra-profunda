"""Build against a locally installed NeoForge server, optionally run an isolated GameTest."""
from pathlib import Path
import argparse
import json
import os
import shutil
import subprocess
import tempfile
import zipfile
ROOT=Path(__file__).resolve().parent
BUILD=ROOT/'build'
MOD=BUILD/'the-long-descent-1.21.1-3.9.0-alpha.13.jar'
VERSION='21.1.269'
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




def check(args,cp,work):
    # Use mapped client classes first for GUI tests and the NeoForge-patched server for game tests.
    cp=[args.client.resolve(),*filter(lambda p:p.name!='guava-20.0.jar',cp)]
    libs=next((p for p in args.client.resolve().parents if p.name=='libraries'),None)
    if libs:
        cp+=list(libs.glob('com/ibm/icu/icu4j/*/*.jar'))
        cp+=list(libs.glob('org/jcraft/jorbis/*/*.jar'))
        cp+=list(libs.glob('org/lwjgl/lwjgl/*/lwjgl-*.jar'))
    test=work/'checks.jar'
    compile_jar(test,ROOT/'tests/client',cp)
    vertical = work/'vertical-check.jar'
    compile_jar(vertical,ROOT/'tests/dh/vertical',cp)
    subprocess.run([args.java,'-Djava.awt.headless=true','-cp',
                    os.pathsep.join(map(str,[vertical,*cp])), 'VerticalMergeProbe'],cwd=work,check=True)
    for cls in ['Check','CheckSurface','descent.client.PitMeshProbe','descent.client.ViewProbe','descent.client.DiveProbe','descent.client.WorldMenuProbe','descent.client.HorizonProbe','RefreshProbe','RetrievalProbe','OrderProbe','ProgressProbe']:
        subprocess.run([args.java,'-Djava.awt.headless=true','-cp',os.pathsep.join(map(str,[test,*cp])),cls],cwd=work,check=True)

def probe(args,libs,neo,cp,work):
    (work/'libraries').symlink_to(libs,target_is_directory=True)
    (work/'mods').mkdir()
    (work/'config').mkdir()
    (work/'config/fml.toml').write_text('versionCheck = false\n')
    for jar in [MOD,*args.mod]:
        if jar == MOD and (args.previous_caves or (args.test=='openings' and os.environ.get('OPENING_VARIANT')=='off')):
            # Simulate biome-source data predating natural caves and level ocean floors.
            with zipfile.ZipFile(jar) as src, zipfile.ZipFile(work/'mods'/MOD.name,'w') as dst:
                for name in src.namelist():
                    data=src.read(name)
                    if name.startswith('data/descent/worldgen/world_preset/'):
                        preset=json.loads(data)
                        source=preset['dimensions']['minecraft:overworld']['generator']['biome_source']
                        if args.previous_caves:
                            source.pop('natural_caves')
                            source.pop('flat_oceans', None)
                        source.get('terrain',{}).pop('surface_openings',None)
                        data=json.dumps(preset).encode()
                    dst.writestr(name,data)
        else:
            shutil.copy(jar,work/'mods')
    compile_jar(work/'launchprobe.jar',ROOT/'tests/launcher',cp,service=True)
    compile_jar(work/'mods/probe.jar',ROOT/'tests/probe/java',[MOD,*cp],ROOT/'tests/probe/resources')
    launch=(neo/'unix_args.txt').read_text().replace('--launchTarget forgeserver','--launchTarget descenttest')
    launch=launch.replace('-DlegacyClassPath=', '-DlegacyClassPath=launchprobe.jar:')
    if args.render_client:
        test = ROOT / 'tests'
        # Keep the CPU renderer fixtures confined to the ephemeral probe.
        fixture = work / 'render-fixtures'
        asm = [f for f in cp if f.name.startswith(('asm-9.', 'asm-tree-9.'))]
        asm.sort(key=lambda p: tuple(map(int, p.parent.name.split('.'))), reverse=True)
        subprocess.run(['javac', '--release', '21', '-proc:none', '-cp', os.pathsep.join(map(str, asm)),
                        '-d', work, test / 'renderer/RenderFixture.java'], check=True)
        cmd = [args.java, '-cp', os.pathsep.join(map(str, [work] + asm)),
               'RenderFixture', fixture, args.render_client]
        if args.sodium_renderer:
            with zipfile.ZipFile(args.sodium_renderer) as archive:
                nested = [n for n in archive.namelist() if n.startswith('META-INF/jarjar/net.caffeinemc.sodium-') and n.endswith('.jar')]
                if nested:
                    sodium = work / 'sodium-fixture.jar'
                    sodium.write_bytes(archive.read(nested[0]))
                    args.sodium_renderer = sodium
            cmd.append(args.sodium_renderer)
            launch = '-Ddescentprobe.sodium=true\n' + launch
        subprocess.run(cmd, check=True)
        name = 'net/minecraft/client/renderer/chunk/RenderChunk.class'
        with zipfile.ZipFile(args.render_client) as client, zipfile.ZipFile(
                work / 'mods/probe.jar', 'a') as jar:
            # Keep the class in a separate test package. JPMS rejects split packages.
            old, new = 'net/minecraft/client', 'testmod/probe/client'
            image, stub = 'com/mojang/blaze3d/platform/NativeImage', 'testmod/ui/blaze3d/platform/NativeImage'
            assert len(old) == len(new) and len(image) == len(stub)
            for f in fixture.rglob('*.class'):
                jar.writestr(f.relative_to(fixture).as_posix().replace(old, new).replace(image, stub),
                             f.read_bytes().replace(old.encode(), new.encode()).replace(image.encode(), stub.encode()))
            jar.writestr(name.replace(old, new), client.read(name).replace(old.encode(), new.encode()))
        with zipfile.ZipFile(MOD) as source, zipfile.ZipFile(
                work / 'mods' / MOD.name, 'w', zipfile.ZIP_DEFLATED) as local:
            for path in source.namelist():
                data = source.read(path)
                if path.startswith('descent/mixin/') and path != 'descent/mixin/SodiumWindowMixin.class':
                    data = data.replace(old.encode(), new.encode())
                    data = data.replace(b'net.minecraft.client', b'testmod.probe.client')
                    data = data.replace(image.encode(), stub.encode())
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
    flags=[args.test] if args.test!='classic' else []
    if args.previous_caves:flags.append('previous')
    if any('create' in p.name.lower() for p in args.mod): flags.append('zinc')
    if args.test in ('faults','wide','separate','runtime','biomes','outposts','ores','oreseparate','perf','openings'):flags.append('hadal')
    if args.test=='openings':
        if os.environ.get('OPENING_VARIANT') in ('wide','separate'):flags.append('large' if os.environ['OPENING_VARIANT']=='wide' else 'separate')
        if os.environ.get('OPENING_VARIANT')=='off':flags.append('off')
        if os.environ.get('OPENING_ORDER')=='reverse':flags.append('reverse')
        if os.environ.get('OPENING_MAPS')=='1':flags.append('maps')
        if os.environ.get('OPENING_ORDER')=='wooded':flags.append('wooded')
        launch='-Ddescentprobe.count='+str(int(os.environ.get('OPENING_COUNT','16')))+'\n'+launch
    if args.test=='wide': flags.append('large')
    if args.test=='oreseparate': flags.extend(['ores','separate'])
    if args.test in ('biomes','outposts','ores','oreseparate','perf','openings'):
        if args.test=='outposts':shutil.copyfile(os.environ['OUTPOST_SITES'],work/'sites.txt')
        launch='-Ddescentprobe.seed='+str(int(os.environ.get('BIOME_SEED','0')))+'\n'+launch
        if 'BIOME_SAMPLE' in os.environ: shutil.copyfile(os.environ['BIOME_SAMPLE'],work/'sample.txt')
    (work/'probe.args').write_text(''.join('-Ddescentprobe.'+flag+'=true\n' for flag in flags)+launch)
    log=BUILD/('probe-'+args.test+'.log')
    with log.open('w') as out:
        run=subprocess.run([args.java,'-XX:ActiveProcessorCount=5','-Xmx4G','-Duser.home='+str(work),'@probe.args'],
                           cwd=work,timeout=600,stdout=out,stderr=subprocess.STDOUT)
    lines=log.read_text(errors='replace').splitlines()
    for line in lines:
        if line.startswith('PROBE '):print(line)
    if run.returncode or 'PROBE PASSED' not in lines: raise SystemExit('Check '+str(log))


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('libraries',type=Path)
    for name,key in [('client','DESCENT_CLIENT'),('dh','DESCENT_DH')]:
        parser.add_argument('--'+name,default=os.environ.get(key),type=Path,required=not os.environ.get(key))
    parser.add_argument('--java',default='java')
    parser.add_argument('--patched-client',type=Path,default=os.environ.get('NEOFORGE_CLIENT'),help='NeoForge client patch JAR from the same 1.21.1 installation')
    parser.add_argument('--previous-caves',action='store_true')
    parser.add_argument('--reuse',action='store_true')
    parser.add_argument('--dh-probe',action='store_true')
    parser.add_argument('--timing-probe',action='store_true')
    parser.add_argument('--check',action='store_true')
    parser.add_argument('--test',choices=['hadal','wide','separate','faults','classic','runtime','biomes','outposts','ores','oreseparate','perf','openings'])
    parser.add_argument('--mod',type=Path,action='append',default=[])
    parser.add_argument('--renderer', action='store_true', help='Headless Minecraft renderer checks with --test runtime')
    parser.add_argument('--sodium-renderer',type=Path,help='Sodium 0.8.15 JAR for the renderer checks')
    args=parser.parse_args()
    if args.sodium_renderer: args.renderer=True
    if args.renderer and args.test!='runtime': parser.error('Use --test runtime for renderer checks')
    args.render_client=args.client if args.renderer else None
    libs=args.libraries.resolve()
    neo=libs/'net/neoforged/neoforge'/VERSION
    patched=neo/f'neoforge-{VERSION}-server.jar'
    cp=[patched]+sorted(p for p in libs.rglob('*.jar') if p!=patched and not p.name.endswith('fatjar.jar') and p.name!='server-1.21.1.jar')
    BUILD.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=BUILD) as tmp:
        extras=Path(tmp)/'mixinextras.jar'
        with zipfile.ZipFile(neo/f'neoforge-{VERSION}-universal.jar') as archive:
            extras.write_bytes(archive.read('META-INF/jarjar/mixinextras-neoforge-0.5.5.jar'))
        if not args.patched_client:
            lib=next((p for p in args.client.resolve().parents if p.name=='libraries'),None)
            if lib: args.patched_client=lib/'net/neoforged/neoforge'/VERSION/f'neoforge-{VERSION}-client.jar'
        if not args.patched_client or not args.patched_client.is_file():
            parser.error('Pass --patched-client pointing to the installed NeoForge 21.1.269 client patch JAR')
        deps=[*cp,args.patched_client.resolve(),args.client.resolve(),args.dh.resolve(),extras]
        if not args.reuse:
            compile_jar(MOD,ROOT/'src/main/java',deps,ROOT/'src/main/resources')
        with zipfile.ZipFile(MOD) as z:
            assert z.testzip() is None
            names=set(z.namelist())
            for name in names:
                if name.startswith(('testmod/','com/seibel/', 'descent/industry/','descent/creatures/','descent/inhabitants/','descent/exploration/')):
                    raise ValueError('Unwanted class '+name)
            assert not any("descentmines" in n or "descent_mines" in n for n in names)
            assert z.read("assets/descent/sounds/ambient/ocean/deep_call.ogg").startswith(b"OggS")
            assert "ambient.ocean.deep_call" in json.loads(z.read("assets/descent/sounds.json"))
            # A terrain-only package has no custom item/block assets, loot or recipes.
            for path in names:
                if path.startswith(('descent/gear/', 'assets/descent/models/', 'assets/descent/blockstates/',
                                    'data/descent/loot_table/', 'data/descent/recipe/',
                                    'data/descent/advancement/recipes/', 'data/minecraft/tags/item/')):
                    raise ValueError('Unexpected gameplay content '+path)
            for cfg in ['descent.mixins.json','descent.horizons.mixins.json']:
                spec=json.loads(z.read(cfg))
                for target in spec['mixins']+spec.get('client',[]):
                    assert spec['package'].replace('.','/')+'/'+target+'.class' in names, target
        print('Verified',MOD,flush=True)
        if args.timing_probe:
            compile_jar(BUILD/'timing-test-only.jar',ROOT/'tests/timing/java',deps,ROOT/'tests/timing/resources')
        if args.dh_probe:
            compile_jar(BUILD/'surface-test-only.jar',ROOT/'tests/dh/surface/java',[MOD,*deps],ROOT/'tests/dh/surface/resources')
        if args.check: check(args,[MOD,*deps],Path(tmp))
        if args.test: probe(args,libs,neo,cp,Path(tmp))

if __name__=='__main__':main()
