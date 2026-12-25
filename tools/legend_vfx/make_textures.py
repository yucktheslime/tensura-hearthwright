"""Draws the two texture sheets for the 44 legendary power effects. All original vector shapes, no outside art.
   python3 tools/legend_vfx/make_textures.py   -> textures/vfx/legend_shapes.png (8x4) and legend_emblems.png (8x6), 256 px cells,
   each with an _ink version for the dark layer.
   White on black, alpha = square root of brightness (the game drops anything under 10% alpha, so faint light survives).
   A cell can never show up as a solid square."""
import cv2, numpy as np, math, os, sys
S=1024; C=256
OUT=os.path.join(os.path.dirname(__file__),'../../src/main/resources/assets/tensura_hearthwright/textures/vfx')
rng=np.random.default_rng(7)
yy,xx=np.mgrid[0:C,0:C].astype(np.float32); U=(xx+.5)/C; V=(yy+.5)/C
X=U*2-1; Y=V*2-1; Rr=np.sqrt(X*X+Y*Y); A=np.arctan2(Y,X)
def ss(a,b,x):
    t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
def noise(n,oct=4,tile=True,seed=1):
    r=np.random.default_rng(seed); out=np.zeros((C,C),np.float32); amp=1; tot=0
    for o in range(oct):
        k=n*2**o; g=r.random((k,k)).astype(np.float32); g=np.pad(g,((2,2),(2,2)),mode='wrap') if tile else np.pad(g,2,mode='reflect')
        s=C//k if C%k==0 else C/k
        big=cv2.resize(g,(int((k+4)*C/k),int((k+4)*C/k)),interpolation=cv2.INTER_CUBIC); q=int(2*C/k)
        out+=big[q:q+C,q:q+C]*amp; tot+=amp; amp*=.5
    return np.clip(out/tot,0,1)
def vign(p=.92,w=.12): return 1-ss(p-w,p,Rr)
def edge(): # fades the cell border so nothing leaks to the next cell
    m=np.minimum(np.minimum(U,1-U),np.minimum(V,1-V)); return ss(0,.03,m)
shapes={}
shapes[0]=np.exp(-Rr**2*5)*vign(1,.3)                                              # glow
star=np.exp(-np.abs(X)*26)*np.exp(-np.abs(Y)*3.2)+np.exp(-np.abs(Y)*26)*np.exp(-np.abs(X)*3.2)+np.exp(-Rr**2*60)
shapes[1]=np.clip(star,0,1)*vign(1,.35)                                            # four point star
ring=np.exp(-((Rr-.8)/.022)**2)+.55*np.exp(-((Rr-.8)/.075)**2)+.6*np.exp(-((Rr-.66)/.009)**2)
t=np.abs(((A/(2*np.pi)*24)%1)-.5); ring+=.8*(t<.06)*(Rr>.68)*(Rr<.75)
shapes[2]=np.clip(ring,0,1)*vign(1,.12)                                            # thin ring with ticks
n=noise(8,4,seed=3)
sl=ss(0,.06,V)*(1-ss(.08,1,V))**1.6; sl=sl*(.55+.75*n)+np.exp(-((V-.08)/.03)**2)   # slash: v=0 sharp edge, v=1 tail
shapes[3]=np.clip(sl,0,1)*ss(0,.03,V)
shapes[4]=np.clip(np.exp(-((V-.5)/.05)**2)+.5*np.exp(-((V-.5)/.16)**2),0,1)*ss(0,.1,V)*(1-ss(.9,1,V))  # bolt core
nb=noise(4,4,seed=5)
shapes[5]=np.clip(np.exp(-((V-.5+(nb-.5)*.18)/.13)**2)*(.6+.7*nb),0,1)*ss(0,.12,V)*(1-ss(.88,1,V))      # soft beam, tiles in u
# flame tongue: base at v=1
w=.62*np.power(np.clip(V,0,1),.75)*(1-ss(.8,1.0,V)*.45); d=X+.22*np.sin(V*7)*(1-V)
fl=(1-ss(.35,1,np.abs(d)/np.maximum(w,1e-3)))*ss(.02,.35,V)*(1-ss(.88,1,V)); nf=noise(5,4,seed=9)
shapes[6]=np.clip(fl*(.55+.9*nf),0,1)*edge()
ns=noise(4,5,seed=11); shapes[7]=np.clip((ns*1.5-.15),0,1)*np.exp(-(Rr/.62)**3)*vign(1,.25)             # smoke
# radial cracks
im=np.zeros((S,S),np.uint8)
def crack(x,y,a,l,th,d):
    if d==0 or l<14: return
    for i in range(4):
        a+=rng.normal(0,.28); nx,ny=x+math.cos(a)*l/4,y+math.sin(a)*l/4
        cv2.line(im,(int(x),int(y)),(int(nx),int(ny)),255,max(1,int(th)),cv2.LINE_AA); x,y=nx,ny; th*=.82
        if rng.random()<.55: crack(x,y,a+rng.choice([-1,1])*rng.uniform(.5,1.1),l*.5,th*.8,d-1)
