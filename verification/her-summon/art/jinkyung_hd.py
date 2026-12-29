import bpy, math, os, sys, struct, gzip
from mathutils import Vector
from pathlib import Path
bpy.ops.object.select_all(action='SELECT');bpy.ops.object.delete(use_global=False)
root=Path(os.environ.get('HER_SUMMON_ART_OUTPUT', str(Path.cwd()/'her-summon-art')))
asset=root/'src/main/resources/assets/tensura_hearthwright/models/entity'
asset.mkdir(parents=True,exist_ok=True)
out=root/'previews';out.mkdir(exist_ok=True)
# Original sculpted stylized game character reference: chapter 62 long center-part black hair, simple dark clothing.
# Bone anchors match the native humanoid pose bones; all dimensions are model pixels (16 = one block).
anchors={'head':(0,0,24),'body':(0,0,24),'rightArm':(-5,0,22),'leftArm':(5,0,22),'rightLeg':(-1.9,0,12),'leftLeg':(1.9,0,12)}
models=[]; mats={}
def linear(c):
 x=c/255
 return x/12.92 if x<.04045 else ((x+.055)/1.055)**2.4
def make_mat(name,h,rough=.58,metal=0,sub=0):
 c=tuple(int(h[i:i+2],16) for i in (0,2,4))
 m=bpy.data.materials.new(name);m.use_nodes=True
 bs=m.node_tree.nodes.get('Principled BSDF');bs.inputs['Base Color'].default_value=tuple(linear(a) for a in c)+(1,);bs.inputs['Roughness'].default_value=rough;bs.inputs['Metallic'].default_value=metal
 if 'Subsurface Weight' in bs.inputs:bs.inputs['Subsurface Weight'].default_value=sub
 m.diffuse_color=tuple(linear(a) for a in c)+(1,);mats[name]=(m,c)
 return name
make_mat('skin','D9A38A',.48,sub=.045);make_mat('skin_light','E5B299',.52,sub=.04);make_mat('skin_shadow','B57E70',.58,sub=.025)
make_mat('lip','95615F',.65);make_mat('lip_light','C28A7E',.65)
make_mat('sclera','E8DFD7',.30);make_mat('iris','312D29',.28);make_mat('pupil','0C1017',.25);make_mat('eye_high','F4F5EE',.22);make_mat('lash','2A2325',.68)
make_mat('hair_base','111922',.37);make_mat('hair_dark','091018',.47);make_mat('hair_mid','1A2736',.36);make_mat('hair_sheen','344354',.33)
make_mat('shirt','222A32',.80);make_mat('shirt_fold','18212B',.86);make_mat('shirt_seam','333E49',.78)
make_mat('pants','202730',.83);make_mat('pants_fold','151D28',.86);make_mat('pants_seam','38424D',.81)
make_mat('shoe','151B23',.48);make_mat('shoe_edge','333D45',.57);make_mat('sole','464C51',.76)
def obj(name,bone,verts,faces,mat,face_mats=None,smooth=True):
 mesh=bpy.data.meshes.new(name);mesh.from_pydata(verts,[],faces);mesh.update()
 ob=bpy.data.objects.new(name,mesh);bpy.context.collection.objects.link(ob)
 if face_mats:
  names=list(dict.fromkeys(face_mats))
  for v in names:mesh.materials.append(mats[v][0])
  for p,c in zip(mesh.polygons,face_mats):p.material_index=names.index(c);p.use_smooth=smooth
 else:
  mesh.materials.append(mats[mat][0])
  for p in mesh.polygons:p.use_smooth=smooth
 models.append((bone,ob));return ob
def lathe(name,bone,rings,mat,n=16,detail=None):
 # rings: z, center x, center y, half width x, half depth y. Smooth elliptical organic surface.
 vs=[];fs=[];fm=[]
 for ring in rings:
  z,x,y,rx,ry=ring
  for i in range(n):
   a=i*2*math.pi/n
   vs.append((x+rx*math.cos(a),y+ry*math.sin(a),z))
 for j in range(len(rings)-1):
  for i in range(n):
   k=(i+1)%n;fs.append((j*n+i,j*n+k,(j+1)*n+k,(j+1)*n+i))
   if detail:fm.append(detail(j,i,n))
 fs.append(tuple(reversed(range(n))));fs.append(tuple((len(rings)-1)*n+i for i in range(n)))
 if detail:fm += [mat,mat]
 return obj(name,bone,vs,fs,mat,fm if detail else None)
