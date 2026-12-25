from pathlib import Path
import subprocess,tempfile,shutil
root=Path(__file__).resolve().parents[2]
base=root/'src/main/java/dev/yucktheslime/tensurahearthwright'
pkg='dev.yucktheslime.tensurahearthwright'
stubs={
'net/minecraft/util/Mth.java':'package net.minecraft.util; public final class Mth{ public static float clamp(float v,float a,float b){return Math.max(a,Math.min(b,v));}}',
'net/minecraft/world/entity/LivingEntity.java':'package net.minecraft.world.entity; public class LivingEntity{}',
'dev/yucktheslime/tensurahearthwright/body/HearthwrightAgeGate.java':f'package {pkg}.body; public final class HearthwrightAgeGate{{public static boolean isShapeableAdult(net.minecraft.world.entity.LivingEntity e){{return false;}}}}',
'dev/yucktheslime/tensurahearthwright/client/body/physics/UnifiedBodyPhysicsClient.java':f'package {pkg}.client.body.physics; import net.minecraft.world.entity.LivingEntity; public final class UnifiedBodyPhysicsClient{{public static boolean drivesHearthwrightMode(LivingEntity e){{return false;}} public static UnifiedPhysicsSolver.Output sample(LivingEntity e,float s,float p){{return UnifiedPhysicsSolver.Output.ZERO;}} public static float proportionScale(LivingEntity e,boolean b){{return 1;}} public static UnifiedPhysicsRules.Settings settings(){{return UnifiedPhysicsRules.Settings.DEFAULTS;}}}}',
'dev/yucktheslime/tensurahearthwright/client/body/physics/NativeModelScope.java':f'package {pkg}.client.body.physics; public final class NativeModelScope{{public static float partialFor(net.minecraft.world.entity.LivingEntity e){{return 0;}}}}',
'com/mojang/blaze3d/vertex/PoseStack.java':'package com.mojang.blaze3d.vertex; public class PoseStack{public static class Pose{} public Pose last(){return new Pose();}}',
'com/mojang/blaze3d/vertex/VertexConsumer.java':'package com.mojang.blaze3d.vertex; public interface VertexConsumer{ VertexConsumer addVertex(PoseStack.Pose p,float x,float y,float z); VertexConsumer setColor(int r,int g,int b,int a); VertexConsumer setUv(float u,float v); VertexConsumer setOverlay(int a); VertexConsumer setLight(int a); VertexConsumer setNormal(PoseStack.Pose p,float x,float y,float z); }',
}
with tempfile.TemporaryDirectory() as d:
 p=Path(d);src=[]
 for n,code in stubs.items():
  a=p/n;a.parent.mkdir(parents=True,exist_ok=True);a.write_text(code);src.append(str(a))
 for n in ['body/HearthwrightBodyProfile.java','client/body/HearthwrightMotionBridge.java','client/body/HearthwrightVoxelMesh.java','client/body/VoxelSkinUv.java','client/body/HearthwrightProfileQuad.java']+[f'client/body/physics/{n}.java' for n in ['SpringDamper','UnifiedPhysicsSolver','UnifiedPhysicsRules','UnifiedPhysicsStateCache','NativeSurfaceMotion','PhysicsDrawDiagnostics']]:
  src.append(str(base/n))
 src.append(str(Path(__file__).parent/'PhysicsPolishTest.java'))
 compiler=['javac'] if shutil.which('javac') else ['java','-m','jdk.compiler/com.sun.tools.javac.Main']
 subprocess.run(compiler+['-source','21','-target','21','-d',d]+src,check=True)
 subprocess.run(['java','-cp',d,'PhysicsPolishTest'],check=True)
