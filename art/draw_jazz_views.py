"""Draws the side and rear views of the Jazz: python draw_jazz_views.py side.svg rear.svg"""
import math,sys
INK='#0c0d11'; A='var(--a,#e5203b)'
def new():
    out=[]
    def p(d,fill='none',stroke=None,w=4,extra=''):
        s=f' stroke="{stroke}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round"' if stroke else ''
        out.append(f'<path d="{d}" fill="{fill}"{s} {extra}/>')
    return out,p
G='<defs><linearGradient id="{0}s" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#d3d8df"/><stop offset=".45" stop-color="#aeb6c2"/><stop offset="1" stop-color="#8791a1"/></linearGradient><linearGradient id="{0}g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#3a4150"/><stop offset="1" stop-color="#1b1e27"/></linearGradient></defs>'
# ---- side ----
out,p=new()
out.append('<svg xmlns="http://www.w3.org/2000/svg" viewBox="20 20 1560 720">')
out.append(G.format('a'))
p('M420 600L1230 600L1230 668Q800 672 440 660Z','#101116')
p('M1282 98L1314 42',stroke='#5a606e',w=7)
B='M48 610L44 520Q50 480 74 460L84 420Q96 392 130 374Q210 310 330 290L402 280Q520 196 640 146Q760 100 930 94Q1130 90 1290 106L1440 122Q1444 142 1424 152L1396 158Q1440 200 1480 250L1500 300L1520 380Q1534 420 1536 490L1546 520L1540 590L1520 608L1440 616L1200 636L470 640L200 648L110 640Z'
p(B,'url(#as)',INK,7)
out.append(f'<clipPath id="ac"><path d="{B}"/></clipPath><g clip-path="url(#ac)">')
p('M330 290L402 280Q420 312 540 324L920 296L1270 262L1390 300L1390 318L900 356Q620 380 490 444Q470 380 360 372L236 372Z','#dfe3e9')
p('M130 374Q210 310 330 290L350 300Q330 340 236 372L130 382Z','#f0f2f5')
p('M500 604Q700 566 900 552Q1090 536 1150 500L1120 600L900 606Z','#c3c9d3')
p('M44 520L200 500L200 660L44 660Z','#9aa3b1')
p('M470 606L1200 600L1200 616L470 622Z','#dfe3e9')
p('M470 624L1200 618L1200 640L470 646Z','#6c7484')
p('M1400 470Q1480 440 1530 400L1560 640L1430 640Z','#959eac')
p('M640 146Q760 100 930 94Q1130 90 1290 106L1440 122L1400 134Q1200 110 940 112Q760 116 600 176Z','#eceff3')
out.append('</g>')
p('M402 296Q500 226 600 178Q760 118 940 116Q1120 112 1220 130Q1300 134 1322 160L1350 214Q1330 244 1270 262L920 296L560 326Q440 320 402 296Z',INK)
p('M446 298Q500 246 560 212L540 312Q480 312 446 298Z','#2a2f3b')
p('M606 192Q740 132 896 132L872 288L590 314Z','url(#ag)')
p('M740 146Q800 134 850 133L770 297L660 307Z','#4a5262',extra='opacity=".7"')
p('M968 126Q1100 122 1190 136L1212 256L960 282Z','#2a2f3b')
p('M1040 126L1110 127L1090 268L1004 277Z','#434a59',extra='opacity=".7"')
p('M1226 142Q1290 142 1308 164L1336 212Q1320 236 1272 250Z','#242833')
p('M600 172Q760 108 940 104Q1180 100 1400 130',stroke=A,w=8)
p('M500 330Q470 440 494 590Q500 612 530 614L1100 608Q1140 604 1150 580Q1180 470 1280 380Q1310 330 1272 264',stroke='#5d6473')
p('M920 298Q890 440 904 608',stroke='#5d6473')
p('M492 444Q620 380 900 352L1390 306',stroke='#6d7483',w=5)
p('M340 292Q320 340 236 372',stroke='#5d6473')
for x,y in((834,354),(1218,312)):
    p(f'M{x-50} {y}Q{x} {y-26} {x+50} {y-6}Q{x} {y+26} {x-50} {y}Z','#eef0f4','#5d6473')
