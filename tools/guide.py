"""Render the miner's teal leather field journal with brass fittings and a pulsing opal."""
from market import item

def cover(x,y,t):
    if not (2<=x<=13 and 1<=y<=14):return
    if x==2 or x==13 or y in (1,14):return '221625'
    if y>=12:return 'ae7544' if x==3 or y==13 else 'ffe8ac'
    if x in (3,4):return 'f8bb5c' if y in (3,9) else ('a74e28' if x==3 else '502b30')
    if x in (5,12) or y in (2,11):return 'fbd571' if x in (5,12) and y in (2,3,10,11) else '103645'
    d=abs(x-8.5)+abs(y-6.5)
    if d==3:return 'e9a745'
    if d<3:return ['5fc6c4','90f4db','ffffc9','90f4db'][(t+y//2)%4]
    return '225b60' if x+y<13 else '18474b'

if __name__=='__main__':item('field_guide',cover,4)
