"""Builds every True Dragon and hatchling rig on the mod's own bone and clip contract."""
import sys,json,os,copy
import gen0 as g, anim0 as a
from gen0 import *
from scipy.interpolate import PchipInterpolator as PI
ROOT=os.path.dirname(os.path.abspath(__file__))+'/out/assets/tensura_hearthwright'
for d in('geo','textures','animations'): os.makedirs(f'{ROOT}/{d}',exist_ok=True)
S_ADULT=.74      # rendered size = this x the mod's existing visual scale (1.35 to 1.75)
def cfg(baby):
    nk=[1,1,1,1,2,2,2] if baby else [1,1,2,2,3,3,4]
    b=[0,3,7,10,13,16] if baby else [0,2,4,7,9,12,14,16]; names=[f'tail_{i+1}' for i in range(len(b)-2)]+['tail_tip']
    M={'root':'root','body':'body','chest':'chest','head':'head','jaw':'jaw','horns':'horns','crest':'crest','breath_origin':'breath_origin'}
    for i in range(7): M[f'neck{i+1}']=f'neck_{nk[i]}'
    for k in range(len(b)-1):
        for i in range(b[k],b[k+1]): M[f'tail{i+1}']=names[k]
    for s,X in(('_r','_R'),('_l','_L')):
        for o,n in dict(foreleg='foreleg*',forearm='foreleg*_lower',forefoot='foreleg*_ankle',foreclaws='foreleg*_claws',hindleg='hindleg*',shin='hindleg*_lower',hindfoot='hindleg*_ankle',hindclaws='hindleg*_claws',
            wing='wing*',wing_arm='wing*',wing_fore='wing*_arm',wing_hand='wing*_hand',wing_mem_a='wing*_membrane_root',wing_mem_b='wing*_membrane_arm').items(): M[o+s]=n.replace('*',X)
        for i in range(4): M[f'finger{i+1}'+s]=f'wing{X}_finger_{i+1}'
        for i in range(3): M[f'wing_mem{i+1}'+s]=f'wing{X}_membrane_{i+1}'
    return M
def parents(baby):
    P=[('root',None),('body','root'),('chest','body')]; p='chest'
    for i in range(2 if baby else 4): P.append((f'neck_{i+1}',p)); p=f'neck_{i+1}'
    P+=[('head',p),('jaw','head'),('horns','head'),('crest','head'),('breath_origin','head')]
    for X in 'LR':
        P+=[(f'foreleg_{X}','chest'),(f'foreleg_{X}_lower',f'foreleg_{X}'),(f'foreleg_{X}_ankle',f'foreleg_{X}_lower'),(f'foreleg_{X}_claws',f'foreleg_{X}_ankle')]
    for X in 'LR':
        w=f'wing_{X}'; P+=[(w,'chest'),(w+'_membrane_root',w),(w+'_arm',w),(w+'_membrane_arm',w+'_arm'),(w+'_hand',w+'_arm')]
        for i in range(1,5):
            P+=[(f'{w}_finger_{i}',w+'_hand'),(f'{w}_finger_{i}_tip',f'{w}_finger_{i}')]
            if i<4: P.append((f'{w}_membrane_{i}',f'{w}_finger_{i}'))
    P+=[('abdomen','body'),('pelvis','abdomen')]
    for X in 'LR':
        P+=[(f'hindleg_{X}','pelvis'),(f'hindleg_{X}_lower',f'hindleg_{X}'),(f'hindleg_{X}_ankle',f'hindleg_{X}_lower'),(f'hindleg_{X}_claws',f'hindleg_{X}_ankle')]
    p='pelvis'
    for n in [f'tail_{i+1}' for i in range(4 if baby else 6)]+['tail_tip']: P.append((n,p)); p=n
    return P
# how far two neighbouring bones ever turn apart in the animations, plus a little
SW=dict(chest=16,neck_1=58,neck_2=46,neck_3=32,neck_4=24,tail_1=20,tail_2=20,tail_3=29,tail_4=23,tail_5=37,tail_6=29,tail_tip=32)
SWB=dict(chest=16,neck_1=95,neck_2=50,tail_1=27,tail_2=36,tail_3=34,tail_4=39,tail_tip=44)
def swing(a,b,M={}):
    if g.BABY not in M: M[g.BABY]=cfg(g.BABY)
    c=M[g.BABY]; return 0 if c.get(a,a)==c.get(b,b) else (SWB if g.BABY else SW).get(c.get(b,b),30)
