import json,math,struct,gzip,shutil
from pathlib import Path
r=Path(__file__).parent/'style'
dst=Path(__file__).resolve().parents[3]/'src/main/resources/assets/tensura_hearthwright'
side={'front':[(0,0,1),(1,0,1),(1,0,0),(0,0,0)],'back':[(1,1,1),(0,1,1),(0,1,0),(1,1,0)],'left':[(0,1,1),(0,0,1),(0,0,0),(0,1,0)],'right':[(1,0,1),(1,1,1),(1,1,0),(1,0,0)],'top':[(0,1,1),(1,1,1),(1,0,1),(0,0,1)],'bottom':[(0,0,0),(1,0,0),(1,1,0),(0,1,0)]}
normal={'front':(0,-1,0),'back':(0,1,0),'left':(-1,0,0),'right':(1,0,0),'top':(0,0,1),'bottom':(0,0,-1)}
# native anchors and actual tall bind pivots, in model pixels.
anchors={'head':(0,0,26.3),'body':(0,0,24),'rightArm':(-5.2,0,24.6),'leftArm':(5.2,0,24.6),'rightLeg':(-2,0,16.75),'leftLeg':(2,0,16.75)}
names={'head':'head','body':'body','right_arm':'rightArm','right_forearm':'rightArm','left_arm':'leftArm','left_forearm':'leftArm','right_leg':'rightLeg','right_shin':'rightLeg','left_leg':'leftLeg','left_shin':'leftLeg'}
def rot(v,angles):
 x,y,z=v;rx,ry,rz=[math.radians(a) for a in angles]
 y,z=y*math.cos(rx)-z*math.sin(rx),y*math.sin(rx)+z*math.cos(rx)
 x,z=x*math.cos(ry)+z*math.sin(ry),-x*math.sin(ry)+z*math.cos(ry)
 x,y=x*math.cos(rz)-y*math.sin(rz),x*math.sin(rz)+y*math.cos(rz)
 return x,y,z
def cross(a,b):return (a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0])
for i,source_stage in [(1,1),(2,2),(3,3),(4,3),(5,4),(6,4),(7,3),(8,4),(9,4)]:
 root=r
 d=json.loads(gzip.decompress((root/f'layout-{source_stage}.json.gz').read_bytes()).decode());
 if i==3:d['geometry']=[c for c in d['geometry'] if not ('coat' in c['name'] or 'fur' in c['name'] or 'long sleeve' in c['name'])]
 groups={n:[] for n in anchors}
 for cube in d['geometry']:
  bone=names[cube['bone']]; c=cube['center'];size=cube['size'];angles=cube['rotation'];taper=cube.get('taper',1);anchor=anchors[bone]
  for face,corners in side.items():
   tile=cube.get('front') if face=='front' else cube.get('side') if face in ('left','right','back') else cube.get('top') if face=='top' else None
   ox,oy=d['tiles'][tile or cube['tile']];vertices=[]
   for v,uv in zip(corners,[(0,0),(1,0),(1,1),(0,1)]):
    pos=rot(tuple((v[k]-.5)*size[k]*(1 if k==2 else taper+(1-taper)*v[2]) for k in range(3)),angles)
    x,y,z=[pos[k]+c[k]-anchor[k] for k in range(3)]
    vertices.append(((x/16,-z/16,y/16),((ox+.25+uv[0]*15.5)/128,(oy+.25+uv[1]*15.5)/128)))
   vertices.reverse()
   a,b,cc=[p[0] for p in vertices[:3]];n=cross(tuple(b[k]-a[k] for k in range(3)),tuple(cc[k]-a[k] for k in range(3)));s=math.sqrt(sum(t*t for t in n));n=tuple(t/s for t in n)
   for p,uv in vertices:groups[bone].append(tuple(round(t*4096) for t in p)+tuple(round(t*127) for t in n)+tuple(round(t*65535) for t in uv))
 buf=bytearray(b'JKS1')+bytes([6]);total=0
 for bone,vs in groups.items():
  name=bone.encode();buf+=bytes([len(name)])+name+struct.pack('>H',len(vs));total+=len(vs)//4
  for v in vs:buf+=struct.pack('>hhhbbbHH',*v)
 path=dst/f'models/entity/jinkyung_style_{i}.mesh.gz';path.write_bytes(gzip.compress(buf,mtime=0))
 atlas=dst/f'textures/entity/her_summon/jinkyung_style_{i}.png'
 if i in (3,5,6,7,8):
  from PIL import Image
  im=Image.open(root/f'atlas-{source_stage}.png').convert('RGBA')
  for name in ('shirt','shirtdark','shirtlight'):
   ox,oy=d['tiles'][name]
   for yy in range(oy,oy+16):
    for xx in range(ox,ox+16):
     rr,gg,bb,aa=im.getpixel((xx,yy))
     if i==3:col=(min(255,int(rr*1.3+20)),min(255,int(gg*1.4+22)),min(255,int(bb*1.35+23)),aa)
     elif i==5:col=(int(rr*.38),int(gg*.49),int(bb*.59),aa)
     elif i==6:col=(int(rr*.72),int(gg*.73),int(bb*.76),aa)
     elif i==7:col=(int(rr*.65),int(gg*.73),int(bb*.55),aa)
     else:col=(int(rr*.64),int(gg*.83),int(bb*.91),aa)
     im.putpixel((xx,yy),col)
  im.save(atlas)
 else:shutil.copy(root/f'atlas-{source_stage}.png',atlas)
 print(i,len(d['geometry']),total,path.stat().st_size)