def ell(name,bone,center,scale,mat,segments=16,rings=10):
 x,y,z=center;sx,sy,sz=scale
 rr=[]
 for j in range(rings+1):
  phi=-math.pi/2+math.pi*j/rings
  rr.append((z+sz*math.sin(phi),x,y,max(.003,sx*math.cos(phi)),max(.003,sy*math.cos(phi))))
 return lathe(name,bone,rr,mat,segments)
def smooth_curve(points,steps=4):
 # Catmull-Rom, preserving the endpoints. Interpolate the radii as well as center.
 ps=[list(p) for p in points];result=[]
 for i in range(len(ps)-1):
  a=ps[max(i-1,0)];b=ps[i];c=ps[i+1];d=ps[min(i+2,len(ps)-1)]
  for k in range(steps):
   t=k/steps
   r=[.5*((2*b[j])+(-a[j]+c[j])*t+(2*a[j]-5*b[j]+4*c[j]-d[j])*t*t+(-a[j]+3*b[j]-3*c[j]+d[j])*t*t*t) for j in range(len(b))]
   r[3]=max(.006,r[3]);r[4]=max(.006,r[4]);result.append(r)
 result.append(ps[-1]);return result
def sweep(name,bone,points,mat,sides=8,steps=3,hair=False):
 # A sculpted tapered elliptical lock or seam, true 3D thickness, curved centerline.
 pp=smooth_curve(points,steps)
 vs=[];fs=[];fm=[]
 for i,p in enumerate(pp):
  v=Vector(p[:3]);a=Vector(pp[max(0,i-1)][:3]);b=Vector(pp[min(len(pp)-1,i+1)][:3]);t=(b-a).normalized()
  ref=Vector((0,1,0))
  if abs(t.dot(ref))>.94:ref=Vector((1,0,0))
  u=t.cross(ref).normalized();w=t.cross(u).normalized()
  for k in range(sides):
   angle=k*2*math.pi/sides
   pt=v+u*(p[3]*math.cos(angle))+w*(p[4]*math.sin(angle));vs.append(tuple(pt))
 for j in range(len(pp)-1):
  for i in range(sides):
   k=(i+1)%sides;fs.append((j*sides+i,j*sides+k,(j+1)*sides+k,(j+1)*sides+i))
   if hair:
    fm.append('hair_mid' if i==2 and mat=='hair_mid' else 'hair_dark' if i==5 else mat)
 fs += [tuple(reversed(range(sides))),tuple((len(pp)-1)*sides+i for i in range(sides))]
 if hair:fm += [mat,mat]
 return obj(name,bone,vs,fs,mat,fm if hair else None)
# sculpted, slimmer neck and anime face, no villager nose
lathe('neck','body',[(22.9,0,.03,1.05,.88),(23.9,0,.03,.95,.82),(25.7,0,.08,.91,.84)],'skin',18)
lathe('face_sculpt','head',smooth_curve([(25.05,0,-.34,.38,.39),(25.38,0,-.20,1.00,.92),(26.03,0,-.12,1.70,1.39),(26.8,0,.03,2.13,1.67),(27.75,0,.15,2.39,1.83),(28.75,0,.18,2.43,1.87),(29.65,0,.20,2.39,1.89),(30.55,0,.25,2.14,1.76),(31.15,0,.23,1.6,1.42),(31.48,0,.19,.65,.7)],2),'skin',40)
# ears, subtle realistic nose with small nostril underside, thin lips
for side in (-1,1):
 ell('ear_'+str(side),'head',(side*2.41,.05,27.68),(.40,.43,.72),'skin',14,7)
 ell('ear_inner_'+str(side),'head',(side*2.62,-.10,27.68),(.13,.24,.45),'skin_shadow',10,6)
sweep('nose_bridge','head',[(0,-1.65,28.45,.10,.09),(0,-1.75,27.65,.15,.12),(0,-1.93,27.05,.24,.18),(0,-1.76,26.91,.14,.10)],'skin',10,3)
ell('nose_tip','head',(0,-1.92,27.12),(.22,.15,.15),'skin',14,6)
for side in(-1,1):
 ell('nostril_'+str(side),'head',(side*.13,-1.96,26.99),(.045,.045,.035),'skin_shadow',8,4)