g.SWING=swing; g.MORPH=lambda n:grow(n)
EXTRA=lambda n:'membrane' in n or n=='breath_origin'
# ---- baby proportions: (cube scale, distance to child joints) per old bone
def grow(n):
    if n in('head','jaw','horns','crest','breath_origin'): return 1.72,1.72
    if n.startswith('neck'): return 1.12,.62
    if n.startswith('tail'): return .92,.66
    if n.startswith(('wing','finger')): return .60,.60
    if n.startswith(('foreleg','forearm','hindleg','shin')): return 1.08,.74
    if n.startswith(('fore','hind')): return 1.12,1.0
    return 1.,1.
def morph(m):
    f=grow; new={}
    for n in m.order:
        b=m.bones[n]; p=b['parent']; new[n]=b['pivot'].copy() if p is None else new[p]+(b['pivot']-m.bones[p]['pivot'])*f(p)[1]
    for c in m.cubes: k=f(c.bone)[0]; c.c=new[c.bone]+(c.c-m.bones[c.bone]['pivot'])*k; c.s=c.s*k
    lo=12.383802161694263      # how far a baby stands lower than its bones say. Fixed, so joints and animations stay exactly where they were
    for n in m.order:
        if n!='root': new[n][1]-=lo
        m.bones[n]['pivot']=new[n]
    for c in m.cubes: c.c[1]-=lo
def rebone(m,baby):
    M=cfg(baby); old=m.bones; nb={}
    first={}
    for n in m.order: first.setdefault(M[n],old[n])
    for n,p in parents(baby):
        if n in first: q=first[n]; nb[n]=dict(parent=p,pivot=q['pivot'],ry=q['ry'] if 'membrane' in n else 0.)
        elif n in('abdomen','pelvis'): nb[n]=dict(parent=p,pivot=old['body']['pivot']+np.array([0,2 if n=='abdomen' else 0,-22 if n=='abdomen' else 0.]),ry=0.)
        elif n.endswith('_tip'):
            X='r' if '_R_' in n else 'l'; i=int(n[-5]); w=old[f'wing_hand_{X}']['pivot']; k=.6 if baby else 1.
            d=fdir(i-1)*[1 if X=='r' else -1,1,1]; nb[n]=dict(parent=p,pivot=w+d*FLEN[i-1]*.6*k,ry=0.)
    for c in m.cubes:
        o=c.bone; c.bone=M[o]
        if o.startswith('finger'):
            t=c.kw.get('t0',0)
            if t>=.59: c.bone+='_tip'
        elif o=='body': 
            z=c.c[2]; c.bone='pelvis' if z>46 else 'abdomen' if z>8 else 'body'
    m.bones=nb; m.order=[n for n,_ in parents(baby)]
def scale(m,S):
    for b in m.bones.values(): b['pivot']=b['pivot']*S
    for c in m.cubes: c.c=c.c*S; c.s=c.s*S
OLD={}
def make(species,baby=False,S=S_ADULT):
    g.BABY=baby; g.DEN=.5 if baby else 1.
    m,P=g.build(species); img,gl,size,used=g.texture(m,P); print(species,'texture rows',used); g.BABY=False; g.DEN=1.
    if baby:
        # storm palette for hatchlings etc is shared with the adult so growth reads as the same dragon
        morph(m); OLD['baby']={n:m.bones[n]['pivot'].copy() for n in m.order}
    rebone(m,baby); scale(m,S)
    gl[gl[...,3]==0]=0
    return m,img,gl,size
# ---- animation: old pose -> contract bones
def retarget(P,baby,S):
    M=cfg(baby); R={};p={};s={}
    for X,Y in(('_r','_R'),('_l','_L')):
        def mat(n): r=[D(x) for x in P.r.get(n,[0]*3)]; return Rz(r[2])@Ry(r[1])@Rx(r[0])
        R['wing'+Y]=np.degrees(euler(mat('wing'+X)@mat('wing_arm'+X)))
    for n,v in P.r.items():
        if n[:-2] in('wing','wing_arm'): continue
        R[M[n]]=np.array(R.get(M[n],np.zeros(3)))+v
    for n,v in P.p.items(): p[M[n]]=np.array(v)*S
    for n,v in P.s.items(): s[M[n]]=v
    Q=a.Pose(); Q.r={k:list(v) for k,v in R.items()}; Q.p={k:list(v) for k,v in p.items()}; Q.s=s; return Q
