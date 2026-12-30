"""Deel 2: het verleden van de entiteit (eigen werk, geen bestaande schilderijen)."""
import sys, os, json, math
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
RES = sys.argv[1]; A = RES+'/assets/schilderij2/'; D = RES+'/data/schilderij2/painting_variant/'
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
        json.dump({"asset_id": f"schilderij2:{naam}", "width": s.w, "height": s.h}, open(D+naam+'.json', 'w')); ALLES[naam] = (s.w, s.h)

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

LET = {'M':[(0,1,0,0),(0,0,.5,.6),(.5,.6,1,0),(1,0,1,1)],'A':[(0,1,.5,0),(.5,0,1,1),(.2,.62,.8,.62)],'K':[(0,0,0,1),(1,0,0,.55),(.2,.45,1,1)],'E':[(0,0,0,1),(0,0,1,0),(0,.5,.8,.5),(0,1,1,1)],
 'N':[(0,1,0,0),(0,0,1,1),(1,1,1,0)],'G':[(1,.1,.4,0),(.4,0,0,.4),(0,.4,.1,.9),(.1,.9,.6,1),(.6,1,1,.8),(1,.8,1,.55),(1,.55,.6,.55)],'L':[(0,0,0,1),(0,1,1,1)],'R':[(0,0,0,1),(0,0,.9,.1),(.9,.1,.9,.42),(.9,.42,0,.52),(.3,.52,1,1)],
 'I':[(.5,0,.5,1)],'J':[(.8,0,.8,.8),(.8,.8,.4,1),(.4,1,0,.75)],'V':[(0,0,.5,1),(.5,1,1,0)],'O':[(.5,0,0,.4),(0,.4,.2,.95),(.2,.95,.8,.95),(.8,.95,1,.4),(1,.4,.5,0)],'S':[(1,.08,.3,0),(.3,0,0,.28),(0,.28,.9,.62),(.9,.62,.8,.95),(.8,.95,0,.92)],
 'C':[(1,.12,.4,0),(.4,0,0,.5),(0,.5,.4,1),(.4,1,1,.88)],'H':[(0,0,0,1),(1,0,1,1),(0,.5,1,.5)],'D':[(0,0,0,1),(0,0,.8,.2),(.8,.2,.85,.75),(.85,.75,0,1)]}
LET.update({'B':[(0,0,0,1),(0,0,.8,.12),(.8,.12,.8,.4),(.8,.4,0,.48),(.3,.48,1,.62),(1,.62,.9,.95),(.9,.95,0,1)],'F':[(0,0,0,1),(0,0,1,0),(0,.5,.8,.5)],'T':[(0,0,1,0),(.5,0,.5,1)],'W':[(0,0,.25,1),(.25,1,.5,.45),(.5,.45,.75,1),(.75,1,1,0)],
 'Z':[(0,0,1,0),(1,0,0,1),(0,1,1,1)],'U':[(0,0,.05,.8),(.05,.8,.5,1),(.5,1,.95,.8),(.95,.8,1,0)],'P':[(0,0,0,1),(0,0,.9,.1),(.9,.1,.9,.48),(.9,.48,0,.55)],'?':[(0,.15,.5,0),(.5,0,1,.2),(1,.2,.5,.6),(.5,.85,.5,1)],
 '^':[(.5,0,.5,1),(.5,0,0,.4),(.5,0,1,.4)]})

