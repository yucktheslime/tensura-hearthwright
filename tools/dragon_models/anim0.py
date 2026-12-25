"""Bakes one shared animation file for every True Dragon variant. Internal space as in gen.py. Feet are IK-planted."""
import numpy as np, math, json, os
from scipy.interpolate import PchipInterpolator
from gen0 import *
PB,PC=V(0,88,62),V(0,93,4); LS=1.; TS=1.; FN=1.
R2=lambda a:np.array([[math.cos(a),-math.sin(a)],[math.sin(a),math.cos(a)]])   # on (y,z)
yz=lambda v:v[1:]
ang=lambda v:math.atan2(v[1],v[0])
LEG={'f':(FL['hip'],FL['knee'],FL['ankle'],('foreleg','forearm','forefoot')),'h':(HL['hip'],HL['knee'],HL['ankle'],('hindleg','shin','hindfoot'))}
def smooth(x): x=min(1,max(0,x)); return x*x*(3-2*x)
class Pose:
    def __init__(s): s.r={};s.p={};s.s={}
    def rot(s,b,x=0,y=0,z=0): q=s.r.setdefault(b,[0,0,0]); q[0]+=x;q[1]+=y;q[2]+=z
    def lr(s,b,x=0,y=0,z=0,yl=None): s.rot(b+'_r',x,y,z); s.rot(b+'_l',x,-y,-z)
def wing(P,fold,raise_=0,sweep=0,lag=0,curl=0,side=None):
    """fold 0..1; raise_ deg root elevation; lag = outer wing elevation relative to root"""
    f=fold; F=[69,49,26,0]
    for s,m in (('_r',1),('_l',-1)):
        if side and side!=s: continue
        P.rot('wing'+s,-9*f,m*(sweep-4*f),m*(raise_+34*f))
        P.rot('wing_arm'+s,0,m*-41*f,0)
        P.rot('wing_fore'+s,0,m*80*f,m*lag*.55)
        P.rot('wing_hand'+s,0,m*-46*f,m*lag*.65)
        for i in range(4): P.rot(f'finger{i+1}'+s,0,m*-(F[i]*f+curl*(3-i)*.4),m*lag*.10*(i-1))
        P.s['wing_mem_a'+s]=[1,1,1-.72*f]; P.s['wing_mem_b'+s]=[1,1,1-.80*f]
        for i in range(3): P.s[f'wing_mem{i+1}'+s]=[1,1,1-.80*f]
def neck(P,base=0,mid=0,top=0,yaw=0,roll=0,wave=None):
    w=[(1,0,0),(1,.2,0),(.6,.8,0),(.2,1,.2),(0,.8,.7),(0,.3,1),(0,0,1)]
    for i in range(7):
        a,b,c=w[i]; P.rot(f'neck{i+1}',base*a/2.8+mid*b/3.1+top*c/2.9+(wave(i) if wave else 0),yaw/7,roll/7)
def tail(P,pitch=0,yaw=0,curl=0,wave=None):
    for i in range(TAILN):
        t=(i+1)/TAILN; w=wave(i) if wave else (0,0); P.rot(f'tail{i+1}',pitch*(1.6-1.2*t)/TAILN+curl*t/8+w[0],yaw*(.5+t)/TAILN+w[1],0)