def mir(P):
    sw=lambda n:n[:-2]+('_l' if n.endswith('_r') else '_r') if n.endswith(('_r','_l')) else n
    Q=a.Pose(); Q.r={sw(n):[v[0],-v[1],-v[2]] for n,v in P.r.items()}; Q.p={sw(n):[-v[0],v[1],v[2]] for n,v in P.p.items()}; Q.s={sw(n):v for n,v in P.s.items()}; return Q
def keyed(d,t,feet=None): return a.ground({k:float(PI(*zip(*v))(t)) for k,v in d.items()},t,4,0,feet)
z=a.z
def warp(f,T0,T1): return lambda t:f(t*T0/T1)
def clips(chaos=False):
    O=a.A; FT=a.FT; fly0=lambda:a.fly(0,FT); idle0=lambda:O['idle'][2](0)
    C={'idle':O['idle'],'walk':O['walk'],'run':O['run'],'fly':O['fly'],'flight':O['fly'],'glide':O['glide'],'flight_hover':O['hover'],'roar':O['roar'],'takeoff':O['takeoff'],'landing':O['land'],
       'bite_lunge':O['bite'],'claw_swipe_right':O['claw'],'claw_swipe_left':(O['claw'][0],False,lambda t:mir(O['claw'][2](t))),'tail_whip':O['tail_sweep'],'stagger_hit':O['hurt'],'sleep_curled':O['sleep']}
    C['flight_fast']=(1.25,True,lambda t:a.fly(t,1.25,dict(nb=-32,nm=-26,nt=-4,hp=30,pb=-4),.9))
    up=lambda t:keyed(dict(fold=[(0,1),(1.0,0),(1.2,0)],wr=[(0,0),(.5,34),(1.2,20)],nb=[(0,0),(.6,4),(1.2,0)]),t)
    C['unfold_wings']=C['wing_unfold']=(1.2,'hold_on_last_frame',up); C['fold_wings']=C['wing_fold']=(1.2,False,lambda t:up(1.2-t))
    def lean(sg):
        def f(t):
            w=a.smooth(t/.5)*(1-a.smooth((t-1.2)/.6)); P=a.fly(t,1.8,None,1-.85*w); P.rot('root',0,0,sg*-34*w); a.neck(P,0,0,0,sg*-16*w,sg*12*w); P.rot('head',0,sg*-8*w,sg*16*w); a.tail(P,0,sg*26*w); return P
        return 1.8,False,f
    C['bank_right']=lean(1); C['bank_left']=lean(-1)
    def dive(t):
        w=a.smooth(t/.55)*(1-a.smooth((t-1.35)/.75)); P=a.mix(a.fly(t*FT/2.1,FT),a.fly(0,FT,dict(nb=-8,nm=-8,nt=0,hp=8,jaw=16),.0),w); pi=float(PI([0,.25,.8,1.25,1.65,2.1],[0,10,-48,-30,22,0])(t)); P.rot('body',pi)
        W=a.Pose(); a.wing(W,.62*w,-6*w,0,0)
        for n,v in W.r.items(): P.rot(n,*v)
        for n,v in W.s.items(): o=P.s.get(n,[1]*3); P.s[n]=[o[0],o[1],max(.2,o[2]*v[2])]
        a.tail(P,-14*w); return P
    C['dive_swoop']=(2.1,False,dive)
    R=dict(pb=z(2.6,(.35,-5),(.85,26),(1.9,24)),pc=z(2.6,(.85,10),(1.9,8)),dy=z(2.6,(.35,-12),(.85,2),(1.9,1),(2.25,-10)),fr=z(2.6,(.4,0),(.75,1),(2.0,1),(2.35,0)),fl=z(2.6,(.4,0),(.75,1),(2.0,1),(2.35,0)),f1=z(2.6,(.8,26),(1.9,24)),f2=z(2.6,(.8,34),(1.9,34)),f3=z(2.6,(.8,-44),(1.9,-44)),nb=z(2.6,(.85,-10),(1.9,-16)),hp=z(2.6,(.85,-8),(1.9,-6)),jaw=z(2.6,(.9,26),(1.9,24)),tp=z(2.6,(.85,-66),(1.9,-62)),fold=[(0,1),(.6,0),(2.1,0),(2.6,1)],wr=[(0,0),(.7,58),(.98,-30),(1.25,56),(1.53,-30),(1.85,40),(2.6,0)],wl=[(0,0),(.7,-6),(.88,26),(1.25,-14),(1.43,26),(1.85,-6),(2.6,0)])
    C['wing_buffet']=(2.6,False,lambda t:keyed(R,t))
    # approved breath motion, unchanged; the mod's v0.4.2 neck/head pose lock must be off for it to show
    C['breath_charge']=(1.1,'hold_on_last_frame',O['breath_start'][2]); C['breath_loop']=O['breath_loop']; C['breath_release']=O['breath_end']; C['fly_breath']=O['fly_breath']
    K=dict(pb=z(2.8,(.5,-4),(1.2,10),(1.9,8)),pc=z(2.8,(1.2,8),(1.9,6)),dy=z(2.8,(.5,-14),(1.2,3),(1.9,2)),nb=z(2.8,(.5,-18),(1.2,8),(1.9,8)),nt=z(2.8,(.5,14),(1.2,-12),(1.9,-12)),hp=z(2.8,(.5,8),(1.2,16),(1.9,14)),jaw=z(2.8,(1.1,8),(1.3,34),(1.9,30)),fold=[(0,1),(.5,.7),(1.25,0),(2.0,0),(2.8,1)],wr=z(2.8,(.5,-6),(1.25,42),(1.6,34),(2.0,38)),tp=z(2.8,(1.2,-22),(1.9,-22)),shake=z(2.8,(1.2,0),(1.4,.35),(1.8,.35),(2.0,0)))
    C['magic_cast_aoe']=(2.8,False,lambda t:keyed(K,t))
    C['ultimate_roar_cast']=(5.0,False,warp(O['roar'][2],3.4,5.0))
    H=dict(dy=[(0,0),(.6,-22),(1.6,-40)],nb=[(0,0),(.7,-30),(1.6,-58)],nm=[(0,0),(1.6,-34)],nt=[(0,0),(1.6,30)],hp=[(0,0),(1.6,30)],fold=[(0,1),(.5,.45),(1.6,.8)],wr=[(0,0),(.5,30),(1.6,-26)],tg=[(0,0),(1.0,1),(1.6,1)],ty=[(0,0),(1.6,46)])
    def d2h(t):
        P=keyed(H,min(t,1.6)); k=1-.72*a.smooth((t-1.0)/1.0); P.s['root']=[k,k,k]; return P
    C['dragon_to_humanoid_transform']=(2.0,'hold_on_last_frame',d2h); C['humanoid_to_dragon_transform']=(2.0,False,lambda t:d2h(2.0-t))
    # new clips run at the lengths v0.6.6 already uses; approved clips keep their own timing
    for n,T in dict(flight_fast=.92,fold_wings=1.45,wing_fold=1.45,unfold_wings=1.4,wing_unfold=1.4,bank_left=1.55,bank_right=1.55,dive_swoop=2.45,wing_buffet=1.65,magic_cast_aoe=2.5,ultimate_roar_cast=3.15,dragon_to_humanoid_transform=2.4,humanoid_to_dragon_transform=2.4).items():
        T0,l,f=C[n]; C[n]=(T,'hold_on_last_frame' if n in('fold_wings','wing_fold') else l,warp(f,T0,T))
    return C
