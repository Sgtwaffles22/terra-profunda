"""Compare timing snapshots, including differences that the normalised checksum excludes."""
import argparse
from pathlib import Path
from collections import Counter
import sys
import gzip
from array import array

def load(path):
    with gzip.open(path/'states.bin.gz','rb') as f: raw=f.read()
    grid=array('H')
    grid.frombytes(raw)
    if sys.byteorder=='little':grid.byteswap()
    assert len(grid)==36*147*4160
    return grid, (path/'palette.txt').read_text().splitlines()

def coordinates(i):
    s,j=divmod(i,4160)
    c,y=divmod(s,147)
    x,z=divmod(c,6)
    x=(x-55)*16
    y=(y-127)*16
    z=(z-61)*16
    if j>=4096:
        j-=4096
        return f'biome {x+(j&3)*4} {y+(j>>4)*4} {z+((j>>2)&3)*4}'
    return f'block {x+(j&15)} {y+(j>>8)} {z+((j>>4)&15)}'

def compare(first,second):
    a,na=load(first)
    b,nb=load(second)
    diffs=Counter()
    examples={}
    layers=Counter()
    biome_changes=0
    for i,(u,v) in enumerate(zip(a,b)):
        if na[u]!=nb[v]:
            if i%4160>=4096: biome_changes+=1
            key=na[u],nb[v]
            diffs[key]+=1
            if key not in examples:examples[key]=coordinates(i)
            layers[i//4160%147-127]+=1
    print(f'{sum(diffs.values()):,} differences of {len(a):,} positions in {len(layers)} vertical sections')
    print(f'{sum(diffs.values())-biome_changes:,} block changes, {biome_changes:,} biome changes')
    for key,n in diffs.most_common(25):
        print(f'{n:6}  {examples[key]}  {key[0]} -> {key[1]}')
    return diffs

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('before',type=Path)
    p.add_argument('after',type=Path)
    args=p.parse_args()
    compare(args.before,args.after)