# eyes: almond shape tilted slightly, custom eyelid contour and iris.
for side in(-1,1):
 cx=side*1.02;yy=-1.58;zz=28.05
 ell('eye_white_'+str(side),'head',(cx,yy,zz),(.71,.16,.21),'sclera',20,8)
 ell('iris_'+str(side),'head',(cx,-1.72,zz+.005),(.20,.048,.18),'iris',20,8)
 ell('pupil_'+str(side),'head',(cx,-1.76,zz+.005),(.105,.024,.132),'pupil',14,6)
 ell('eye_light_'+str(side),'head',(cx-.06,-1.785,zz+.07),(.046,.016,.046),'eye_high',10,5)
 sweep('upper_lid_'+str(side),'head',[(cx-.66,yy-.014,zz+.015,.046,.05),(cx-.38,yy-.17,zz+.15,.053,.050),(cx+.18,yy-.18,zz+.19,.053,.05),(cx+.65,yy-.014,zz+.015,.032,.04)],'lash',7,3)
 sweep('brow_'+str(side),'head',[(cx-.63,yy+.02,zz+.40,.045,.045),(cx-.25,yy-.13,zz+.49,.077,.06),(cx+.28,yy-.10,zz+.48,.065,.055),(cx+.61,yy+.02,zz+.47,.025,.03)],'lash',7,3)
sweep('mouth','head',[(-.52,-1.46,26.15,.018,.025),(-.25,-1.60,26.16,.030,.035),(0,-1.64,26.13,.033,.036),(.25,-1.60,26.16,.03,.035),(.52,-1.46,26.15,.018,.025)],'lip',8,3)
sweep('lower_lip','head',[(-.32,-1.48,26.03,.018,.025),(0,-1.55,26.00,.039,.033),(.32,-1.48,26.03,.018,.025)],'lip_light',8,3)
# Crown and parted sculpted long black locks. Broad shape plus individually tapered curved ribbons, static.
ell('hair_crown','head',(0,.34,30.34),(2.69,2.12,2.03),'hair_base',32,14)
# rear skull coverage
ell('hair_rear','head',(0,1.03,28.65),(2.59,1.49,2.63),'hair_dark',26,10)
# back flowing lobes overlap shoulder line with different lengths
for i in range(8):
 x=-2.28+i*.65; end_x=x*(.95 if abs(x)>.7 else 1.15)
 end_z=21.45+(.24*abs(x))+(i%3)*.23
 sweep('back_long_'+str(i),'head',[(x*.65,.7,31.75,.28,.18),(x*.88,1.85,30.1,.6,.34),(x,2.24,27.7,.61,.38),(x*1.03,2.13,25.3,.54,.31),(end_x,1.72,22.8,.40,.25),(end_x+.09*(-1 if i%2 else 1),1.25,end_z,.045,.035)],'hair_mid' if i%3==0 else 'hair_base',10,4,True)
# long side locks, cheek and temple, dark with cool ribbon specular highlights
for side in (-1,1):
 for i in range(3):
  x=side*(1.55+i*.37); depth=-1.4+i*.65
  sweep('side_lock_'+str(side)+'_'+str(i),'head',[(side*.55,-.15,31.8,.22,.17),(x*.83,-1.0+i*.35,30.8,.47,.33),(side*(2.25+i*.17),depth,28.65,.46,.43),(side*(2.4+i*.04),depth+.12,26.35,.43,.32),(side*(2.25+i*.2),depth+.2,24.4,.30,.22),(side*(2.15+i*.2),depth+.3,22.9+i*.45,.035,.028)],'hair_mid' if i==0 else 'hair_base',10,4,True)
 # centre part front strands taper away from eyes. One asymmetrical long fringe.
 for i in range(3):
  sweep('fringe_'+str(side)+'_'+str(i),'head',[(side*(.04+i*.1),-1.15,32.0,.13,.15),(side*(.7+i*.25),-1.94,31.27,.35,.26),(side*(1.16+i*.30),-2.12,30.15,.42,.28),(side*(1.55+i*.22),-2.05,28.95,.34,.22),(side*(1.82+i*.17),-1.75,27.8-i*.32,.075,.06)],'hair_mid' if i==1 else 'hair_base',10,4,True)
# elegant dark loose T-shirt: more detailed layered shoulder/collar, folds
lathe('shirt_body','body',[(12.0,0,.04,3.12,1.68),(12.45,0,.04,3.28,1.77),(15,0,.08,2.78,1.58),(17.8,0,.1,2.95,1.67),(20.7,0,.05,3.75,1.89),(22.65,0,.04,4.15,1.67),(23.4,0,.04,2.68,1.40),(23.65,0,.08,1.38,1.02)],'shirt',32)
# collar seam irregular loop around neck, actual open collar
sweep('collar_front','body',[(-1.5,-.25,23.6,.10,.09),(-1.18,-1.12,23.25,.12,.07),(0,-1.50,22.85,.11,.07),(1.16,-1.12,23.26,.12,.07),(1.48,-.25,23.6,.09,.08)],'shirt_seam',8,4)
sweep('collar_back','body',[(-1.48,0,23.6,.08,.08),(-.8,1.06,23.6,.09,.09),(.8,1.06,23.6,.09,.09),(1.48,0,23.6,.08,.08)],'shirt_seam',8,4)
for i in range(4):
 x=(i-1.5)*1.18
 sweep('shirt_fold_'+str(i),'body',[(x,-1.75,12.4,.045,.05),(x*.8,-1.67,15.1,.055,.065),(x-.12,-1.73,17.9,.030,.040)],'shirt_fold',6,3)