# ---------------- mensen ----------------
HUID=(214,166,130); BRUIN=(92,56,32); BLOND=(206,170,92); KIEL=(176,162,136); GEEL=(214,172,64); BROEK=(58,62,96)
def mensje(k, x, g, h, shirt=KIEL, haar=BRUIN, broek=BROEK, kijkt=0, baret=None, jurk=False, armen=((-1,.0),(1,.0)), rug=False, mond=0):
    """blokkig poppetje, zelfde stijl als in deel 1; armen: (kant, omhoog 0..1)"""
    a = k.H/k.W; Y = lambda v: g-v*h; X = lambda v: x+v*h*a
    if jurk: k.poly([(X(-.17),Y(.04)),(X(-.10),Y(.62)),(X(.10),Y(.62)),(X(.17),Y(.04))], shirt)
    else:
        k.poly([(X(-.10),Y(0)),(X(-.10),Y(.38)),(X(.10),Y(.38)),(X(.10),Y(0))], broek); k.lijn([(X(0),Y(.02)),(X(0),Y(.34))], tuple(int(v*.7) for v in broek), .006)
        k.poly([(X(-.12),Y(.36)),(X(-.12),Y(.74)),(X(.12),Y(.74)),(X(.12),Y(.36))], shirt)
    for s, o in armen:
        sx, sy = X(.13*s), Y(.68); hx, hy = X(s*(.17+.20*o)), Y(.40+.42*o); d = .055*h*k.H/k.u
        k.lijn([(sx,sy),(hx,hy)], tuple(int(v*.86) for v in shirt), d); k.oval(hx, hy, d*.55, d*.55, HUID)
    k.poly([(X(-.13),Y(.74)),(X(-.13),Y(1)),(X(.13),Y(1)),(X(.13),Y(.74))], haar if rug else HUID)
    if not rug:
        k.poly([(X(-.135),Y(.92)),(X(-.135),Y(1.01)),(X(.135),Y(1.01)),(X(.135),Y(.92))], haar)
        for e in (-.06,.06): k.oval(X(e+.02*kijkt), Y(.86), .016*h*k.H/k.u, .02*h*k.H/k.u, INKT)
        if mond > 0: k.oval(X(0), Y(.79), .02*h*k.H/k.u, .028*h*k.H/k.u, (90,30,30))
        elif mond < 0: k.lijn([(X(-.045),Y(.80)),(X(0),Y(.785)),(X(.045),Y(.80))], (130,64,54), .009*h*k.H/k.u)
    if jurk: k.poly([(X(-.15),Y(.70)),(X(-.15),Y(1)),(X(-.10),Y(1)),(X(-.11),Y(.70))], haar); k.poly([(X(.15),Y(.70)),(X(.15),Y(1)),(X(.10),Y(1)),(X(.11),Y(.70))], haar)
    if baret: k.oval(X(-.02), Y(1.02), .16*h*k.H/k.u, .06*h*k.H/k.u, baret); k.oval(X(.02), Y(1.08), .02*h*k.H/k.u, .02*h*k.H/k.u, baret)
ROODB=(150,44,38)
def ezel(k, x, g, h, beeld=(232,224,204)):
    a = k.H/k.W
    for dx in (-.22,.22): k.lijn([(x+dx*h*a,g),(x,g-1.05*h)], (108,76,46), .014)
    k.poly([(x-.30*h*a,g-.32*h),(x-.30*h*a,g-.90*h),(x+.30*h*a,g-.90*h),(x+.30*h*a,g-.32*h)], (126,92,54)); k.poly([(x-.27*h*a,g-.35*h),(x-.27*h*a,g-.87*h),(x+.27*h*a,g-.87*h),(x+.27*h*a,g-.35*h)], beeld)
def binnen(k, licht=1.0):
    m = lambda c: tuple(int(v*licht) for v in c); k.verloop(m((132,108,80)), m((96,74,54))); k.poly([(0,.80),(1,.80),(1,1),(0,1)], m((88,58,38)))
    for i in range(9): k.lijn([(i/8,0),(i/8,.80)], m((112,88,64)), .008)
    k.lijn([(0,.80),(1,.80)], m((60,40,28)), .016)

# ---------------- het verleden, in tien schilderijen ----------------
def v1():
    k = landschap(4, 3, 32); ezel(k, .40, .93, .36, (176,196,190)); k.poly([(.365,.80),(.365,.74),(.435,.74),(.435,.80)], (206,186,150)); k.poly([(.355,.745),(.40,.69),(.445,.745)], (132,52,40)); mensje(k, .24, .95, .40, baret=ROODB, armen=((-1,0),(1,.45)), kijkt=1, mond=-1); return k