def baby_clips():
    C=clips(); 
    for k in('dragon_to_humanoid_transform','humanoid_to_dragon_transform'): C.pop(k)
    C['sleep']=C['sleep_curled']; O=a.A
    def flutter(t):
        T=1.6; P=a.ground(dict(dy=6*abs(a.S(t,T,0,1)),nb=4*a.S(t,T,0,2),jaw=10+6*a.S(t,T,0,4)),t,T,0); a.wing(P,.12,20+34*a.S(t,T,0,4),0,20*a.S(t,T,.16,4)); return P
    C['flutter']=(1.6,True,flutter)
    C['chirp_roar']=(1.3,False,lambda t:keyed(dict(nb=z(1.3,(.3,-10),(.55,16),(.95,14)),nt=z(1.3,(.3,8),(.55,-18),(.95,-16)),hp=z(1.3,(.55,20),(.95,18)),jaw=z(1.3,(.45,6),(.58,34),(.7,16),(.82,34),(1.0,20)),dy=z(1.3,(.3,-6),(.6,3)),fold=[(0,1),(.6,.35),(1.3,1)],wr=z(1.3,(.6,30))),t))
    return C
def bake(C,prefix,baby,S,tempo=1.):
    out={}
    for n,(T,loop,f) in C.items():
        N=max(8,round(T*20)); ts=np.linspace(0,T,N+1); Ps=[retarget(f(0 if(loop is True and i==N) else t),baby,S) for i,t in enumerate(ts)]; B={}
        for kind,name,df,eps in(('r','rotation',0,.12),('p','position',0,.04),('s','scale',1,.004)):
            for b in set().union(*[getattr(p,kind) for p in Ps]):
                v=np.array([getattr(p,kind).get(b,[df]*3) for p in Ps],float)
                if kind=='r': v=np.degrees(np.unwrap(np.radians(v),axis=0))*[-1,-1,1]
                if kind=='p': v=v*[-1,1,1]
                if np.abs(v-df).max()<eps*.5: continue
                k=a.rdp(ts,v,eps); B.setdefault(b,{})[name]=[round(float(x),3) for x in v[0]] if np.ptp(v,0).max()<1e-6 else {f'{ts[i]*tempo:.4f}'.rstrip('0').rstrip('.') or '0':[round(float(x),3)+0. for x in v[i]] for i in k}
        out[prefix+n]=dict(loop=loop,animation_length=round(T*tempo,4),bones=dict(sorted(B.items())))
    return out