# sleeves and arm shape, hands sculpted as mitten/palm/fingers, strong existing Minecraft rig.
for side,bone in [(-1,'rightArm'),(1,'leftArm')]:
 x=side*4.58
 lathe(bone+'_sleeve',bone,[(18.45,x,0,1.35,1.35),(18.85,x,0,1.45,1.45),(21.2,x-.10*side,0,1.39,1.38),(22.25,x-.22*side,0,1.27,1.26),(22.9,x-.45*side,.02,.85,.87)],'shirt',20)
 lathe(bone+'_sleeve_trim',bone,[(18.40,x,0,1.35,1.37),(18.80,x,0,1.45,1.43)],'shirt_seam',20)
 lathe(bone+'_arm',bone,smooth_curve([(11.48,x+.22*side,-.025,.59,.65),(12.4,x+.17*side,-.015,.75,.77),(13.9,x+.08*side,0,.90,.89),(15.4,x+.04*side,0,.88,.95),(16.5,x+.10*side,0,.95,.99),(17.7,x,0,1.06,1.07),(19.0,x,0,1.14,1.14)],2),'skin',20)
 ell(bone+'_palm',bone,(x+.22*side,-.04,10.65),(.69,.65,1.12),'skin',18,9)
 for j in range(4):
  fx=x+.22*side+(j-1.5)*.29
  length=1.10-abs(j-1.65)*.13
  sweep(bone+'_finger_'+str(j),bone,[(fx,-.15,10.65,.155,.18),(fx-.035*side,-.4,10.15,.14,.16),(fx-.07*side,-.42,10.65-length,.08,.09)],'skin_light' if j%2==0 else 'skin',8,3)
 sweep(bone+'_thumb',bone,[(x-.37*side,-.05,11.25,.23,.21),(x-.62*side,-.35,10.66,.22,.20),(x-.53*side,-.55,10.25,.10,.12)],'skin',10,3)
# tailored slim trousers, natural bends/folds at knees and cuffs; separate footwear
for side,bone in [(-1,'rightLeg'),(1,'leftLeg')]:
 x=side*1.83
 lathe(bone+'_pants',bone,[(1.7,x,.055,.99,1.10),(2.55,x,.09,1.03,1.12),(4.8,x,.12,1.06,1.22),(5.9,x,.045,1.13,1.19),(8.1,x,0,1.42,1.54),(10.5,x,0,1.58,1.65),(12.4,x,0,1.6,1.65)],'pants',24)
 sweep(bone+'_seam',bone,[(x+side*.85,-.72,2.2,.035,.05),(x+side*.98,-.7,5.5,.038,.06),(x+side*1.22,-.92,9.8,.045,.035)],'pants_seam',6,4)
 lathe(bone+'_pant_cuff',bone,[(1.45,x,.05,1.02,1.1),(1.9,x,.06,1.03,1.14)],'pants_fold',18)
 lathe(bone+'_shoe',bone,[(.28,x,-.44,1.21,1.73),(.48,x,-.44,1.26,1.79),(.92,x,-.55,1.2,1.72),(1.35,x,-.15,1.10,1.38),(1.75,x,.15,1.03,1.05)],'shoe',24)
 lathe(bone+'_sole',bone,[(.01,x,-.44,1.22,1.73),(.12,x,-.44,1.27,1.82),(.36,x,-.44,1.27,1.81),(.48,x,-.44,1.24,1.75)],'sole',24)
 for j in range(2):
  sweep(bone+'_shoe_lace_'+str(j),bone,[(x-.5,-.7-j*.25,1.35-j*.10,.055,.055),(x,-.82-j*.25,1.40-j*.10,.055,.055),(x+.5,-.72-j*.25,1.35-j*.10,.055,.055)],'shoe_edge',6,3)
