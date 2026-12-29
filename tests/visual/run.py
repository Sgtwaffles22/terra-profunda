"""Isolated NeoForge equipment smoke test for a Linux machine with KWin virtual and Xwayland.
Uses locally installed Minecraft/NeoForge libraries, never a launcher profile or an existing save.
"""
from pathlib import Path
import argparse,json,os,shlex,shutil,subprocess,sys,tempfile,time,signal
root=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(root))
from build import compile_jar,MOD,VERSION
p=argparse.ArgumentParser(description=__doc__)
p.add_argument('install',type=Path,help='Minecraft installation with libraries, versions and assets')
p.add_argument('--java',type=Path,required=True)
p.add_argument('--mod',type=Path,action='append',default=[])
p.add_argument('--compile-only',action='store_true')
args=p.parse_args()
base=args.install.resolve()
libs=base/'libraries'
def info(id):return json.loads((base/'versions'/id/(id+'.json')).read_text())
mc=info('1.21.1');neo=info('neoforge-'+VERSION)
deps={}
for profile in (mc,neo):
    for dep in profile['libraries']:
        name=dep['name']
        if any(key in name for key in ['natives-windows','natives-mac','java-objc-bridge','natives-osx']):continue
        file=libs/dep['downloads']['artifact']['path']
        if not file.is_file():raise FileNotFoundError(str(file))
        parts=name.split(':')
        deps[parts[0],parts[1],':'.join(parts[3:])]=file
version=libs/'net/neoforged/neoforge'/VERSION
van=libs/'net/minecraft/client/1.21.1-20240808.144430'
source=root/'tests/visual'
build=root/'build'
out=build/('visual-packed' if args.mod else 'visual')
out.mkdir(parents=True,exist_ok=True)
fixture=out/'visual-test.jar'
cp=[MOD,version/f'neoforge-{VERSION}-client.jar',version/f'neoforge-{VERSION}-universal.jar',*van.glob('*-srg.jar'),*deps.values()]
compile_jar(fixture,source/'java',cp,source/'resources')
print('Compiled client checks',flush=True)
if args.compile_only:sys.exit(0)
with tempfile.TemporaryDirectory(dir=build,prefix='visual-') as tmp, tempfile.TemporaryDirectory(dir='/tmp',prefix='descent-x-') as rt:
    work=Path(tmp)
    for d in ['mods','config','natives','home','cache','tmp']:(work/d).mkdir()
    for jar in [MOD,fixture,*args.mod]:shutil.copyfile(jar,work/'mods'/jar.name)
    (work/'options.txt').write_text('version:3955\nonboardAccessibility:false\ntutorialStep:none\npauseOnLostFocus:false\nskipMultiplayerWarning:true\nrenderDistance:4\nsimulationDistance:5\nmaxFps:40\nenableVsync:false\nguiScale:2\n')
    (work/'config/fml.toml').write_text('versionCheck = false\nearlyWindowControl = false\n')
    gamecp=list(deps.values())
    opts=['-Xmx4G','-XX:ActiveProcessorCount=5','-Djava.awt.headless=true','-Duser.home='+str(work/'home'),
          '-Djava.io.tmpdir='+str(work/'tmp'),'-Dhttp.proxyHost=127.0.0.1','-Dhttp.proxyPort=1',
          '-Dhttps.proxyHost=127.0.0.1','-Dhttps.proxyPort=1','-Djava.net.useSystemProxies=false',
          '-Dorg.lwjgl.system.SharedLibraryExtractPath='+str(work/'natives')]
    for flag in neo['arguments']['jvm']:
        opts.append(flag.replace('${library_directory}',str(libs)).replace('${version_name}',neo['id']).replace('${classpath_separator}',':'))
    opts+=['-cp',':'.join(map(str,gamecp)),neo['mainClass'],*neo['arguments']['game'],
           '--username','GearCheck','--version',neo['id'],'--gameDir',str(work),'--assetsDir',str(base/'assets'),
           '--assetIndex',mc['assets'],'--uuid','00000000000000000000000000003800','--accessToken','0',
           '--userType','legacy','--versionType','release','--disableMultiplayer','--disableChat','--width','1440','--height','920']
    (work/'client.args').write_text('\n'.join(json.dumps(s) for s in opts)+'\n')
    run=work/'test-client'
    run.write_text('#!/bin/sh\nset -eu\ntest -n "${DISPLAY:-}"\nexec '+shlex.quote(str(args.java.resolve()))+' @client.args\n')
    run.chmod(0o700)
    env=dict(PATH='/usr/bin:/bin',LANG='C.UTF-8',HOME=str(work/'home'),TMPDIR=str(work/'tmp'),
             XDG_CONFIG_HOME=str(work/'home/config'),XDG_DATA_HOME=str(work/'home/data'),
             XDG_CACHE_HOME=str(work/'cache'),XDG_RUNTIME_DIR=rt,LIBGL_ALWAYS_SOFTWARE='1',
             XWAYLAND_NO_GLAMOR='1',ALSOFT_DRIVERS='null',KWIN_DRM_NO_AMS='1',KWIN_COMPOSE='Q',QT_QUICK_BACKEND='software',
             XDG_SESSION_TYPE='wayland',KWIN_NO_GLOBAL_SHORTCUTS='1')
    cmd=['dbus-run-session','--','kwin_wayland','--virtual','--xwayland','--no-lockscreen','--no-global-shortcuts',
         '--no-kactivities','--width','1600','--height','1050','--exit-with-session',str(run)]
    log=out/'client.log'
    with log.open('w') as fp:
        process=subprocess.Popen(cmd,cwd=work,env=env,stdout=fp,stderr=subprocess.STDOUT,start_new_session=True)
        try:process.wait(timeout=300)
        except subprocess.TimeoutExpired:
            os.killpg(process.pid,signal.SIGTERM)
            process.wait(timeout=15)
    for f in [*work.glob('*.png'),work/'logs/latest.log',*work.glob('crash-reports/*.txt')]:
        if f.is_file():shutil.copyfile(f,out/f.name)
    lines=log.read_text(errors='replace').splitlines()
    for s in lines:
        if 'GEARCLIENT' in s:print(s[-165:])
    if not any('GEARCLIENT PASS' in s for s in lines):raise SystemExit('See '+str(log))