def legs(P,dy=0,dz=0,pb=0,pc=0,feet=None,free=None):
    """plant all four ankles. feet[k]=(dy,dz,pitch) offset; free[k]=(weight,a1,a2,a3) blends to a free FK pose"""
    dy*=LS;dz*=LS
    P.p['root']=[0,dy,dz]; P.rot('body',pb); P.rot('chest',pc)
    b0=yz(PB)+np.array([dy,dz]); a=D(pb); c0=b0+R2(a)@(yz(PC)-yz(PB)); ac=D(pb+pc)
    for k in ('f_r','f_l','h_r','h_l'):
        h,kn,an,nm=LEG[k[0]]; s=k[1:]; o,oa=(c0,ac) if k[0]=='f' else (b0,a); o0=yz(PC if k[0]=='f' else PB)
        hip=o+R2(oa)@(yz(h)-o0); ft=(feet or {}).get(k,(0,0,0)); T=yz(an)+np.array(ft[:2])*LS
        L1=np.linalg.norm(yz(kn-h));L2=np.linalg.norm(yz(an-kn)); d=T-hip; q=np.linalg.norm(d); qm=min(q,(L1+L2)*.998); d=d*qm/q
        ca=(L1*L1+qm*qm-L2*L2)/(2*L1*qm); g=math.acos(max(-1,min(1,ca)))
        sg=-1 if k[0]=='f' else 1                       # elbow points back, knee points forward
        u=R2(sg*g)@(d/qm)*L1; w=d-u; wrap=lambda x:(x+math.pi)%(2*math.pi)-math.pi
        t1=wrap(ang(u)-ang(yz(kn-h))); t2=wrap(ang(w)-ang(yz(an-kn)))
        r=[math.degrees(wrap(t1-oa)),math.degrees(wrap(t2-t1)),math.degrees(wrap(D(ft[2])-t2))]
        fr=(free or {}).get(k)
        if fr: r=[x*(1-fr[0])+y*fr[0] for x,y in zip(r,fr[1:])]
        for n,x in zip(nm,r): P.rot(n+s,x)
        if ft[2]: P.rot(('foreclaws' if k[0]=='f' else 'hindclaws')+s,-.55*ft[2])
def S(t,T,ph=0,n=1): return math.sin(2*math.pi*(n*t/T-ph))
def lay(P,w,dy,dz,pb):
    '''rest the tail on the ground: walk down the chain choosing each joint so it settles at its own radius'''
    a=D(pb); o=yz(PB)+np.array([dy,dz])*LS+R2(a)@(yz(TAIL[0])-yz(PB))
    for i in range(TAILN):
        seg=yz(TAIL[i+1]-TAIL[i]); L=np.linalg.norm(seg); rad=(21*(1-i/TAILN)**.85+5)*TS
        want=-math.asin(max(-.8,min(.8,(o[0]-rad)/(L*2.2)))); cur=ang(R2(a)@seg); cur=math.asin((R2(a)@seg)[0]/L)
        d=max(-D(20),min(D(20),-(want-cur))); a+=d; o=o+R2(a)@seg
        q=P.r.setdefault(f'tail{i+1}',[0,0,0]); q[0]=q[0]*(1-w)+math.degrees(d)*w
# ---- base poses
G0=dict(dy=0,dz=0,pb=0,pc=0,nb=0,nm=0,nt=0,ny=0,nr=0,hp=0,hy=0,hr=0,jaw=0,tp=0,ty=0,tc=0,fold=1,wr=0,ws=0,wl=0,fr=0,fl=0,f1=0,f2=0,f3=0,fz=0,hf=0,shake=0,tg=0)
def ground(q,t=0,T=4,live=1,feet=None):
    q={**G0,**q}; P=Pose(); br=S(t,T)*live
    free={}
    for k,w in (('f_r',q['fr']),('f_l',q['fl'])):
        if w: free[k]=(min(1,w),q['f1'],q['f2'],q['f3'])
    legs(P,q['dy']+.9*br,q['dz'],q['pb'],q['pc']+.5*br,feet,free)
    P.s['chest']=[1+.010*br,1+.014*br,1]
    neck(P,q['nb']-1.0*br,q['nm']+1.6*S(t,T,.12)*live,q['nt'],q['ny']+3*S(t,T,.3)*live,q['nr'],lambda i:q['shake']*math.sin(t*46+i*.9))
    P.rot('head',q['hp']-1.5*S(t,T,.2)*live+q['shake']*1.5*math.sin(t*46+7),q['hy']-3*S(t,T,.34)*live,q['hr']); P.rot('jaw',-q['jaw'])
    tail(P,q['tp'],q['ty'],q['tc'],lambda i:(.45*S(t,T,.08*i)*live,1.5*S(t,T,.055*i)*live*(.4+i/TAILN)))
    if q['tg']: lay(P,q['tg'],q['dy']+.9*br,q['dz'],q['pb'])
    wing(P,q['fold'],q['wr']+1.2*S(t,T,.1)*live,q['ws'],q['wl'])
    return P