def v2():
    k = Doek(4, 3, 32); k.verloop((150,176,186), (222,208,172), 0, .6); k.poly([(0,.62),(1,.62),(1,1),(0,1)], (142,120,86))
    for x, c in ((.02,(176,150,112)),(.30,(150,128,100)),(.72,(184,160,122))): k.poly([(x,.66),(x,.30),(x+.24,.30),(x+.24,.66)], c); k.poly([(x-.02,.31),(x+.12,.12),(x+.26,.31)], (116,58,44)); k.poly([(x+.09,.66),(x+.09,.46),(x+.15,.46),(x+.15,.66)], (66,44,32))
    ezel(k, .40, .95, .34, (214,166,130)); mensje(k, .24, .96, .40, baret=ROODB, armen=((-1,0),(1,.45)), kijkt=1, mond=-1)
    for x, c, h, j in ((.58,(150,60,54),(40,30,28),0),(.72,(74,110,62),BLOND,0),(.87,(120,84,140),BRUIN,1)): mensje(k, x, .95, .37, c, h, kijkt=-1, mond=-1, jurk=bool(j), armen=((-1,.8),(1,.8)))
    return k
def samen(k, x=.44, g=.94):
    mensje(k, x, g, .42, baret=ROODB, kijkt=1, mond=-1); mensje(k, x+.13, g, .25, GEEL, BLOND, jurk=True, kijkt=-1, mond=-1, armen=((-1,.35),(1,0)))
def v3():
    k = landschap(4, 3, 32, .98); s = Image.new('RGB', k.im.size, (255,176,92)); k.im = Image.blend(k.im, s, .22); k.d = ImageDraw.Draw(k.im); k.oval(.62, .30, .07, .07, (255,226,150)); samen(k, .26); return k
def v4():
    k = Doek(4, 3, 32); binnen(k, .42); k.poly([(.44,.80),(.44,.60),(.92,.60),(.92,.80)], (52,34,26)); k.poly([(.42,.61),(.42,.57),(.94,.57),(.94,.61)], (74,50,36))
    k.oval(.68, .36, .30, .26, (58,20,22)); k.oval(.68, .38, .20, .19, (84,24,24)); k.poly([(.60,.57),(.58,.36),(.78,.36),(.76,.57)], (24,20,26)); k.oval(.68, .36, .13, .035, (6,4,8))
    for x, l in ((.61,.12),(.66,.26),(.745,.19)): k.lijn([(x,.37),(x,.37+l)], (6,4,8), .022)
    k.lijn([(.66,.36),(.60,.14)], (150,112,70), .018); mensje(k, .25, .94, .56, tuple(int(v*.6) for v in KIEL), baret=(96,28,26), kijkt=1, armen=((-1,0),(1,.6))); return k
def v5():
    k = Doek(4, 3, 32); binnen(k, .62); ezel(k, .56, .92, .72, (22,16,20)); mensje(k, .56, .60, .36, (150,120,46), (150,124,70), jurk=True, armen=((-1,.9),(1,.9)), mond=1)
    k.poly([(.80,.92),(.80,.72),(.92,.72),(.92,.92)], (92,62,40)); k.poly([(.785,.74),(.785,.70),(.935,.70),(.935,.74)], (120,82,52)); k.lijn([(.86,.70),(.83,.62),(.88,.60)], GEEL, .016)
    mensje(k, .22, .97, .56, tuple(int(v*.8) for v in KIEL), baret=(120,36,32), kijkt=1, armen=((-1,.95),(1,.95)), mond=1); k.lijn([(.30,.96),(.40,.93),(.52,.95)], (8,5,9), .03); return k
def v6():
    k = Doek(4, 3, 32); k.verloop((14,14,30), (70,34,30), 0, .75); k.poly([(0,.74),(1,.70),(1,1),(0,1)], (24,26,22)); k.poly([(.56,.80),(.56,.44),(.88,.44),(.88,.80)], (104,88,68)); k.poly([(.52,.46),(.72,.18),(.92,.46)], (84,30,26))
    k.poly([(.67,.64),(.67,.51),(.78,.51),(.78,.64)], (226,180,84)); mensje(k, .725, .70, .20, (30,24,24), (20,16,16)); k.poly([(.67,.80),(.67,.64),(.78,.64),(.78,.80)], (104,88,68)); k.poly([(.70,.80),(.70,.66),(.75,.66),(.75,.80)], (46,30,22))
    for i, x in enumerate((.05,.16,.27,.39,.50)):
        mensje(k, x, .99+.01*(i%2), .40+.03*(i%3), (26,22,28), (16,14,18), (18,16,22), rug=True, armen=((-1,0),(1,.95) if i%2==0 else (1,.1)))
        if i % 2 == 0: fx = x+.075*1.5; k.lijn([(fx,.66),(fx,.52)], (90,60,36), .014); k.oval(fx, .49, .055, .075, (150,56,22)); k.oval(fx, .49, .035, .05, (244,160,50)); k.oval(fx, .50, .016, .025, (255,236,160))
    return k