for i in range(11): crack(S/2,S/2,i/11*2*np.pi+rng.normal(0,.12),410,15,4)
def small(im): return cv2.resize(im,(C,C),interpolation=cv2.INTER_AREA).astype(np.float32)/255
ck=small(im); shapes[8]=np.clip(ck*1.2+.55*cv2.GaussianBlur(ck,(0,0),5),0,1)*vign(.98,.2)
# ice facet: v=0 tip, v=1 root
ice=np.zeros((C,C),np.float32)+.30; ice+=.45*ss(.0,.5,U)*(U<.5); ice+=.22*(U>=.5)
ice+=.5*np.exp(-((U-.5)/.02)**2)+.35*np.exp(-((U-.03)/.03)**2)+.35*np.exp(-((U-.97)/.03)**2); ice*=.75+.5*noise(6,3,seed=13); ice+=.35*np.exp(-(V/.12)**2)
shapes[9]=np.clip(ice,0,1)
sp=.5+.5*np.cos(3*A-9*np.sqrt(Rr+1e-4)*1.6); shapes[10]=np.clip(sp**2.2*(.55+.7*noise(6,3,seed=15)),0,1)*vign(.98,.3)*ss(.02,.2,Rr)  # swirl
# hex tiles (tile in u and v): 4 x 4.6 -> use 4 across, rows spaced so that it repeats
def hexd(u,v):
    nx,ny=4,4; px=u*nx; py=v*ny; best=np.full((C,C),9,np.float32); sec=best.copy()
    for j in range(-1,ny+2):
        for i in range(-1,nx+2):
            cx=i+(.5 if j%2 else 0); dd=np.sqrt((px-cx)**2+((py-j)*1.0)**2)
            sec=np.where(dd<best,best,np.minimum(sec,dd)); best=np.minimum(best,dd)
    return best,sec
b,s=hexd(U,V); hx=s-b; shapes[11]=np.clip(np.exp(-(hx/.05)**2)+.35*np.exp(-(hx/.2)**2)+.12+.1*(1-b),0,1)*.95
# rune band, tiles in u: 8 invented runes made of strokes
im=np.zeros((S,S),np.uint8)
for y in (90,S-90): cv2.line(im,(0,y),(S,y),255,16)
for y in (150,S-150): cv2.line(im,(0,y),(S,y),130,6)
r2=np.random.default_rng(21); G=[(0,0),(1,0),(0,1),(1,1),(0,2),(1,2),(.5,.5),(.5,1.5)]
for k in range(8):
    x0=k*128+34; pts=[(int(x0+p[0]*60),int(262+p[1]*250)) for p in G]; cur=r2.integers(0,6)
    cv2.line(im,pts[k%2],pts[4+k%2],255,15,cv2.LINE_AA)
    for q in range(3):
        nxt=(cur+r2.integers(1,7))%8; cv2.line(im,pts[cur],pts[nxt],255,14,cv2.LINE_AA); cur=nxt
ru=small(im); shapes[12]=np.clip(ru+.5*cv2.GaussianBlur(np.tile(ru,(1,3)),(0,0),5)[:,C:2*C],0,1)*ss(0,.03,V)*(1-ss(.97,1,V))
# feather
im=np.zeros((S,S),np.uint8); L=[];Rgt=[]
for i in range(41):
    t_=i/40; w_=165*math.sin(math.pi*min(1,t_*1.02+.02))**.75*(1-.25*t_); cx=S/2+60*math.sin(t_*2.2)-40; cy=70+t_*800
    L.append((cx-w_,cy+40*(1-t_))); Rgt.append((cx+w_,cy+40*(1-t_)))
cv2.fillPoly(im,[np.array(L+Rgt[::-1],np.int32)],150,cv2.LINE_AA)
for i in range(2,40,2):
    t_=i/40; cx=S/2+60*math.sin(t_*2.2)-40; cy=70+t_*800
    cv2.line(im,(int(cx),int(cy)),(int(L[i][0]),int(L[i][1]-70)),235,5,cv2.LINE_AA); cv2.line(im,(int(cx),int(cy)),(int(Rgt[i][0]),int(Rgt[i][1]-70)),235,5,cv2.LINE_AA)