def shot(T,keys):
    """keys: {param:[(time,value),...]} monotone cubic between keys, always starting and ending on idle frame 0"""
    I={k:PchipInterpolator([a for a,_ in v],[b for _,b in v]) for k,v in keys.items()}
    return T,False,lambda t:ground({k:float(f(t)) for k,f in I.items()},t,T,0 if 0 else (1-smooth(min(t,T-t)/.25))*0)
def walk(t,T,stride,duty,lift,phase,bob,amp,q):
    feet={}
    for k,ph in phase.items():
        u=(t/T+ph)%1
        if u<duty: z=stride*(u/duty-.5); y=0; pt=0
        else:
            v=(u-duty)/(1-duty); z=stride*(.5-smooth(v)); y=lift*math.sin(math.pi*v)**.9; pt=(-34 if k[0]=='h' else -46)*math.sin(math.pi*min(1,v*1.25))**2 if v<.8 else 0
        feet[k]=(y+ (0 if pt==0 else 0),z,pt)
    P=ground({**q,'dy':q.get('dy',0)+bob*S(t,T,.1,2)},t,T,0,feet)
    P.rot('body',0,amp*S(t,T),amp*.7*S(t,T,.25)); P.rot('chest',0,-1.7*amp*S(t,T),-amp*.7*S(t,T,.25)); 
    neck(P,1.2*S(t,T,.3,2),-1.4*S(t,T,.36,2),0,1.0*amp*S(t,T,.1)); P.rot('head',.9*S(t,T,.45,2))
    tail(P,0,0,0,lambda i:(.35*S(t,T,.05*i,2),2.0*S(t,T,.05*i+.2)*(.4+i/TAILN)))
    wing(P,0,1.5*S(t,T,.2,2)); 
    for b in list(P.s): 
        if b.startswith('wing_mem'): P.s[b]=[1,1,.28 if b.startswith('wing_mem_a') else .20]
    return P
def fly(t,T,q=None,amp=1):
    q={**dict(pb=0,nb=-26,nm=-20,nt=-8,hp=20,jaw=0,lt=1,ny=0),**(q or {})}; P=Pose(); f=S(t,T); up=S(t,T,-.25) # up>0 while wings rise
    P.p['root']=[0,-13*LS*S(t,T,.20)*amp,0]; P.rot('root',0); P.rot('body',q['pb']+2.4*S(t,T,.1)*amp); P.rot('chest',-1.8*S(t,T,.18)*amp)
    # downstroke fast & open, upstroke slightly folded, outer wing trailing the root
    th=2*math.pi*(t/T); r=math.sin(th+.45*math.sin(th)); lag=math.sin(th+.45*math.sin(th)-1.05); rise=max(0,math.cos(th))
    wing(P,.20*rise**1.5*amp,(6+36*r)*amp+(1-amp)*9,3-7*rise*amp,(lag*24-r*8)*amp+4*(1-amp))
    neck(P,q['nb']+3*S(t,T,.25)*amp,q['nm'],q['nt'],q['ny']); P.rot('head',q['hp']-2.5*S(t,T,.3)*amp); P.rot('jaw',-q['jaw'])
    k=q['lt']
    for s in('_r','_l'):
        for n,a in zip(('foreleg','forearm','forefoot','hindleg','shin','hindfoot'),(-58,96,-78,-66,14,-52)): P.rot(n+s,a*k+3*S(t,T,.35)*amp)
    tail(P,-22,0,0,lambda i:(1.5*S(t,T,.06*i+.15)*amp+.5*(1-amp)*S(t,T,.06*i),.8*S(t,T,.05*i)*(1-amp)))
    return P
def mix(A,B,w):
    P=Pose()
    for a in('r','p'):
        for b in {**getattr(A,a),**getattr(B,a)}: x=getattr(A,a).get(b,[0]*3);y=getattr(B,a).get(b,[0]*3); getattr(P,a)[b]=[i*(1-w)+j*w for i,j in zip(x,y)]
    for b in {**A.s,**B.s}: x=A.s.get(b,[1]*3);y=B.s.get(b,[1]*3); P.s[b]=[i*(1-w)+j*w for i,j in zip(x,y)]
    return P
