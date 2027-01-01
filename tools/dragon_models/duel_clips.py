"""Adds moves to the animation files. For the fight in the air: duel_stoop (wings folded, diving) and duel_lock (upright, clawing).
For throwing a spell: spit_ground, spit_walk and spit_air (head drawn back, thrown forward with open jaws; the shot leaves after 0.6 seconds).
Made from the moves that are already there; none of those changes.   python3 duel_clips.py [--check]"""
import json,pathlib,sys
D=pathlib.Path(__file__).resolve().parents[2]/'src/main/resources/assets/tensura_hearthwright/animations'
FILES={'true_dragon':'animation.true_dragon.','chaos':'animation.chaos.','elemental_water':None}
def at(ch,t):
    if isinstance(ch,list): return [float(v) for v in ch]
    k=sorted((float(a),v) for a,v in ch.items())
    if t<=k[0][0]: return list(k[0][1])
    for (a,p),(b,q) in zip(k,k[1:]):
        if t<=b: return [x+(y-x)*(t-a)/(b-a) for x,y in zip(p,q)]
    return list(k[-1][1])
def r3(v): return [round(x,3)+0.0 for x in v]
def lerp(a,b,w): return [x+(y-x)*w for x,y in zip(a,b)]
ONE={'rotation':[0.,0.,0.],'position':[0.,0.,0.],'scale':[1.,1.,1.]}
def make(A,pre):
    fly,fold,hover=(A[pre+n]['bones'] for n in ('flight','wings_folded','flight_hover'))
    n=A[pre+'flight']['animation_length']; out={}
    # diving: the body of the flight, held still, the wings two thirds folded, the legs tucked back, a slight shiver
    b={}
    for bone in sorted(set(fly)|{k for k in fold if k.startswith('wing')}):
        for c in ('rotation','position','scale'):
            p=fly.get(bone,{}).get(c); q=fold.get(bone,{}).get(c) if bone.startswith('wing') else None
            if p is None and q is None: continue
            v=[]
            for i in range(3):
                t=n*.25+[0,.06,-.06][i]*n; x=at(p,t) if p is not None else ONE[c]; v.append(lerp(x,at(q,0) if q is not None else (x if not bone.startswith('wing') else ONE[c]),.62) if bone.startswith('wing') else x)
            b.setdefault(bone,{})[c]={'0':r3(v[0]),'0.1':r3(v[1]),'0.3':r3(v[2]),'0.4':r3(v[0])}
    for leg,x in (('foreleg',48),('hindleg',38)):
        for s in 'LR':
            c=b.setdefault(f'{leg}_{s}',{}); base=at(c['rotation'],0) if 'rotation' in c else [0,0,0]; c['rotation']=r3([base[0]+x,base[1],base[2]])
    out['duel_stoop']={'loop':True,'animation_length':0.4,'bones':b}
    # clawing: hovering wings, all four legs reaching and kicking in turn, neck arched towards the other, jaws snapping
    L=1.2; h=A[pre+'flight_hover']['animation_length']; b={}
    for bone,ch in hover.items():
        for c,v in ch.items():
            b.setdefault(bone,{})[c]={str(round(i*L/8,3)):r3(at(v,(i/8)*h%h if i<8 else 0)) for i in range(9)}
    def add(bone,keys):
        c=b.setdefault(bone,{}); old=c.get('rotation',[0.,0.,0.]); c['rotation']={str(round(t,3)):r3([x+y for x,y in zip(at(old,t),d)]) for t,d in keys}
    for i,(leg,s) in enumerate((('foreleg','L'),('hindleg','R'),('foreleg','R'),('hindleg','L'))):
        far,near=(-34,18) if leg=='foreleg' else (-30,14); ks=[(j*L/8,[near+(far-near)*(1 if (j-i*2)%8 in (0,1) else .35 if (j-i*2)%8 in (2,7) else 0),0,(6 if s=='L' else -6)]) for j in range(9)]; add(f'{leg}_{s}',ks)
        add(f'{leg}_{s}_lower',[(t,[-(r[0]-near)*.6-10,0,0]) for t,r in ks])
    for j,x in (('neck_1',12),('neck_2',14),('neck_3',12),('neck_4',8),('head',6)): add(j,[(0,[x,0,0]),(L/4,[x+5,4,0]),(L/2,[x,0,0]),(3*L/4,[x+5,-4,0]),(L,[x,0,0])])
    jaw=next((k for k in fly|hover|A[pre+'bite_lunge']['bones'] if 'jaw' in k.lower()),None)
    if jaw: add(jaw,[(0,[24,0,0]),(.2,[4,0,0]),(.35,[28,0,0]),(.75,[22,0,0]),(.9,[4,0,0]),(L,[24,0,0])])
    # throwing a spell
    aim,back=A[pre+'breath_loop']['bones'],A[pre+'breath_charge']; bl=back['animation_length']; back=back['bones']
    neck=lambda k:k.startswith('neck') or k=='head' or 'jaw' in k.lower()
    for name,rest,only in (('spit_ground',A[pre+'idle'],lambda k:not k.startswith('wing')),('spit_walk',A[pre+'walk'],neck),('spit_air',A[pre+'flight'],neck)):
        L2=1.25; rb=rest['bones']; s={}
        for bone in sorted(set(rb)|{k for k in set(aim)|set(back) if only(k)}):
            for c in ('rotation','position','scale'):
                chans=[x.get(bone,{}).get(c) for x in (rb,back,aim)]
                if all(x is None for x in chans): continue
                val=lambda ch,t:at(ch,t) if ch is not None else ONE[c]
                if not only(bone): s.setdefault(bone,{})[c]={str(round(i*L2/8,3)):r3(val(chans[0],(i*L2/8)%rest['animation_length'])) for i in range(9)}; continue
                keys={}
                for t,w,which in ((0,0,1),(.4,.85,1),(.58,1.08,2),(.72,1,2),(.86,.75,2),(L2-.02,0,2)):
                    keys[str(round(t,3))]=r3(lerp(val(chans[0],t%rest['animation_length']),val(chans[which],bl if which==1 else 0),w))
                s.setdefault(bone,{})[c]=keys
        out[name]={'loop':False,'animation_length':round(L2,3),'bones':s}
    out['duel_lock']={'loop':True,'animation_length':L,'bones':b}
    return out
bad=0
for f,pre in FILES.items():
    p=D/(f+'.animation.json'); text=p.read_text(encoding='utf-8'); J=json.loads(text); A=J['animations']
    pre=pre or next(k for k in A if k.endswith('.flight'))[:-6]
    for n,c in make(A,pre).items():
        if A.get(pre+n)!=json.loads(json.dumps(c)): bad+=1
        A[pre+n]=c
    if '--check' not in sys.argv: p.write_text(json.dumps(J,separators=(',',':'),ensure_ascii=False)+('\n' if text.endswith('\n') else ''),encoding='utf-8')
print(bad,'clips new or changed'); sys.exit(1 if bad and '--check' in sys.argv else 0)