def v7():
    k = Doek(4, 3, 32); binnen(k, .36); k.poly([(.44,.90),(.44,.08),(.92,.08),(.92,.90)], (150,112,52)); k.poly([(.475,.86),(.475,.13),(.885,.13),(.885,.86)], (12,9,14))
    for i in range(5): k.d.arc([(.68-.17+.03*i)*k.W, (.48-.30+.055*i)*k.H, (.68+.17-.03*i)*k.W, (.48+.30-.055*i)*k.H], 40*i, 40*i+230, fill=(70-8*i,24,28), width=int(.018*k.u))
    mensje(k, .46, .95, .58, tuple(int(v*.75) for v in KIEL), baret=(110,32,30), rug=True, armen=((-1,0),(1,.75))); k.poly([(.505,.86),(.505,.55),(.60,.55),(.60,.86)], (12,9,14)); return k
def v8():
    k = Doek(4, 3, 32, (222,216,198)); k.verloop((214,206,184), (232,226,210)); figuur(k, .34, .95, .84, None, 1, (74,64,58)); mensje_lijn(k, .78, .88, .30); return k
def mensje_lijn(k, x, g, h):
    a = k.H/k.W; P = lambda u, v: (x+u*h*a, g-v*h); c = (150,140,122)
    k.lijn([P(-.17,.04),P(-.10,.62),P(.10,.62),P(.17,.04),P(-.17,.04)], c, .010); k.lijn([P(-.13,.72),P(-.13,1),P(.13,1),P(.13,.72),P(-.13,.72)], c, .010); k.lijn([P(-.11,.58),P(-.30,.40)], c, .010); k.lijn([P(.11,.58),P(.30,.40)], c, .010)
def v9():
    k = Doek(4, 3, 32); k.verloop((52,34,32), (26,18,20)); r = np.random.default_rng(4); n = 0; pal = [(54,138,146),(150,60,54),(74,110,62),(120,84,140),(176,120,52),(60,70,120)]
    for y in (.04,.36,.68):
        for x in (.02,.19,.36,.53,.70,.87):
            if x in (.36,.53): n += 1; continue
            k.poly([(x,y),(x+.12,y),(x+.12,y+.26),(x,y+.26)], (128,96,46)); k.poly([(x+.012,y+.018),(x+.108,y+.018),(x+.108,y+.242),(x+.012,y+.242)], (38,28,30)); c = (54,138,146) if (x, y) == (.70,.36) else pal[r.integers(6)]
            k.poly([(x+.025,y+.242),(x+.025,y+.17),(x+.095,y+.17),(x+.095,y+.242)], c); k.poly([(x+.036,y+.175),(x+.036,y+.075),(x+.084,y+.075),(x+.084,y+.175)], HUID); k.poly([(x+.034,y+.10),(x+.034,y+.065),(x+.086,y+.065),(x+.086,y+.10)], [BRUIN,(40,30,28),BLOND][r.integers(3)] if (x, y) != (.70,.36) else BRUIN)
            for e in (.050,.070): k.oval(x+e, y+.122, .008, .010, INKT)
            k.oval(x+.060, y+.152, .010, .013, (70,24,24)); n += 1
    figuur(k, .505, 1.0, .97, None, 1, INKT, True, [((0,.74),(-.20,.72),(-.36,.60)), ((0,.74),(.20,.70),(.33,.58))]); return k
