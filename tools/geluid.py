"""Maakt alle geluiden van de mod zelf."""
import numpy as np, subprocess, sys
from scipy.signal import butter, sosfilt
SR = 44100; OUT = sys.argv[1]; rng = np.random.default_rng(2027)
T = lambda s: np.arange(int(SR*s))/SR
def F(x, lo=None, hi=None):
    if lo: x = sosfilt(butter(2, lo, 'high', fs=SR, output='sos'), x)
    if hi: x = sosfilt(butter(2, hi, 'low', fs=SR, output='sos'), x)
    return x
N = lambda s: rng.normal(size=int(SR*s))
def galm(x, secs, mix):
    n = int(SR*secs); ir = F(rng.normal(size=n)*np.exp(-np.linspace(0, 7, n)), 150, 3000); ir /= np.sqrt((ir**2).sum()); m = len(x)+n
    return np.concatenate([x, np.zeros(n)])*(1-mix)+np.fft.irfft(np.fft.rfft(x, m)*np.fft.rfft(ir, m), m)*mix
def ogg(naam, x, piek=.85, uit=True):
    x = x/np.abs(x).max()*piek
    if uit: f = min(900, len(x)//8); x[-f:] *= np.linspace(1, 0, f)
    subprocess.run(['ffmpeg','-y','-loglevel','error','-f','f32le','-ar',str(SR),'-ac','1','-i','-','-c:a','libvorbis','-q:a','4','-map_metadata','-1',f'{OUT}/{naam}.ogg'], input=x.astype('<f4').tobytes(), check=True); print(naam, round(len(x)/SR, 1))
def leg(buf, x, op):
    a = int(op*SR); e = min(len(buf), a+len(x)); buf[a:e] += x[:e-a]
# nagels over canvas
b = np.zeros(int(SR*2.6))
for i in range(5):
    d = rng.uniform(.28, .5); x = T(d); s = F(N(d), 1400, 6500)[:len(x)]*(.55+.45*np.sin(2*np.pi*(55+30*x/d)*x))*np.sin(np.pi*x/d)**.5; leg(b, s, .1+i*.46)
ogg('gekras', galm(b, .9, .25))
# doffe bons + schuiven: iets komt van de muur
b = np.zeros(int(SR*1.9)); x = T(.5); leg(b, np.sin(2*np.pi*(74-30*x)*x)*np.exp(-x*9)*1.6+F(N(.5), 100, 900)*np.exp(-x*22), .05); x = T(.9); leg(b, F(N(.9), 250, 1500)*np.sin(np.pi*x/.9)*.5, .55); x = T(.3); leg(b, np.sin(2*np.pi*62*x)*np.exp(-x*14), 1.4)
ogg('bons', galm(b, 1.2, .3))
# natte, snelle voetstappen van links naar rechts
b = np.zeros(int(SR*1.7))
for i in range(12):
    x = T(.13); g = np.sin(np.pi*(i+.5)/12); leg(b, (F(N(.13), 200, 2600)*np.exp(-x*42)+np.sin(2*np.pi*95*x)*np.exp(-x*38))*g*rng.uniform(.8, 1.1), .03+i*.125)
ogg('rennen', galm(b, .6, .25))
# ademhaling door een keel van verf
x = T(3.2); e = np.clip(np.sin(2*np.pi*x/1.6), 0, 1)**1.4+.6*np.clip(-np.sin(2*np.pi*x/1.6), 0, 1)**2; r = F(N(3.2), 350, 1700)*e*(.6+.4*np.sign(np.sin(2*np.pi*31*x)))
ogg('adem', galm(r, .8, .2))
# gil: gescheurde viool
x = T(2.3); f = 610+240*np.sin(2*np.pi*5.1*x)*x-190*x; s = sum(((np.cumsum(f*k)/SR)%1-.5)*a for k, a in ((1,1),(1.06,.8),(1.51,.6),(2.02,.5))); s = np.tanh(1.8*F(s+F(N(2.3), 1500, 6000)*.7, 350, 6000))*np.minimum(1, x*45)*np.exp(-np.maximum(0, x-1.4)*4)
ogg('gil', galm(s+np.sin(2*np.pi*48*x)*np.exp(-x*2.5), 1.4, .3), .95)
# strijkers die niet kloppen (sluipend)
x = T(5); s = sum(((f*x+.004*np.sin(2*np.pi*r*x))%1-.5)*a for f, r, a in ((146.8,4.7,1),(155.6,5.3,.9),(220.4,5.9,.5),(233.5,4.1,.5))); ogg('viool', galm(F(s, 120, 1500)*(x/5)**1.6, 2, .45), .75)
# canvas scheurt
x = T(.9); s = F(N(.9), 700, 8000)*(.5+.5*np.sign(np.sin(2*np.pi*(38+70*x)*x)))*np.minimum(1, x*30)*np.exp(-np.maximum(0, x-.6)*9); ogg('scheur', galm(s, .5, .15))
# fluisterende galerij
b = np.zeros(int(SR*3.4))
for i in range(26):
    d = rng.uniform(.07, .2); x = T(d); c = rng.choice([900, 1600, 2400, 3300]); leg(b, F(N(d), c*.7, c*1.4)*np.sin(np.pi*x/d)*rng.uniform(.4, 1), rng.uniform(0, 3.1))
ogg('fluister', galm(b, 1.8, .5), .7)
# zucht/verdwijnen in verf
x = T(1.3); s = F(N(1.3), 200, 2600)*(x/1.3)**2.4+np.sin(2*np.pi*(420*x-150*x*x))*(x/1.3)**2*.35; b = np.concatenate([s, np.zeros(int(SR*.5))]); x = T(.4); leg(b, F(N(.4), 80, 700)*np.exp(-x*16)*1.4, 1.3); ogg('slok', galm(b, .9, .3))
# uitgang: zachte open toon
x = T(6); s = sum(np.sin(2*np.pi*f*x+.6*np.sin(2*np.pi*.4*x))*a for f, a in ((196,1),(294,.7),(392,.5),(587.5,.25)))*np.sin(np.pi*x/6)**.6; ogg('uitgang', galm(s, 2, .4), .6)
# drone van de schilderijwereld, naadloos
S = 18; x = T(S+3); s = sum(((f*x+.02*np.sin(2*np.pi*r*x))%1-.5)*a for f, r, a in ((36.7,.07,.8),(38.9,.05,.7),(55,.11,.4)))
s = F(s, 28, 210)*1.5+F(N(S+3), 500, 1300)*(.35+.35*np.sin(2*np.pi*x/6))*.35+sum(np.sin(2*np.pi*f*x)*np.clip(np.sin(2*np.pi*x/p+q), 0, 1)**3*.12 for f, p, q in ((311,9,0),(329.5,9,2),(466,6,4)))
n = int(SR*S); f = int(SR*3); k = s[:n].copy(); r = np.linspace(0, 1, f); k[:f] = k[:f]*r+s[n:n+f]*(1-r); ogg('wereld', k, .7, False)

# ---------------- nieuw in deel 2 ----------------
rng = np.random.default_rng(88)
def snik(dur, f0, kracht=1.0):
    x = T(dur); f = f0*(1+.16*np.sin(np.pi*x/dur)-.10*x/dur)*(1+.03*np.sin(2*np.pi*6.5*x)); bron = sum(np.sin(2*np.pi*np.cumsum(f*k)/SR)/k**1.2 for k in range(1, 12))
    v = sum(F(bron, a, b)*g for a, b, g in ((300,560,1),(800,1200,.55),(2100,2900,.22))); return (v+F(N(dur), 900, 4200)[:len(x)]*.16)*np.sin(np.pi*x/dur)**.8*kracht*(1+.35*np.sign(np.sin(2*np.pi*31*x)))
b = np.zeros(int(SR*4.2))
for op, d, f, k in ((.05,.75,158,1),(.95,.20,176,.7),(1.22,.18,170,.65),(1.47,.17,166,.6),(1.95,1.25,150,1),(3.45,.22,160,.55),(3.72,.30,148,.6)): leg(b, snik(d, f, k), op)
for op in (.80,1.72,3.22): x = T(.3); leg(b, F(N(.3), 700, 3800)*np.sin(np.pi*x/.3)*.22, op)
ogg('huilen', galm(b, 2.2, .45), .8)
# vrede: rustige tokkel (eigen melodie), vogels en wind
S2 = 26; b = np.zeros(int(SR*(S2+4)))
def tok(m, s=2.6): x = T(s); f = 440*2**((m-69)/12); return (np.sin(2*np.pi*f*x)+.4*np.sin(4*np.pi*f*x)*np.exp(-x*3)+.12*np.sin(6*np.pi*f*x)*np.exp(-x*7))*np.exp(-x*2.1)*np.minimum(1, x*300)
for i, m in enumerate((60,64,67,72,71,67,64,62, 57,60,64,69,67,64,60,59, 53,57,60,65,64,60,57,55, 55,59,62,67,65,62,59,60)): leg(b, tok(m)*(.9 if i%4==0 else .6), i*.78+rng.uniform(0,.03)); 
for i, m in enumerate((48,45,41,43)): leg(b, tok(m, 5)*.8, i*6.24)
for _ in range(16):
    op = rng.uniform(0, 24); fb = rng.uniform(2400, 4300)
    for q in range(rng.integers(2, 6)): d = rng.uniform(.05, .12); x = T(d); leg(b, np.sin(2*np.pi*(fb*x+rng.uniform(-6000, 6000)*x*x))*np.sin(np.pi*x/d)*.10, op+q*rng.uniform(.11, .17))
ogg('vrede', galm(b+F(rng.normal(size=len(b)), 200, 700)*.02, 1.8, .3), .6)
# hetzelfde wijsje, maar op een kapot speeldoosje
b = np.zeros(int(SR*9)); t0 = .1
for i, m in enumerate((72,76,79,84,83,79,76,74)):
    x = T(1.8); f = 440*2**((m-69+rng.uniform(-.5, .25))/12); leg(b, (np.sin(2*np.pi*f*x)*np.exp(-x*3)+.4*np.sin(2*np.pi*f*2.76*x)*np.exp(-x*7)), t0); t0 += .62+.07*i
ogg('doosje', galm(F(b, 300, 4500), 2.4, .5), .6)
# alles breekt open naar normaal
x = T(3.4); s = sum(np.sin(2*np.pi*f*x*(1+.10*x/3.4))*a for f, a in ((261.6,1),(329.6,.8),(392,.7),(523.3,.5),(784,.3)))*(x/3.4)**1.5+F(N(3.4), 1500, 9000)*(x/3.4)**3*.8; s[-int(SR*.05):] *= np.linspace(1, 0, int(SR*.05)); ogg('vrij', galm(s, 2.5, .4), .85)
