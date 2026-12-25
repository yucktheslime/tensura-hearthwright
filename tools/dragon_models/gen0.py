"""Original True Dragon model generator -> GeckoLib (Bedrock geo) + textures + glowmasks.
Internal space: right-handed, Y up, dragon faces -Z, dragon's right = +X. 16 units = 1 block."""
import numpy as np, json, math, os, sys
from PIL import Image
OUT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'out')
V=lambda *a: np.array(a,float)
def nrm(v): return v/ (np.linalg.norm(v)+1e-9)
def Rx(a): c,s=math.cos(a),math.sin(a); return np.array([[1,0,0],[0,c,-s],[0,s,c]])
def Ry(a): c,s=math.cos(a),math.sin(a); return np.array([[c,0,s],[0,1,0],[-s,0,c]])
def Rz(a): c,s=math.cos(a),math.sin(a); return np.array([[c,-s,0],[s,c,0],[0,0,1]])
D=math.radians
def euler(R):
    ry=math.asin(max(-1,min(1,-R[2,0])))
    return (math.atan2(R[2,1],R[2,2]),ry,math.atan2(R[1,0],R[0,0]))
FACES=('north','south','east','west','up','down')
SIDE=('east','west')

class Cube:
    __slots__=('bone','c','s','R','faces','mat','kw','uv','mirror_of')
    def __init__(s,bone,c,sz,R,faces,mat,**kw):
        s.bone=bone;s.c=np.array(c,float);s.s=np.maximum(np.array(sz,float),.3);s.R=R;s.faces=faces;s.mat=mat;s.kw=kw;s.uv={};s.mirror_of=None