FT=1.8; HV=dict(pb=34,nb=-10,nm=-22,nt=-26,hp=-4,lt=.62)
def takeoff(t):
    g=ground({k:float(PchipInterpolator(*zip(*v))(t)) for k,v in dict(dy=[(0,0),(.55,-26),(.85,6),(1.6,0)],pb=[(0,0),(.55,-6),(.95,20),(1.6,10)],nb=[(0,0),(.55,-12),(1.6,0)],fold=[(0,1),(.5,.1),(.9,0),(1.6,0)],tp=[(0,0),(.55,-30),(.95,-80),(1.6,-60)],wr=[(0,0),(.55,58),(.95,-34),(1.6,6)],wl=[(0,0),(.55,-8),(.8,22),(1.6,0)]).items()},t,4,0)
    return mix(g,fly(0,FT),smooth((t-.85)/.75))
def land(t):
    g=ground({k:float(PchipInterpolator(*zip(*v))(t)) for k,v in dict(dy=[(0,0),(.8,0),(1.1,-22),(1.7,0)],pb=[(0,14),(.7,16),(1.2,-3),(1.7,0)],nb=[(0,0),(1.1,-12),(1.7,0)],fold=[(0,0),(.9,0),(1.7,1)],tp=[(0,-60),(.7,-70),(1.15,-26),(1.7,0)],wr=[(0,6),(.35,48),(.75,-26),(1.1,20),(1.7,0)]).items()},t,4,0)
    return mix(fly(0,FT),g,smooth(t/.8))
