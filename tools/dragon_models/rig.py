"""Loads a dragon exactly as the game file has it and poses it the way GeckoLib does. Space: X mirrored back, Y up, dragon faces -Z."""
import json,math,ctypes,os,numpy as np
from PIL import Image
HERE=os.path.dirname(os.path.abspath(__file__)); L=ctypes.CDLL(HERE+'/gap.so'); FP=ctypes.POINTER(ctypes.c_float); UP=ctypes.POINTER(ctypes.c_ubyte); IP=ctypes.POINTER(ctypes.c_int)
R=math.radians
def zyx(x,y,z):
    cx,sx,cy,sy,cz,sz=math.cos(x),math.sin(x),math.cos(y),math.sin(y),math.cos(z),math.sin(z)
    return np.array([[cz*cy,cz*sy*sx-sz*cx,cz*sy*cx+sz*sx],[sz*cy,sz*sy*sx+cz*cx,sz*sy*cx-cz*sx],[-sy,cy*sx,cy*cx]])
F={'west':([0,1,1],[0,1,0],[0,0,0],[0,0,1],[-1,0,0]),'east':([1,1,0],[1,1,1],[1,0,1],[1,0,0],[1,0,0]),'north':([0,1,0],[1,1,0],[1,0,0],[0,0,0],[0,0,-1]),'south':([1,1,1],[0,1,1],[0,0,1],[1,0,1],[0,0,1]),'up':([0,1,1],[1,1,1],[1,1,0],[0,1,0],[0,1,0]),'down':([0,0,0],[1,0,0],[1,0,1],[0,0,1],[0,-1,0])}
class Rig:
    def __init__(s,geo,tex=None):
        g=json.load(open(geo))['minecraft:geometry'][0] if isinstance(geo,str) else geo['minecraft:geometry'][0]; s.names=[];s.par=[];s.piv=[];s.rot=[];ix={};P=[];N=[];T=[];B=[];s.face=[]
        for i,b in enumerate(g['bones']):
            ix[b['name']]=i; s.names.append(b['name']); s.par.append(ix[b['parent']] if b.get('parent') else -1); p=b['pivot']; s.piv.append([-p[0],p[1],p[2]]); s.rot.append(b.get('rotation',[0,0,0]))
            for ci,c in enumerate(b.get('cubes',[])):
                sz=np.array(c['size'],float); o=np.array([-(c['origin'][0]+sz[0]),c['origin'][1],c['origin'][2]]); M=None
                if 'rotation' in c: pv=np.array([-c['pivot'][0],c['pivot'][1],c['pivot'][2]]); r=c['rotation']; M=zyx(-R(r[0]),-R(r[1]),R(r[2]))
                for f,u in c['uv'].items():
                    q=o+np.array(F[f][:4])*sz; n=np.array(F[f][4],float)
                    if M is not None: q=(q-pv)@M.T+pv; n=M@n
                    (u0,v0),(w,h)=u['uv'],u['uv_size']; P.append(q); N.append(n); T.append([[u0+w,v0],[u0,v0],[u0,v0+h],[u0+w,v0+h]]); B.append(i); s.face.append((b['name'],ci,f))
        s.P=np.array(P);s.N=np.array(N);s.T=np.array(T,float);s.B=np.array(B);s.piv=np.array(s.piv,float);s.ix=ix;s.n=len(P);s.sheet=np.array(['membrane' in s.names[b] for b in B])
        s.tex=np.array(Image.open(tex).convert('RGBA')) if tex else None
    def mats(s,anim=None,t=0,add=None):
        def key(ch):
            if ch is None: return None
            if isinstance(ch,list): return np.array(ch,float)
            k=ch.get('__k')
            if k is None:
                it=sorted(((float(a),v) for a,v in ch.items()),key=lambda z:z[0]); ch['__k']=k=(np.array([a for a,_ in it]),np.array([v for _,v in it],float))
            return np.array([np.interp(t,k[0],k[1][:,j]) for j in range(3)])
        A=[];O=[]
        for i,n in enumerate(s.names):
            r=np.array(s.rot[i],float);p=np.zeros(3);sc=np.ones(3);c=anim['bones'].get(n) if anim else None
            if c:
                a=key(c.get('rotation'));b=key(c.get('position'));d=key(c.get('scale'))
                if a is not None:r=r+a
                if b is not None:p=p+b
                if d is not None:sc=d
            if add and n in add: r=r+np.array(add[n])
            m=zyx(-R(r[0]),-R(r[1]),R(r[2]))*sc; o=np.array([-p[0],p[1],p[2]])+s.piv[i]-m@s.piv[i]
            if s.par[i]>=0: M0,O0=A[s.par[i]],O[s.par[i]]; m,o=M0@m,M0@o+O0
            A.append(m);O.append(o)
        return np.array(A),np.array(O)
    def pose(s,anim=None,t=0,add=None):
        A,O=s.mats(anim,t,add); return np.einsum('nij,nkj->nki',A[s.B],s.P)+O[s.B][:,None],np.einsum('nij,nj->ni',A[s.B],s.N)
