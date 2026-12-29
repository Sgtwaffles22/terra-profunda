"""Exercise 400 actual seeded owner chunks per preset in bounded, disposable GameTest worlds."""
import argparse
from pathlib import Path
import os, sys, re, subprocess

root=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('preset',choices=['caches','cachesseparate'])
parser.add_argument('args',nargs=argparse.REMAINDER,help='build.py arguments, after preset')
opt=parser.parse_args()
counts=[0]*4
for start in range(0,100,10):
    result=subprocess.run([sys.executable,'build.py',*opt.args,'--reuse','--test',opt.preset],
         cwd=root,env=dict(os.environ,BIOME_SEED='42',CACHE_COUNT='10',CACHE_OFFSET=str(start)),
         stdout=subprocess.PIPE,text=True)
    log=root/'build'/('probe-'+opt.preset+'.log')
    if log.exists():log.replace(log.with_name(log.stem+f'-{start:02d}.log'))
    result.check_returncode()
    m=re.search(r'PROBE cache candidates per band 10 placed \[(.+?)\] structures true',result.stdout)
    assert m and 'PROBE PASSED' in result.stdout,result.stdout[-600:]
    counts=[a+int(b) for a,b in zip(counts,m.group(1).split(', '))]
    print('PASS',opt.preset,start+10,'sites per band',counts,flush=True)
assert len(counts)==4 and min(counts)>0
