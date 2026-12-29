"""Pixel masks for the worn-equipment icons and held reliefs.

Coordinates are texels in a 32 × 32 frame. Dots are transparent. Mirror the
helmets, cuirasses and greaves about the centre seam. Boots use a staggered
pair of the same side view. Surface letters share Forge Art's depth palette.
"""

# The centre lamp and belt clasp use the same square copper housing.
_HARDHAT = """
............DTTT
........DDDDSTYY
.......DLLLLSTYT
......DLHHLLSTYT
.....DLHLSSSSTYT
.....DLHLSDNNNNN
....DLLSSSDTYYYY
....DLSSSDYTTTTT
....DSSSSDYTMGGG
....DTTTTDYTMGAA
...DTTYSTDYTMGAA
..TYYYYYYDTTMGGG
..TTTTTTTNTTTTTT
..NNNNNNNNNNNNNN
....DTLSSD
...DYLSSND
...DSSSSND
...DTTTTND
...DYDLTND
...DTYTTND
....DLLSSD
....DLSSSD
....DTTTTD
.....NNNN
"""

_ICE_HELM = """
..............LL
..L........DLLHH
..HL.....DLLHHLL
..HHL...DLHLLSSS
..LHHLLDLHLLSSSD
..SLHHLLHLLSSSDT
..TSLLHLLLSSSDTY
...TSLLHHLLSDTYM
...DTSSLLLHHDTMG
...DTTTSSLLLDTGA
....DLMTTTSSDTTG
....DLLGMMTTSDTM
....DHLAGGGGMTDT
....DHLSDAMGGGMT
....DHLTD..AMGMN
....DLLTD
...TLHLTD
...TLLTSD
...SLSTSD
....SLTLD
....DSLLD
.....DSLLD
......DSLD
.......DLL
.........L
"""

_CROWN = """
...T
...YT
...YST
...YSLT
...TSST......TTT
...TDST....TTYYT
...TDST..TTSSSLT
...TLSSSTTSSSLTD
...DLSLLTSSSLTDN
...DSSSLTDSLTDNM
...DTTTSSDTYDNMG
....DYYTTYTDDMGA
....DSSYYTDDNMGA
....DMSDSTYTDNMG
....DGGMDDSYTDNM
....DLSGGMDSYTDT
....DLSNMGGMDYTS
...TDLSND.NNNDTS
...TDLSND....DTS
...TDSSTND...DTS
...TDSSTND....DT
...TDLSDTN....DT
....TDSDTN.....T
....TDLSDT
.....TDSDT
......TDST
........DT
"""

_OVERALLS = """
......DDDDD
...DDDSSSSTD
..DSLHLLSSTTD
..DLHLSSSSDTYD
..DLLSSSSDSTTYDD
..DSSSSSDSSLSTTT
..DTTTTTDSSSLDNN
..DTYSTTDSSSDTYY
..DTTTTTDTTTDTMM
..NDSSSDDYYYDTMG
..NDLLSDDSSSDTMG
..NDDDDDDDSSDTMG
...DTTTTDSSSDTMM
.......NDSSSDTTT
.......DDTTTTDNN
.......DLLSSTTTT
.......DSSSSDDDD
.......DNNDDSSSS
.......DLLLLDDLL
.......DSSSSSSDD
.......DTTTTTTTT
.......DYTTTTTYY
.......DTTYTDTDD
.......DNWWWWTYY
........NNNNNNNN
"""

_FROST_COAT = """
..H
..HL......L
..HHL....LHH
..LHHLLLLHHLT
..SLHHHHHLLSLT
..TSLLLSSLSSTYTT
..DTTSSLLHHLSTYY
..LLGTTSSLLHLTSS
..DHLMGGTTLLLSST
..DSLLMMGGTSHLSY
..DTSLLLTTDTLHTM
...GMTTSSDSTTTMG
....MMGGDSDLTMGA
.......DLSDSTMGA
.......DLSGGTDMG
.......DLLSGGDTG
.......DSLLSMGTM
........DSSSLMGT
........DLLLLSSM
........DSSTSSSS
........DLLSTTSS
........DTLLSGTT
........DTTLLSGG
.........DTTSLLM
...........DDTTL
.............DDT
"""

