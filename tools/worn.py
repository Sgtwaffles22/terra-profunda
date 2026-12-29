"""Paint the armour directly in UV space. The open upper-right tile bank serves the moving pieces."""
from PIL import Image,ImageDraw
from forge_art import COLOURS, ASSETS, brighten, mix
from gear import FAMILIES

SCALE=4
def worn(family,layer):
    img=Image.new('RGBA',(64*SCALE,32*SCALE));draw=ImageDraw.Draw(img)
    palette=COLOURS['prism' if family=='ghostglass' else family]
    is_visor=family=='ghostglass'
    verd=family=='verdite';ice=family=='rimeguard';abyss=family=='abyssal'
    def face(u,v,w,h,part,side):
        W,H=w*SCALE,h*SCALE
        front=side=='front';back=side=='back';sidewall=side in ('left','right')
        # Face masks are drawn at 4 texels per model unit. Uncovered skin remains transparent.
        pixels=Image.new('L',(W,H))
        p=ImageDraw.Draw(pixels)
        def rect(c,x,y,r,b):
            p.rectangle((x,y,r,b),fill=ord(c) if c else 0)
        def line(c,xy,width=1):
            p.line(xy,fill=ord(c),width=width,joint='curve')
        def mirror(c,xy,width=1):
            line(c,xy,width)
            line(c,[(W-1-x,y) for x,y in xy],width)
        def stud(x,y,c='Y'):
            rect('N',x-1,y-1,x+1,y+1);rect(c,x,y,x,y)
        def rail(y,tint='T'):
            rect('N',0,y-1,W-1,y+3)
            rect(tint,0,y,W-1,y+2)
            rect('Y' if tint=='T' else 'L',0,y,W-1,y)
        def jewel(x,y,r):
            for n,c in enumerate('NTMGA'):
                k=r-n
                if k<0:break
                p.polygon([(x-k,y),(x,y-k),(x+k,y),(x,y+k)],fill=ord(c))
        shell='L' if ice else 'S'
        if side in ('top','base'):
            if is_visor or (part in ('head','arm') and side=='base') or (part=='boot' and side=='top') or (part=='waist' and side=='top'):return
            rect('N',0,0,W-1,H-1)
            rect('D',1,1,W-2,H-2)
            if side=='top':
                rect(shell,2,2,W-3,H-3)
                rect('S' if ice else 'L',3,4,4,H-4)
                if part=='head':
                    mirror('T',[(8,0),(8,10),(13,15),(13,H)],2)
                    mirror('H' if ice else 'D',[(3,3),(5,8),(6,H-5)],2)
                    for x in (4,W-5):stud(x,5)
            elif part=='boot':
                for y in range(2,H-2,4):rect('W' if verd else 'S',2,y,W-3,y+1)
        elif part=='head':
            if is_visor:
                rect('D',0,9,W-1,19);rail(10)
                rect('N',0,14,W-1,17)
                if front:
                    rect('M',1,13,W-2,20);rect('G',3,14,W-4,17)
                    rect('A',4,14,11,14);rect('N',14,15,17,21)
                elif sidewall:
                    rect('S',6,10,W-9,19);jewel(15,15,5)
            else:
                rect('D',0,0,W-1,H-4);rect(shell,0,1,W-1,23)
                if front:
                    mirror('L' if not ice else 'H',[(2,9),(7,6),(9,2)],3)
                    mirror('D',[(3,0),(7,4),(14,7)],2)
                    rect('N',3,13,W-4,H-1)
                    rect('',5,15,W-6,H-1)
                    for x in (0,W-5):
                        rect(shell,x,11,x+4,27);rect('T',x,23,x+4,25)
                        rect('L' if not ice else 'Y',x+1,16,x+2,22)
                    mirror('N',[(0,11),(7,11),(13,13),(15,13)],4)
                    mirror('T',[(0,10),(7,10),(13,12),(15,12)],3)
                    mirror('Y',[(1,9),(7,9),(14,11)])
                    if verd:
                        rect('T',13,0,18,11);rect('Y',14,0,15,9)
                        for x in (4,9,22,27):stud(x,10)
                    if ice:mirror('G',[(3,12),(12,14)],2)
                    if abyss:
                        mirror('G',[(0,7),(4,7),(10,9)])
                        rect('D',14,12,17,20);rect('T',15,13,16,19)
                    jewel(15,9,5)
                else:
                    rail(10)
                    rail(24)
                    for x in (3,12,19,28):stud(x,11)
                    if sidewall:
                        rect('D',6,14,24,23)
                        for x in (8,13,18):
                            line('N',[(x,21),(x+3,16)],3)
                            line('M' if ice or abyss else 'T',[(x,20),(x+2,16)])
                        line('L' if not ice else 'H',[(4,7),(21,7),(27,3)],2)
                    if back:
                        mirror('D',[(5,0),(5,5),(13,11),(13,22)],2)
                        mirror('L',[(2,16),(10,21),(15,21)],2)
                        jewel(15,17,4)
        elif is_visor:return
        elif part=='body':
            rect('N',0,0,W-1,H-2)
            rect(shell,0,1,W-1,26)
            if front or back:
                mirror('D',[(0,4),(9,4),(14,10),(15,10)],3)
                mirror('L' if not ice else 'H',[(3,12),(10,15),(15,14)],3)
                mirror('N',[(0,19),(11,25),(15,27)],3)
                mirror('T',[(0,19),(11,24),(15,26)],2)
                mirror('Y',[(2,18),(12,23)])
                for yy in (27,33,39):
                    drop=1 if verd else 4 if ice else 3
                    mirror('S',[(1,yy),(12,yy+drop),(15,yy+drop)],4)
                    mirror('L',[(1,yy-1),(12,yy+drop-1),(15,yy+drop-1)])
                    if abyss:mirror('T',[(1,yy-1),(6,yy)])
                if verd:
                    rect('W',1,41,W-2,44)
                    for k in (3,8,23,28):stud(k,42)
                if ice:mirror('G',[(1,27),(6,29),(14,30)],2)
                if front:
                    mirror('T',[(6,0),(7,6),(15,14)],3)
                    mirror('Y',[(5,0),(6,6),(14,14)])
                    if verd:
                        for x,y in [(4,12),(10,9),(4,22)]:stud(x,y);stud(W-1-x,y)
                    if ice:mirror('G',[(1,16),(10,19)],2)
                    if abyss:
                        mirror('G',[(1,8),(7,12),(11,12)])
                        mirror('G',[(7,19),(13,26)])
                    jewel(15,16,7 if abyss else 6)
                else:
                    for x in [6,22]:rect('D',x,0,x+3,25);rect('T',x+1,1,x+2,22)
                    jewel(15,13,5)
            else:
                rail(14);rail(22)
                for k in range(26,43,6):rect('S',0,k,15,k+3)
            rail(43)
            if front:rect('Y',12,42,19,46);rect('D',13,43,18,45)
        elif part=='waist':
            rect('D',0,37,W-1,47);rail(42)
        elif part=='arm':
            rect('D',0,0,W-1,20);rect(shell,0,1,W-1,14)
            line('H' if ice else 'L',[(2,3),(13,3)],2)
            rail(13)
            if ice or abyss:line('G',[(1,17),(14,17)])
            for x in (3,12):stud(x,14)
            if sidewall:jewel(7,8,4)
            # Low wrist guards leave the palm and grip unobstructed.
            rect('N',0,29,W-1,42)
            rect(shell,0,30,W-1,39)
            rail(39)
            if verd:
                rect('W',0,33,W-1,37)
                for i in (3,12):stud(i,35)
            elif ice:
                mirror('T',[(0,30),(7,37)],3)
                mirror('G',[(0,31),(7,38)])
            else:
                mirror('T',[(0,29),(7,35)],2)
                mirror('G',[(0,33),(7,39)])
                if front or sidewall:jewel(7,34,4)
        elif part=='leg':
            rect('N',0,0,W-1,H-1)
            rect('S',0,0,W-1,21)
            for k in (5,11,17,29,35):
                if verd:
                    rect('D',0,k,15,k+3);rect('L',0,k,15,k)
                    if k==11:rail(k)
                else:
                    mirror('D',[(0,k-2),(7,k+1)],4)
                    mirror('H' if ice else 'L',[(0,k-2),(7,k+1)])
                    if k==11:mirror('G' if ice else 'T',[(0,k),(7,k+3)],2)
            if sidewall:
                rect('T',3,0,5,25)
                if not verd:rect('G',4,6,4,22)
            if front:
                rect('D',1,18,14,28);jewel(7,23,5)
                for x in (2,13):stud(x,19)
            rail(37)
        elif part=='boot':
            rect('D',0,27,15,47);rect(shell,1,29,14,40)
            rail(28);rail(42)
            if front:
                line('L' if not ice else 'H',[(1,39),(6,36),(14,36)],2)
                line('T',[(0,38),(13,33)],2)
            if sidewall:jewel(8,35,5)
            if back:line('G',[(7,32),(7,38)],2)
        for y in range(H):
            for x in range(W):
                k=pixels.getpixel((x,y))
                if not k:continue
                s=chr(k)
                n=lambda a,b:0<=a<W and 0<=b<H and pixels.getpixel((a,b))==k
                light=.12*(not n(x,y-1))+.08*(not n(x-1,y))-.11*(not n(x+1,y))-.15*(not n(x,y+1))
                light+=(((x*31+y*73+x*y*11)%13)-6)*.009+(H/2-y)*.003
                if s in 'SL' and 2<((x+y*2)//4)%9<5:light+=.06
                img.putpixel((u*SCALE+x,v*SCALE+y),brighten(palette[s],light)+(255,))
    def box(u,v,w,h,d,part):
        for U,V,W,H,side in [(u,v+d,d,h,'left'),(u+d,v+d,w,h,'front'),(u+d+w,v+d,d,h,'right'),
           (u+2*d+w,v+d,w,h,'back'),(u+d,v,w,d,'top'),(u+d+w,v,w,d,'base')]:
            face(U,V,W,H,part,side)
    if layer==1:
        box(0,0,8,8,8,'head');box(16,16,8,12,4,'body')
        box(40,16,4,12,4,'arm');box(0,16,4,12,4,'boot')
    else:
        box(0,16,4,12,4,'leg');box(16,16,8,12,4,'waist')
    # Extra model parts use 2x2x2 UV islands, deformed in the model definition.
    for i,s in enumerate('DSLTYGMANHWB'):
        u=(32+i%4*8)*4;v=(i//4*4)*4
        for y in range(16):
            for x in range(32):
                k=0 if s in 'AMG' else .03*((x*29+y*7)%5-2)
                k+=.16*(y%8==0)+.1*(x%8==0)-.15*(y%8==7)-.1*(x%8==7)
                if s in 'GM':k+=(8-y%8-x%8)*.035
                img.putpixel((u+x,v+y),brighten(palette[s],k)+(255,))
    # Four material samples for the moving raised plates. Layer 2 retains the same
    # offsets so a greave and boot can be worn with unrelated armour.
    samples=[
        ['LLLLLLLL','LSSSSSSD','LSYSSYSD','LSSLLSSD','LSSSSSSD','LSYSSYSD','LDDDDDDD','NNNNNNNN'] if verd else
        ['HHHHHHHL','HLLLHHLS','HLLHHLLS','HLHHLLLS','HHHLLLSS','HHLLLSSS','HLLLSSTS','SSSSSSST'] if ice else
        ['YYTTTTTT','TYSSSSTD','DTYSSDND','SDTYDNDG','SSDTDGMG','SSDNDMGD','SDDSDMDD','DDDDDDDN'],
        ['LSSSSSSD','SDDDDDDN','DNMGMMNN','DNNNNNNN','DNMGMMNN','DNNNNNNN','DDDDDDDN','NNNNNNNN'],
        ['HHHHHHHH','LHHHHHHL','LLHHHHLL','TLLHHLLT','MTLLLLTM','GMTLLTMG','GGMTTMGG','SSMGGMSS'] if ice else
        ['LLLLLLLS','TSSSSSSD','YTDSSDTY','DYTDDTYD','DDYTTYDD','SDDYYDDS','MSSDDSSM','GMMMMMMG'],
        ['TTTTTTTT','YDDDDDDT','YDMGGMDT','YDGAAKDT','YDGAGKDT','YDMKKMDT','YDDDDDDT','YYYYYYTT']
    ]
    for sample,rows in enumerate(samples):
        x0=128+32*sample
        for y in range(16):
            for x in range(32):
                k=rows[y%8][x%8]
                v=.07*(y%8<4)-.07*(x%8>5)+.012*((x*7+y*13)%5-2)
                img.putpixel((x0+x,48+y),brighten(palette[k],v)+(255,))
    return img

if __name__=='__main__':
    out=ASSETS/'textures/models/armor'
    out.mkdir(parents=True,exist_ok=True)
    for family in list(FAMILIES)+['ghostglass']:
        for layer in ([1] if family=='ghostglass' else [1,2]):
            worn(family,layer).save(out/f'{family}_layer_{layer}.png',optimize=True)
