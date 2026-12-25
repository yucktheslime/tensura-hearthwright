"""Counts places where you can look into a dragon: the nearest surface is seen from its inside. usage: holes.py geo tex anim.json prefix [quick]"""
import os,sys,json,time,collections,numpy as np,cv2; from rig import *
K=float(os.environ.get('SCALE',1))      # babies are .21 of an adult: same number of pixels on them
def dirs():
    o=[(a,0) for a in range(0,360,30)]+[(a+15,35) for a in range(0,360,45)]+[(a+15,-35) for a in range(0,360,45)]+[(20,80),(200,-80)]; return o
def scan(r,poses,ppu=2./K,views=None,keep=None):
    """poses: [(name,anim,t)] -> total model pixels, inside pixels per bone, worst views"""
    tot=0;ins=collections.Counter();worst=[];pin=0; al=r.tex[...,3]; co=core(r,.75*K); fringe=0
    for name,an,t in poses:
        P,N=r.pose(an,t)
        for v in views or dirs():
            V=view(*v); q,W,H=flat(P,r.T,V,ppu); z,d=ids(q,W,H,al,co); f=d>>1; ok=d>=0; tot+=int(ok.sum()); fr=(N@V[2])>0; bad=np.zeros_like(ok); bad[ok]=~fr[f[ok]]&~r.sheet[f[ok]]
            fringe+=int((bad&((d&1)==0)).sum()); bad&=(d&1)==1; n=int(bad.sum())
            # small holes with sky behind them
            bg=(~ok).astype(np.uint8); k,lab,st,_=cv2.connectedComponentsWithStats(bg,connectivity=4); small=int(sum(1 for i in range(1,k) if st[i,4]<=6*K*K*ppu*ppu)); pin+=small
            if n:
                for b,c in zip(*np.unique(r.B[f[bad]],return_counts=True)): ins[r.names[b]]+=int(c)
            worst.append((n,small,name,round(t,2),v))
    worst.sort(reverse=True); scan.fringe=fringe; return tot,ins,worst,pin
def times(an,k=4): return [an['animation_length']*(i+.5)/k for i in range(k)]
if __name__=='__main__':
    r=Rig(sys.argv[1],sys.argv[2]); A=json.load(open(sys.argv[3]))['animations']; quick=len(sys.argv)>5; t0=time.time()
    names=[n for n in A if n.startswith(sys.argv[4])]; poses=[('rest',None,0)]+[(n.split('.')[-1],A[n],t) for n in names for t in times(A[n],1 if quick else 2)]
    if quick: poses=poses[::3]
    tot,ins,w,pin=scan(r,poses); s=sum(ins.values()); print(f'{len(poses)} poses, {r.n} faces, {tot/1e6:.0f} M model pixels, inside seen on {s} = {1e6*s/tot:.0f} per million (edges only: {1e6*scan.fringe/tot:.0f}), small sky holes {pin}, {time.time()-t0:.0f}s'); print(ins.most_common(25)); print(w[:6])
