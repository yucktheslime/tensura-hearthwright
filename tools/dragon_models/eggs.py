"""Dragon eggs as plain vanilla block models (no GeckoLib): 16-sided profile from 0/22.5/45/-22.5 deg Y rotations."""
import json,os,math,numpy as np
from PIL import Image
from gen0 import VAR,ramp,noise,OUT,hash3
A=OUT+'/assets/tensura_hearthwright'
H=18; R=6.7; N=15
YS=[H*(1-math.cos(math.pi*(i/N)**.92))/2*.6+H*(i/N)*.4 for i in range(N+1)]
def prof(t): return R*math.sin(math.pi*min(1,max(0,t))**.86)**.62      # fat low, tapered top
def model(v):
    el=[]; TX,TY=64,64
    for i in range(N):
        y0,y1=YS[i],YS[i+1]; r=max(prof((y0*.6+y1*.4)/H),1.1)
        if i%2: r+=.2                                               # overlapping scale courses
        side=2*r*math.tan(math.pi/16)*1.02
        for a in (0,22.5,45,-22.5):
            for ax in (0,1):
                hx,hz=(r,side/2) if ax==0 else (side/2,r); k={0:0,22.5:1,45:2,-22.5:3}[a]+4*ax
                fs={}
                v0,v1=16*(1-y1/H)*.75,16*(1-y0/H)*.75
                for f in (('east','west') if ax==0 else ('north','south')):
                    u=(k+(8 if f in('west','south') else 0))%16; fs[f]={'uv':[u,round(v0,3),u+1,round(v1,3)],'texture':'#egg'}
                for f in('up','down'): fs[f]={'uv':[0,13,round(min(16,hx),2),round(min(16,13+min(3,hz)),2)],'texture':'#egg'}
                e={'from':[round(8-hx,3),round(y0,3),round(8-hz,3)],'to':[round(8+hx,3),round(y1,3),round(8+hz,3)],'faces':fs}
                if a: e['rotation']={'angle':a,'axis':'y','origin':[8,0,8]}
                el.append(e)
    return {'parent':'minecraft:block/block','render_type':'minecraft:cutout','ambientocclusion':False,'textures':{'egg':f'tensura_hearthwright:block/dragon_egg/{v}','particle':f'tensura_hearthwright:block/dragon_egg/{v}'},'elements':el,
     'display':{'gui':{'rotation':[20,35,0],'translation':[0,-1,0],'scale':[.72]*3},'ground':{'translation':[0,2,0],'scale':[.5]*3},'fixed':{'translation':[0,-1,0],'scale':[.7]*3},
      'thirdperson_righthand':{'rotation':[70,0,0],'translation':[0,1.5,2],'scale':[.5]*3},'thirdperson_lefthand':{'rotation':[70,0,0],'translation':[0,1.5,2],'scale':[.5]*3},
      'firstperson_righthand':{'rotation':[0,35,0],'translation':[0,1,0],'scale':[.55]*3},'firstperson_lefthand':{'rotation':[0,35,0],'translation':[0,1,0],'scale':[.55]*3}}}
def tex(v):
    P=VAR[v]; W=256; img=np.zeros((W,W,3)); y,x=np.mgrid[0:W,0:W].astype(float); th=x/W*2*math.pi
    p=np.stack([np.cos(th)*40,y*.6,np.sin(th)*40],-1); n=noise(p,.06,3)*.6+noise(p,.19,4)*.4
    # overlapping scales, points up; rows widen with the egg
    k=16.; row=12.; s=np.zeros((W,W))
    for d in(1,0,-1):
        rr=np.floor(y/row)+d; cy=(rr+.55)*row; off=(rr%2)*k/2; cx=(np.floor((x-off)/k)+.5)*k+off; dx=np.abs(x-cx)/(k*.53); dy=(y-cy)/(row*.98)
        e=dx**1.7+np.maximum(-dy,0)**1.3+np.maximum(dy,0)**2; ins=e<1; sh=1-.62*e**1.4+.22*(-dy)-np.where(dx<.07,.10,0); s=np.where(ins,sh,s)
    t=.10+.62*s+.38*(n-.5)+.10*(1-y/192); c=ramp(P['scale'],t); b=ramp(P['belly'],.3+.7*s)
    w=np.clip((y-128)/60,0,1)[...,None]*.45; c=c*(1-w)+b*w
    tip=(s>.98)[...,None]; 
    c*=(.95+.1*hash3(x,y,x*0,3))[...,None]; c[208:]=ramp(P['scale'],.15+.3*n)[208:]
    os.makedirs(A+'/textures/block/dragon_egg',exist_ok=True); Image.fromarray(np.clip(c,0,255).astype(np.uint8)).save(f'{A}/textures/block/dragon_egg/{v}.png')
def asgeo(m):   # same cubes in Bedrock form, only for the preview
    q=[]
    for e in m['elements']:
        f,t=e['from'],e['to']; o={'origin':[-(t[0]-8),f[1],f[2]-8],'size':[t[i]-f[i] for i in range(3)],'uv':{}}
        if 'rotation' in e: o['pivot']=[0,0,0];o['rotation']=[0,-e['rotation']['angle'],0]
        for n,u in e['faces'].items(): a=[x*16 for x in u['uv']]; o['uv'][n]={'uv':a[:2],'uv_size':[a[2]-a[0],a[3]-a[1]]}
        q.append(o)
    return {'minecraft:geometry':[{'description':{'texture_width':256,'texture_height':256},'bones':[{'name':'egg','pivot':[0,0,0],'cubes':q}]}]}
if __name__=='__main__':
    for d in('models/block','models/item','blockstates'): os.makedirs(f'{A}/{d}',exist_ok=True)
    G={}
    for v in VAR:
        tex(v); m=model(v); b=f'{v}_true_dragon_egg'
        json.dump(m,open(f'{A}/models/block/{b}.json','w'),separators=(',',':')); json.dump({'parent':f'tensura_hearthwright:block/{b}'},open(f'{A}/models/item/{b}.json','w'))
        json.dump({'variants':{'':{'model':f'tensura_hearthwright:block/{b}'}}},open(f'{A}/blockstates/{b}.json','w'))
    json.dump(asgeo(model('storm')),open(os.path.join(OUT,'..','egg.geo.json'),'w'),separators=(',',':')); print('elements',len(m['elements']))