def zit(k, x, g, h):                                          # hij, huilend, op zijn rug gezien
    a = k.H/k.W; P = lambda u, v: (x+u*h*a, g-v*h); d = .07*h*k.H/k.u
    k.lijn([P(-.10,.16),P(-.34,.05),P(-.12,.03)], INKT, d); k.lijn([P(.10,.16),P(.34,.05),P(.12,.03)], INKT, d); k.lijn([P(0,.10),P(0,.62)], INKT, d*3)
    k.lijn([P(-.10,.58),P(-.30,.44),P(-.10,.74)], INKT, d*.9); k.lijn([P(.10,.58),P(.30,.44),P(.10,.74)], INKT, d*.9); k.oval(*P(0,.84), .12*h*k.H/k.u, .16*h*k.H/k.u, BOTD); k.oval(*P(0,.85), .10*h*k.H/k.u, .14*h*k.H/k.u, (176,164,140))
def v10():
    k = Doek(4, 3, 32, (58,42,34)); c = (.5,.46); w = .10; hh = .15
    k.poly([(0,0),(1,0),(c[0]+w,c[1]-hh),(c[0]-w,c[1]-hh)], (44,32,28)); k.poly([(0,1),(1,1),(c[0]+w,c[1]+hh),(c[0]-w,c[1]+hh)], (74,50,36)); k.poly([(.30,1),(.70,1),(c[0]+w*.4,c[1]+hh),(c[0]-w*.4,c[1]+hh)], (116,30,30))
    k.poly([(0,0),(c[0]-w,c[1]-hh),(c[0]-w,c[1]+hh),(0,1)], (150,138,120)); k.poly([(1,0),(c[0]+w,c[1]-hh),(c[0]+w,c[1]+hh),(1,1)], (128,116,102)); k.poly([(c[0]-w,c[1]-hh),(c[0]+w,c[1]-hh),(c[0]+w,c[1]+hh),(c[0]-w,c[1]+hh)], (40,30,30))
    for t0, t1 in ((.06,.30),(.42,.60),(.68,.80),(.86,.93)):
        X = lambda t: (c[0]-w)*t; B = lambda t: (c[1]-hh)*t; O = lambda t: 1+(c[1]+hh-1)*t; q = lambda t, f: (X(t), B(t)+(O(t)-B(t))*f)
        k.poly([q(t0,.24),q(t1,.24),q(t1,.64),q(t0,.64)], (128,96,46)); k.poly([q(t0+.02,.27),q(t1-.02,.27),q(t1-.02,.61),q(t0+.02,.61)], (40,30,34))
    zit(k, .5, c[1]+hh, .26); mensje(k, .5, 1.10, .46, (54,138,146), BRUIN, rug=True); return k
for i, f in enumerate((v1, v2, v3, v4, v5, v6, v7, v8, v9, v10)): f().klaar(f'verhaal_{i+1}', 60+i, .75, 64)
k = landschap(4, 3, 32); samen(k, .26); k.klaar('samen', 5, 1.0, 64)
landschap(4, 3, 32).klaar('thuis', 5, 1.0, 64)
for w, h in MATEN: k = Doek(w, h, 16, (10,9,11)); k.klaar(f'zwart_{w}x{h}', 12, .5, 8)
def bramkop(k):                                               # gewoon portret, zelfde als in deel 1
    k.verloop((92,104,88), (52,58,54)); k.poly([(.12,1),(.2,.68),(.42,.60),(.58,.60),(.8,.68),(.88,1)], (44,116,124)); k.poly([(.43,.64),(.43,.5),(.57,.5),(.57,.64)], (196,150,118))
    k.poly([(.33,.54),(.33,.22),(.67,.22),(.67,.54)], HUID); k.poly([(.31,.32),(.31,.17),(.69,.17),(.69,.32),(.62,.27),(.38,.27)], BRUIN)
    for x in (.42,.58): k.poly([(x-.04,.36),(x-.04,.325),(x+.04,.325),(x+.04,.36)], (240,238,230)); k.poly([(x-.008,.36),(x-.008,.325),(x+.022,.325),(x+.022,.36)], (48,70,130))
    k.lijn([(.44,.455),(.50,.475),(.56,.455)], (116,58,50), .014)