_ECHO_COAT = """
.......T
...T...YT..T
...YT..YLT.YT
...YLT.TSLTSDT
...TLSSTSLSLDT
...TSSDTSDSLTTTT
..TDSLSSSSDTYYYT
..TLSGGGSDTYDSSS
..DLSMGMSTYDSSST
..TTDSSDTYSDSSTY
..DYYTTTYSDSSTYN
..DSSTYYSDDTYDNM
..DLSGGMDSYTDNMG
...DSSMNTYSDNMGA
...DTTNDYSDSNMGA
....DTNTSSSSDNMG
......TDYYTTSDNM
......TDSDYYTTDN
......TDSLLSDYTD
......TDSGGGSSYT
......TDSDMMGSSY
......TDSLLDMMGT
......TDDSSSTTDD
......TDTTTTYYTT
.......DYTDSSDTY
........DDSGDTTD
..........DSSTGN
............DDTT
"""

_WORK_LEGS = """
......DTTTTTTTTT
......DYYYTTTTYY
.....DDWNNNDDTMM
....DTTWWYWWWYGG
....DYYTTTTTTTTT
....DTDDTTLLSDDD
....DTYTSSSSSLSD
....DTDDTSSSSSSD
....DTTTDSDDDDDD
....DDSSTDLLSSSD
.....DSSTSSSSSSD
.....DSSSTTTTSDD
.....DNNDDSSSDN
.....DTTTTTTTD
.....DYLSSSTTD
.....DTLGGGSTD
.....DTSMMGSTD
.....DTTTTTTTD
.....DDSSSSSSD
......DWWWWWWD
......DSLLLSSD
......DSSSSSSD
......DTTTTTTD
......DYTTTTTD
......NNNNNNNN
"""

_RIME_LEGS = """
......DTTTTTTTTT
......DLLLLLTTYY
.....DHHSSLLLTYM
.....DHLLLSSSTMG
....LDLLLLLSTYTM
....HLSSTLLTTYTT
....HLLSGGTTTMTD
....SLLLMMGGMDSD
....TSLLLLLSSDLD
....TGTSLLLLSDTD
.....MGTSSLLLDTD
.....DLGGTLLSTD
.....DHLLGYTTD
.....DLHLLGTTD
.....DLLHLGSTD
.....DSTLLLSTD
......DSMGTSTD
......DLSGGLSD
......DSLLMGGD
......DTSLLLSD
......DGTSSSLD
......DMGGTTSD
.......DLLGGT
........DSLLT
..........DDT
"""

_ECHO_LEGS = """
......DNNTTTTTTT
.....DTYYTTTTTYT
.....TYDLSSSTYDN
.....TDLSSSTYDMG
....TDSGGGTYSDNM
....TDSDMGSSSLDT
....TDLSSDMGSLDD
....TDSLLSDSSTYD
....TDSDGGDSTYSD
....TDSDDMGTYSSD
....TDSLSSTYSSDD
....TDSDSTYSLDN
....TDLDTYSDDD
.....TDTYSSTYD
.....DTYSSYMGT
.....DSLTYDGMT
.....DSSTYSDMT
.....DSSDTYSDT
.....DGTSDTYTD
......TGGSDTYD
......TDMLSSDD
......TDSDLLSD
......TDSTTTTD
......DTTYYTTD
........DTTTTD
"""

_WORK_BOOTS = """
...DTTTTTTTTT
...DYYTYTTTYT
...DTTTTTTTTT
....DSSLDWWND
....DSSLDWYND
....DSSLDDDDD
....DSSLDSSSD
....DTTLTTTTD
....DYLLTYTTD
....DTDTDDTTD
....DGDTLGGTD
....DMDSLMMTD
...DTTTTTTTTD
..DLTSSSDWWWD
.DLHLLSSSDSSD
DLLLLLSSSDSSD
DSSSSSSSDDSSD
DTTTTTTTTTTTD
DYYTTTTTTTTTD
NNNNNNNNNNNNN
.NNN.NN..NNN
"""