# Export exactly the evaluated triangulated Blender mesh linked to the native pose bone.
# Use quads with duplicated triangle vertices in MC's entity format. Indexed compact binary.
def pack_model():
 groups={b:[] for b in anchors}
 scene=bpy.context.evaluated_depsgraph_get()
 for bone,ob in models:
  mesh=ob.data
  mesh.calc_loop_triangles()
  for tri in mesh.loop_triangles:
   mat=mesh.materials[tri.material_index].name
   co=mats[mat][1]
   corners=[]
   for li in tri.loops:
    vi=mesh.loops[li].vertex_index;v=ob.matrix_world@mesh.vertices[vi].co
    try:n=mesh.corner_normals[li].vector
    except:n=mesh.vertices[vi].normal
    x,y,z=anchors[bone]
    p=(v.x-x,z-v.z,v.y-y);nn=(n.x,-n.z,n.y)
    corners.append(tuple(round(i*256) for i in p)+tuple(max(-127,min(127,round(i*127))) for i in nn)+co)
   groups[bone].append(corners)
 blob=bytearray(b'HSM2')
 blob+=struct.pack('>B',len(groups));ntris=0;nverts=0
 for bone,triangles in groups.items():
  vertices=[];index={};indices=[]
  for tri in triangles:
   for vertex in tri:
    if vertex not in index:index[vertex]=len(vertices);vertices.append(vertex)
    indices.append(index[vertex])
  assert len(vertices)<65535
  name=bone.encode();blob+=struct.pack('>B',len(name))+name+struct.pack('>II',len(vertices),len(indices))
  for v in vertices:blob+=struct.pack('>hhhbbbBBB',*v)
  for idx in indices:blob+=struct.pack('>H',idx)
  ntris+=len(indices)//3;nverts+=len(vertices)
 print('HD mesh',ntris,'triangles,',nverts,'indexed vertices,',len(blob),'bytes')
 with gzip.open(asset/'jinkyung_hd.mesh.gz','wb',compresslevel=9) as f:f.write(blob)
pack_model()
# Export original GLB for inspectable actual geometry and materials if user requests.
# No background/lighting objects are exported.
for o in bpy.context.selected_objects:o.select_set(False)
for _,o in models:o.select_set(True)
bpy.ops.export_scene.gltf(filepath=str(out/'Kang-Jinkyung-HD.glb'),export_format='GLB',use_selection=True,export_materials='EXPORT')
# true render of the model, no unrelated generated art
scene=bpy.context.scene
scene.render.engine='CYCLES';scene.cycles.samples=48;scene.cycles.use_denoising=False
scene.render.resolution_x=1100;scene.render.resolution_y=1300;scene.render.resolution_percentage=100
scene.world.color=(.09,.09,.09)
scene.view_settings.view_transform='AgX'
# Ground and backdrop
bpy.ops.mesh.primitive_plane_add(size=2000,location=(0,0,-.055))
plane=bpy.context.object;ground=bpy.data.materials.new('studio');ground.diffuse_color=(.035,.065,.095,1);ground.use_nodes=True;bs=ground.node_tree.nodes.get('Principled BSDF');bs.inputs['Base Color'].default_value=(.035,.065,.095,1);bs.inputs['Roughness'].default_value=.8;plane.data.materials.append(ground)
def light(name,pos,energy,color,size):
 data=bpy.data.lights.new(name,'AREA');data.energy=energy;data.color=color;data.shape='DISK';data.size=size
 ob=bpy.data.objects.new(name,data);scene.collection.objects.link(ob);ob.location=pos;ob.rotation_euler=(Vector((0,0,18))-ob.location).to_track_quat('-Z','Y').to_euler()
light('soft key',(-35,-45,50),15000,(1,.88,.76),30)
light('blue fill',(35,-20,30),10000,(.60,.80,1),23)
light('rim',(0,35,45),25000,(.53,.72,1),25)
def camera(name,loc,target,scale):
 data=bpy.data.cameras.new(name);data.type='ORTHO';data.ortho_scale=scale
 ob=bpy.data.objects.new(name,data);scene.collection.objects.link(ob);ob.location=loc;ob.rotation_euler=(Vector(target)-ob.location).to_track_quat('-Z','Y').to_euler();return ob
scene.camera=camera('hero three quarter',(28,-58,36),(0,0,16.2),37)
scene.render.filepath=str(out/'Jinkyung-HD-ThreeQuarter.png')
bpy.ops.wm.save_as_mainfile(filepath=str(out/'Kang-Jinkyung-HD.blend'))
bpy.ops.render.render(write_still=True)
scene.camera=camera('face portrait',(9,-43,32),(0,0,26),16)
scene.render.resolution_x=980;scene.render.resolution_y=980
scene.render.filepath=str(out/'Jinkyung-HD-Portrait.png')
bpy.ops.render.render(write_still=True)