z=lambda T,*k:[(0,0),*k,(T,0)]
A={
 'idle':(5.0,True,lambda t:ground({},t,5.0)),
 'walk':(2.4,True,lambda t:walk(t,2.4,66,.66,17,{'h_l':0,'f_l':.75,'h_r':.5,'f_r':.25},1.6,2.4,dict(dy=-4))),
 'run':(1.0,True,lambda t:walk(t,1.0,92,.46,26,{'h_l':0,'f_r':.04,'h_r':.5,'f_l':.54},4.0,3.0,dict(dy=-9,nb=-22,nm=-12,hp=22,tp=-14))),
 'fly':(FT,True,lambda t:fly(t,FT)),
 'hover':(1.6,True,lambda t:fly(t,1.6,HV)),
 'glide':(5.0,True,lambda t:fly(t,5.0,None,.07)),
 'takeoff':(1.6,False,takeoff),'land':(1.7,False,land),
 'bite':shot(1.2,dict(nb=z(1.2,(.38,16),(.56,-46),(.72,-44)),nm=z(1.2,(.38,26),(.56,-34),(.72,-32)),nt=z(1.2,(.38,-24),(.56,14),(.72,10)),hp=z(1.2,(.38,-4),(.56,34),(.72,28)),jaw=z(1.2,(.2,4),(.46,46),(.57,2),(.9,2)),pc=z(1.2,(.38,4),(.56,-7)),dy=z(1.2,(.38,2),(.58,-9)),dz=z(1.2,(.38,9),(.57,-15)),shake=z(1.2,(.56,0),(.68,2.2),(.85,0)))),
 'claw':shot(1.5,dict(fr=z(1.5,(.3,1),(1.0,1)),f1=z(1.5,(.45,78),(.68,52),(.92,2)),f2=z(1.5,(.45,26),(.68,6),(.92,44)),f3=z(1.5,(.45,48),(.68,-34),(.92,-40)),pb=z(1.5,(.45,11),(.68,-2),(1,0)),pc=z(1.5,(.45,9),(.68,-4)),dz=z(1.5,(.45,10),(.68,-14)),dy=z(1.5,(.45,-2),(.7,-7)),nb=z(1.5,(.45,8),(.7,-14)),hp=z(1.5,(.45,-14),(.7,12)),ny=z(1.5,(.45,-16),(.7,12)),tp=z(1.5,(.45,-30),(.8,0)),jaw=z(1.5,(.5,24),(.9,14)),fold=[(0,1),(.45,.6),(.8,.8),(1.5,1)],wr=z(1.5,(.45,18),(.8,4)))),
 'tail_sweep':shot(1.8,dict(ty=z(1.8,(.55,95),(.9,-150),(1.15,-120)),tp=z(1.8,(.55,-22),(.9,-6),(1.2,-6)),ny=z(1.8,(.55,42),(.95,-46)),hy=z(1.8,(.55,16),(.95,-18)),jaw=z(1.8,(.6,18),(1.2,12)),dy=z(1.8,(.55,-8),(.9,-4)),fold=[(0,1),(.7,.72),(1.8,1)])),
 'breath_start':(1.1,False,None),'breath_loop':(1.2,True,None),'breath_end':(.8,False,None),
 'roar':shot(3.4,dict(pb=z(3.4,(.35,-4),(1.05,34),(2.35,36),(2.9,6)),pc=z(3.4,(1.05,12),(2.35,12)),dz=z(3.4,(1.05,8),(2.35,8)),dy=z(3.4,(.35,-14),(1.05,3),(2.35,3),(2.95,-12)),fr=z(3.4,(.45,0),(.85,1),(2.45,1),(2.85,0)),fl=z(3.4,(.45,0),(.85,1),(2.45,1),(2.85,0)),f1=z(3.4,(.85,24),(1.6,34),(2.45,26)),f2=z(3.4,(.85,36),(1.6,30),(2.45,30)),f3=z(3.4,(.85,-46),(2.45,-46)),nb=z(3.4,(.9,-10),(1.3,-4),(2.35,-6)),nm=z(3.4,(.9,2),(1.3,-14),(2.3,-16)),nt=z(3.4,(.9,-26),(1.3,-16),(2.35,-16)),hp=z(3.4,(.9,-26),(1.3,-6),(2.35,-4)),jaw=z(3.4,(.9,6),(1.25,50),(2.3,48),(2.7,4)),shake=z(3.4,(1.15,0),(1.4,.55),(2.2,.55),(2.4,0)),fold=[(0,1),(.4,.8),(1.15,0),(2.4,0),(3.4,1)],wr=z(3.4,(1.15,40),(1.8,30),(2.4,36)),tp=z(3.4,(1.05,-84),(2.35,-86)),tc=z(3.4,(1.05,10),(2.35,10)))),
 'hurt':shot(.6,dict(nb=z(.6,(.12,14)),nt=z(.6,(.12,-18)),hr=z(.6,(.12,14),(.3,-6)),ny=z(.6,(.12,16)),jaw=z(.6,(.12,28)),dy=z(.6,(.14,-6)),dz=z(.6,(.14,7)))),
}
BR=dict(nb=-34,nm=-38,nt=6,hp=48,jaw=38,pc=-3,dy=-7,fold=.55,wr=16)
def bstart(t):
    K={k:[(0,G0[k]),(1.1,v)] for k,v in BR.items()}
    K.update(nb=[(0,0),(.6,26),(1.1,-34)],nm=[(0,0),(.6,24),(1.1,-38)],nt=[(0,0),(.6,-26),(1.1,6)],hp=[(0,0),(.6,2),(1.1,48)],jaw=[(0,0),(.6,8),(.95,34),(1.1,38)],pc=[(0,0),(.6,8),(1.1,-3)],dy=[(0,0),(.6,3),(1.1,-7)])
    return ground({k:float(PchipInterpolator(*zip(*v))(t)) for k,v in K.items()},t,4,0)
def bloop(t):
    q=dict(BR); q['ny']=16*S(t,1.2)*0+0; q['jaw']+=2*S(t,1.2,0,3); q['hp']+=1.0*S(t,1.2,0,4); q['nb']+=.8*S(t,1.2,0,2); q['wr']+=2*S(t,1.2,0,1); return ground(q,t,1.2,0)
def bend_(t):
    w=smooth(t/.8); return mix(ground(BR,0,4,0),ground({},0,4,0),w)