cv2.polylines(im,[np.array([(S/2+60*math.sin(i/40*2.2)-40,70+i/40*900) for i in range(41)],np.int32)],False,255,14,cv2.LINE_AA)
shapes[13]=small(im)*edge()
# water: caustic foam, tiles
c1=noise(4,3,seed=31); c2=noise(4,3,seed=32); ca=1-np.abs(c1-c2)*7; shapes[14]=np.clip(np.clip(ca,0,1)**2+.16+.12*c1,0,1)
# chain links, tiles in u
im=np.zeros((S,S),np.uint8)
for k in (0,1,2):
    cv2.ellipse(im,(k*512,S//2),(190,140),0,0,360,255,58,cv2.LINE_AA)
for k in (0,1): cv2.line(im,(k*512+110,S//2),(k*512+402,S//2),215,64,cv2.LINE_AA)
shapes[15]=small(im)
# drop, petal, blade, fang, dust, rays, grid ring, cloth, arc wave, fracture glass
dr=(1-ss(.8,1,np.sqrt((X/.55)**2+((Y-.35)/.55)**2))); tip=(np.abs(X)<.52*np.clip((Y+.9)/1.2,0,1)**1.4)*(Y<.35)*(Y>-.9)
dq=(1-ss(.92,1,np.abs(X)/np.maximum(.56*np.sin(np.pi*np.clip((Y+.92)/1.84,0,1)**1.7),1e-3))); shapes[16]=np.clip(dq*(.65+.6*np.exp(-((X+.2)**2+(Y-.2)**2)*14)),0,1)*edge()
pt=1-ss(.75,1,np.abs(X)/np.maximum(.55*np.sin(np.pi*np.clip(V,0,1))**.8,1e-3)); shapes[17]=np.clip(pt*(.45+.6*np.exp(-(X/.12)**2)),0,1)*ss(0,.06,V)*(1-ss(.94,1,V))
# great sword pointing down (v=1 tip)
im=np.zeros((S,S),np.uint8); cv2.fillPoly(im,[np.array([(452,330),(572,330),(560,880),(512,1000),(464,880)])],190,cv2.LINE_AA)
cv2.line(im,(512,330),(512,960),255,16,cv2.LINE_AA); cv2.fillPoly(im,[np.array([(300,300),(512,270),(724,300),(700,350),(512,330),(324,350)])],255,cv2.LINE_AA)
cv2.line(im,(512,120),(512,290),220,40,cv2.LINE_AA); cv2.circle(im,(512,95),44,255,-1,cv2.LINE_AA); g=small(im); shapes[18]=np.clip(g+.5*cv2.GaussianBlur(g,(0,0),6),0,1)*edge()
fg=1-ss(.7,1,np.abs(X+.35*(1-V)**2-.1)/np.maximum(.42*V**.9,1e-3)); shapes[19]=np.clip(fg*(.5+.5*ss(-.4,.3,X))*(1-ss(.93,1,V)),0,1)*edge()      # fang, tip up
ray=(.5+.5*np.cos(A*16))**5+(.5+.5*np.cos(A*16+np.pi))**9*.6; shapes[20]=np.clip(ray*(1-ss(.35,.98,Rr))*ss(.12,.3,Rr)+np.exp(-Rr**2*22),0,1)          # sun rays
gl=np.zeros((S,S),np.uint8); r3=np.random.default_rng(5); pts=[(S/2+r*math.cos(a+j),S/2+r*math.sin(a+j)) for r,k in ((130,6),(290,9),(480,13)) for a in np.linspace(0,2*np.pi,k,endpoint=False) for j in [r3.normal(0,.12)]]
sd=cv2.Subdiv2D((0,0,S,S)); [sd.insert((float(np.clip(p[0],1,S-2)),float(np.clip(p[1],1,S-2)))) for p in pts]
gt=np.zeros((S,S),np.float32)
for tr in sd.getTriangleList():
    p=tr.reshape(3,2)
    if (p<0).any() or (p>S).any(): continue
    cv2.fillConvexPoly(gt,p.astype(np.int32),float(r3.uniform(.08,.42))); cv2.polylines(gt,[p.astype(np.int32)],True,1.0,7,cv2.LINE_AA)
shapes[21]=np.clip(cv2.resize(gt,(C,C),interpolation=cv2.INTER_AREA),0,1)*vign(.96,.08)                                                            # fractured glass
cl=.55+.3*np.sin(U*2*np.pi*2)+.12*noise(8,3,seed=41); shapes[22]=np.clip(cl*(1-.0*V)+.9*(np.abs(V-.06)<.025)+.9*(np.abs(V-.94)<.02),0,1)                 # cloth
sw=np.exp(-((V-.5-.16*np.sin(U*2*np.pi))/.045)**2)+.5*np.exp(-((V-.5+.16*np.sin(U*2*np.pi))/.045)**2); shapes[23]=np.clip(sw,0,1)                         # double wave, tiles
rk=.35+.55*noise(6,4,seed=51); rk+=.5*np.clip(np.gradient(noise(6,4,seed=51),axis=1)*22,-.4,.5); shapes[24]=np.clip(rk,0,1)                                # rock
hp=np.zeros((C,C),np.float32); q=np.maximum(np.abs(X)*.866+np.abs(Y)*.5,np.abs(Y)); shapes[25]=np.clip((q<.84)*(.28+.25*(1-V))+np.exp(-((q-.84)/.04)**2)+.4*np.exp(-((q-.66)/.02)**2),0,1)*edge()   # single hex plate
ln=np.exp(-((U-.5)/.06)**2)*np.sin(np.pi*V)**.6; shapes[26]=np.clip(ln+.4*np.exp(-((U-.5)/.2)**2)*np.sin(np.pi*V),0,1)*edge()                              # light needle
bb=np.exp(-((Rr-.78)/.05)**2)+.8*np.exp(-((X+.34)**2+(Y+.38)**2)*40)+.18*(Rr<.78); shapes[27]=np.clip(bb,0,1)*vign(1,.1)                                    # bubble
wv=ss(0,.75,V)*(.35+.65*np.clip(ca,0,1))+np.exp(-((V-.08-.05*np.sin(U*4*np.pi))/.04)**2); shapes[28]=np.clip(wv,0,1)*ss(0,.03,V)                             # wave crest, tiles in u
hl=(1-ss(.0,1,V))**1.7*(.6+.6*noise(8,3,seed=61)); shapes[29]=np.clip(hl,0,1)[::-1]                                                                       # light curtain, bright at v=1, tiles in u
sq=np.maximum(np.abs(X),np.abs(Y)); shapes[30]=np.clip(np.exp(-((sq-.82)/.02)**2)+.4*np.exp(-((sq-.82)/.07)**2),0,1)*edge()                                 # square frame
sn=np.zeros((S,S),np.uint8)
for k in range(6):
    a=k*np.pi/3; e=np.array([math.cos(a),math.sin(a)]); cv2.line(sn,(512,512),tuple((512+e*430).astype(int).tolist()),255,20,cv2.LINE_AA)
    for r,l in ((170,90),(270,120),(360,80)):
        for sg in (-1,1):
            f=np.array([math.cos(a+sg*.95),math.sin(a+sg*.95)]); p=512+e*r; cv2.line(sn,tuple(p.astype(int).tolist()),tuple((p+f*l).astype(int).tolist()),255,15,cv2.LINE_AA)
g=small(sn); shapes[31]=np.clip(g+.45*cv2.GaussianBlur(g,(0,0),4),0,1)*edge()                                                                              # snowflake

# ---------------------------------------------------------------- emblems: x,y in -1..1, y down
class E:
    def __init__(s): s.i=np.zeros((S,S),np.uint8)
    def p(s,x,y): return (int(round(512+x*430)),int(round(512+y*430)))
    def l(s,*pts,w=26,c=255,close=False): cv2.polylines(s.i,[np.array([s.p(*q) for q in pts],np.int32)],close,c,w,cv2.LINE_AA); return s
    def m(s,*pts,**k): s.l(*pts,**k); return s.l(*[(-x,y) for x,y in pts],**k)
    def f(s,*pts,c=255): cv2.fillPoly(s.i,[np.array([s.p(*q) for q in pts],np.int32)],c,cv2.LINE_AA); return s
    def fm(s,*pts,c=255): s.f(*pts,c=c); return s.f(*[(-x,y) for x,y in pts],c=c)
    def c(s,x,y,r,w=26,c=255): cv2.circle(s.i,s.p(x,y),int(r*430),c,w,cv2.LINE_AA); return s
    def a(s,x,y,rx,ry,a0,a1,w=26,rot=0,c=255): cv2.ellipse(s.i,s.p(x,y),(int(rx*430),int(ry*430)),rot,a0,a1,c,w,cv2.LINE_AA); return s
    def cur(s,fn,n=40,w=26,**k): return s.l(*[fn(i/n) for i in range(n+1)],w=w,**k)
def P(r,deg): a=math.radians(deg); return (r*math.cos(a),r*math.sin(a))
def crown(e,y,w,h,**k): return e.f((-w,y),(-w*1.1,y-h),(-w*.5,y-h*.45),(0,y-h*1.25),(w*.5,y-h*.45),(w*1.1,y-h),(w,y),**k)
def sword(e,x,top,bot,w=.07,ang=0):
    def r(px,py): a=math.radians(ang); return (x+px*math.cos(a)-py*math.sin(a),px*math.sin(a)+py*math.cos(a))
    g=top+(bot-top)*.72; e.f(r(-w,top+.14),r(0,top),r(w,top+.14),r(w*.9,g),r(-w*.9,g)); e.l(r(-.24,g+.02),r(.24,g+.02),w=34); return e.l(r(0,g),r(0,bot),w=30)
def skull(e,y=0,s=1): 
    e.a(0,y-.12*s,.5*s,.48*s,0,360,w=-1); e.f((-.3*s,y+.2*s),(.3*s,y+.2*s),(.24*s,y+.55*s),(-.24*s,y+.55*s)); 
    for x in (-.2,.2): e.c(x*s,y-.08*s,.14*s,w=-1,c=0)
    e.f((0,y+.08*s),(.07*s,y+.22*s),(-.07*s,y+.22*s),c=0)
    for x in (-.1,0,.1): e.l((x*s,y+.36*s),(x*s,y+.55*s),w=12,c=0)
    return e
def heart(e,s=1,y=0,**k): 
    q=[(s*.052*16*math.sin(t)**3,y-s*.052*(13*math.cos(t)-5*math.cos(2*t)-2*math.cos(3*t)-math.cos(4*t))) for t in np.linspace(0,2*np.pi,60)]
    return e.f(*q,**k)
def bolt(e,x=0,y=0,s=1,**k): return e.f(*[(x+a*s,y+b*s) for a,b in ((.12,-.9),(-.36,.12),(-.04,.12),(-.16,.9),(.38,-.18),(.05,-.18),(.32,-.9))],**k)
def drop(e,x,y,s,**k): q=[(x+s*.6*math.sin(t)*math.sin(t/2)**1.2,y-s*math.cos(t)) for t in np.linspace(0,2*np.pi,40)]; return e.f(*[(a,b) for a,b in q],**k)
def wing(e,s=1):
    for k in range(5): e.m((.12,.1),(P(.95*s-.1*k,-62+k*24)[0],P(.95*s-.1*k,-62+k*24)[1]*.9+.1),w=44-5*k)
    return e
D={}
def em(name):
    def deco(fn): D[name]=fn; return fn
    return deco
@em('genocide')
def _(e): skull(e,-.05,.8); [e.l(P(.68,a),P(.96,a),w=30) for a in range(0,360,30)]
@em('true_edge')
def _(e): e.f((0,-1),(.09,-.1),(0,1),(-.09,-.1)); e.m((.2,-.35),(.62,-.35),w=14); e.m((.2,0),(.9,0),w=14); e.m((.2,.35),(.62,.35),w=14)
@em('sovereign_vitality')
def _(e): crown(e,-.3,.42,.45); heart(e,.72,.3); e.l((-.5,.28),(-.2,.28),(-.08,.05),(.08,.5),(.2,.28),(.5,.28),w=22,c=0)
@em('life_reaver')
def _(e): 
    o=[P(.92,a) for a in range(-172,-28,6)]; i=[(P(.92,a)[0]*.86+.06,P(.92,a)[1]*.62-.0) for a in range(-34,-172,-6)]; e.f(*[(x,y+.12) for x,y in o+i]); e.l((.8,-.5),(.3,.95),w=34); drop(e,-.22,.42,.34)
@em('skyfall')
def _(e): wing(e); e.f((0,-.9),(.2,-.45),(.07,-.45),(.07,.8),(-.07,.8),(-.07,-.45),(-.2,-.45))
@em('abyssal_feast')
def _(e): 
    e.a(0,0,.9,.62,0,360,w=30); [e.f((x-.12,-.58+abs(x)*.28),(x+.12,-.58+abs(x)*.28),(x,-.1)) for x in (-.5,-.25,0,.25,.5)]; [e.f((x-.12,.58-abs(x)*.28),(x+.12,.58-abs(x)*.28),(x,.1)) for x in (-.38,-.13,.13,.38)]
@em('death_sentence')
def _(e): e.f((-.45,-.8),(.45,-.8),(0,0)); e.f((-.45,.8),(.45,.8),(0,0)); e.l((-.6,-.86),(.6,-.86),w=44); e.l((-.6,.86),(.6,.86),w=44); e.m((.8,-.5),(.8,.5),w=18)
@em('glacial_prison')
def _(e): [e.l((x,-.75),(x,.75),w=34) for x in (-.5,0,.5)]; [e.f((x-.1,-.72),(x,-1),(x+.1,-.72)) for x in (-.5,0,.5)]; e.l((-.75,-.45),(.75,-.45),w=26); e.l((-.75,.45),(.75,.45),w=26); [e.l((0,0),P(.3,a),w=16) for a in range(30,390,60)]
@em('storm_vortex')
def _(e): [e.a(.06*(-1)**k,-.8+k*.32,.82-.14*k,.17-.02*k,20,340,w=34-3*k) for k in range(6)]
@em('inferno_eruption')
def _(e): 
    for x,s in ((0,1),(-.45,.62),(.45,.62)): e.f(*[(x+s*.42*math.sin(t*math.pi)*(1-t*.35)*sg+s*.12*math.sin(t*6),.6-s*1.45*t) for sg,ts in ((1,np.linspace(0,1,24)),(-1,np.linspace(1,0,24))) for t in ts])
    e.l((-.85,.75),(-.4,.68),(0,.8),(.4,.68),(.85,.75),w=34)
@em('thunder_chain')
def _(e): bolt(e,0,0,.8); [e.c(*P(.82,a),.13,w=22) for a in (-150,-30,30,150)]; [e.l(P(.68,a),P(.4,a),w=14) for a in (-150,-30,30,150)]
@em('void_rift')
def _(e): e.f(*[(.26*math.sin(t*math.pi)*sg+.08*math.sin(t*14),-.95+1.9*t) for sg,ts in ((1,np.linspace(0,1,30)),(-1,np.linspace(1,0,30))) for t in ts]); e.a(0,0,.85,.3,150,390,w=20,rot=-20); e.a(0,0,.62,.2,150,390,w=14,rot=-20)
@em('seismic_pulse')
def _(e): [e.a(0,.55,r,r*.9,195,345,w=34) for r in (.35,.65,.95)]; e.l((0,.55),(-.12,.7),(.08,.82),(-.05,1),w=26); e.c(0,.5,.12,w=-1)
@em('tidal_cage')
def _(e): [e.cur(lambda t,y=y:(-.85+1.7*t,y+.13*math.sin(t*4*math.pi)),w=30) for y in (-.35,0,.35)]; e.a(0,0,.95,.95,0,360,w=20); drop(e,0,-.62,.18); drop(e,0,.68,.18)
@em('echo_strike')
def _(e): [e.a(-.95+.32*k,0,.75,.95,-48,48,w=44-10*k,c=255-45*k) for k in range(4)]; e.c(-.6,0,.12,w=-1)
@em('adaptive_aegis')
def _(e): e.l(*[P(.9,a) for a in range(30,390,60)],close=True,w=36); e.l(*[P(.55,a) for a in range(30,390,60)],close=True,w=20); [e.l(P(.55,a),P(.9,a),w=18) for a in range(30,390,60)]; e.f(*[P(.24,a) for a in range(30,390,60)])
@em('death_ward')
def _(e): e.a(0,-.45,.26,.34,0,360,w=38); e.l((0,-.1),(0,.95),w=48); e.l((-.5,.12),(.5,.12),w=44); e.a(0,0,.95,.95,-60,240,w=16)
@em('sovereign_rally')
def _(e): crown(e,-.42,.34,.4); [sword(e,0,-.95,.55,ang=a) if False else e.m((.2+.22*k,.75),(.2+.22*k,-.12+.16*k),w=30) for k in range(3) for a in (0,)]; e.l((0,-.25),(0,.85),w=40); e.l((-.8,.85),(.8,.85),w=26)
@em('demon_lords_ambition')
def _(e): e.fm((.12,-.05),(.55,-.2),(.72,-.55),(.6,-.98),(.95,-.6),(.86,-.05),(.45,.2)); e.f((-.3,.0),(.3,.0),(.22,.5),(0,.85),(-.22,.5)); [e.f((x-.1,.2),(x+.1,.28 if x<0 else .2),(x,.36),c=0) for x in (-.13,.13)]
@em('law_of_collapse')
def _(e): [e.l((-r,-r),(r,-r),(r,r),(-r,r),close=True,w=20) for r in (.85,.55,.26)]; [e.l((sx*.85,sy*.85),(sx*.35,sy*.5),(sx*.1,sy*.1),w=22) for sx in (-1,1) for sy in (-1,1)]
@em('stormcaller')
def _(e): bolt(e,0,.18,.75); [e.c(x,-.62+abs(x)*.35,.24,w=-1) for x in (-.45,0,.45)]; e.m((.62,.0),(.82,.3),(.66,.34),(.86,.72),w=16)
@em('winters_grasp')
def _(e): [e.l((0,.1),P(.95,a),w=40-abs(a+90)//6) for a in (-150,-118,-90,-62,-25)]; e.c(0,.3,.3,w=30); [e.l((0,.3),(P(.22,a)[0],.3+P(.22,a)[1]),w=14) for a in range(0,360,60)]; e.l((-.22,.62),(-.22,.95),w=24); e.l((.22,.62),(.22,.95),w=24)
@em('ashen_wake')
def _(e): [e.cur(lambda t,k=k,sg=sg:(sg*(.1+(.85-.13*k)*t),.25+.22*k-.95*t**1.6+.1*math.sin(t*6)),w=38-6*k) for k in range(4) for sg in (-1,1)]; e.f((0,-.75),(.16,-.35),(.1,.5),(0,.95),(-.1,.5),(-.16,-.35))
@em('gravity_well')
def _(e): [e.a(0,-.45+.28*k,.9-.22*k,.26-.06*k,0,360,w=22) for k in range(4)]; [e.cur(lambda t,x=x:(x*(1-t)**1.6,-.45+1.4*t),w=14) for x in (-.9,-.45,0,.45,.9)]; e.c(0,.8,.14,w=-1)
@em('blood_tempo')
def _(e): e.l((-.95,0),(-.55,0),(-.4,-.45),(-.2,.6),(0,-.85),(.2,.6),(.4,-.45),(.55,0),(.95,0),w=38); e.a(0,0,.95,.95,20,160,w=16); e.a(0,0,.95,.95,200,340,w=16)
@em('second_dawn')
def _(e): e.a(0,.3,.42,.42,180,360,w=-1); [e.l((P(.55,a)[0],.3+P(.55,a)[1]),(P(1.0,a)[0],.3+P(1.0 if a%40 else 1.15,a)[1]),w=30) for a in range(-180,1,20)]; e.l((-.95,.42),(.95,.42),w=34); e.l((-.6,.62),(.6,.62),w=24); e.l((-.3,.8),(.3,.8),w=18)
@em('final_judgment')
def _(e): e.l((0,-.9),(0,.75),w=34); e.l((-.75,-.6),(.75,-.6),w=30); [(e.l((x,-.6),(x-.24,.1),w=12),e.l((x,-.6),(x+.24,.1),w=12),e.a(x,.1,.27,.24,0,180,w=-1)) for x in (-.66,.66)]; e.f((-.35,.9),(.35,.9),(.1,.68),(-.1,.68)); e.c(0,-.88,.1,w=-1)
@em('crimson_pact')
def _(e): drop(e,0,-.1,.55); e.a(0,0,.92,.92,0,360,w=22); e.l(P(.92,90),P(.92,210),P(.92,330),close=True,w=14); e.l((-.18,.15),(.14,-.2),w=20,c=0)
@em('plague_bearer')
def _(e): [e.a(P(.42,a)[0],P(.42,a)[1],.42,.42,a+40,a+320,w=36) for a in (-90,30,150)]; e.c(0,0,.13,w=-1); e.c(0,0,.3,w=16)
@em('starfall')
def _(e): 
    q=[P(.52 if k%2==0 else .21,-90+k*36) for k in range(10)]; e.f(*[(x-.28,y+.32) for x,y in q]); [e.l((-.05+.28*k*.5,.0-.02*k-.12),(.55+.2*k,-.8+.3*k),w=26-5*k) for k in range(3)]
@em('mirage')
def _(e): [e.f((x,-.75),(x+.3,0),(x,.75),(x-.3,0),c=c) for x,c in ((-.55,90),(.55,90),(-.28,150),(.28,150),(0,255))]; e.l((0,-.5),(0,.5),w=12,c=0)
@em('bulwark')
def _(e): e.f((-.65,-.75),(0,-.95),(.65,-.75),(.6,.2),(0,.98),(-.6,.2)); e.f((-.48,-.6),(0,-.75),(.48,-.6),(.44,.13),(0,.74),(-.44,.13),c=60); e.l((0,-.7),(0,.7),w=44); e.l((-.46,-.2),(.46,-.2),w=44)
@em('all_seeing')
def _(e): e.cur(lambda t:(-.95+1.9*t,-.52*math.sin(t*math.pi)),w=36); e.cur(lambda t:(-.95+1.9*t,.52*math.sin(t*math.pi)),w=36); e.c(0,0,.34,w=26); e.f((0,-.3),(.09,0),(0,.3),(-.09,0)); [e.l(P(.66,a),P(.92,a),w=20) for a in (-120,-90,-60,60,90,120)]
@em('warlords_banner')
def _(e): e.l((-.55,-.95),(-.55,.98),w=36); e.f((-.5,-.8),(.8,-.8),(.5,-.38),(.8,.05),(-.5,.05)); e.f((-.1,-.65),(.02,-.44),(.25,-.38),(.02,-.32),(-.1,-.1),(-.22,-.32),(-.4,-.38),(-.22,-.44),c=0)
@em('absolute_severance')
def _(e): e.l((-.85,.85),(.85,-.85),w=44); e.a(0,0,.85,.85,-20,110,w=24); e.a(-.1,-.1,.85,.85,160,290,w=24); e.l((-.6,.25),(-.25,-.1),w=14); e.l((.6,-.25),(.25,.1),w=14)
@em('mirror_reflection')
def _(e): e.a(0,-.2,.55,.68,0,360,w=34); e.l((0,.5),(0,.95),w=44); e.l((-.28,-.05),(.05,-.55),w=22); e.l((-.02,.1),(.3,-.38),w=14); e.m((.95,-.7),(.68,-.5),w=18)
@em('predators_gluttony')
def _(e): e.a(0,-.05,.85,.75,185,355,w=40); e.a(0,.05,.85,.75,5,175,w=40); [e.f((x-.13,-.62+abs(x)*.3),(x+.13,-.62+abs(x)*.3),(x*.9,-.12 if abs(x)>.3 else -.32)) for x in (-.5,-.17,.17,.5)]; [e.f((x-.13,.62-abs(x)*.3),(x+.13,.62-abs(x)*.3),(x*.9,.12 if abs(x)>.3 else .32)) for x in (-.5,-.17,.17,.5)]; e.f((-.16,0),(0,-.12),(.16,0),(0,.12))
@em('shadow_step')
def _(e): 
    for x,y,c in ((-.42,.35,255),(.38,-.4,140)): e.a(x,y,.2,.34,0,360,w=-1,rot=12,c=c); e.a(x-.03,y+.45,.15,.14,0,360,w=-1,rot=12,c=c)
    e.cur(lambda t:(-.25+.5*t,.25-.45*t-.35*math.sin(t*math.pi)),w=16); 
@em('eternal_oath')
def _(e): e.cur(lambda t:(.88*math.sin(2*math.pi*t),.42*math.sin(4*math.pi*t)),n=80,w=44); e.f((0,-.9),(.1,-.68),(0,-.46),(-.1,-.68)); e.f((0,.9),(.1,.68),(0,.46),(-.1,.68))
@em('magicule_feedback')
def _(e): e.f((0,-.62),(.34,0),(0,.62),(-.34,0),c=170); e.l((0,-.62),(.34,0),(0,.62),(-.34,0),close=True,w=20); e.l((-.34,0),(.34,0),w=14); e.a(0,0,.85,.85,-70,70,w=28); e.a(0,0,.85,.85,110,250,w=28); [e.f(P(.85+.17,a),P(.85-.17,a),P(.85,a+22)) for a in (70,250)]
@em('world_eaters_echo')
def _(e): e.c(.12,0,.5,w=-1); [e.c(-.2+.0*k,-.36+.24*k,.15,w=-1,c=0) for k in range(4)]; e.a(0,0,.95,.95,120,240,w=36); e.a(0,0,.95,.95,-50,50,w=20); e.a(0,0,.76,.76,-40,40,w=14)
@em('spirit_bane')
def _(e): e.cur(lambda t:(.5*math.sin(t*math.pi)**.7*(1 if True else 1)-.0,-.9+1.2*t),w=30); e.cur(lambda t:(-.5*math.sin(t*math.pi)**.7,-.9+1.2*t),w=30); e.cur(lambda t:(.25*math.sin(t*5),.3+.6*t),w=26); [e.c(x,-.35,.09,w=-1) for x in (-.18,.18)]; e.l((-.9,.6),(.9,-.6),w=28)
@em('aegis_shatter')
def _(e): e.f((-.62,-.72),(-.1,-.9),(-.2,-.3),(.02,-.05),(-.2,.3),(-.08,.88),(-.55,.25)); e.f((.62,-.72),(.08,-.9),(-.02,-.35),(.2,-.02),(-.0,.3),(.1,.85),(.6,.25),c=200); [e.l(P(.85,a),P(1.0,a),w=18) for a in (-160,-20,20,160)]
@em('rulers_command')
def _(e): crown(e,-.35,.46,.42); e.f((-.3,-.2),(.3,-.2),(.3,.25),(.58,.25),(0,.95),(-.58,.25),(-.3,.25))
ORDER="genocide true_edge sovereign_vitality life_reaver skyfall abyssal_feast death_sentence glacial_prison storm_vortex inferno_eruption thunder_chain void_rift seismic_pulse tidal_cage echo_strike adaptive_aegis death_ward sovereign_rally demon_lords_ambition law_of_collapse stormcaller winters_grasp ashen_wake gravity_well blood_tempo second_dawn final_judgment crimson_pact plague_bearer starfall mirage bulwark all_seeing warlords_banner absolute_severance mirror_reflection predators_gluttony shadow_step eternal_oath magicule_feedback world_eaters_echo spirit_bane aegis_shatter rulers_command".split()
assert len(ORDER)==44 and set(ORDER)==set(D),(set(ORDER)^set(D))
def save(cells,rows,name):
    im=np.zeros((rows*C,8*C),np.float32)
    for i,c in cells.items(): im[i//8*C:i//8*C+C,i%8*C:i%8*C+C]=np.clip(c,0,1)
    g=np.round(im*255).astype(np.uint8); al=np.round(np.sqrt(im)*255).astype(np.uint8); os.makedirs(OUT,exist_ok=True)
    cv2.imwrite(os.path.join(OUT,name),cv2.merge([g,g,g,al]),[cv2.IMWRITE_PNG_COMPRESSION,9]); print(name,g.shape,os.path.getsize(os.path.join(OUT,name))//1024,'KB')
    # The dark layer needs its own version: flat white with the shape in the alpha, so soft edges stay clean instead of turning grey.
    # Stone, ice, cloth and chain keep their inner shading.
    rgb=np.full_like(im,1.0); al=im.copy()
    if name=='legend_shapes.png':
        for i in (9,22,24,15):
            s_=(slice(i//8*C,i//8*C+C),slice(i%8*C,i%8*C+C)); rgb[s_]=np.clip(im[s_]*1.15+.05,0,1); al[s_]=np.clip(im[s_]*2.4,0,1)
    r_=np.round(rgb*255).astype(np.uint8); a_=np.round(al*255).astype(np.uint8); n2=name.replace('.png','_ink.png')
    cv2.imwrite(os.path.join(OUT,n2),cv2.merge([r_,r_,r_,a_]),[cv2.IMWRITE_PNG_COMPRESSION,9]); print(n2,os.path.getsize(os.path.join(OUT,n2))//1024,'KB')
    return g
a=save(shapes,4,'legend_shapes.png'); ems={}
for i,n_ in enumerate(ORDER):
    e=E(); D[n_](e); g=small(e.i); ems[i]=np.clip(g+.42*cv2.GaussianBlur(g,(0,0),5),0,1)*edge()
e=E() # 44: a person's shape, for afterimages
e.a(0,-.74,.17,.2,0,360,w=-1); e.fm((0,-.52),(.24,-.5),(.3,-.36),(.27,.02),(.2,.06),(.22,.34),(.0,.34)); e.fm((.27,-.44),(.38,-.3),(.42,.1),(.36,.18),(.31,.1)); e.fm((.01,.3),(.22,.3),(.2,.92),(.24,.98),(.04,.98))
g=small(e.i); ems[44]=np.clip(g*(.72+.28*(1-V))+.3*cv2.GaussianBlur(g,(0,0),4)*(1-g),0,1)*edge()
b=save(ems,6,'legend_emblems.png')
if len(sys.argv)>1: cv2.imwrite(sys.argv[1],cv2.resize(np.vstack([a,b]),None,fx=.62,fy=.62,interpolation=cv2.INTER_AREA))