def dump(o,name):
    p=f'{ROOT}/animations/{name}.animation.json'; json.dump({'format_version':'1.8.0','animations':o},open(p,'w'),separators=(',',':')); print(name,len(o),'clips',os.path.getsize(p)//1024,'KB')
def save(name,m,img,gl,size,ident):
    g.export(m,ident,size,f'{ROOT}/geo/{name}.geo.json'); Image.fromarray(img).save(f'{ROOT}/textures/{name}.png'); Image.fromarray(gl).save(f'{ROOT}/textures/{name}_glow.png')
    p=np.array([c.c+c.R@(c.s/2*np.array([i,j,k])) for c in m.cubes for i in(-1,1) for j in(-1,1) for k in(-1,1)])
    print(name,'contract bones',len([n for n in m.order if not EXTRA(n)]),'extra',len([n for n in m.order if EXTRA(n)]),'cubes',len(m.cubes),'faces',sum(len(c.faces) for c in m.cubes),'px',np.ptp(p,0).round(1),'low',p[:,1].min().round(1),'tex',size)
S_BABY=.155
def use_baby():
    o=OLD['baby']; V3=lambda n:o[n+'_r'].copy()
    a.PB,a.PC=o['body'],o['chest']; a.LEG={'f':(V3('foreleg'),V3('forearm'),V3('forefoot'),('foreleg','forearm','forefoot')),'h':(V3('hindleg'),V3('shin'),V3('hindfoot'),('hindleg','shin','hindfoot'))}
    a.TAIL=[o[f'tail{i+1}'] for i in range(16)]; a.TAIL.append(a.TAIL[-1]+(a.TAIL[-1]-a.TAIL[-2])); a.LS=.70; a.TS=.92
if __name__=='__main__':
    for v in ['base','storm','frost','scorch','elemental','elemental_earth','elemental_wind','elemental_sky','chaos']:
        save(v,*make(v),('geometry.hearthwright.chaos' if v=='chaos' else f'geometry.hearthwright.true_dragon_{v}'))
    dump(bake(clips(),'animation.true_dragon.',False,S_ADULT),'true_dragon'); dump(bake(clips(True),'animation.chaos.',False,S_ADULT),'chaos')
    for v in ['storm','frost','scorch','elemental','chaos']:
        save('hatchling_'+v,*make(v,True,S_BABY),f'geometry.hearthwright.hatchling_{v}')
    use_baby(); C=baby_clips()
    for v in ['storm','frost','scorch','elemental','chaos']: dump(bake(C,f'animation.hatchling_{v}.',True,S_BABY,.8),'hatchling_'+v)