k = Doek(3, 3, 32); bramkop(k); k.klaar('bram_0', 34, .7)
# het schilderij op zolder: Bram staat erin en beweegt niet. drie rimpelingen
for i in range(3):
    k = Doek(3, 4, 32, (222,216,198)); k.verloop((206,198,178), (236,230,214)); k.poly([(0,.74),(1,.74),(1,1),(0,1)], (214,206,186)); 
    for q in range(4): rr = .18+.16*((q+i/3) % 4); k.d.ellipse([k.W*.5-rr*k.u, k.H*.5-rr*k.u*1.25, k.W*.5+rr*k.u, k.H*.5+rr*k.u*1.25], outline=(190,180,158), width=int(.012*k.u))
    mensje(k, .5, .82, .46, (54,138,146), BRUIN, (52,54,92), mond=1, armen=((-1,.25),(1,.7))); k.klaar(f'zolder_{i}', 80+i, .6, 48)

# ---------------- teksten in zijn oude huis ----------------
def tekst(naam, w, h, regels, seed, papier=None, inkt=(30,20,22), rood=()):
    r = np.random.default_rng(seed); papier = papier or [(196,184,156),(34,24,26),(176,160,130),(86,28,26)][seed % 4]
    if sum(papier) < 260 and inkt == (30,20,22): inkt = (206,196,172)
    k = Doek(w, h, 32, papier); k.oval(.4, .4, .6, .4, tuple(min(255, int(v*1.07)) for v in papier)); n = len(regels); rh = .88/n
    for i, regel in enumerate(regels):
        b = min(.90/len(regel), rh*.80*k.H/k.W*1.15); hh = min(rh*.74, b*k.W/k.H*1.7); x = .5-len(regel)*b/2+b*.14; y = .06+rh*i+(rh-hh)/2; kl = (150,22,18) if i in rood else inkt
        for c in regel:
            for x1, y1, x2, y2 in LET.get(c, []):
                j = lambda: r.uniform(-.007, .007); k.lijn([(x+x1*b*.70+j(), y+y1*hh+j()), (x+x2*b*.70+j(), y+y2*hh+j())], kl, max(.026, min(.05, b*.16*k.W/k.u)))
            x += b
        if i in rood:
            for _ in range(3): q = r.uniform(.2, .8); k.lijn([(q,y+hh*.9),(q,y+hh*.9+r.uniform(.04,.14))], kl, .012)
    k.klaar(naam, seed, .4, 20)
TEKST = [(4,2,['HET IS','ZIJN SCHULD'],(1,)),(2,1,['ZIJN SCHULD'],(0,)),(2,2,['WAAR','IS','ZIJ'],()),(4,3,['HIJ','SCHILDERDE','HAAR WEG'],(2,)),(3,3,['VERBRAND','ZE','ALLEMAAL'],()),(2,2,['KIJK','NIET'],()),
 (2,1,['SPIJT'],()),(2,2,['KOM','TERUG'],(1,)),(4,2,['HIJ HUILT','NOG STEEDS'],()),(4,3,['LAAT ONS','ERUIT'],(1,)),(1,1,['ZIJ'],()),(1,1,['WEG'],(0,)),(1,2,['OP','ZOL','DER','^'],(3,)),(2,1,['BLIJF WEG'],()),(3,3,['DE VERF','WORDT','NOOIT','DROOG'],()),(2,2,['ZING','VOOR','HAAR'],()),(1,2,['HIJ','WAS','LIEF'],()),(4,4,['ZIJN','SCHULD','ZIJN','SCHULD'],(1,3)),(1,1,['NEE'],()),(3,4,['WIJ','HEBBEN','HEM','ZO','GEMAAKT'],(2,))]