_RIME_BOOTS = """
...........HH
....LL....HHL
....HHL..HHLS
....LHHLLHLSL
....SLHHHLLST
....TSLLLSTTG
....TGSTTTGGT
....DGMGGGLSD
....DLLMGHLTD
....DHLLLHSTD
....DHLLSLGTD
....DLHLSTMGD
...DLLLSTTGGS
...DLLTTGGLSD
..DLLTGGMHHLT
.DLLTMMHHLLST
DLHHHHLLLSSST
DHHLLLLSSTTTD
LLSSSTTTTDDDD
DTGGTGGGTTSSD
..DDDD..DDDDD
"""

_ECHO_BOOTS = """
............T
...........YT
.....T....YLT
.....YT.TYLST
.....YLTYSSDT
.....TYSGLSDT
.....TDGMSSTT
.....TGMSLTYD
.....TDSSYSSD
....TDTYYDSTD
....TDYDDSTTD
....TDSGGMYTD
....TDGMLGGTD
...YTDLSDDMTD
...YTSSSDTYSD
..TYSLSSTYSSD
.TSLSSTTYLSSD
TLLSSTYSMGGTD
TYTTTYSSTMMTD
DYYTSSSDTTTTD
..DDDDD.DDDDD
"""

_SETS = {
    'verdite': (_HARDHAT, _OVERALLS, _WORK_LEGS, _WORK_BOOTS),
    'rimeguard': (_ICE_HELM, _FROST_COAT, _RIME_LEGS, _RIME_BOOTS),
    'abyssal': (_CROWN, _ECHO_COAT, _ECHO_LEGS, _ECHO_BOOTS),
}


def armor(self, kind):
    """Paint symmetric panels or a staggered pair of boots on the item plane."""
    kind_index = ('helmet', 'chestplate', 'leggings', 'boots').index(kind)
    rows = _SETS[self.family][kind_index].strip().splitlines()
    paired = kind == 'boots'
    y0 = (32 - len(rows) - (2 if paired else 0)) // 2
    for y, row in enumerate(rows, y0):
        assert len(row) <= (13 if paired else 16)
        for x, c in enumerate(row):
            if c == '.':
                continue
            if paired:
                self.dot(c, 2 + x, y)
                self.dot(c, 17 + x, y + 2)
            else:
                self.dot(c, x, y)
                self.dot(c, 31 - x, y)


def visor(self):
    # Curved woven strap and its upper light-catching edge.
    self.poly('D', [(15, 5), (9, 5), (4, 8), (2, 14), (3, 19),
                    (8, 21), (13, 21), (15, 18)], True)
    self.line('S', [(3, 13), (5, 9), (10, 6), (21, 6), (25, 9), (28, 14)], 2)
    self.poly('', [(15, 9), (10, 9), (7, 11), (6, 13), (15, 13)], True)
    self.box('T', 2, 13, 27, 17)
    self.box('Y', 4, 13, 25, 14)
    self.box('N', 4, 15, 25, 19)
    self.box('M', 5, 16, 14, 18)
    self.box('G', 6, 16, 13, 17)
    self.box('A', 6, 16, 8, 16)
    self.box('L', 2, 14, 4, 19)
    self.box('S', 2, 16, 4, 17)
    self.line('T', [(4, 19), (8, 22), (12, 22), (15, 19)], 2)
    self.line('Y', [(5, 19), (8, 21), (11, 21)])
    # Cut corners pick out the lens housing from the square glass below.
    self.poly('D', [(19, 10), (26, 10), (29, 13), (29, 23),
                    (26, 26), (19, 26), (16, 23), (16, 13)])
    self.box('T', 17, 12, 28, 24)
    self.box('Y', 18, 12, 26, 12)
    self.box('N', 18, 13, 27, 23)
    self.box('M', 19, 14, 26, 22)
    self.box('G', 19, 14, 25, 20)
    self.box('A', 20, 15, 22, 17)
    self.box('A', 23, 15, 24, 15)
    self.line('G', [(25, 18), (23, 20), (20, 20)])
    for x in (17, 28):
        self.box('L', x, 16, x, 19)