out.append('<circle cx="1350" cy="298" r="33" fill="none" stroke="#7a8291" stroke-width="3"/>')
p('M414 373L474 370',stroke='#6d7483',w=7)
p('M540 330L580 318L584 356L544 360Z','#101116')
p('M536 292Q546 266 584 268Q614 276 612 300Q606 320 560 326Q532 322 536 292Z','#1b1d25',INK,4)
p('M84 440Q92 400 126 384L236 374Q220 408 176 422L92 446Z','#4b5362',INK,5)
p('M110 416Q126 396 150 392L216 384Q200 402 168 410Z','#eef2f7')
p('M50 492L92 490Q106 510 108 584L84 580L54 548Z','#14161d',INK,4)
p('M44 600L118 616L120 640L60 626Z','#22252e')
p('M46 594L190 640',stroke=A,w=6)
p('M1378 152L1408 158Q1460 210 1484 256L1512 372L1494 368L1402 304Q1400 290 1450 244Z','#c81f35',INK,4)
p('M1420 296L1460 256Q1480 300 1492 346Z','#ff5a68')
p('M1350 122L1440 122Q1446 140 1424 152L1386 156Q1376 134 1350 122Z','#dde1e7',INK,3)
def wheel(cx,cy):
    p(f'M{cx-150} 650Q{cx-150} 448 {cx} 448Q{cx+138} 452 {cx+142} 640Z','#08090c')
    p(f'M{cx-146} 640Q{cx-146} 452 {cx} 452Q{cx+136} 456 {cx+140} 630',stroke='#e6e9ee',w=5)
    out.append(f'<circle cx="{cx}" cy="{cy}" r="122" fill="#1d1f27" stroke="{INK}" stroke-width="4"/><circle cx="{cx}" cy="{cy}" r="92" fill="#101116" stroke="#8a91a0" stroke-width="5"/>')
    P=lambda a,r:f'{cx+92*r*math.sin(a):.1f} {cy-92*r*math.cos(a):.1f}'
    for k in range(5):
        a=2*math.pi*k/5-.2
        for c,o in(('#e3e7ed',0),('#aab1be',.2)):
            p(f'M{P(a+o*1.6,.2)}L{P(a+o*1.5,.95)}L{P(a+.24+o*1.5,.95)}L{P(a+.35+o,.2)}Z',c)
    out.append(f'<circle cx="{cx}" cy="{cy}" r="17" fill="#22242b" stroke="#c9ced8" stroke-width="3"/>')
wheel(324,600); wheel(1312,600)
out.append('</svg>'); open(sys.argv[1],'w').write('\n'.join(out))
# ---- rear ----
out,p=new()
def both(d,*a,**k):  # draws the left half shape and its mirror around x=546
    p(d,*a,**k)
    q=[];num=''
    import re
    t=re.findall(r'[A-Z]|-?\d+\.?\d*',d);i=0;r='';
    while i<len(t):
        if t[i].isalpha(): r+=t[i];i+=1
        else: r+=f'{1092-float(t[i]):g} {t[i+1]} ';i+=2
    p(r,*a,**k)
