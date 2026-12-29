import math,sys
out=[]
def p(d,fill='none',stroke=None,w=4,extra=''):
    s=f' stroke="{stroke}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round"' if stroke else ''
    out.append(f'<path d="{d}" fill="{fill}"{s} {extra}/>')
A='var(--a,#e5203b)'
INK='#0c0d11'
out.append('<svg class="car" xmlns="http://www.w3.org/2000/svg" viewBox="15 28 1680 950" role="img" aria-label="Honda Jazz GK RS สีเงิน แบบกราฟิก">')
out.append('<defs><linearGradient id="hood" x1="0" y1="0" x2="0.35" y2="1"><stop offset="0" stop-color="#cfd4dc"/><stop offset="1" stop-color="#e9ecf1"/></linearGradient><linearGradient id="side" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#c3c9d3"/><stop offset="1" stop-color="#a4abb8"/></linearGradient><linearGradient id="glass" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#3a4150"/><stop offset="1" stop-color="#1b1e27"/></linearGradient></defs>')
# far wheel, underbody
p('M165 830L372 850Q362 886 300 888L238 885Q190 872 165 830Z','#1a1b21',INK)
p('M840 850L1085 800L1500 690L1560 700L1500 745L1080 850L900 900Z','#101116')
# antenna
p('M1268 100L1283 44',stroke='#5a606e',w=8)
# silhouette
BODY='M150 465Q215 400 318 348Q470 235 632 152Q690 118 760 106Q900 88 1050 89Q1230 90 1340 106Q1410 118 1450 136Q1500 152 1528 178Q1530 188 1520 188L1504 181Q1545 228 1562 262L1596 288Q1625 300 1633 322L1638 380Q1662 430 1667 505Q1669 600 1660 662L1640 694L1524 706L1085 820L1050 830L850 857Q600 868 365 852Q210 838 132 816L62 796Q50 780 53 745L56 612Q75 560 112 520Q128 480 150 465Z'
p(BODY,'#b7bdc8',INK,8)
out.append(f'<clipPath id="cb"><path d="{BODY}"/></clipPath>')
out.append('<g clip-path="url(#cb)">')
# side
p('M930 350L1000 350L1560 250L1700 300L1700 720L1085 822L860 860L850 700L905 575L870 540L890 450Z','url(#side)')
# shoulder highlight above character line
p('M905 440Q930 380 1000 372L1120 385L1255 380L1545 305L1600 330L1590 345L1330 430Q1180 465 1100 552Q1085 480 1010 470Z','#dfe3e9')
# lower door light catch
p('M1125 768Q1250 690 1370 655Q1470 630 1522 560L1520 690L1370 722Z','#c9ced8')
p('M1090 790L1525 688L1525 712L1085 826Z','#d9dde4')
p('M1088 806L1525 702L1525 716L1085 830Z','#7a8190')
# rear quarter shade
p('M1560 262L1700 300L1700 700L1655 680Q1660 560 1605 520Q1570 520 1545 560Q1560 430 1590 345Z','#aeb5c1')
# hood
p('M150 465Q215 400 318 348L925 345Q930 372 905 400Q820 435 735 478L545 508Q360 512 195 490Z','url(#hood)')
p('M330 352L640 352Q440 420 330 498L195 488L160 462Q230 398 330 352Z','#f3f5f8')
p('M905 400Q820 435 735 478L620 494Q760 400 925 352Z','#bcc3ce')
# fender front
p('M925 350L1000 372L1010 470Q960 520 880 545L870 465L735 475Q820 432 905 400Z','#ced3dc')
# bumper
p('M112 520L195 600Q300 630 470 630L640 575L850 530Q915 560 900 600Q860 680 850 860L360 852L62 796L53 745L56 612Z','#c4cad4')
p('M112 520L195 600Q300 632 470 632L640 577L850 530Q890 545 890 575L735 640L620 640L520 690L480 716L370 716L215 700L130 696L62 610Z','#e6e9ee')
p('M735 640L890 575Q858 680 850 860L620 860L570 832L745 800L755 770Z','#aab1be')
out.append('</g>')
# roof
p('M632 152Q690 118 760 106Q900 88 1050 89Q1180 90 1225 97Q1160 112 1112 138Q880 126 660 148Z','#dde1e7')
# windshield
p('M330 346Q480 236 655 148Q880 128 1112 138Q1040 205 925 342Q880 362 700 358L345 356Z',INK)
p('M378 340Q510 240 672 164Q880 144 1080 152Q1010 215 918 330Q700 344 560 340Z','url(#glass)')
p('M425 325Q540 232 690 170L765 164Q640 235 540 335Z','#4a5262',extra='opacity=".75"')
p('M800 157L900 154L735 338L615 338Z',A,extra='opacity=".55"')
p('M935 153L968 152L812 336L775 337Z',A,extra='opacity=".55"')
p('M600 338Q610 298 670 290Q728 292 738 338Z','#11131a')
p('M815 178Q850 168 888 178L878 200Q850 206 824 200Z','#11131a')
p('M440 338Q560 322 700 335',stroke='#4b5262',w=5)
# side windows
W='M993 352Q1080 210 1175 158Q1240 132 1320 132Q1430 142 1462 162Q1525 205 1550 252L1535 296L1340 338L1255 362L1060 378Q1005 370 993 352Z'
p(W,INK)
p('M1012 346Q1050 285 1092 240L1112 358L1060 366Q1022 362 1012 346Z','#2a2f3b')
p('M1105 228Q1185 142 1278 142L1316 330L1255 350L1128 360Z','url(#glass)')
p('M1190 162Q1230 146 1262 144L1292 336L1240 350Z','#4a5262',extra='opacity=".7"')
p('M1322 142Q1380 142 1432 158L1488 296L1364 324Z','#2a2f3b')
p('M1352 143L1392 148L1440 308L1398 317Z','#434a59',extra='opacity=".7"')
p('M1452 170Q1510 205 1536 252L1524 288L1500 292Z','#242833')
# roof rail in theme colour
p('M655 143Q760 100 1050 90Q1260 90 1355 108Q1450 128 1512 172',stroke=A,w=8)
p('M1112 138Q1040 205 925 345',stroke='#eef0f4',w=9)
# door lines
p('M1100 385Q1090 470 1108 580Q1120 690 1118 765',stroke='#5d6473')
p('M1345 338Q1375 440 1378 560Q1378 660 1368 720',stroke='#5d6473')
p('M1548 270Q1585 340 1568 430Q1560 520 1522 600',stroke='#5d6473',w=3.5)
p('M1102 552Q1175 465 1320 432L1590 345',stroke='#6d7483',w=5)
p('M925 345Q935 380 905 402Q820 432 738 476',stroke='#5d6473')
p('M1572 545Q1540 650 1528 700',stroke='#8a91a0',w=3)
# handles
for x,y in((1328,410),(1524,355)):
    p(f'M{x-28} {y}Q{x-10} {y-20} {x+28} {y-10}Q{x+24} {y+10} {x-2} {y+14}Q{x-24} {y+14} {x-28} {y}Z','#eef0f4','#5d6473',4)