class Model:
    def __init__(m): m.bones={};m.order=[];m.cubes=[]
    def bone(m,name,parent,pivot,mirror=False):
        def one(n,p,pv):
            m.bones[n]=dict(parent=p,pivot=np.array(pv,float),ry=0.); m.order.append(n)
        if mirror:
            pl=parent+'_l' if parent+'_l' in m.bones else parent
            pr=parent+'_r' if parent+'_r' in m.bones else parent
            one(name+'_r',pr,pivot); one(name+'_l',pl,[-pivot[0],pivot[1],pivot[2]])
        else: one(name,parent,pivot)
    def cube(m,bone,c,sz,R=np.eye(3),faces=FACES,mat='scale',mirror=False,**kw):
        br=bone+'_r' if mirror and bone+'_r' in m.bones else bone
        q=Cube(br,c,sz,R,faces,mat,**kw); m.cubes.append(q)
        if mirror:
            bl=bone+'_l' if bone+'_l' in m.bones else bone
            M=np.diag([-1.,1,1]); l=Cube(bl,M@q.c,q.s,M@R@M,tuple({'east':'west','west':'east'}.get(f,f) for f in faces),mat,**kw); l.mirror_of=q; m.cubes.append(l)
        return q
    def place(m):
        """where every joint of a baby sits: shapes grow or shrink by MORPH(bone)[0], distances to the next joint by MORPH(bone)[1]"""
        if getattr(m,'new',None) is None:
            m.new={}; m.kid={}
            for n in m.order:
                b=m.bones[n]; p=b['parent']; m.new[n]=b['pivot'].copy() if p is None else m.new[p]+(b['pivot']-m.bones[p]['pivot'])*MORPH(p)[1]
            for a,b in CHAIN.items():
                for x in ('','_r','_l'):
                    if a+x in m.bones and b+x in m.bones: m.kid[a+x]=m.bones[b+x]['pivot']
                    elif a+x in m.bones and b in m.bones: m.kid[a+x]=m.bones[b]['pivot']
            m.kid[f'tail{TAILN}']=TAIL[-1]
        return m.new
    def grow(m,bn,p):
        new=m.place(); k,d=MORPH(bn); v=p-m.bones[bn]['pivot']
        if k==d or bn not in m.kid: return new[bn]+v*k
        e=m.kid[bn]-m.bones[bn]['pivot']; L=np.linalg.norm(e); e=e/L; a=np.dot(v,e); return new[bn]+(v-a*e)*k+e*(a*k if a<0 else a*d if a<=L else L*d+(a-L)*k)
    def back(m,bn,q):
        """from the baby's proportions back to the bone's own full size space, where textures are drawn"""
        if not BABY: return q
        return m.bones[bn]['pivot']+(q-m.place()[bn])/MORPH(bn)[0]
    def tube(m,bone,pts,ra,rb=None,sides=8,mat='scale',belly=None,mirror=False,up=V(0,1,0),over=1.12,off=0,ends=('cap','cap'),maxbend=17,rigid=False,**kw):
        """One closed skin through pts: rings of corners, joined by flat facets that follow the taper and meet edge to edge.
        ra=half width, rb=half height. bone may be a list, one per segment; where two bones can turn apart a hidden socket fills the opening.
        sides: 8 round, 4 square with cut corners, 2 plain box. ends: cap, dome or (dome, bulge)"""
        P=[np.array(p,float) for p in pts]; A=list(ra); B=list(ra if rb is None else rb); n=len(P)-1; L0=[np.linalg.norm(P[i+1]-P[i]) for i in range(n)]
        if sides==2: return m.boxes(bone,P,A,B,mat,mirror,up,off,**kw)
        if BABY:
            nm=lambda b:b+'_r' if b not in m.bones else b; bs=[nm(b) for b in (bone if isinstance(bone,list) else [bone]*n)]; at=bs+[bs[-1]]; k_=[MORPH(b)[0] for b in at]
            P=[m.grow(at[0],P[0])+(p-P[0])*k_[0] for p in P] if rigid else [m.grow(b,p) for b,p in zip(at,P)]; A=[a*k for a,k in zip(A,k_)]; B=[b*k for b,k in zip(B,k_)]
        big=[6.5 if max(2*max(A[i]+A[i+1],B[i]+B[i+1])/2,L0[i]*over)>13 else 5 for i in range(n)]
        if not isinstance(bone,list):
            P,A,B,big=refine(P,A,B,big,maxbend); n=len(P)-1; bone=[bone]*n
        d=[nrm(P[i+1]-P[i]) for i in range(n)]; t=settle(P,[d[0]]+[nrm(d[i]+d[i+1]) for i in range(n-1)]+[d[-1]],A,B,up); S=np.concatenate([[0],np.cumsum([np.linalg.norm(P[i+1]-P[i]) for i in range(n)])]); T=S[-1]
        rings=[];X=None;fr=[]
        for i in range(n+1):
            c=np.cross(up,t[i]); xu=nrm(c) if np.linalg.norm(c)>.25 else None
            if X is None: x=xu if xu is not None else nrm(np.cross(V(0,0,1),t[i]) if abs(t[i][2])<.9 else V(1,0,0))
            else:
                x=nrm(X-t[i]*np.dot(X,t[i]))
                if xu is not None:
                    if np.dot(xu,x)<0: xu=-xu
                    if np.dot(xu,x)>.93: x=xu
            X=x; y=np.cross(t[i],x); q=corners(A[i],B[i],sides); q=q[:,:1]*x+q[:,1:]*y
            if 0<i<n:
                w=d[i]-d[i-1]; l=np.linalg.norm(w)
                if l>1e-6: w/=l; k=min(1.3,1/math.sqrt(max(.2,1-l*l/4))); q=q+np.outer(q@w,w)*(k-1)
            rings.append(P[i]+q); fr.append((x,y,t[i]))
        K=dict(mat=mat,mirror=mirror,belly=belly,**kw)
        for i in range(n): m.band(bone[i],rings[i],rings[i+1],P[i],P[i+1],off+S[i],off+S[i+1],S[i]/T,S[i+1]/T,big[i],**K)
        for i in range(1,n):
            sw=SWING(bone[i-1],bone[i])
            if sw:                                  # joint: socket on one side, a rim that turns inward on the other, so no open end is ever seen
                KK={k_:v_ for k_,v_ in K.items() if k_ not in('belly','mat','mirror')}; m.ball(bone[i-1],rings[i],P[i],d[i],A[i],B[i],sw,off+S[i],S[i]/T,big[i],**K); q=rings[i]; dp=.12*min(A[i],B[i])
                for j in range(len(q)):
                    a_,b_=q[j-1],q[j]; e_=nrm(b_-a_); w_=np.cross(e_,t[i]); w_=w_ if np.dot(w_,P[i]-a_)>0 else -w_; g_=(w_+t[i])*dp; m.piece(bone[i],(a_,b_,b_+g_,a_+g_),nrm(t[i]-w_),belly if belly and j==6 else mat,mirror,nrm(-g_),False,pf=((a_+b_)/2,e_,nrm(-g_),off+S[i],S[i]/T,0),big=big[i],**KK)      # sloped inward, so only the socket behind it is seen through the opening
        for e,(i,sg) in zip(ends,((0,-1),(n,1))):
            if e is None: continue
            kind,bul,nb=((e if isinstance(e,tuple) else (e,.62))+(1,))[:3]; bn=bone[0] if i==0 else bone[-1]; r=rings[i]; c=P[i]; s0=off+S[i]; tt=S[i]/T
            if kind=='dome':
                g=bul*min(A[i],B[i])
                for v in ((38,68) if nb==2 else (52,)):
                    r2=P[i]+(rings[i]-P[i])*math.cos(D(v))+fr[i][2]*sg*g*math.sin(D(v)); c2=P[i]+fr[i][2]*sg*g*math.sin(D(v)); ds=max(A[i],B[i])*.5
                    if sg>0: m.band(bn,r,r2,c,c2,s0,s0+ds,tt,tt,big[max(0,i-1)],**K)
                    else: m.band(bn,r2,r,c2,c,s0-ds,s0,tt,tt,big[0],**K)
                    r,c=r2,c2; s0+=sg*ds
            m.lid(bn,r,c,fr[i][2]*sg,s0,tt,**K)
        return P
    def boxes(m,bone,P,A,B,mat,mirror,up,off,**kw):
        n=len(P)-1; run=off; T=sum(np.linalg.norm(P[i+1]-P[i]) for i in range(n)); acc=0
        for i in range(n):
            d=P[i+1]-P[i]; L=np.linalg.norm(d); z=d/L; x=np.cross(up,z); x=nrm(x) if np.linalg.norm(x)>1e-2 else V(1,0,0); y=np.cross(z,x); a=(A[i]+A[i+1])/2; b=(B[i]+B[i+1])/2
            m.cube(bone,(P[i]+P[i+1])/2,(2*a,2*b,L*1.12),np.stack([x,y,z],1),FACES,mat,mirror=mirror,run=run,t0=acc/T,t1=(acc+L)/T,**kw); run+=L; acc+=L
    def band(m,bn,r0,r1,c0,c1,s0,s1,t0,t1,big,mat='scale',belly=None,mirror=False,tol=.65,**kw):
        """flat facets between two rings"""
        k=len(r0); mid=(c0+c1)/2; ax=c1-c0; L=np.linalg.norm(ax); ax=ax/max(L,1e-9)
        # a piece that is slightly bent is laid flat, so its edges miss the neighbour's by up to half the bend: overlap by that much, or single pixels of the inside flicker through
        bend=lambda a,b,c,d:abs(np.dot(b-a,nrm(np.cross(c-a,d-b)))); lap=.01+1.3*max([0]+[t for t in (bend(r0[j-1],r0[j],r1[j],r1[j-1]) for j in range(k)) if t<=.24*(1.5 if BABY else 1)])
        for j in range(k):
            a,b,c,d=r0[j-1],r0[j],r1[j],r1[j-1]
            if max(np.linalg.norm(b-a),np.linalg.norm(c-d))<.05: continue
            if L>1e-6 and np.dot((c+d)-(a+b),ax)<=1e-6: continue
            q=(a+b+c+d)/4; mt=belly if belly and j==(6 if k==8 else 3) else mat; u=(c+d)-(a+b); l=np.linalg.norm(u)/2
            by=6 if k==8 else 3; lp=lap if not belly else .005 if j==by else 2*lap if (j-by)%k in(1,k-1) else lap      # the pale belly never sticks out: the scales beside it cover the seam
            m.skin(bn,a,b,c,d,q-mid,mt,mirror,(q,nrm(b-a+c-d),nrm(u),(s0+s1)/2,(t0+t1)/2,(t1-t0)/max(l,1e-6)),big=big,tol=tol,lap=lp,**kw)
    def skin(m,bn,a,b,c,d,out,mat,mirror,pf,tol=.65,**kw):
        """covers the flat piece a b c d (a b at one end, d c at the other) with straight edged rectangles.
        A piece that narrows gets one rectangle along each long edge, so its edges stay straight and nothing sticks out.
        A piece that is not flat, or runs to a point, is cut out of the texture instead"""
        fine=(.6 if kw.get('den',1)>1 else 1)*(FINE if BABY else 1); tol*=fine*(.4 if mat=='belly' else 1)      # a baby is drawn five times smaller, so it needs fewer pieces
        nn=np.cross(c-a,d-b); l=np.linalg.norm(nn); n=nn/max(l,1e-9); n=n if np.dot(n,out)>=0 else -n; twist=abs(np.dot(b-a,n)); u=nrm(pf[2]-n*np.dot(pf[2],n)); w0=np.linalg.norm(np.cross(b-a,u)); w1=np.linalg.norm(np.cross(c-d,u)); lo,hi=min(w0,w1),max(w0,w1); K=dict(pf=pf,**kw)
        if twist>.12*fine*(2 if hi<4 else 1) or lo<.22*hi and hi>tol:
            if twist<=.12*fine: return m.piece(bn,(a,b,c,d),n,mat,mirror,u,True,**K)
            h=lambda p,x,y,z:np.dot(p-x,nrm(np.cross(y-x,z-x)*np.sign(np.dot(np.cross(y-x,z-x),out) or 1)))
            for t,e in (((a,b,c),c-b),((a,c,d),d-a)) if h(d,a,b,c)<0 else (((a,b,d),d-a),((b,c,d),c-b)):
                g=nrm(np.cross(t[1]-t[0],t[2]-t[0])); m.piece(bn,t,g if np.dot(g,out)>=0 else -g,mat,mirror,e if np.linalg.norm(e)>.05 else pf[2],True,**K)
            return
        if hi-lo<=tol: return m.piece(bn,(a,b,c,d),n,mat,mirror,u,False,**K)
        W=min(lo,hi/2+.2); two=[]; past=0
        for p,q,p2,q2 in ((a,d,b,c),(b,c,a,d)):              # along each long edge
            e=nrm(q-p); v=np.cross(n,e); v=v if np.dot(v,(p2+q2)-(p+q))>0 else -v; L=np.linalg.norm(q-p)
            y0=min(0,W*np.dot(p2-p,e)/max(np.dot(p2-p,v),1e-6)); y1=max(L,L+W*np.dot(q2-q,e)/max(np.dot(q2-q,v),1e-6)); past=max(past,-y0,y1-L); two.append((p+e*y0,p+e*y0+v*W,p+e*y1+v*W,p+e*y1,e))
        if past>.9*fine: return m.piece(bn,(a,b,c,d),n,mat,mirror,u,True,**K)      # too slanted: square ends would stick out
        for *r,e in two: m.piece(bn,r,n,mat,mirror,e,False,**K)
        if hi>2*W-.02:                                       # and one down the middle where those two do not meet
            m0,m1=(a+b)/2,(c+d)/2
            if w0<w1: m0,m1=m1,m0
            f=min(1,(hi-2*W)/max(hi-lo,1e-6)+.08); g=hi-2*W+.4; e=nrm(m1-m0); v=np.cross(n,e)*g/2; m2=m0+(m1-m0)*f; m.piece(bn,(m0-v,m0+v,m2+v,m2-v),n,mat,mirror,e,False,**K)
    def piece(m,bn,pts,n,mat,mirror,u,cut,pf=None,lap=.005,**kw):
        """one rectangle around the given points, or their exact outline when cut"""
        p=np.stack(pts)
        if BABY:
            b_=bn if bn in m.bones else bn+'_r'; k_=MORPH(b_)[0]; p=np.stack([m.back(b_,x) for x in p])
            if pf is not None: pf=(m.back(b_,pf[0]),pf[1],pf[2],pf[3]/k_,pf[4],pf[5]*k_)
        u=nrm(u-n*np.dot(u,n)); w=np.cross(u,n); R=np.stack([n,w,u],1); o=p.mean(0); q=(p-o)@R; lo,hi=q.min(0),q.max(0); h=.4; e=lap+(hi[0]-lo[0])*.5; mid=(lo+hi)/2
        return m.cube(bn,o+R@V(-h/2,mid[1],mid[2]),(h,hi[1]-lo[1]+2*e,hi[2]-lo[2]+2*e),R,('east',),mat,mirror=mirror,cut=(q-mid)[:,1:] if cut else None,pf=pf,**kw)
    def ball(m,bn,ring,c,fr,a,b,swing,s,t,big,**K):
        """inside of a joint: the ring carried round the pivot, so the gap that opens when the next bone turns shows skin"""
        n=max(1,math.ceil(swing/19)); g=max(a,b) if max(a,b)<1.05*min(a,b) else b; q=ring-c; r0=ring; z=c; flat=q-np.outer(q@fr,fr)
        for i in range(n):
            v=D(swing*(i+1)/n); z1=c+fr*g*math.sin(v); r1=z1+flat*.975*math.cos(v); m.band(bn,r0,r1,z,z1,s+g*D(swing*i/n),s+g*v,t,t,big,**{**K,'tol':2.5}); r0,z=r1,z1
    def lid(m,bn,r,c,n,s,t,mat='scale',belly=None,mirror=False,**kw):
        """flat end, cut to the ring's outline"""
        x=nrm(r[0]-r[-1]); x=nrm(x-n*np.dot(x,n)); y=np.cross(n,x); q=np.stack([(r-c)@x,(r-c)@y],1); lo,hi=q.min(0),q.max(0)
        if min(hi-lo)<.05: return
        o=(lo+hi)/2; k_=MORPH(bn if bn in m.bones else bn+'_r')[0] if BABY else 1; small=max(hi-lo)<2.4*k_; f=lambda q:c+x*q[0]+y*q[1]
        pts=[f((lo[0],lo[1])),f((hi[0],lo[1])),f((hi[0],hi[1])),f((lo[0],hi[1]))] if small else [f(v) for v in q]
        m.piece(bn,pts,n,mat,mirror,y,not small,pf=(f(o),x,y,s,t,0),big=5,lid=1,**{k:v for k,v in kw.items() if k!='big'})

