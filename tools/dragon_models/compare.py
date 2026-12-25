"""compare.py out.png name shots.json : old (left/top) and new pictures with the same camera. shot: {a,t,az,el,c,w(world units across),on}"""
import sys,json,os,numpy as np,cv2; HERE=os.path.dirname(os.path.abspath(__file__)); from rig import *; from PIL import Image,ImageDraw
G=HERE+'/../../src/main/resources/assets/tensura_hearthwright'; O=os.environ.get('OLD',G); NEW=os.environ.get('NEW',HERE+'/out/assets/tensura_hearthwright')
def anim(name):
    f='chaos' if name=='chaos' else 'elemental_water' if name=='elemental_water' else name if name.startswith('hatch') else 'true_dragon'; return {k.split('.')[-1]:v for k,v in json.load(open(f'{G}/animations/{f}.animation.json'))['animations'].items()}
def shoot(r,A,s,W=900,H=760,ss=2):
    an=A[s['a']] if s.get('a') else None; P,N=r.pose(an,s.get('t',0)); V=view(s['az'],s['el']); c=np.array(s.get('c',[0,110,25]),float)
    if s.get('on'): M,O_=r.mats(an,s.get('t',0)); i=r.ix[s['on']]; c=M[i]@r.piv[i]+O_[i]+np.array(s.get('o',[0,0,0]))
    w=s.get('w',400); ppu=W*ss/w; q0=V@c; box=(np.array([q0[0]-w/2,q0[1]-w/2*H/W]),np.array([q0[0]+w/2,q0[1]+w/2*H/W])); q,_,_=flat(P,r.T,V,ppu,box,(W*ss,H*ss)); im=picture(q,W*ss,H*ss,r.tex,N,V); return cv2.resize(im,(W,H),interpolation=cv2.INTER_AREA)
if __name__=='__main__':
    out,name,sh=sys.argv[1],sys.argv[2],json.load(open(sys.argv[3])); A=anim(name); a=Rig(f'{O}/geo/{name}.geo.json',f'{O}/textures/{name}.png'); b=Rig(f'{NEW}/geo/{name}.geo.json',f'{NEW}/textures/{name}.png'); W,H=int(os.environ.get('W',820)),int(os.environ.get('H',640)); only=os.environ.get('ONLY')
    rows=[]
    for s in sh:
        p=[shoot(r,A,s,W,H) for r in ((b,) if only else (a,b))]; rows.append(np.concatenate(p,1))
    if only: c=int(only); rows+= [np.zeros_like(rows[0])]*((-len(rows))%c); im=np.concatenate([np.concatenate(rows[i:i+c],1) for i in range(0,len(rows),c)])
    else:
        c=int(os.environ.get('COLS',1)); rows+= [np.zeros_like(rows[0])]*((-len(rows))%c); im=np.concatenate([np.concatenate(rows[i:i+c],1) for i in range(0,len(rows),c)])
    Image.fromarray(im).save(out); print(out,im.shape)
