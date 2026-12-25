package dev.yucktheslime.tensurahearthwright.client.body.physics;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedPhysicsSolver.Output;
import static dev.yucktheslime.tensurahearthwright.client.body.physics.NativeSurfaceMotion.Region;

/** Wrap a native cube's existing consumer once; preserve UV/light/overlay/color.
 * Cube.compile emits transformed coordinates, so invert only this cube's local pose
 * then put the deformed model-pixel coordinate back through the same pose.
 */
public final class DeformingVertexConsumer implements VertexConsumer {
    private final VertexConsumer out;
    private final Matrix4f forward,inverse;
    private final Output motion;
    private final Region region;
    private final float max;
    private final Vector3f tmp=new Vector3f();
    public static VertexConsumer wrap(VertexConsumer out,PoseStack.Pose pose,Region region,Output motion,float max){
        if(region==Region.NONE||motion.isZero()||out instanceof DeformingVertexConsumer)return out;
        Matrix4f matrix=pose.pose();
        float det=matrix.determinant();
        if(!Float.isFinite(det)||Math.abs(det)<1e-9)return out;
        return new DeformingVertexConsumer(out,matrix,region,motion,max);
    }
    private DeformingVertexConsumer(VertexConsumer out,Matrix4f matrix,Region region,Output motion,float max){
        this.out=out;forward=new Matrix4f(matrix);inverse=new Matrix4f(matrix).invert();this.region=region;this.motion=motion;this.max=max;
    }
    private Vector3f deform(float x,float y,float z){
        inverse.transformPosition(tmp.set(x,y,z));tmp.mul(16);
        float[] p=NativeSurfaceMotion.deform(tmp.x,tmp.y,tmp.z,motion,region,max);
        PhysicsDrawDiagnostics.observe(NativeModelScope.mode(),Math.max(Math.abs(p[0]-tmp.x),Math.max(Math.abs(p[1]-tmp.y),Math.abs(p[2]-tmp.z))));
        tmp.set(p[0]/16,p[1]/16,p[2]/16);forward.transformPosition(tmp);
        if(!Float.isFinite(tmp.x)||!Float.isFinite(tmp.y)||!Float.isFinite(tmp.z))tmp.set(x,y,z);
        return tmp;
    }
    @Override public VertexConsumer addVertex(float x,float y,float z){
        Vector3f p=deform(x,y,z);out.addVertex(p.x,p.y,p.z);return this;
    }
    @Override public void addVertex(float x,float y,float z,int argb,float u,float v,int overlay,int light,float nx,float ny,float nz){
        Vector3f p=deform(x,y,z);out.addVertex(p.x,p.y,p.z,argb,u,v,overlay,light,nx,ny,nz);
    }
    @Override public VertexConsumer setColor(int r,int g,int b,int a){out.setColor(r,g,b,a);return this;}
    @Override public VertexConsumer setUv(float u,float v){out.setUv(u,v);return this;}
    @Override public VertexConsumer setUv1(int u,int v){out.setUv1(u,v);return this;}
    @Override public VertexConsumer setUv2(int u,int v){out.setUv2(u,v);return this;}
    @Override public VertexConsumer setNormal(float x,float y,float z){out.setNormal(x,y,z);return this;}
}