MORPH=lambda n:(1.,1.)  # babies: pack.py puts in how much each part grows
CHAIN={**{f'neck{i}':f'neck{i+1}' for i in range(1,7)},'neck7':'head',**{f'tail{i}':f'tail{i+1}' for i in range(1,16)},'foreleg':'forearm','forearm':'forefoot','forefoot':'foreclaws','hindleg':'shin','shin':'hindfoot','hindfoot':'hindclaws'}
SWING=lambda a,b:0      # pack.py puts in how far two neighbouring bones can turn apart, in degrees
def corners(a,b,sides):
    if sides==3: return np.array([(a,b),(-a,b),(-a,-b),(a,-b)],float)
    if sides==4: k=.65; return np.array([(a,k*b),(k*a,b),(-k*a,b),(-a,k*b),(-a,-k*b),(-k*a,-b),(k*a,-b),(a,-k*b)])
    o=[];dt=math.pi/4; H=lambda t:math.hypot(a*math.cos(t),b*math.sin(t))
    for j in range(8):
        th=j*dt; h=H(th); q=(H(th+dt)-h*math.cos(dt))/math.sin(dt); o.append((h*math.cos(th)-q*math.sin(th),h*math.sin(th)+q*math.cos(th)))
    return np.array(o)
def settle(P,t,A,B,up):
    """where a thick part bends sharply, tilt neighbouring rings toward each other until they no longer cut through one another"""
    n=len(P)-1
    for _ in range(80):
        go=False
        for i in range(n):
            a=math.acos(max(-1,min(1,np.dot(t[i],t[i+1]))))
            if a<.02: continue
            w=nrm(t[i+1]-t[i]); r=0
            for j in (i,i+1):
                x=np.cross(up,t[j]); x=nrm(x) if np.linalg.norm(x)>.25 else nrm(np.cross(V(0,0,1),t[j]) if abs(t[j][2])<.9 else V(1,0,0)); y=np.cross(t[j],x); r=max(r,math.hypot(A[j]*np.dot(w,x),B[j]*np.dot(w,y)))
            if 2*r*math.tan(a/2)>.8*np.linalg.norm(P[i+1]-P[i]): h=nrm(t[i]+t[i+1]); t[i]=nrm(t[i]*.8+h*.2); t[i+1]=nrm(t[i+1]*.8+h*.2); go=True
        if not go: break
    return t
def refine(P,A,B,big,maxbend):
    """round off sharp bends with a curve through the same points"""
    n=len(P)-1; d=[nrm(P[i+1]-P[i]) for i in range(n)]; be=[0]+[math.degrees(math.acos(max(-1,min(1,np.dot(d[i],d[i+1]))))) for i in range(n-1)]+[0]
    o=[P[0]];a=[A[0]];b=[B[0]];g=[]
    for i in range(n):
        k=min(4,max(1,math.ceil(max(be[i],be[i+1])/maxbend))); p0=P[i-1] if i else 2*P[0]-P[1]; p3=P[i+2] if i+2<=n else 2*P[n]-P[n-1]; L=np.linalg.norm(P[i+1]-P[i])
        m0=nrm((d[i-1] if i else d[i])+d[i])*L; m1=nrm(d[i]+(d[i+1] if i+1<n else d[i]))*L
        for j in range(1,k+1):
            f=j/k; h=f*f*(3-2*f); o.append(P[i]*(1-h)+P[i+1]*h+m0*(f**3-2*f*f+f)+m1*(f**3-f*f)); a.append(A[i]*(1-f)+A[i+1]*f); b.append(B[i]*(1-f)+B[i+1]*f); g.append(big[i])
    return o,a,b,g

def skins(*tubes):
    """solid spine tubes (points, half widths, half heights): tells how far below a point, along -n, the skin begins"""
    T=[]
    for P,A,B in tubes:
        P,A,B=np.array(P,float),np.array(A,float),np.array(B,float); d=P[1:]-P[:-1]; d/=np.linalg.norm(d,axis=1)[:,None]; t=np.concatenate([d[:1],d[1:]+d[:-1],d[-1:]]); t/=np.linalg.norm(t,axis=1)[:,None]; T.append((P,t,A,B))
    steps=np.arange(0,18,.25)
    def depth_(q,n,within=1.):
        pt=q-steps[:,None]*n; best=np.full(len(steps),-1e9)
        for P,t,A,B in T:
            sd=((pt[:,None]-P[None])*t[None]).sum(2); s0,s1=sd[:,:-1],sd[:,1:]; ok=(s0>=0)&(s1<=0); f=s0/np.maximum(s0-s1,1e-9)      # between which two rings
            w=pt[:,None]-(P[None,:-1]*(1-f[...,None])+P[None,1:]*f[...,None]); r=np.hypot(w[...,1],w[...,2]); x=np.abs(w[...,0]); a_,b_=A[:-1]*(1-f)+A[1:]*f,B[:-1]*(1-f)+B[1:]*f
            best=np.maximum(best,np.where(ok,np.minimum(np.minimum(a_-x,b_-r),(np.hypot(a_,b_)-x-r)/1.4142),-1e9).max(1))
        i=np.nonzero(best>=within)[0]; return steps[i[0]] if len(i) else None
    return depth_
def scute(m,bn,p,f,nv,sv,nv2,tv,r,s,skin):
    """one pointed scale: a flat top with a square point toward the tail, and sides that run down into the skin so nothing floats"""
    w=.475*s; o=p+nv*r+nv2; y0,y1=-.675*s-3,1.104*s+1.6-w; at=lambda x,y,z=0:o+sv*x+tv*y+nv2*z
    def low(q):
        d=skin(q,nv2)
        if d is not None: return max(.4,d)
        if bn=='chest': return 13.              # reaches out over the neck: go down well inside it
        v=q-p; v=v-f*np.dot(v,f); a,b=np.dot(v,nv),np.dot(v,sv); return max(.4,a-math.sqrt(max(1,(.88*r-1.5)**2-b*b)))/max(.5,np.dot(nv,nv2))
    K=dict(big=5,rimof=[(x,y) for x,y in ((-w,y0),(-w,y1),(0,y1+w),(w,y1),(w,y0))],rimat=(o,sv,tv)); pf=(o,sv,tv,0,0,0)
    m.piece(bn,(at(-w,y0),at(w,y0),at(w,y1),at(-w,y1)),nv2,'plate',True,tv,False,pf=pf,**K)
    m.piece(bn,(at(0,y1-w,-.015),at(w,y1,-.015),at(0,y1+w,-.015),at(-w,y1,-.015)),nv2,'plate',True,nrm(sv+tv),False,pf=pf,**K)
    for i,(a,b) in enumerate((((-w,y0),(-w,y1)),((-w,y1),(0,y1+w)),((0,y1+w),(w,y1)),((w,y1),(w,y0)),((w,y0),(-w,y0)))):
        a,b=at(*a),at(*b); d=max(low(a+(b-a)*g) for g in(0,.5,1)); q=(a+b)/2; n=nrm(np.cross(b-a,nv2)); n=n if np.dot(n,q-at(0,(y0+y1)/2))>0 else -n
        if d<=.4: continue                      # that edge already lies under the skin
        m.piece(bn,(a-nv2*d,b-nv2*d,b,a),n,'plate',True,nv2,False,pf=(q,nrm(b-a),nv2,0,0,0),big=5)
def curve(p0,d0,L,n,bend,axis=V(1,0,0)):
    """polyline starting at p0 along d0, rotating by bend degrees in total about axis"""
    pts=[np.array(p0,float)]; d=nrm(np.array(d0,float));
    ax=nrm(np.array(axis,float)); K=np.array([[0,-ax[2],ax[1]],[ax[2],0,-ax[0]],[-ax[1],ax[0],0]])
    a=D(bend)/n; R=np.eye(3)+math.sin(a)*K+(1-math.cos(a))*K@K
    for i in range(n): pts.append(pts[-1]+d*L/n); d=R@d
    return pts