# fuel badge
p('M1042 451L1080 449',stroke='#6d7483',w=7)
# mirror
p('M1060 372Q1062 345 1090 338L1125 350L1120 382Z','#101116')
p('M1118 368L1165 378L1160 430Q1140 440 1122 425Z','#101116')
p('M1125 330Q1135 306 1180 304Q1235 306 1252 340Q1256 370 1240 380Q1190 390 1135 382Q1120 360 1125 330Z','#1b1d25',INK,5)
p('M1142 326Q1180 312 1228 330',stroke='#7b8292',w=6)
# tail light
p('M1592 288Q1626 300 1634 322L1638 380L1612 366Q1594 330 1592 288Z','#c81f35',INK,4)
p('M1604 304Q1614 330 1624 356',stroke='#ff7d8b',w=5)
# spoiler
p('M1450 136Q1500 152 1528 178Q1530 188 1520 188Q1490 164 1440 146Z','#d5dae1',INK,3)
# grille
p('M186 494Q360 516 548 510L536 552L630 558L470 630Q300 632 200 612Q190 580 162 540Z','#101116',INK,5)
for i in range(4):
    y=575+i*13; p(f'M{192+i*3} {y}Q330 {y+16} {575-i*28} {y-2}',stroke='#3a3f4b',w=4)
p('M188 494Q360 516 546 511',stroke='#dfe3ea',w=7)
p('M164 542Q196 580 200 610Q320 634 470 630L636 560',stroke='#dfe3ea',w=7)
# emblem
p('M290 528Q322 522 356 530Q356 566 344 596Q322 600 302 594Q290 566 290 528Z','#22252e','#c9ced8',5)
p('M305 540L310 584M341 541L335 584M308 563L338 563',stroke='#eef0f4',w=9)
# RS badge
out.append(f'<g transform="translate(406 567) skewX(-12)"><text x="0" y="0" font-family="Arial,Liberation Sans,sans-serif" font-weight="900" font-size="34" letter-spacing="1" fill="#ef2b45">RS</text></g>')
# headlights
p('M548 510Q700 478 878 460Q872 500 842 532Q740 552 640 562L530 550Z','#14161d',INK,5)
p('M566 514Q710 486 862 472Q854 504 834 522L690 542L640 548Q600 530 566 514Z','#4b5362')
for i in range(4):
    x=655+i*46; y=512-i*6
    p(f'M{x} {y}L{x+34} {y-5}L{x+28} {y+20}L{x+4} {y+24}Z','#f4f7fb')
