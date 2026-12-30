"""Schildert alle schilderijen en de entiteit van de mod (eigen werk, geen bestaande schilderijen)."""
import sys, os, json, math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
RES = sys.argv[1]; A = RES+'/assets/schilderij/'; D = RES+'/data/schilderij/painting_variant/'
for d in ('textures/painting', 'textures/entity', 'lang'): os.makedirs(A+d, exist_ok=True)
os.makedirs(D, exist_ok=True)
SS = 6
MATEN = [(1,1),(1,2),(2,1),(2,2),(3,3),(3,4),(4,2),(4,3),(4,4)]
ALLES = {}

def ruis(w, h, schaal, seed):
    r = np.random.default_rng(seed); g = r.random((max(2, h//schaal+2), max(2, w//schaal+2)))
    return np.asarray(Image.fromarray((g*255).astype(np.uint8)).resize((w, h), Image.BICUBIC)).astype(float)/255

class Doek:
    """w,h in blokken; tekenen in eenheden 0..1 van breedte en hoogte"""
    def __init__(s, w, h, res=16, bg=(90,80,70)):
        s.w, s.h, s.res = w, h, res; s.W, s.H = w*res*SS, h*res*SS
        s.im = Image.new('RGB', (s.W, s.H), bg); s.d = ImageDraw.Draw(s.im); s.u = min(s.W, s.H)
    def p(s, pts): return [(x*s.W, y*s.H) for x, y in pts]
    def poly(s, pts, c): s.d.polygon(s.p(pts), fill=c)
    def oval(s, x, y, rx, ry, c):  # straal t.o.v. kleinste zijde
        s.d.ellipse([x*s.W-rx*s.u, y*s.H-ry*s.u, x*s.W+rx*s.u, y*s.H+ry*s.u], fill=c)
    def lijn(s, pts, c, dik): 
        q = s.p(pts); b = max(1, int(dik*s.u)); s.d.line(q, fill=c, width=b, joint='curve')
        for x, y in q: s.d.ellipse([x-b/2, y-b/2, x+b/2, y+b/2], fill=c)
    def verloop(s, boven, onder, y0=0, y1=1):
        for y in range(int(y0*s.H), int(y1*s.H)):
            t = (y/s.H-y0)/(y1-y0); s.d.line([(0, y), (s.W, y)], fill=tuple(int(a+(b-a)*t) for a, b in zip(boven, onder)))
    def klaar(s, naam, seed=1, kwast=1.0, kleuren=44, rand=True):
        a = np.asarray(s.im).astype(float); H, W, _ = a.shape
        if kwast:
            # verf: beeld verschuiven langs ruis en strepen erover
            k = 2.2*SS*kwast*s.res/16
            dx = ((ruis(W, H, 5*SS, seed)-.5)*k).astype(int); dy = ((ruis(W, H, 7*SS, seed+1)-.5)*k).astype(int)
            yy, xx = np.mgrid[0:H, 0:W]; a = a[np.clip(yy+dy, 0, H-1), np.clip(xx+dx, 0, W-1)]
            st = np.asarray(Image.fromarray((np.random.default_rng(seed+2).random((H//(2*SS)+1, W//(9*SS)+1))*255).astype(np.uint8)).resize((W, H), Image.NEAREST)).astype(float)/255
            a = a*(1+(st[..., None]-.5)*.17*kwast)+(ruis(W, H, 2*SS, seed+3)[..., None]-.5)*14*kwast
        im = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).resize((s.w*s.res, s.h*s.res), Image.BOX)
        im = im.quantize(kleuren, dither=Image.Dither.NONE).convert('RGB'); a = np.asarray(im).astype(int).copy()
        if rand:
            a[0] = a[0]*7//10; a[-1] = a[-1]*5//10; a[:, 0] = a[:, 0]*7//10; a[:, -1] = a[:, -1]*5//10
        Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).save(f'{A}textures/painting/{naam}.png')
        json.dump({"asset_id": f"schilderij:{naam}", "width": s.w, "height": s.h}, open(D+naam+'.json', 'w')); ALLES[naam] = (s.w, s.h)

BOT=(206,196,172); BOTD=(150,136,112); INKT=(14,11,14); ROOD=(120,18,16)
def figuur(k, x, grond, hoog, fase=None, richting=1, kleur=INKT, gezicht=True, armen=None):
    """de entiteit: veel te lang, armen tot de knieën. x/grond in 0..1, hoog in hoogte-eenheden"""
    ax = k.H/k.W; h = hoog
    P = lambda dx, dy: (x+dx*h*ax*richting, grond-dy*h)
    heup, schouder, hals = .44, .74, .82
    ln = 0.0 if fase is None else .10
    dik = .055*h*k.H/k.u
    if fase is None: benen = [((-.03,heup),(-.05,.22),(-.04,0)), ((.03,heup),(.05,.22),(.05,0))]
    else:
        benen = []
        for o in (0, math.pi):
            a = math.sin(fase+o); b = max(0, math.cos(fase+o)); kx, ky = .20*a, heup-.21*math.cos(a*.8)
            benen.append(((0,heup),(kx,ky),(kx-.20*b-.02+.05*a, max(.0, ky-.22+.17*b))))
    for b in benen: k.lijn([P(*q) for q in b], kleur, dik)
    k.lijn([P(0,heup), P(ln,schouder)], kleur, dik*2.1); k.lijn([P(ln,schouder), P(ln*1.5,hals)], kleur, dik*.8)
    if armen is None:
        armen = [((ln,schouder),(-.10,.52),(-.09,.24)), ((ln,schouder),(.10,.52),(.09,.24))] if fase is None else \
                [((ln,schouder),(.12-.16*math.sin(fase),.56),(.30-.22*math.sin(fase),.50)), ((ln,schouder),(.12+.16*math.sin(fase),.58),(.32+.2*math.sin(fase),.62))]
    for a in armen: k.lijn([P(*q) for q in a], kleur, dik*.7)
    hx, hy = P(ln*1.7, .91); r = .085*h*k.H/k.u
    k.oval(hx, hy, r*.8, r*1.15, BOTD); k.oval(hx-.004, hy-.004, r*.68, r*1.0, BOT)
    if gezicht:
        e = r*k.u/k.W; f = r*k.u/k.H
        k.oval(hx-.32*e, hy-.15*f, r*.23, r*.3, INKT); k.oval(hx+.32*e, hy-.15*f, r*.23, r*.3, INKT); k.oval(hx, hy+.55*f, r*.17, r*.36, INKT)

def kop(k, cx, cy, r, blik=0, mond=1.0, wit=True):
    """close-up; r in kleinste zijde"""
    e, f = k.u/k.W, k.u/k.H; X = lambda v: cx+v*r*e; Y = lambda v: cy+v*r*f
    k.poly([(X(-.35),Y(.9)),(X(.35),Y(.9)),(X(.5),Y(2.2)),(X(-.5),Y(2.2))], BOTD)                     # hals
    k.poly([(X(-2.6),Y(3.2)),(X(-1.5),Y(1.75)),(X(-.4),Y(1.45)),(X(.4),Y(1.45)),(X(1.5),Y(1.75)),(X(2.6),Y(3.2))], (24,20,24))
    k.oval(cx, cy, r*.80, r*1.22, (118,102,84)); k.oval(X(-.05), Y(-.05), r*.72, r*1.12, (196,184,158)); k.oval(X(-.16), Y(-.35), r*.42, r*.6, (222,214,192))
    for dx, l in ((-.36,1.15),(.34,1.5)):                                                           # uitgelopen ogen
        k.lijn([(X(dx),Y(-.15)),(X(dx*1.08),Y(.45)),(X(dx*.95),Y(l*.75))], (40,30,32), r*.10)
        k.oval(X(dx), Y(-.2), r*.25, r*.33, (60,46,44)); k.oval(X(dx), Y(-.2), r*.20, r*.27, INKT)
        if wit: k.oval(X(dx+blik*.10), Y(-.2), r*.055, r*.06, (240,236,224))
    k.oval(X(.02), Y(.62), r*.21, r*(.12+.34*mond), (50,20,22)); k.oval(X(.02), Y(.62), r*.15, r*(.07+.30*mond), INKT)
    k.lijn([(X(-.55),Y(-.95)),(X(-.2),Y(-.62)),(X(-.42),Y(-.45))], (130,114,96), r*.04)            # barst

# ---------------- landschap dat "thuis" is ----------------
def landschap(w, h, res=16, dag=1.0, huis=True):
    k = Doek(w, h, res); m = lambda c: tuple(int(v*dag) for v in c)
    k.verloop(m((116,150,176)), m((226,206,166)), 0, .62)
    for x, y, r in ((.2,.18,.13),(.32,.21,.10),(.74,.13,.12),(.86,.17,.08)): k.oval(x, y, r*1.6, r*.45, m((232,226,208)))
    k.poly([(0,.52),(.18,.40),(.36,.50),(.60,.36),(.82,.49),(1,.42),(1,.8),(0,.8)], m((104,124,118)))
    k.poly([(0,.62),(.3,.55),(.62,.63),(1,.56),(1,1),(0,1)], m((112,126,66))); k.poly([(0,.78),(.4,.72),(1,.80),(1,1),(0,1)], m((78,98,50)))
    k.poly([(.44,1),(.60,1),(.55,.80),(.62,.66),(.58,.60),(.555,.60),(.57,.66),(.49,.80)], m((186,158,108)))
    if huis:
        k.poly([(.56,.60),(.56,.50),(.70,.50),(.70,.60)], m((206,186,150))); k.poly([(.535,.51),(.63,.40),(.725,.51)], m((132,52,40)))
        k.poly([(.61,.60),(.61,.53),(.65,.53),(.65,.60)], m((62,42,32)))
    for x, y, r in ((.14,.56,.16),(.90,.55,.13)):
        k.lijn([(x,y+.17),(x,y)], m((74,54,38)), .035); k.oval(x, y-.05, r, r*1.15, m((52,78,44))); k.oval(x-.012, y-.09, r*.6, r*.7, m((82,108,58)))
    return k
landschap(4, 3, 32).klaar('thuis', 5, 1.0, 64)
for w, h in MATEN:
    n = f'{w}x{h}'
    k = Doek(w, h, 16, (214,204,180)); k.oval(.3, .3, .5, .3, (222,214,192)); k.klaar('leeg_'+n, 11, .8, 14)
    k = Doek(w, h, 16, (10,9,11)); k.klaar('zwart_'+n, 12, .5, 8)
    for i in range(12):
        k = landschap(w, h, 32); figuur(k, -.22+1.44*i/11, .90, .62 if h > 1 else .74, i*1.35); k.klaar(f'ren_{n}_{i}', 5, 1.0, 64)
    for v in range(2):                                       # statisch, eng: hij kijkt jou aan
        k = Doek(w, h, 32); k.verloop((44,26,24), (16,10,12)); r = .33 if min(w, h) == max(w, h) else .36
        for i in range(9): k.lijn([(i/8, 0), (i/8+.03*(-1)**i, 1)], (54,28,26) if i % 2 else (30,18,20), .03)
        kop(k, .5, .43 if h <= w else .36, r*(1.0 if v == 0 else 1.06), 0, 1.0 if v else .75); k.klaar(f'staar_{n}_{v}', 20, .7)

# ---------------- de vreemde schilderijen ----------------
for i, b in enumerate((-1, 0, 1)):                              # ogen die meekijken
    k = Doek(2, 2, 32, (58,30,28)); k.verloop((70,36,30), (26,16,18)); kop(k, .5, .45, .36, b*1.6, 0); k.klaar(f'ogen_{i}', 31, .8)
for i, (hh, gr, x) in enumerate(((.10,.50,.60),(.20,.58,.56),(.42,.74,.52),(1.15,1.42,.5))):  # komt dichterbij
    k = landschap(3, 3, 32, (.95,.75,.55,.34)[i], i == 0); figuur(k, x, gr, hh); k.klaar(f'dichtbij_{i}', 32)
def kamer(k, open_):
    k.verloop((110,92,70), (74,58,46)); k.poly([(0,.82),(1,.82),(1,1),(0,1)], (66,44,32))
    for i in range(7): k.lijn([(i/6,0),(i/6,.82)], (96,78,60), .012)
    k.poly([(.26,.82),(.26,.16),(.74,.16),(.74,.82)], (40,26,20)); k.poly([(.30,.82),(.30,.20),(.70,.20),(.70,.82)], (8,6,9))
    if open_ == 0: k.poly([(.30,.82),(.30,.20),(.70,.20),(.70,.82)], (120,76,46)); k.oval(.65, .53, .018, .018, (214,180,90))
    if open_ == 1: k.poly([(.30,.82),(.30,.20),(.60,.23),(.60,.86)], (120,76,46)); k.oval(.65, .40, .022, .03, BOT); k.oval(.65, .40, .010, .014, INKT)
    if open_ == 2:
        k.poly([(.30,.82),(.30,.20),(.37,.26),(.37,.92)], (96,60,38)); figuur(k, .53, .84, .60, None, 1, (26,22,28), True, [((0,.74),(-.18,.62),(-.24,.44)), ((0,.74),(.10,.52),(.09,.24))])
for i in range(3): k = Doek(3, 4, 32); kamer(k, i); k.klaar(f'deur_{i}', 33)
def bram(k, i):
    k.verloop((92,104,88), (52,58,54))
    if i < 2:
        k.poly([(.12,1),(.2,.68),(.42,.60),(.58,.60),(.8,.68),(.88,1)], (44,116,124)); k.poly([(.43,.64),(.43,.5),(.57,.5),(.57,.64)], (196,150,118))
        k.poly([(.33,.54),(.33,.22),(.67,.22),(.67,.54)], (214,166,130)); k.poly([(.31,.32),(.31,.17),(.69,.17),(.69,.32),(.62,.27),(.38,.27)], (92,56,32))
        for x in (.42,.58): k.poly([(x-.04,.36),(x-.04,.325),(x+.04,.325),(x+.04,.36)], (240,238,230)); k.poly([(x-.008,.36),(x-.008,.325),(x+.022,.325),(x+.022,.36)], (48,70,130))
        k.poly([(.43,.47),(.43,.455),(.57,.455),(.57,.47)] if i == 0 else [(.44,.485),(.44,.45),(.56,.45),(.56,.485)], (116,58,50))
    if i == 1:
        kop(k, .86, .13, .13, -1, .8)
        for a in range(4): k.lijn([(.86,.60),(.74-.03*a,.62+.018*a),(.66-.02*a,.70+.03*a)], BOT, .022)
    if i == 2: kop(k, .5, .40, .27, 0, 1); k.poly([(.31,.22),(.31,.12),(.69,.12),(.69,.22),(.62,.17),(.38,.17)], (92,56,32)); k.poly([(.12,1),(.2,.80),(.8,.80),(.88,1)], (44,116,124))
for i in range(3): k = Doek(3, 3, 32); bram(k, i); k.klaar(f'bram_{i}', 34, .7)
def basis(k, i):                                               # dit survivalhuis, 's nachts
    k.verloop((20,26,48), (52,50,70)); k.oval(.84, .16, .07, .07, (226,222,196)); r = np.random.default_rng(3)
    for _ in range(26): x, y = r.random(), r.random()*.4; k.oval(x, y, .005, .005, (220,220,200))
    k.poly([(0,.74),(1,.70),(1,1),(0,1)], (34,48,32)); k.poly([(.22,.80),(.22,.44),(.78,.44),(.78,.80)], (112,82,54)); k.poly([(.16,.46),(.30,.22),(.70,.22),(.84,.46)], (112,34,30))
    for x in (.22,.5,.78): k.lijn([(x,.44),(x,.80)], (70,48,32), .03)
    for n, x in enumerate((.30,.60)):
        k.poly([(x,.66),(x,.53),(x+.12,.53),(x+.12,.66)], (232,190,92) if (i == 0 or n == 1) else (190,60,40))
        if n == 1 and i >= 1: k.oval(x+.06, .585, .035, .05, BOT); k.oval(x+.05, .58, .009, .013, INKT); k.oval(x+.07, .58, .009, .013, INKT); k.oval(x+.06, .605, .007, .014, INKT); k.poly([(x+.035,.66),(x+.045,.63),(x+.075,.63),(x+.085,.66)], INKT)
    k.poly([(.45,.80),(.45,.62),(.55,.62),(.55,.80)], (52,34,24))
    if i == 2: figuur(k, .12, .90, .56)
for i in range(3): k = Doek(4, 3, 32); basis(k, i); k.klaar(f'basis_{i}', 35, .7)
def jij(k, i):                                                 # iemand die naar een schilderij kijkt
    k.verloop((100,84,66), (66,54,44)); k.poly([(0,.84),(1,.84),(1,1),(0,1)], (58,40,30))
    k.poly([(.30,.52),(.30,.14),(.70,.14),(.70,.52)], (150,112,52)); k.poly([(.33,.49),(.33,.17),(.67,.17),(.67,.49)], (30,20,22)); kop(k, .5, .28, .085, 0, .8)
    k.poly([(.42,.96),(.42,.80),(.58,.80),(.58,.96)], (40,44,96)); k.poly([(.36,.82),(.36,.60),(.64,.60),(.64,.82)], (54,138,146)); k.poly([(.43,.61),(.43,.46),(.57,.46),(.57,.61)], (74,48,30))
    if i: figuur(k, .84, .99, .84)
for i in range(2): k = Doek(3, 3, 32); jij(k, i); k.klaar(f'jij_{i}', 36, .7)
def bos(k, i):
    k.verloop((62,78,74), (30,38,34)); k.poly([(0,.86),(1,.82),(1,1),(0,1)], (28,34,24)); r = np.random.default_rng(8)
    for n in range(15): x = n/14+r.uniform(-.02,.02); k.lijn([(x,0),(x+r.uniform(-.015,.015),.9)], (26+n%3*8,24+n%3*6,22), r.uniform(.035,.08))
    if i: figuur(k, .30, .90, .86, None, 1, (20,16,18)); figuur(k, .72, .88, .62, None, 1, (20,16,18)); 
for i in range(2): k = Doek(4, 2, 32); bos(k, i); k.klaar(f'bos_{i}', 37, .8)
def groep(k, i):
    k.verloop((150,140,112), (96,88,70)); k.poly([(0,.80),(1,.80),(1,1),(0,1)], (70,84,46))
    for n, (x, c, hk) in enumerate(((.16,(54,138,146),(92,56,32)),(.36,(150,60,54),(30,26,26)),(.56,(74,110,62),(196,160,84)))):
        if i == 1 and n == 1: continue
        k.poly([(x-.05,.90),(x-.05,.72),(x+.05,.72),(x+.05,.90)], (52,54,92)); k.poly([(x-.075,.74),(x-.075,.48),(x+.075,.48),(x+.075,.74)], c)
        k.poly([(x-.05,.49),(x-.05,.32),(x+.05,.32),(x+.05,.49)], (214,166,130)); k.poly([(x-.052,.37),(x-.052,.30),(x+.052,.30),(x+.052,.37)], hk)
        for e in (-.022,.022): k.oval(x+e, .405, .011, .013, INKT)
    figuur(k, .82, .92, .86) if i == 0 else figuur(k, .36, .92, .88)
for i in range(2): k = Doek(4, 3, 32); groep(k, i); k.klaar(f'groep_{i}', 38, .7)
def hand(k, i):
    k.verloop((28,20,22), (12,9,12)); s = .75 if i == 0 else 1.25
    k.lijn([(.5,1.05),(.5,.72)], BOTD, .16*s); k.oval(.5, .62, .15*s, .17*s, BOT)
    for a in range(5): t = -1.15+a*.55; x, y = .5+math.sin(t)*.34*s, .60-math.cos(t)*.42*s; k.lijn([(.5+math.sin(t)*.12*s,.58-math.cos(t)*.12*s),(.5+math.sin(t*1.15)*.25*s,.6-math.cos(t)*.27*s),(x,y)], BOT, .05*s); k.oval(x, y, .022*s, .03*s, (60,40,36))
for i in range(2): k = Doek(2, 2, 32, (12,9,12)); hand(k, i); k.klaar(f'hand_{i}', 39, .7)
# wegwijzers voor het laatste pad
for i, s in enumerate((1, -1)):
    k = Doek(2, 1, 32, (16,12,14)); X = lambda v: .5+s*v
    k.lijn([(X(-.5),.55),(X(-.1),.55)], BOTD, .26); k.oval(X(-.06), .55, .20, .22, BOT); k.lijn([(X(0),.45),(X(.18),.42),(X(.38),.44)], BOT, .10)
    for y in (.55,.66,.76): k.lijn([(X(.02),y),(X(.10),y+.02),(X(.04),y+.05)], BOTD, .08)
    k.klaar(f'wijs_{i}', 40, .5)
for i in range(2):                                             # het einde: jij hangt nu zelf aan de muur
    k = Doek(3, 3, 32); k.verloop((60,30,28), (18,12,14))
    if i: figuur(k, .70, 1.02, .98)
    k.poly([(.30,1),(.30,.70),(.56,.70),(.56,1)], (54,138,146)); k.poly([(.335,.71),(.335,.48),(.525,.48),(.525,.71)], (214,166,130)); k.poly([(.33,.55),(.33,.46),(.53,.46),(.53,.55)], (74,48,30))
    for x in (.385,.475): k.poly([(x-.024,.60),(x-.024,.575),(x+.024,.575),(x+.024,.60)], (240,238,230)); k.poly([(x-.01,.60),(x-.01,.575),(x+.01,.575),(x+.01,.60)], (72,48,120))
    k.oval(.43, .66, .026, .032, (70,24,24)); k.klaar(f'einde_{i}', 41, .6)
# de opdracht, met de hand gekrast
LET = {'M':[(0,1,0,0),(0,0,.5,.6),(.5,.6,1,0),(1,0,1,1)],'A':[(0,1,.5,0),(.5,0,1,1),(.2,.62,.8,.62)],'K':[(0,0,0,1),(1,0,0,.55),(.2,.45,1,1)],'E':[(0,0,0,1),(0,0,1,0),(0,.5,.8,.5),(0,1,1,1)],
 'N':[(0,1,0,0),(0,0,1,1),(1,1,1,0)],'G':[(1,.1,.4,0),(.4,0,0,.4),(0,.4,.1,.9),(.1,.9,.6,1),(.6,1,1,.8),(1,.8,1,.55),(1,.55,.6,.55)],'L':[(0,0,0,1),(0,1,1,1)],'R':[(0,0,0,1),(0,0,.9,.1),(.9,.1,.9,.42),(.9,.42,0,.52),(.3,.52,1,1)],
 'I':[(.5,0,.5,1)],'J':[(.8,0,.8,.8),(.8,.8,.4,1),(.4,1,0,.75)],'V':[(0,0,.5,1),(.5,1,1,0)],'O':[(.5,0,0,.4),(0,.4,.2,.95),(.2,.95,.8,.95),(.8,.95,1,.4),(1,.4,.5,0)],'S':[(1,.08,.3,0),(.3,0,0,.28),(0,.28,.9,.62),(.9,.62,.8,.95),(.8,.95,0,.92)],
 'C':[(1,.12,.4,0),(.4,0,0,.5),(0,.5,.4,1),(.4,1,1,.88)],'H':[(0,0,0,1),(1,0,1,1),(0,.5,1,.5)],'D':[(0,0,0,1),(0,0,.8,.2),(.8,.2,.85,.75),(.85,.75,0,1)]}
k = Doek(4, 3, 32, (196,184,156)); k.oval(.4, .4, .6, .4, (208,198,172)); r = np.random.default_rng(21)
for regel, y, b in (('MAAK EEN',.07,.088),('SCHILDERIJ',.30,.074),('GALERIJ',.53,.100),('VOOR ONS',.76,.088)):
    x = .5-len(regel)*b*.5
    for c in regel:
        for x1, y1, x2, y2 in LET.get(c, []):
            j = lambda: r.uniform(-.006, .006); kl = ROOD if regel == 'GALERIJ' else (30,20,22)
            k.lijn([(x+x1*b*.68+j(), y+y1*.165+j()), (x+x2*b*.68+j(), y+y2*.165+j())], kl, .032)
        x += b
for x, y, l in ((.30,.70,.09),(.55,.70,.14),(.72,.69,.06)): k.lijn([(x,y),(x,y+l)], ROOD, .012)
k.klaar('tekst', 42, .35, 20)

# ---------------- de entiteit zelf: plat, van verf ----------------
T = 256  # texture; model rekent met 128
def deel(u, v, w, h, teken, seed):
    s = 16; im = Image.new('RGBA', (w*s, h*s)); teken(ImageDraw.Draw(im), w*s, h*s); a = np.asarray(im).astype(float).copy(); H, W, _ = a.shape
    dx = ((ruis(W, H, 40, seed)-.5)*22).astype(int); dy = ((ruis(W, H, 60, seed+1)-.5)*22).astype(int); yy, xx = np.mgrid[0:H, 0:W]
    a = a[np.clip(yy+dy, 0, H-1), np.clip(xx+dx, 0, W-1)]; st = ruis(W, H, 18, seed+2)[..., None]; a[..., :3] *= .82+.36*st
    o = np.asarray(Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).resize((w*2, h*2), Image.BOX)).copy(); o[..., 3] = np.where(o[..., 3] > 110, 255, 0)
    ent[v*2:(v+h)*2, u*2:(u+w)*2] = o; ent[v*2:(v+h)*2, (u+w)*2:(u+2*w)*2] = o[:, ::-1]
ent = np.zeros((T, T, 4), np.uint8); C = lambda c: (*c, 255)
def t_kop(d, W, H, mond=1.0):
    d.ellipse([W*.06, H*.02, W*.94, H*.98], fill=C((118,102,84))); d.ellipse([W*.10, H*.04, W*.86, H*.93], fill=C((200,188,162))); d.ellipse([W*.16, H*.08, W*.58, H*.5], fill=C((224,216,194)))
    for x, l in ((.30,.70),(.68,.86)):
        d.line([(W*x, H*.4), (W*(x+.02), H*l)], fill=C((38,28,30)), width=int(W*.07)); d.ellipse([W*(x-.14), H*.26, W*(x+.14), H*.52], fill=C(INKT))
    d.ellipse([W*.36, H*(.72-.13*mond), W*.64, H*(.72+.2*mond)], fill=C((46,18,20))); d.ellipse([W*.41, H*(.72-.09*mond), W*.59, H*(.72+.16*mond)], fill=C(INKT))
def t_lijf(d, W, H):
    d.polygon([(0,H*.12),(W*.35,0),(W*.65,0),(W,H*.12),(W*.80,H*.6),(W*.86,H),(W*.14,H),(W*.20,H*.6)], fill=C((26,22,28))); d.polygon([(W*.40,0),(W*.60,0),(W*.55,H*.5),(W*.45,H*.5)], fill=C((150,136,112)))
    for i in range(4): d.line([(W*.24, H*(.42+.13*i)), (W*.76, H*(.40+.13*i))], fill=C((52,44,52)), width=int(W*.05))
    d.line([(W*.5,H*.1),(W*.53,H*.62)], fill=C(ROOD), width=int(W*.06))
def t_arm(d, W, H):
    d.line([(W*.5,0),(W*.42,H*.45),(W*.5,H*.80)], fill=C((28,24,30)), width=int(W*.5)); d.line([(W*.5,H*.74),(W*.5,H*.86)], fill=C((196,184,158)), width=int(W*.42))
    for x in (.14,.38,.62,.86): d.line([(W*.5,H*.84),(W*x,H*.99)], fill=C((196,184,158)), width=int(W*.13))
def t_been(d, W, H): d.line([(W*.5,0),(W*.58,H*.5),(W*.5,H*.95)], fill=C((24,20,26)), width=int(W*.52)); d.ellipse([W*.1,H*.92,W*.95,H], fill=C((14,11,14)))
deel(0, 0, 14, 18, t_kop, 1); deel(0, 40, 14, 18, lambda d, W, H: t_kop(d, W, H, 1.7), 1); deel(32, 0, 14, 20, t_lijf, 3); deel(64, 0, 6, 28, t_arm, 5); deel(80, 0, 6, 28, t_arm, 7); deel(64, 40, 6, 24, t_been, 9); deel(80, 40, 6, 24, t_been, 12)
Image.fromarray(ent).save(A+'textures/entity/geschilderde.png')
o = np.zeros((T, T, 4), np.uint8)
for v in (0, 40):
    for x in (.30,.68):
        for sp in (0, 14):
            xx = x if sp == 0 else 1-x; px, py = int((sp+14*xx)*2), int((v+18*.39)*2); o[py:py+1, px:px+1] = (255,250,236,255)
Image.fromarray(o).save(A+'textures/entity/geschilderde_ogen.png')
json.dump(ALLES, open('/tmp/varianten.json', 'w')); print(len(ALLES), 'schilderijen')
# het reuzengezicht op de muur van de schilderijwereld: elk teken is een blok
PAL = {'z':(8,10,15),'g':(54,57,61),'d':(77,51,35),'r':(142,60,46),'l':(135,107,98),'w':(209,178,161),'b':(229,225,207),'k':(223,224,220)}
regels = []
for v in range(2):
    k = Doek(3, 3, 16); k.verloop((44,26,24), (10,8,10)); kop(k, .5, .42, .36 if v == 0 else .38, 0, .15 if v == 0 else 1.25); im = k.im.resize((44, 34), Image.BOX); a = np.asarray(im).astype(int)
    for y in range(34): regels.append(''.join(min(PAL, key=lambda c: sum((int(a[y, x, i])-PAL[c][i])**2 for i in range(3))) for x in range(44)))
open(RES+'/data/schilderij/gezicht.txt', 'w').write('\n'.join(regels))