def horn(m,bone,p0,d0,L,r,n=6,bend=0,axis=V(1,0,0),mirror=True,mat='horn',flat=1.0,tip=.12,sides=None,pw=.8,**kw):
    if BABY and mat=='horn': L*=.42; r*=.8; n=max(2,n//2)
    if BABY and sides is None and r>3.55: sides=4
    if sides is None: sides=8 if r>=4.6 and L>40 else 4 if r>3.55 else 3
    if sides==3: r*=.93; n=max(2,math.ceil(abs(bend)/24),math.ceil(n*.55))
    pts=curve(p0,d0,L,n,bend,axis); rr=[r*(tip+(1-tip)*(1-i/n)**pw) for i in range(n+1)]
    m.tube(bone,pts,rr,[q*flat for q in rr],sides=sides,mat=mat,mirror=mirror,rigid=True,**kw); return pts

# ------------------------------------------------------------------ skeleton constants (shared by all variants)
NECK=[V(0,112,-66),V(0,124,-84),V(0,139,-97),V(0,156,-105),V(0,172,-111),V(0,186,-119),V(0,196,-131),V(0,202,-146)]
TAILN=16
def tailpts():
    p=[V(0,84,86)];
    for i in range(TAILN):
        t=i/TAILN; ang=D(-20-14*math.sin(t*math.pi*.9)+ (34*t if t>.35 else 34*t))   # droop then level out
        L=21-5*t; p.append(p[-1]+V(0,math.sin(ang)*L,math.cos(ang)*L))
    return p
TAIL=tailpts()
SPINE=[V(0,84,92),V(0,87,76),V(0,89,58),V(0,90,40),V(0,91,22),V(0,93,4),V(0,96,-14),V(0,99,-32),V(0,103,-50),V(0,110,-66),V(0,118,-79)]
FL=dict(hip=V(33,92,-44),knee=V(41,54,-28),ankle=V(41,17,-42))
HL=dict(hip=V(28,86,62),knee=V(38,52,36),ankle=V(38,25,74))
W0=V(20,126,-34); WE=W0+V(58,0,32); WW=WE+V(62,0,-46)
FANG=[4,29,56,86]; FLEN=[186,176,152,122]
def fdir(i): a=D(FANG[i]); return V(math.cos(a),0,math.sin(a))
FTIP=[WW+fdir(i)*FLEN[i] for i in range(4)]

BABY=False; DEN=1.; FINE=float(os.environ.get('FINE',1.5))
VAR={   # colours follow Gemini Agent's lineage brief; shapes are original
 'storm':dict(scale=[(14,16,20),(32,36,45),(72,82,98)],belly=[(104,114,124),(206,215,222)],mem=[(16,22,34),(44,78,104)],horn=[(26,40,52),(148,232,255)],glow=(140,230,255),horns='sweep',spike=1.0,bulk=1.0,tail='blade',vein=(110,190,220)),
 'frost':dict(scale=[(96,140,186),(170,206,238),(236,246,255)],belly=[(158,190,220),(244,250,255)],mem=[(72,120,176),(168,216,244)],horn=[(120,170,214),(240,252,255)],glow=(130,235,255),horns='crown',spike=1.25,bulk=.95,tail='shards',vein=(222,244,255)),
 'scorch':dict(scale=[(36,18,22),(104,22,30),(168,44,40)],belly=[(120,58,24),(250,158,68)],mem=[(54,16,20),(158,46,28)],horn=[(34,18,20),(232,132,56)],glow=(255,155,61),horns='ram',spike=1.1,bulk=1.08,tail='club',vein=(255,150,60)),
 'elemental':dict(scale=[(134,120,92),(214,202,172),(248,242,224)],belly=[(150,116,48),(236,200,112)],mem=[(18,82,88),(64,176,168)],horn=[(120,84,30),(240,204,110)],glow=(120,255,226),horns='antler',spike=.9,bulk=1.0,tail='leaf',vein=(232,204,122)),
 'chaos':dict(scale=[(12,10,18),(30,24,44),(74,56,100)],belly=[(48,38,62),(126,104,142)],mem=[(24,8,32),(112,28,130)],horn=[(18,14,22),(130,100,130)],glow=(255,59,107),horns='chaos',spike=1.45,bulk=1.12,tail='scythe',vein=(184,51,230)),
 'base':dict(scale=[(52,48,46),(96,90,84),(150,142,130)],belly=[(120,106,84),(204,188,150)],mem=[(62,50,44),(132,108,88)],horn=[(58,50,44),(206,192,166)],glow=(255,226,150),horns='sweep',spike=.8,bulk=1.0,tail='shards',vein=(170,140,112)),
 'elemental_earth':dict(scale=[(58,44,32),(112,86,56),(160,132,88)],belly=[(140,116,72),(222,196,130)],mem=[(70,54,30),(128,122,60)],horn=[(72,60,44),(196,176,120)],glow=(255,206,96),horns='ram',spike=1.1,bulk=1.12,tail='club',vein=(170,160,80)),
 'elemental_wind':dict(scale=[(86,132,116),(152,200,176),(222,244,228)],belly=[(168,190,160),(244,250,232)],mem=[(80,150,136),(176,228,206)],horn=[(120,150,130),(240,248,226)],glow=(170,255,214),horns='antler',spike=.8,bulk=.92,tail='leaf',vein=(226,250,236)),
 'elemental_sky':dict(scale=[(40,82,150),(84,142,212),(170,208,246)],belly=[(176,184,196),(250,248,238)],mem=[(48,92,176),(136,190,240)],horn=[(150,122,60),(248,222,140)],glow=(150,220,255),horns='crown',spike=.95,bulk=.97,tail='shards',vein=(236,226,170)),
}

def build(name):
    P=VAR[name]; m=Model(); k=P['bulk']; sp=P['spike']
    B=m.bone
    B('root',None,V(0,0,0)); B('body','root',V(0,88,62)); B('chest','body',V(0,93,4))
    par='chest'
    for i in range(7): B(f'neck{i+1}',par,NECK[i]); par=f'neck{i+1}'
    B('head','neck7',NECK[7]); H=NECK[7]; B('jaw','head',H+V(0,-6,-3)); B('breath_origin','head',H+V(0,-7,-66))
    par='body'
    for i in range(TAILN): B(f'tail{i+1}',par,TAIL[i]); par=f'tail{i+1}'
    B('foreleg','chest',FL['hip'],1); B('forearm','foreleg',FL['knee'],1); B('forefoot','forearm',FL['ankle'],1)
    B('foreclaws','forefoot',V(41,5.6,-56),1); B('hindleg','body',HL['hip'],1); B('shin','hindleg',HL['knee'],1); B('hindfoot','shin',HL['ankle'],1)
    B('hindclaws','hindfoot',V(38,6,50),1); B('horns','head',H+V(0,10,0)); B('crest','head',H+V(0,6,-30)); B('wing','chest',W0,1); B('wing_arm','wing',W0,1); B('wing_mem_a','wing_arm',W0,1); B('wing_fore','wing_arm',WE,1); B('wing_mem_b','wing_fore',WE,1)
    B('wing_hand','wing_fore',WW,1)
    for i in range(4):
        B(f'finger{i+1}','wing_hand',WW,1)
        if i<3: B(f'wing_mem{i+1}',f'finger{i+1}',WW,1)
    for n_,ax in [('wing_mem_a',WE-W0),('wing_mem_b',WW-WE)]+[(f'wing_mem{i+1}',fdir(i)) for i in range(3)]:
        a=-math.atan2(ax[2],ax[0]); m.bones[n_+'_r']['ry']=a; m.bones[n_+'_l']['ry']=-a
    # ---- torso
    ha=[20,25,29,29,28,30,34,38,37,31,24]; hb=[20,26,30,29,29,33,39,43,41,34,26]
    sb=['body']*5+['chest']*5
    # keel: the breast is pulled down to its old lower line, as part of the same skin
    sp_=[p.copy() for p in SPINE]; hk=[b*k for b in hb]
    for i,low_ in {5:35.3,6:41.5,7:47.7,8:44.8,9:35.1}.items():
        t_=nrm(SPINE[i+1]-SPINE[i-1]); y_=np.cross(t_,V(1,0,0)); y_=y_ if y_[1]>0 else -y_; e_=max(0,low_-hk[i]); sp_[i]=sp_[i]-y_*e_/2; hk[i]+=e_/2
    m.tube(sb,sp_,[a*k for a in ha[:-1]]+[ha[-1]*min(k,1)],hk[:-1]+[hb[-1]*min(k,1)],belly='belly',ends=('cap',('dome',.5,2)))      # the front end fits the neck, which has the same width on every dragon
    # ---- neck and tail tubes
    nr=[25,22,19.5,17.5,16,15,14.5,14.5]
    m.tube([f'neck{i+1}' for i in range(7)],NECK,[r*.92 for r in nr],[r*1.06 for r in nr],belly='belly',over=1.32,off=40,ends=('cap','dome'))
    tr=[21*(1-(i/TAILN))**.85*k+2.6 for i in range(TAILN+1)]
    # each tail bone gets two sub-segments for a smoother taper
    tp=[];tb=[];tq=[]
    for i in range(TAILN):
        tp+= [TAIL[i],(TAIL[i]+TAIL[i+1])/2]; tq+=[tr[i],(tr[i]+tr[i+1])/2]; tb+=[f'tail{i+1}']*2
    tp.append(TAIL[-1]); tq.append(tr[-1])
    m.tube(tb,tp,tq,tq,belly='belly',over=1.35,off=10)
    bt=(sp_,[a*k for a in ha[:-1]]+[ha[-1]*min(k,1)],hk[:-1]+[hb[-1]*min(k,1)]); nt=(NECK,[r*.92 for r in nr],[r*1.06 for r in nr]); on_body,on_neck,on_tail=skins(bt),skins(nt),skins((tp,tq,tq))
    # ---- dorsal spikes: whole spine as one continuous profile
    line=[]
    for i in range(7):
        for f in (.2,.7): line.append((f'neck{i+1}',NECK[i]*(1-f)+NECK[i+1]*f,NECK[i+1]-NECK[i],nr[i]*1.03,13+1.2*i if i<5 else 17-3*(i-5)))
    for i in range(10,1,-1):
        for f in (.25,.75):
            j=i-1; line.append((sb[j],SPINE[i]*(1-f)+SPINE[j]*f,SPINE[i]-SPINE[j],((hb[i]*(1-f)+hb[j]*f))*k*.97,17-.4*abs(6-i)))
    for i in range(TAILN-1):
        line.append((f'tail{i+1}',TAIL[i]*.6+TAIL[i+1]*.4,TAIL[i]-TAIL[i+1],tr[i]*.95,17*(1-i/TAILN)**.7+3))
    for q,(bn,p,f,r,h) in enumerate(line[::2] if BABY else line):
        f=nrm(f); upv=nrm(np.cross(V(1,0,0),f)); upv=upv if upv[1]>-.1 or bn.startswith('neck') else -upv
        if bn.startswith('neck'): upv=nrm(V(0,-f[2],f[1]))
        h*=sp*(1 if q%2 else .72)
        h*=1.3; pts=curve(p+upv*(r-3),upv*1.0-f*.55,h+3,2,-34,V(-1,0,0)); pts[0]=pts[0]-(pts[1]-pts[0])*min(.8,4/np.linalg.norm(pts[1]-pts[0]))
        rr=[max(1.1,(3.3+h*.17)*(1-(i/2)**1.1)) for i in range(3)]
        m.tube(bn,pts if not BABY else [pts[0],(pts[0]+pts[2])/2+0*pts[1],pts[2]] if 0 else pts,[x*.36 for x in rr],[x*1.25 for x in rr],sides=3,mat='horn',mirror=False,ends=(None,'cap'),rigid=True)
        if BABY: continue
        # overlapping flank scutes either side of the ridge
        for a,sc in ((34,1.0),(66,.85)):
            if (r<9 and a>40) or (q%2 and r<14): continue
            nv=nrm(upv*math.cos(D(a))+V(1,0,0)*math.sin(D(a)))
            tv=nrm(-f+nv*(.62 if bn.startswith('neck') else .45 if q<16 else .32 if q<18 else .2)); sv=nrm(np.cross(tv,nv)); nv2=np.cross(sv,tv); scute(m,bn,p,f,nv,sv,nv2,tv,r,r*.5*sc,on_neck if bn.startswith('neck') else on_tail if bn.startswith('tail') else on_body)
    # ---- forelegs
    h,kn,an=FL['hip'],FL['knee'],FL['ankle']
    m.tube('foreleg',[h+V(-6,24,-2),h+V(-2,12,-3),h+V(1,0,0),h*.55+kn*.45,kn+V(0,1,0)],[13,21*k,22*k,16*k,11],[18,27*k,28*k,20*k,13],mirror=True,up=V(0,0,-1),ends=(('dome',.62,2),'dome'))
    m.tube('forearm',[kn+V(0,7,3),kn*.75+an*.25,kn*.4+an*.6,an+V(0,-3,0)],[10.5,13,10,8.5],[11,14,10.5,9],mirror=True,up=V(0,0,-1),ends=('dome','dome'))
    if not BABY: horn(m,'forearm',kn+V(0,2,9),V(.1,.35,1),20*sp,5,5,-40)
    m.tube('forefoot',[an+V(0,4,4),an+V(0,-6,-3),V(41,5.5,-56)],[9,12,12],[8,8,6],mirror=True,ends=('dome','dome'))
    for j,x in enumerate((-10,-3.4,3.4,10)):
        yaw=x*.022; b=V(41+x*.95,5.6,-56+abs(x)*.35); d=V(math.sin(yaw*1.6),.12,-1)
        t=curve(b,d,17,3,-26,V(1,0,0)); m.tube('foreclaws',t,[4.4,4.8,4.2,3.6],[4.8,5.2,4.2,3.6],mirror=True,ends=('cap',('dome',.5)))
        horn(m,'foreclaws',t[-1]+V(0,1,1.5),V(d[0],.25,-1),13,3.1,4,-58,mat='claw')
    horn(m,'forefoot',V(31,8,-40),V(-.35,.1,.9),10,2.8,3,50,mat='claw')
    # ---- hind legs
    h,kn,an=HL['hip'],HL['knee'],HL['ankle']
    hw,hl=((12,21*k,23*k,20.5*k,12.5),(19,29*k,33*k,30*k,15.5)) if BABY else ((12,21*k,23*k,18*k,12),(20,32*k,35*k,25*k,14))      # a baby's short thigh stays full down to the knee
    m.tube('hindleg',[h+V(-7,20,8),h+V(-2,10,6),h+V(2,-2,0),h*.5+kn*.5,kn+V(0,2,0)],hw,hl,mirror=True,up=V(0,0,-1),ends=(('dome',.62,2),'dome'))
    m.tube('shin',[kn+V(0,5,-4),kn*.72+an*.28,kn*.35+an*.65,an+V(0,-1,2)],[11,13.5,9.5,7.5],[13,15,10,8],mirror=True,up=V(0,1,0),ends=('dome','dome'))
    m.tube('hindfoot',[an+V(0,3,3),an+V(0,-10,-5),V(38,6,50)],[7.5,9,12],[8,8.5,6.5],mirror=True,ends=('dome','dome'))
    if not BABY: horn(m,'shin',kn+V(0,4,-13),V(.1,.9,-.6),15*sp,4.5,4,60)
    if not BABY: horn(m,'hindfoot',an+V(0,2,6),V(0,.5,1),13,3.6,4,-30)
    for j,x in enumerate((-9,0,9)):
        b=V(38+x,6,50+abs(x)*.3); d=V(x*.022,.1,-1)
        t=curve(b,d,20,3,-24,V(1,0,0)); m.tube('hindclaws',t,[5.2,5.6,4.8,4],[5.4,5.8,4.6,3.9],mirror=True,ends=('cap',('dome',.5)))
        horn(m,'hindclaws',t[-1]+V(0,1,1.5),V(d[0],.25,-1),15,3.5,4,-58,mat='claw')
    # ---- wings
    m.tube('wing_arm',[W0+V(-10,-14,2),W0,W0*.6+WE*.4,WE],[11,11,8.5,6.5],[12,12,9.5,7],mirror=True,ends=('dome','dome'))
    m.tube('wing_fore',[WE+V(-3,0,2),WE*.75+WW*.25,WE*.35+WW*.65,WW],[7,7.6,5.8,5],[7,7.6,5.8,5],mirror=True,ends=('dome','dome'))
    m.tube('wing_hand',[WW+V(-5,0,4),WW+V(5,0,-2)],[6.4,6],[6.4,6],mirror=True,ends=('dome','dome'))
    horn(m,'wing_hand',WW+V(1,2,-4),V(.35,.35,-1),26*sp,4.2,6,50,V(0,-1,0),mat='claw')
    horn(m,'wing_arm',WE+V(-1,2,4),V(-.1,.5,1),16*sp,4,4,-20)
    for i in range(4):
        d=fdir(i); L=FLEN[i]; n=5; pts=[WW+d*L*t/n for t in range(n+1)]
        m.tube(f'finger{i+1}',pts,[4.2*(1-t/n)**.7+1.0 for t in range(n+1)],sides=4,mat='wingbone',mirror=True)
    def edge(a,b,c,depth,n=14):   # scalloped trailing edge pulled toward wrist c
        o=[]
        for t in range(n+1):
            t/=n; q=a*(1-t)+b*t; s=(4*t*(1-t))**.75; o.append(q+(c-q)*depth*s)
        return o
    def panel(bone,poly,ax,org,y,rim=None):
        """flat membrane slab in a frame whose +x runs along ax; the outline is cut out by texture alpha"""
        x=nrm(ax); z=np.cross(x,V(0,1,0)); R=np.stack([x,V(0,1,0),z],1)
        q=np.array([R.T@(p-org) for p in poly]); lo,hi=q.min(0),q.max(0)
        c=org+R@V((lo[0]+hi[0])/2,y,(lo[2]+hi[2])/2)
        m.cube(bone,c,(hi[0]-lo[0],.4,hi[2]-lo[2]),R,('up','down'),'mem',mirror=True,poly=[(p[0],p[2]) for p in poly],rim=None if rim is None else [((a[0],a[2]),(b[0],b[2])) for l in rim for a,b in zip(l,l[1:])])
    for i in range(3):
        panel(f'wing_mem{i+1}',[WW]+edge(FTIP[i],FTIP[i+1],WW,.2),fdir(i),WW,-.6-.15*i)
    hipA=W0+V(4,0,112)
    mid=WE+V(-4,0,118)
    e=edge(FTIP[3],mid,WE,.16); e2=edge(mid,hipA,W0+V(0,0,20),.13)
    fold=[]; keep=[WE+(mid-WE)*.88]; dirn=lambda q:math.degrees(math.atan2(q[2]-WE[2],q[0]-WE[0]))-math.degrees(math.atan2(mid[2]-WE[2],mid[0]-WE[0]))
    for q in e2[1:]:                    # the outer sheet reaches on over the inner one, a little inside its edge, and slides on it when the wing folds
        d=dirn(q); keep.append(WE+(q-WE)*min(1,.88+.12*d/14))
        if d<36: fold.append(WE+(q-WE)*(1-.09*max(0,d-6)/30))
    near=[q for q in fold if dirn(q)<9]
    panel('wing_mem_b',[WW]+e+fold+[WE],WW-WE,WE,-1.1,rim=[[WE,WW],e+near])
    panel('wing_mem_a',[WE]+keep+[W0],WE-W0,W0,-1.3,rim=[keep+[W0,WE]])
    # ---- head
    def h_(x,y,z): return H+V(x,y,z)
    hd='head'; hk=dict(den=2)
    m.tube(hd,[h_(0,-1,10),h_(0,2,2),h_(0,3,-10),h_(0,2,-22)],[12,15.5,15,12],[13,14,12.5,10],ends=('dome','cap'),**hk)
    m.tube(hd,[h_(0,1,-19),h_(0,-.2,-30),h_(0,-1.4,-41),h_(0,-2.2,-51),h_(0,-3,-60)],[12,10.4,9,8,5.4],[8.4,7,6.2,5.8,3.8],ends=('cap',('dome',.4)),**hk)
    m.tube(hd,[h_(9,-4,2),h_(12,-4,-8),h_(9.5,-4.5,-22)],[5,6.5,3.5],[8,8,4.5],mirror=True,ends=('dome','dome'),**hk)          # cheek muscle
    m.tube('crest',[h_(0,7,-16),h_(0,6,-32),h_(0,4,-50)],[3.4,2.8,1.8],[3,2.4,1.8],mat='plate',**hk)                # nose ridge
    m.tube(hd,[h_(11.5,9.5,2),h_(12.6,9.6,-10),h_(9.4,6.8,-23)],[3.2,3.8,1.6],[3.4,3.6,1.6],mat='plate',mirror=True,ends=(('dome',.4),'cap'),**hk) # brow
    m.cube(hd,h_(12.4,3.6,-15.8),(3.6,4.4,8.5),Ry(D(-14))@Rx(D(-16)),FACES,'eye',mirror=True,den=2)
    m.cube(hd,h_(3.75,-.35,-57.4),(2,1.9,3.8),Ry(D(16))@Rx(D(-9)),FACES,'mouth',mirror=True,den=2)
    for i in range(0 if BABY else 5): horn(m,'crest',h_(4.6-.3*i if i>3 else 3.6,3.8+.7*i,-54+8*i),V(.25,1,.7),4.5+.7*i,1.5,3,-30,den=2)
    # teeth: jaw line follows the snout taper
    def lip(t): return 10.6-5.6*t, -20-37*t
    wide=lambda z,less:10.6-5.6*(-z-20)/37-less
    m.tube(hd,[h_(0,-7.0,z) for z in (-10,-24,-40,-55)],[wide(z,1.5) for z in (-10,-24,-40,-55)],[.5]*4,sides=3,mat='mouth',**hk)
    m.cube(hd,h_(0,-9.3,-6.4),(16,8.6,8),np.eye(3),FACES,'mouth',den=2)
    for i in range(0,9,2 if BABY else 1):
        x,z=lip(i/8.); L=(8.5 if i==7 else 6.6 if i==5 else 3.4+.9*(i%2)); horn(m,hd,h_(x-.8,-6.2,z),V(.06,-1,-.05),L,1.5 if L<6 else 2.0,2 if L<6 else 3,18,mat='tooth',den=2,sides=2)
    j='jaw'
    m.tube(j,[h_(0,-10,0),h_(0,-11.6,-14),h_(0,-11.4,-30),h_(0,-11,-44),h_(0,-10.4,-55)],[12.5,10.6,8.4,6.6,4.2],[4.6,4.6,3.7,3.2,2.4],belly='belly',ends=('dome',('dome',.5)),**hk)
    m.tube(j,[h_(0,-6.75,-9),h_(0,-7.2,-17),h_(0,-7.75,-31),h_(0,-7.9,-44),h_(0,-8.1,-51)],[wide(z,3.4) for z in (-9,-17,-31,-44,-51)],[.5]*5,sides=3,mat='mouth',**hk)
    m.tube(j,[h_(0,-7.4,-12),h_(0,-6.9,-28),h_(0,-7.4,-42)],[4,3.6,1.6],[1.2,1.1,.8],mat='tongue',ends=('cap',('dome',.6)),**hk)
    for i in range(0,8,2 if BABY else 1):
        x,z=lip(i/7.6); L=(7.2 if i==6 else 3+.8*(i%2)); horn(m,j,h_(x-2.2,-8.6,z+1.5),V(.1,1,-.05),L,1.4 if L<6 else 1.8,2,-15,mat='tooth',den=2,sides=2)
    for i in range(3): horn(m,j,h_(10-1.6*i,-12.5,-4-11*i),V(.55,-.6,.75),(13-2.6*i)*sp**.5,2.6-.4*i,4,-35,den=2)
    # cheek frill
    for i in range(4): horn(m,hd,h_(12.5,6-5*i,6-1.0*i),V(.85,.35-.32*i,1),(24-3.4*i)*sp**.5,3.4-.35*i,5,-22,V(1,.2,0),den=1)
    hs=P['horns']
    if hs=='sweep':
        horn(m,'horns',h_(8,11,4),V(.42,.62,1),66,6.6,11,-62,V(1,.25,0)); horn(m,'horns',h_(4,13.5,-4),V(.2,.8,.9),30,3.8,7,-40); horn(m,'horns',h_(12,7,2),V(.8,.25,1),38,4.2,7,-46,V(.6,.8,0))
    elif hs=='crown':
        for i,(x,l,r) in enumerate(((3,52,4.6),(8,62,5),(12,46,4.4),(14,32,3.6))): horn(m,'horns',h_(x,13-2.4*i,4-1.5*i),V(.12+.26*i,1.0-.18*i,.62+.1*i),l,r,8,-22,V(1,.1,0))
    elif hs=='ram':
        horn(m,'horns',h_(9,10,2),V(.75,.75,.8),92,8.4,15,265,V(1,.42,-.12)); horn(m,'horns',h_(5,13,-6),V(.15,.9,.8),24,3.8,6,-35)
    elif hs=='antler':
        p=horn(m,'horns',h_(7,12,2),V(.55,.9,.85),70,5.2,11,-34,V(1,.4,0))
        for q,l in ((3,26),(5,28),(7,22),(9,14)): horn(m,'horns',p[min(q*(len(p)-1)//11,len(p)-1)] if BABY else p[q],V(.45,1,-.35),l,2.8,5,28)
    elif hs=='chaos':
        horn(m,'horns',h_(8,11,3),V(.55,.7,.8),84,7.4,13,-96,V(1,-.35,.2)); horn(m,'horns',h_(12,6,0),V(1,.1,.5),52,5.2,9,-120,V(.1,1,0)); horn(m,'horns',h_(3,14,-6),V(.1,1,.35),36,4.4,7,-46)
    # ---- tail tips
    tb=f'tail{TAILN}'; T=TAIL[-1]; td=nrm(TAIL[-1]-TAIL[-2]); tt=P['tail']
    if tt=='blade':
        horn(m,tb,T-td*4,td,52,7,9,0,mirror=False,flat=.45,pw=.6,up=V(1,0,0)); horn(m,tb,T,td+V(.9,0,0),26,4,5,-30,V(0,1,0))
    elif tt=='shards':
        horn(m,tb,T-td*4,td,48,5,7,0,mirror=False)
        for i in range(4): horn(m,f'tail{TAILN-i//2}',T-td*(9*i),td+V(.8,.35-.2*(i%2),0),32-4*i,3.6,5,0)
    elif tt=='club':
        m.tube(tb,[T-td*8,T,T+td*12,T+td*24,T+td*32],[4,10,13,10,4],mat='horn')
        for a in range(0,180,45):
            v=V(math.cos(D(a+22)),math.sin(D(a+22)),0); horn(m,tb,T+td*12+v*9,v+td*.4,18,4,4,0,mirror=False); horn(m,tb,T+td*12-v*9,-v+td*.4,18,4,4,0,mirror=False)
    elif tt=='leaf':
        for a in (0,24,48): horn(m,tb,T-td*2,td+V(math.tan(D(a)),0,0),50-9*(a/24),6,8,0,mirror=a>0,flat=.3,pw=.55,up=V(0,1,0))
    elif tt=='scythe':
        horn(m,tb,T-td*4,td+V(0,.5,0),76,7.5,13,150,V(1,0,0),mirror=False,flat=1.6,up=V(0,0,1)); horn(m,tb,T,td+V(.9,.1,0),34,4.2,6,-50,V(0,1,0))
    return m,P

# ------------------------------------------------------------------ texture
def hash3(x,y,z,s=0):
    n=(x.astype(np.int64)*374761393+y.astype(np.int64)*668265263+z.astype(np.int64)*2147483647+s*1274126177)&0xffffffff
    n=((n^(n>>13))*1274126177)&0xffffffff; return ((n^(n>>16))&0xffff)/65535.
def noise(p,f,s=0):
    q=p*f; i=np.floor(q); t=q-i; t=t*t*(3-2*t); i=i.astype(np.int64); r=0
    for a in (0,1):
        for b in (0,1):
            for c in (0,1):
                r=r+hash3(i[...,0]+a,i[...,1]+b,i[...,2]+c,s)*(t[...,0] if a else 1-t[...,0])*(t[...,1] if b else 1-t[...,1])*(t[...,2] if c else 1-t[...,2])
    return r
def ramp(cols,t):
    c=np.array(cols,float); t=np.clip(t,0,1)*(len(c)-1); i=np.minimum(t.astype(int),len(c)-2); f=(t-i)[...,None]; return c[i]*(1-f)+c[i+1]*f
def scales(u,v,k):
    """overlapping rounded scales, tips toward +u. returns shade 0..1"""
    best=np.zeros_like(u);
    r=np.floor(u/(k*.62))
    for d in (1,0,-1):                      # rows nearer the head sit on top
        rr=r+d; cu=(rr+.5)*k*.62; cv=(np.floor(v/k-(rr%2)*.5)+.5+(rr%2)*.5)*k
        du=(u-cu)/(k*.78); dv=(v-cv)/(k*.54); e=du*du+dv*dv; ins=e<1
        sh=np.where(ins,1-.75*e**1.5+.12*(-du),0); best=np.where(ins,sh,best)
    return np.clip(best,0,1)
def inpoly(px,pz,poly):
    ins=np.zeros(px.shape,bool); n=len(poly)
    for i in range(n):
        x1,y1=poly[i];x2,y2=poly[(i+1)%n]
        c=((y1>pz)!=(y2>pz))&(px<(x2-x1)*(pz-y1)/((y2-y1) if y2!=y1 else 1e-9)+x1); ins^=c
    return ins
def depth(y,z,poly):
    """distance in from the outline of a convex piece"""
    q=np.array(poly,float); c=q.mean(0); o=np.full(y.shape,1e9)
    for i in range(len(q)):
        e=q[(i+1)%len(q)]-q[i]; l=np.hypot(*e)
        if l<1e-6: continue
        n=np.array([e[1],-e[0]])/l; n=n if np.dot(c-q[i],n)>0 else -n; o=np.minimum(o,(y-q[i][0])*n[0]+(z-q[i][1])*n[1])
    return o
def inside(y,z,poly,m):
    """within m of a convex outline"""
    q=np.array(poly,float); c=q.mean(0); o=np.ones(y.shape,bool)
    for i in range(len(q)):
        e=q[(i+1)%len(q)]-q[i]; l=np.hypot(*e)
        if l<1e-6: continue
        n=np.array([e[1],-e[0]])/l; n=n if np.dot(c-q[i],n)<0 else -n; o&=(y-q[i][0])*n[0]+(z-q[i][1])*n[1]<=m
    return o
# face frame: (origin corner, u axis, v axis) in half-size units, Blockbench orientation
FR={'north':((1,1,-1),(-1,0,0),(0,-1,0)),'south':((-1,1,1),(1,0,0),(0,-1,0)),'east':((1,1,1),(0,0,-1),(0,-1,0)),
    'west':((-1,1,-1),(0,0,1),(0,-1,0)),'up':((-1,1,-1),(1,0,0),(0,0,1)),'down':((-1,-1,1),(1,0,0),(0,0,-1))}
NV={'north':(0,0,-1),'south':(0,0,1),'east':(1,0,0),'west':(-1,0,0),'up':(0,1,0),'down':(0,-1,0)}
def fdim(c,f):
    o,u,v=FR[f]; return abs(np.dot(u,c.s)),abs(np.dot(v,c.s))

cutz=lambda c:4 if BABY or c.mat in('horn','claw') else 3 if c.kw.get('den',1)==1 and c.s.max()<16 else 2      # texels per unit along a cut edge
def paint(c,f,w,h,P):
    if c.kw.get('cut') is not None and not c.kw.get('_fine'):
        c.kw['_fine']=1; z=cutz(c); b,g=paint(c,f,w//z,h//z,P); b=b.repeat(z,0).repeat(z,1); g=g.repeat(z,0).repeat(z,1)
        o,u,v=[np.array(a,float) for a in FR[f]]; fw,fh=fdim(c,f); U,Vv=np.meshgrid((np.arange(w)+.5)/w*fw,(np.arange(h)+.5)/h*fh); loc=(o*c.s/2)+U[...,None]*u+Vv[...,None]*v
        b[...,3]=np.where(inside(loc[...,1],loc[...,2],c.kw['cut'],.5*math.hypot(fw/w,fh/h)+.01),255,0); g[...,3]=np.where(b[...,3]>0,g[...,3],0); return b,g
    o,u,v=[np.array(a,float) for a in FR[f]]; fw,fh=fdim(c,f)
    U,Vv=np.meshgrid((np.arange(w)+.5)/w*fw,(np.arange(h)+.5)/h*fh)
    loc=(o*c.s/2)+U[...,None]*u+Vv[...,None]*v; p=c.c+loc@c.R.T; n=c.R@V(*NV[f])
    mat=(c.kw.get('facemat') or {}).get(f,c.mat)
    N=noise(p,.045,1)*.6+noise(p,.13,2)*.4; fine=hash3(np.round(p[...,0]*3),np.round(p[...,1]*3),np.round(p[...,2]*3),9)
    zl=loc[...,2]+c.kw.get('run',0); ya=loc[...,1]+100; pf=c.kw.get('pf')
    if pf is not None: zl=(p-pf[0])@pf[2]+pf[3]; ya=(p-pf[0])@pf[1]+100
    a=np.full((h,w),255.); g=np.zeros((h,w))
    if mat in('scale','plate','wingbone'):
        den=c.kw.get('den',1); k=(c.kw.get('big') or (6.5 if c.s.max()>13 else 5)) if den==1 else 3.6
        if mat=='scale' and f in SIDE:
            s=scales(-zl if c.bone.startswith(('neck','head','jaw')) else zl,ya,k)
        else: s=scales(loc[...,2]+50,loc[...,0]+50,5.5)*.35+.5
        if mat=='wingbone': s=.45+.25*np.sin(zl*.5)*.5
        if mat=='plate':
            ed=np.minimum(np.minimum(U,fw-U),np.minimum(Vv,fh-Vv)) if c.kw.get('rimof') is None else depth((p-c.kw['rimat'][0])@c.kw['rimat'][1],(p-c.kw['rimat'][0])@c.kw['rimat'][2],c.kw['rimof']); s=np.where(ed<1.05,.95,.55+.2*N)
        t=.08+.52*s+.34*(N-.5)+.13*(-n[1])*.6+(.10 if mat=='plate' else 0)+(fine-.5)*.07
        col=ramp(P['scale'],t)
    elif mat=='belly':
        q=(zl%8.5)/8.5; s=np.where(q<.14,.05,.45+.5*q); t=s*.75+(N-.5)*.45+(fine-.5)*.08; col=ramp(P['belly'],t)
    elif mat in('horn','claw','tooth'):
        T=c.kw.get('t0',0)+(c.kw.get('t1',1)-c.kw.get('t0',0))*(loc[...,2]/c.s[2]+.5) if pf is None else np.clip(pf[4]+pf[5]*((p-pf[0])@pf[2]),0,1)
        cols={'horn':P['horn'],'claw':[(20,18,20),(96,88,84)],'tooth':[(168,150,118),(246,240,222)]}[mat]
        ring=.10*np.sign(np.sin(zl*1.5)) if mat=='horn' else 0
        t=(T**1.3)*.85+.08+ring*(1-T)+(fine-.5)*.14; col=ramp(cols,t)
    elif mat=='mem':
        px,pz=p[...,0]*np.sign(p[...,0].mean()),p[...,2]; ins=inpoly(px,pz,c.kw['poly']); a=np.where(ins,255.,0)
        q=np.hypot(px-WW[0],pz-WW[2]); t=.15+.55*np.clip(q/185,0,1)+.35*(N-.5)
        col=ramp(P['mem'],t); ang=np.degrees(np.arctan2(pz-WW[2],px-WW[0]))
        inner=c.bone.startswith(('wing_mem_a','wing_mem_b'))
        vv=(np.abs(((ang+4*np.sin(q*.05))%8.6)-4.3)*q*.0175<.75)&(q>26) if not inner else (np.abs(((px*.9-pz*.12+5*np.sin(pz*.05))%19)-9.5)<.7)
        cr=np.abs(noise(p,.075,5)-.5)<.012
        col=np.where((vv|cr)[...,None],col*.55+np.array(P['vein'])*.42,col)
        e=ins.copy()
        if c.kw.get('rim') is not None:
            for (ax_,az_),(bx_,bz_) in c.kw['rim']:
                l=max(1e-6,(bx_-ax_)**2+(bz_-az_)**2); f_=np.clip(((px-ax_)*(bx_-ax_)+(pz-az_)*(bz_-az_))/l,0,1); e&=np.hypot(px-ax_-f_*(bx_-ax_),pz-az_-f_*(bz_-az_))>2.2
        else:
            for dx,dz in((2.2,0),(-2.2,0),(0,2.2),(0,-2.2)): e&=inpoly(px+dx,pz+dz,c.kw['poly'])
        col=np.where((ins&~e)[...,None],col*.55,col); col=col*(.94+.12*fine[...,None])
    elif mat=='eye':
        G=np.array(P['glow'],float); du=np.abs(U/fw-.5)
        sl=(du<.11)&(f in SIDE); col=np.where(sl[...,None],np.array([14,8,12.]),G*(.62+.38*(1-np.abs(Vv/fh-.4)*1.6))[...,None]); g=np.where(sl,0,1.)
    elif mat=='tongue': col=ramp([(96,26,40),(170,62,74)],.4+N*.5)
    else: col=ramp([(22,8,12),(74,22,28)],.1+.4*N)
    if c.kw.get('lid') and mat in('scale','belly'): col=col*.9
    G=np.array(P['glow'],float); col=np.where((g>0)[...,None]&(mat!='eye'),col*(1-g[...,None])+G*g[...,None],col)
    base=np.dstack([np.clip(col,0,255),a]).astype(np.uint8)
    glow=np.dstack([np.clip(col,0,255),np.where(g>.12,255,0)]).astype(np.uint8)
    if mat=='eye': glow[...,3]=np.where(g>0,255,0)
    return base,glow

def pack(rects,W):
    rects=sorted(rects,key=lambda r:(-r[1],-r[0])); sh=[]; y=0; pos={}
    for w,h,key in rects:
        for s in sh:
            if h<=s[1] and s[2]+w<=W: pos[key]=(s[2],s[0]); s[2]+=w; break
        else: sh.append([y,h,w]); pos[key]=(0,y); y+=h
    return pos,y

def texture(m,P):
    rects=[];cubes=[c for c in m.cubes if c.mirror_of is None]; idx={id(c):i for i,c in enumerate(cubes)}
    for i,c in enumerate(cubes):
        den=c.kw.get('den',1)*DEN
        for f in c.faces:
            fw,fh=fdim(c,f)
            if c.kw.get('fill') and f in('up','down'): continue
            z=cutz(c) if c.kw.get('cut') is not None else 1; rects.append((z*max(1,round(fw*den)),z*max(1,round(fh*den)),(i,f)))
    PAD=3; rects=[(w+PAD*(c0:=cubes[k_[0]].mat=='mem'),h+PAD*c0,k_) for w,h,k_ in rects]; rects.append((24,24,('sw',0)))
    W=1024; pos,H=pack(rects,W); TH=1024 if H<=1024 else 2048; assert H<=2048,H
    img=np.zeros((TH,W,4),np.uint8); gl=img.copy()
    sx,sy=pos[('sw',0)]; yy,xx=np.mgrid[0:24,0:24].astype(float); sw=ramp(P['scale'],.06+.30*scales(yy,xx,6.)); img[sy:sy+24,sx:sx+24,:3]=sw; img[sy:sy+24,sx:sx+24,3]=255
    for c in cubes:
        if c.kw.get('fill'):
            for f in ('up','down'): c.uv[f]=(sx,sy,24,24)
    for w,h,(i,f) in rects:
        if i=='sw': continue
        if cubes[i].mat=='mem': w-=PAD;h-=PAD
        x,y=pos[(i,f)]; b,g=paint(cubes[i],f,w,h,P); img[y:y+h,x:x+w]=b; gl[y:y+h,x:x+w]=g; cubes[i].uv[f]=(x,y,w,h)
    for c in m.cubes:
        if c.mirror_of is not None:
            sw={'east':'west','west':'east'}
            for f in c.faces: x,y,w,h=c.mirror_of.uv[sw.get(f,f)]; c.uv[f]=(x+w,y,-w,h)
    return img,gl,(W,TH),H

r4=lambda v:[round(float(x),3)+0. for x in v]
def export(m,ident,size,path):
    bones=[]
    for n in m.order:
        b=m.bones[n]; pv=b['pivot']; o={'name':n}
        if b['parent']: o['parent']=b['parent']
        o['pivot']=r4((-pv[0],pv[1],pv[2])); cs=[]; RB=Ry(b['ry'])
        if b['ry']: o['rotation']=r4((0,-math.degrees(b['ry']),0))
        for c in m.cubes:
            if c.bone!=n: continue
            cc=pv+RB.T@(c.c-pv); e=euler(RB.T@c.R); org=cc-c.s/2; uv={}
            for f in c.faces:
                x,y,w,h=c.uv[f]
                if f in('up','down'): x,y,w,h=x+w,y+h,-w,-h
                a_,b_=(.03 if w>0 else -.03),(.03 if h>0 else -.03); uv[f]={'uv':r4((x+a_,y+b_)),'uv_size':r4((w-2*a_,h-2*b_))}      # a hair inside its own patch, so an edge never picks up a pixel of the patch next to it
            q={'origin':r4((-(org[0]+c.s[0]),org[1],org[2])),'size':r4(c.s)}
            if max(map(abs,e))>1e-5: q['pivot']=r4((-cc[0],cc[1],cc[2])); q['rotation']=r4((-math.degrees(e[0]),-math.degrees(e[1]),math.degrees(e[2])))
            q['uv']=uv; cs.append(q)
        if cs:o['cubes']=cs
        bones.append(o)
    g={'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':ident,'texture_width':size[0],'texture_height':size[1],'visible_bounds_width':34,'visible_bounds_height':22,'visible_bounds_offset':[0,7,0]},'bones':bones}]}
    os.makedirs(os.path.dirname(path),exist_ok=True); json.dump(g,open(path,'w'),separators=(',',':'))

if __name__=='__main__':
    A=OUT+'/assets/tensura_hearthwright'
    for v in (sys.argv[1:] or VAR):
        m,P=build(v); img,gl,size,used=texture(m,P)
        export(m,f'geometry.true_dragon.{v}',size,f'{A}/geo/entity/true_dragon_{v}.geo.json')
        os.makedirs(A+'/textures/entity/true_dragon',exist_ok=True)
        Image.fromarray(img).save(f'{A}/textures/entity/true_dragon/{v}.png'); gl[gl[...,3]==0]=0; Image.fromarray(gl).save(f'{A}/textures/entity/true_dragon/{v}_glowmask.png')
        print(v,'bones',len(m.bones),'cubes',len(m.cubes),'faces',sum(len(c.faces) for c in m.cubes),'tex',size,'rows used',used)