out.append('<svg xmlns="http://www.w3.org/2000/svg" viewBox="26 26 1040 1020">')
out.append(G.format('b'))
both('M60 860L190 880L186 1010Q170 1036 120 1034Q70 1030 64 1000Z','#1d1f27',INK,4)
for x in(84,106,128,150): both(f'M{x} 890L{x+4} 1020',stroke='#363943',w=5)
p('M180 860L912 860L890 930L200 930Z','#101116')
p('M546 140L546 46',stroke='#5a606e',w=10)
both('M66 392Q70 362 110 360L136 366L120 424Q80 432 68 412Z','#1b1d25',INK,4)
B='M300 150Q420 134 546 134Q672 134 792 150Q850 160 868 210L930 330L1000 420L1010 540Q1040 600 1042 700L1034 850L1004 894L88 894L58 850L50 700Q52 600 82 540L92 420L162 330L224 210Q242 160 300 150Z'
p(B,'url(#bs)',INK,7)
out.append(f'<clipPath id="bc"><path d="{B}"/></clipPath><g clip-path="url(#bc)">')
p('M300 150Q546 118 792 150L780 182Q546 168 312 182Z','#eceff3')
p('M50 600L230 590Q250 680 290 726L802 726Q842 680 862 590L1042 600L1042 700L60 700Z','#c3c9d3')
p('M50 700Q546 760 1042 700L1042 770L50 770Z','#dfe3e9')
p('M50 770L1042 770L1042 900L50 900Z','#939cab')
out.append('</g>')
p('M184 436L908 436Q900 560 850 670Q836 712 800 726L292 726Q256 712 242 670Q192 560 184 436Z','#b4bbc7','#5d6473',4)
p('M310 462L782 462Q750 560 716 598Q700 610 670 610L420 610Q390 608 376 594Q340 560 310 462Z','#98a1af')
p('M222 214Q240 180 316 176Q546 160 776 176Q852 180 870 214L846 238L900 330L884 424L208 424L192 330L246 238Z',INK)
p('M276 250Q400 226 546 226Q692 226 816 250L862 340L856 408L236 408L230 340Z','url(#bg)')
p('M300 404L420 236L520 230L400 404Z','#4a5262',extra='opacity=".6"')
both('M322 404L334 300Q342 276 376 276Q410 278 418 300L430 404Z','#11131a')
p('M488 250L604 250L600 272L492 272Z','#11131a')
p('M300 188Q546 172 792 188',stroke=A,w=9)
p('M372 394Q520 372 600 392L656 426',stroke=INK,w=12)
both('M238 232L250 236L214 330L208 420L184 424L200 574L128 556Q104 540 98 500L96 424L166 364Q200 320 210 270Z','#d42a3e',INK,5)
both('M132 446L176 430L186 520L150 508Q134 480 132 446Z','#eceff3')
both('M112 520L192 544L196 566L132 550Z','#8f1526')
p('M180 426L912 426L904 456Q546 474 188 456Z','#eceff3','#5d6473',3)
p('M518 416Q546 410 574 416Q576 440 568 458Q546 464 524 458Q516 440 518 416Z','#22252e','#c9ced8',4)
p('M530 424L533 450M562 424L559 450M532 438L560 438',stroke='#eef0f4',w=6)
p('M444 486L648 486L648 588L444 588Z','#7d8493',INK,5)
out.append('<g text-anchor="middle" font-family="Arial,Liberation Sans,sans-serif" font-weight="800" fill="#fff"><text x="546" y="544" font-size="54">JAZZ</text><text x="546" y="576" font-size="24">RS</text></g>')
out.append('<text x="826" y="506" font-family="Arial,Liberation Sans,sans-serif" font-style="italic" font-weight="900" font-size="34" fill="#d42a3e">RS</text>')
both('M82 740L240 748L108 766L110 812L240 832L200 850L104 836Z','#2a2e39')
both('M112 804L190 814L186 830L116 826Z','#c81f35')
p('M88 894L200 888L286 826L806 826L892 888L1004 894L990 906Q546 934 102 906Z','#22252e',INK,4)
for x in(390,480,612,702): p(f'M{x} 850L{x} 896',stroke='#3a3f4b',w=5)
p('M100 902Q546 930 992 902',stroke=A,w=7)
out.append('<ellipse cx="836" cy="908" rx="36" ry="17" fill="#0c0d11" stroke="#aab1be" stroke-width="7"/>')
out.append('</svg>'); open(sys.argv[2],'w').write('\n'.join(out))