def view(az,el):
    """camera axes: right, up, toward the viewer"""
    a,e=R(az),R(el); z=np.array([math.cos(e)*math.sin(a),math.sin(e),-math.cos(e)*math.cos(a)]); x=np.cross([0,1,0],z) if abs(math.sin(e))<.999 else np.array([math.cos(a),0,math.sin(a)]); x=x/np.linalg.norm(x); return np.stack([x,np.cross(z,x),z])
def flat(P,T,V,ppu,box=None,size=None):
    q=np.einsum('ij,nkj->nki',V,P); lo,hi=(q[...,:2].reshape(-1,2).min(0)-4/ppu,q[...,:2].reshape(-1,2).max(0)+4/ppu) if box is None else box
    W,H=(np.ceil((hi-lo)*ppu).astype(int)) if size is None else size
    o=np.empty((len(P),4,5),np.float32); o[...,0]=(q[...,0]-lo[0])*ppu; o[...,1]=(hi[1]-q[...,1])*ppu; o[...,2]=q[...,2]; o[...,3:]=T; return o,int(W),int(H)
def ids(q,W,H,alpha,core):
    """nearest surface per pixel: depth, and face*2 + 1 when the spot is well inside that face's own outline"""
    z=np.empty(W*H,np.float32); d=np.empty(W*H,np.int32); q=np.ascontiguousarray(q); a=np.ascontiguousarray(alpha); c=np.ascontiguousarray(core); f=getattr(L,'pass')
    f(q.ctypes.data_as(FP),len(q),a.ctypes.data_as(UP),c.ctypes.data_as(UP),a.shape[1],a.shape[0],W,H,z.ctypes.data_as(FP),d.ctypes.data_as(IP)); return z.reshape(H,W),d.reshape(H,W)
def core(r,edge=.75):
    """texels at least `edge` units inside the outline of the face that uses them"""
    import cv2; al=(r.tex[...,3]>=128).astype(np.uint8); o=np.zeros_like(al); done=set()
    for i in range(r.n):
        u0,v0=np.round(r.T[i].min(0)).astype(int); u1,v1=np.round(r.T[i].max(0)).astype(int)
        if (u0,v0,u1,v1) in done or u1<=u0 or v1<=v0: continue
        done.add((u0,v0,u1,v1)); e=[np.linalg.norm(r.P[i][0]-r.P[i][1]),np.linalg.norm(r.P[i][1]-r.P[i][2])]; k=max(1,int(math.ceil(edge*max((u1-u0)/max(e[0],1e-6),(v1-v0)/max(e[1],1e-6))))) ; t=np.zeros((v1-v0+2*k,u1-u0+2*k),np.uint8); t[k:-k,k:-k]=al[v0:v1,u0:u1]
        o[v0:v1,u0:u1]|=cv2.erode(t,np.ones((2*k+1,2*k+1),np.uint8))[k:-k,k:-k]
    return o
SUN=np.array([.55,1,-.45])/np.linalg.norm([.55,1,-.45])
def picture(q,W,H,tex,N,V,bg=(144,161,179)):
    n=N/np.linalg.norm(N,axis=1,keepdims=True); f=np.sign((n@V[2])); f[f==0]=1; n=n*f[:,None]; d=np.maximum(n@SUN,0)[:,None]; h=(n[:,1]*.5+.5)[:,None]
    sh=(np.array([1.05,.98,.88])*d*.85+np.array([.26,.24,.27])*(1-h)+np.array([.52,.57,.66])*h).astype(np.float32); img=np.empty((H,W,3),np.uint8); img[:]=bg; z=np.empty(W*H,np.float32); q=np.ascontiguousarray(q); t=np.ascontiguousarray(tex)
    L.paint(q.ctypes.data_as(FP),len(q),t.ctypes.data_as(UP),t.shape[1],t.shape[0],sh.ctypes.data_as(FP),W,H,z.ctypes.data_as(FP),img.ctypes.data_as(UP)); return img