A['breath_start']=(1.1,False,bstart);A['breath_loop']=(1.2,True,bloop);A['breath_end']=(.8,False,bend_)
A['fly_breath']=(FT,True,lambda t:fly(t,FT,dict(nb=-30,nm=-30,nt=-14,hp=22,jaw=36)))
SL=dict(dy=-50,nb=-66,nm=-34,nt=46,hp=36,ny=78,hy=22,ty=48,tg=1,wr=-10)
def sleep(t):
    T=6.0; q=dict(SL); b=S(t,T); fx={'f_r':(-8,-34,0),'f_l':(-8,-34,0),'h_r':(0,0,0),'h_l':(0,0,0)}
    P=ground({**q,'dy':q['dy']+1.4*b},t,T,0,{k:(0,v[1],0) for k,v in fx.items()}); P.s['chest']=[1+.018*b,1+.022*b,1]; return P
A['sleep']=(6.0,True,sleep)
def death(t):
    K=dict(nb=[(0,0),(.7,20),(1.9,-60),(2.4,-66)],nm=[(0,0),(.7,18),(1.9,-46),(2.4,-52)],nt=[(0,0),(.7,-30),(1.9,46),(2.4,52)],hp=[(0,0),(.7,-20),(1.9,30),(2.4,42)],jaw=[(0,0),(.6,40),(1.6,16),(2.4,12)],dy=[(0,0),(.7,-6),(1.8,-40),(2.4,-40)],hr=[(0,0),(1.6,0),(2.4,14)],fold=[(0,1),(.7,.4),(2.2,.55),(2.4,.55)],wr=[(0,0),(.7,20),(2.2,-34),(2.4,-34)],tg=[(0,0),(.7,.1),(1.8,1),(2.4,1)],shake=[(0,0),(.5,.8),(1.2,0),(2.4,0)])
    return ground({k:float(PchipInterpolator(*zip(*v))(min(t,2.4))) for k,v in K.items()},t,4,0,{'f_r':(0,-30*smooth(t/1.8),0),'f_l':(0,-22*smooth(t/1.8),0)})
A['death']=(3.0,'hold_on_last_frame',death)

def rdp(ts,vs,eps):
    keep=[0,len(ts)-1]; st=[(0,len(ts)-1)]
    while st:
        a,b=st.pop()
        if b-a<2: continue
        w=((ts[a+1:b]-ts[a])/(ts[b]-ts[a]))[:,None]; e=np.abs(vs[a]*(1-w)+vs[b]*w-vs[a+1:b]).max(1); i=int(e.argmax())
        if e[i]>eps: c=a+1+i; keep.append(c); st+=[(a,c),(c,b)]
    return sorted(keep)
def bake():
    out={}; rep={}
    for n,(T,loop,f) in A.items():
        N=max(8,round(T*20)); ts=np.linspace(0,T,N+1); Ps=[f(0 if (loop is True and i==N) else t) for i,t in enumerate(ts)]
        B={}
        for kind,name,df,eps in(('r','rotation',0,.12),('p','position',0,.06),('s','scale',1,.004)):
            bs=set().union(*[getattr(p,kind) for p in Ps])
            for b in bs:
                v=np.array([getattr(p,kind).get(b,[df]*3) for p in Ps],float)
                if kind=='r': v=v*[-1,-1,1]
                if kind=='p': v=v*[-1,1,1]
                if np.abs(v-df).max()<eps*.5: continue
                k=rdp(ts,v,eps)
                B.setdefault(b,{})[name]=[round(float(x),3) for x in v[0]] if np.ptp(v,0).max()<1e-6 else {f'{ts[i]:.4f}'.rstrip('0').rstrip('.') or '0':[round(float(x),3)+0. for x in v[i]] for i in k}
        out['animation.true_dragon.'+n]=dict(loop=loop,animation_length=T,bones=dict(sorted(B.items())))
        rep[n]=(T,loop)
    return out
if __name__=='__main__':
    o=bake(); p=OUT+'/assets/tensura_hearthwright/animations/entity/true_dragon.animation.json'; os.makedirs(os.path.dirname(p),exist_ok=True)
    json.dump({'format_version':'1.8.0','animations':o},open(p,'w'),separators=(',',':')); print(len(o),'animations',os.path.getsize(p)//1024,'KB')