for i, (w, h, r_, rd) in enumerate(TEKST): tekst(f'tekst_{i}', w, h, r_, 100+i, rood=rd)
# kindertekeningen
k = Doek(1, 1, 32, (232,226,208)); mensje_lijn(k, .32, .88, .62); k.lijn([(.62,.88),(.66,.42),(.62,.30),(.72,.24),(.78,.34),(.70,.42),(.74,.88)], (60,60,120), .04); k.oval(.82, .14, .10, .10, (230,190,70)); k.klaar('kind_0', 130, .3, 20)
k = Doek(2, 1, 32, (232,226,208)); k.lijn([(.10,.86),(.10,.46),(.36,.46),(.36,.86),(.10,.86)], (150,60,50), .05); k.lijn([(.06,.48),(.23,.16),(.40,.48)], (150,60,50), .05); figuur(k, .74, .92, .84, None, 1, (40,36,44)); mensje_lijn(k, .55, .92, .42); k.klaar('kind_1', 131, .3, 20)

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
# nieuw in deel 2: dezelfde entiteit, van achteren gezien
def t_achterkop(d, W, H): d.ellipse([W*.06, H*.02, W*.94, H*.98], fill=C((118,102,84))); d.ellipse([W*.10, H*.04, W*.88, H*.92], fill=C((176,164,140))); [d.line([(W*x, H*.16), (W*(x-.04), H*.8)], fill=C((132,116,96)), width=int(W*.03)) for x in (.3,.5,.68)]
def t_rug(d, W, H): d.polygon([(0,H*.12),(W*.35,0),(W*.65,0),(W,H*.12),(W*.80,H*.6),(W*.86,H),(W*.14,H),(W*.20,H*.6)], fill=C((26,22,28))); [d.line([(W*.5,H*(.12+.11*i)),(W*.5,H*(.18+.11*i))], fill=C((58,48,56)), width=int(W*.09)) for i in range(7)]
deel(0, 64, 14, 18, t_achterkop, 1); deel(32, 40, 14, 20, t_rug, 3)
Image.fromarray(ent).save(A+'textures/entity/geschilderde.png')
o = np.zeros((T, T, 4), np.uint8)
for v in (0, 40):
    for x in (.30,.68):
        for sp in (0, 14):
            xx = x if sp == 0 else 1-x; px, py = int((sp+14*xx)*2), int((v+18*.39)*2); o[py:py+1, px:px+1] = (255,250,236,255)
Image.fromarray(o).save(A+'textures/entity/geschilderde_ogen.png')
# ---------------- Bram: gewone skin-indeling 64x64 ----------------
b = np.zeros((64, 64, 4), np.uint8); r = np.random.default_rng(6)
def vlak(x, y, w, h, c, n=5): b[y:y+h, x:x+w, :3] = np.clip(np.array(c)+r.integers(-n, n+1, (h, w, 1)), 0, 255); b[y:y+h, x:x+w, 3] = 255
def doos(u, v, w, h, d, c): vlak(u+d, v, w, d, c); vlak(u+d+w, v, w, d, tuple(int(q*.7) for q in c)); vlak(u, v+d, 2*(w+d), h, c); vlak(u, v+d, d, h, tuple(int(q*.9) for q in c)); vlak(u+d+w, v+d, d, h, tuple(int(q*.9) for q in c))
SH=(54,138,146); BK=(52,54,92)
doos(0, 0, 8, 8, 8, HUID); vlak(8, 0, 8, 8, BRUIN); vlak(0, 8, 32, 2, BRUIN); vlak(0, 10, 7, 3, BRUIN); vlak(17, 10, 7, 3, BRUIN); vlak(24, 8, 8, 7, BRUIN); vlak(8, 10, 1, 1, BRUIN); vlak(15, 10, 1, 1, BRUIN)
vlak(9, 12, 1, 1, (240,238,230), 0); vlak(10, 12, 1, 1, (48,70,130), 0); vlak(13, 12, 1, 1, (48,70,130), 0); vlak(14, 12, 1, 1, (240,238,230), 0); vlak(11, 13, 2, 1, (190,140,108), 0); vlak(10, 14, 4, 1, (140,84,70), 0)
doos(16, 16, 8, 12, 4, SH); vlak(22, 20, 4, 1, HUID); vlak(20, 28, 8, 1, (40,110,118)); vlak(16, 31, 24, 1, (44,34,30))
for u, v in ((40,16),(32,48)): doos(u, v, 4, 12, 4, SH); vlak(u, v+8, 16, 8, HUID); vlak(u+8, v, 4, 4, HUID)
for u, v in ((0,16),(16,48)): doos(u, v, 4, 12, 4, BK); vlak(u, v+13, 16, 3, (62,60,64)); vlak(u+8, v, 4, 4, (50,48,52))
Image.fromarray(b).save(A+'textures/entity/bram.png')
print(len(ALLES), 'schilderijen'); json.dump(ALLES, open('/tmp/v2.json', 'w'))