p('M640 553Q740 544 836 526Q856 504 866 470',stroke='#ffffff',w=6)
p('M150 466Q190 488 194 516L178 536Q140 540 112 520Q126 484 150 466Z','#4b5362',INK,5)
p('M146 482Q168 494 176 514L166 526Q142 526 130 516Z','#eef2f7')
# lower bumper: side intakes
p('M490 722L548 684L700 660Q728 660 734 676L752 768Q750 784 640 786L590 756Z','#14161d',INK,5)
p('M58 622L104 640L128 694L88 742L66 742Z','#14161d',INK,5)
p('M600 736Q630 726 700 724',stroke='#3a3f4b',w=5)
out.append('<ellipse cx="692" cy="746" rx="28" ry="24" fill="#2a2e39" stroke="#8a91a0" stroke-width="5"/><ellipse cx="692" cy="746" rx="13" ry="12" fill="#eef2f7"/>')
p('M548 684L700 660Q728 660 734 676',stroke='#f4f6f9',w=5)
# main lower intake
p('M150 728L212 734L370 750L470 758L520 826L360 830L108 800Z','#14161d',INK,5)
for i in range(4):
    y=762+i*15; p(f'M{140-i*7} {y-8}Q300 {y+14} {472+i*10} {y+10}',stroke='#343945',w=4)
p('M128 716L78 800L108 806L152 730L212 736L212 716Z','#e6e9ee',INK,3)
p('M370 734L486 742L575 838L532 838L468 760L370 752Z','#e6e9ee',INK,3)
# lip
p('M62 796L132 816Q365 852 560 850L850 830L850 858Q600 870 365 854Q210 840 132 822Z','#22252e',INK,4)
p('M76 800Q300 846 560 847L760 838',stroke=A,w=6)
# plate
p('M214 645L371 650L371 754L214 742Z','#7d8493',INK,5)
p('M220 651L365 656L365 662L220 657Z','#a4abb8')
out.append('<g transform="translate(293 698) skewY(3)" text-anchor="middle" font-family="Arial,Liberation Sans,sans-serif" font-weight="800" fill="#ffffff"><text font-size="46" y="8" letter-spacing="1">JAZZ</text><text font-size="22" y="34">RS</text></g>')
# arches
p('M846 862Q850 690 908 610Q950 566 1005 574Q1062 592 1080 690Q1090 760 1080 822L1000 850Z','#08090c')
p('M846 862Q850 690 908 610Q950 566 1005 574Q1062 592 1080 690Q1090 760 1080 822',stroke='#eceff3',w=6)
p('M1522 712Q1524 620 1552 552Q1580 514 1612 528Q1650 560 1657 650L1648 700Z','#08090c')
p('M1522 712Q1524 620 1552 552Q1580 514 1612 528Q1650 560 1657 650',stroke='#eceff3',w=5)
# wheels
def wheel(cx,cy,rx,ry,tr,ty,tread,rot,n=5):
    p(tread,'#1d1f27',INK,4)
    out.append(f'<g transform="rotate({rot} {cx} {cy})"><ellipse cx="{cx}" cy="{cy}" rx="{tr}" ry="{ty}" fill="#23252e" stroke="#0c0d11" stroke-width="4"/><ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="#101116" stroke="#8a91a0" stroke-width="5"/>')
    P=lambda a,r:f'{cx+rx*r*math.sin(a):.1f} {cy-ry*r*math.cos(a):.1f}'
    for k in range(n):
        a=2*math.pi*k/n+.12
        for s,c in((-1,'#e3e7ed'),(1,'#aab1be')):
            p(f'M{P(a+s*.10,.2)}L{P(a+s*.07,.95)}L{P(a+s*.32,.95)}L{P(a+s*.55,.2)}Z',c)
    out.append(f'<ellipse cx="{cx}" cy="{cy}" rx="{rx*.2:.1f}" ry="{ry*.18:.1f}" fill="#22242b" stroke="#c9ced8" stroke-width="3"/></g>')
wheel(974,777,76,138,95,174,'M930 612Q868 640 852 740Q812 840 812 880Q830 935 890 950Q940 958 985 948L960 640Z',3)
wheel(1588,667,47,106,61,135,'M1570 536Q1530 600 1526 705L1466 736Q1470 785 1512 802L1590 802L1580 600Z',2)
for i in range(5):
    x=824+i*11; p(f'M{x} {892+i*9}Q{x+4} {840} {x+8+i} {780-i*4}',stroke='#363943',w=5)
for i in range(4):
    x=1482+i*13; p(f'M{x} {772+i*7}Q{x+10} 750 {x+12} {738-i*4}',stroke='#363943',w=4)
out.append('</svg>')
import re
BODYCOL='cfd4dc e9ecf1 c3c9d3 a4abb8 b7bdc8 dfe3e9 c9ced8 d9dde4 aeb5c1 f3f5f8 bcc3ce ced3dc c4cad4 e6e9ee aab1be dde1e7 d5dae1'.split()
def dk(m):
    h=m.group(1)
    if h not in BODYCOL: return m.group(0)
    v=[int(h[i:i+2],16) for i in(0,2,4)]
    return '#'+''.join('%02x'%max(0,min(255,round(225-(240-c)*1.25))) for c in v)
out=[re.sub(r'#([0-9a-f]{6})',dk,l) for l in out]
open(sys.argv[1],'w',encoding='utf-8').write('\n'.join(out)+'')
