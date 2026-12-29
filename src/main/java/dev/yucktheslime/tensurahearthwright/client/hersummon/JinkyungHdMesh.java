package dev.yucktheslime.tensurahearthwright.client.hersummon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import org.joml.Matrix3f;

/** Actual authored indexed polygon mesh, exported from the artist's Blender model.
 * Six native MCA pose bones drive the mesh. Smooth authored normals, vertex colors,
 * partitioned compressed resource files, and a distant low-poly LOD bound render cost. */
final class JinkyungHdMesh {
    private static final Set<String> BONES=Set.of("head","body","rightArm","leftArm","rightLeg","leftLeg");
    private static final String BASE="/assets/tensura_hearthwright/models/entity/jinkyung_hd.mesh.";
    private record Vertex(float x,float y,float z,float nx,float ny,float nz,int color){}
    private record Part(Vertex[] vertices,int[] indices){}
    private final Map<String,Part> parts;
    private JinkyungHdMesh(Map<String,Part> parts){this.parts=Map.copyOf(parts);}
    static JinkyungHdMesh load(){
        List<InputStream> streams=new ArrayList<>();
        try{
            for(int i=0;i<5;i++){
                InputStream in=JinkyungHdMesh.class.getResourceAsStream(BASE+String.format(Locale.ROOT,"%02d",i));
                if(in==null)throw new IOException("Missing HD mesh part "+i);streams.add(in);
            }
            DataInputStream in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(new SequenceInputStream(Collections.enumeration(streams)))));
            if(in.readInt()!=0x48534d32||in.readUnsignedByte()!=6)throw new IOException("Bad HSM2 header");
            Map<String,Part> parts=new HashMap<>();int total=0,vertTotal=0;
            for(int p=0;p<6;p++){
                int len=in.readUnsignedByte();if(len<1||len>16)throw new IOException("bad bone");
                String bone=new String(in.readNBytes(len),java.nio.charset.StandardCharsets.US_ASCII);
                if(!BONES.contains(bone)||parts.containsKey(bone))throw new IOException("bad/duplicate bone "+bone);
                int vc=in.readInt(),ic=in.readInt();if(vc<1||vc>20000||ic<3||ic%3!=0||ic>90000)throw new IOException("mesh budget");
                total+=ic/3;vertTotal+=vc;
                if(total>24000||vertTotal>20000)throw new IOException("total mesh budget");
                Vertex[] vertices=new Vertex[vc];int[] indices=new int[ic];
                for(int i=0;i<vc;i++){
                    float x=in.readShort()/4096f,y=in.readShort()/4096f,z=in.readShort()/4096f;
                    float nx=in.readByte()/127f,ny=in.readByte()/127f,nz=in.readByte()/127f;
                    int color=0xff000000|(in.readUnsignedByte()<<16)|(in.readUnsignedByte()<<8)|in.readUnsignedByte();
                    if(Math.abs(x)>1.5||Math.abs(y)>1.5||Math.abs(z)>1.5||nx*nx+ny*ny+nz*nz<.01)throw new IOException("unsafe vertex");
                    vertices[i]=new Vertex(x,y,z,nx,ny,nz,color);
                }
                for(int i=0;i<ic;i++){indices[i]=in.readUnsignedShort();if(indices[i]>=vc)throw new IOException("index out of range");}
                parts.put(bone,new Part(vertices,indices));
            }
            if(in.read()!=-1)throw new IOException("trailing mesh data");in.close();
            dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.info("HER_SUMMON HD indexed mesh loaded triangles={} vertices={}",total,vertTotal);
            return new JinkyungHdMesh(parts);
        }catch(Exception ex){
            dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.error("HER_SUMMON HD model failed; retaining distant fallback",ex);return null;
        }finally{for(InputStream in:streams)try{in.close();}catch(IOException ignored){}}
    }
    void render(String bone,PoseStack.Pose pose,VertexConsumer out,int light,int overlay){
        Part p=parts.get(bone);if(p==null)return;
        Matrix3f norm=pose.normal();
        for(int i=0;i<p.indices.length;i+=3){
            v(p.vertices[p.indices[i]],pose,norm,out,light,overlay);
            v(p.vertices[p.indices[i+1]],pose,norm,out,light,overlay);
            v(p.vertices[p.indices[i+2]],pose,norm,out,light,overlay);
            // vanilla entity render type consumes QUADS; repeating one corner creates one clean triangle.
            v(p.vertices[p.indices[i+2]],pose,norm,out,light,overlay);
        }
    }
    private static void v(Vertex v,PoseStack.Pose pose,Matrix3f m,VertexConsumer out,int light,int overlay){
        float x=m.m00()*v.nx+m.m10()*v.ny+m.m20()*v.nz,y=m.m01()*v.nx+m.m11()*v.ny+m.m21()*v.nz,z=m.m02()*v.nx+m.m12()*v.ny+m.m22()*v.nz;
        float inv=(float)(1/Math.sqrt(Math.max(1e-8,x*x+y*y+z*z)));
        out.addVertex(pose.pose(),v.x,v.y,v.z).setColor((v.color>>16)&255,(v.color>>8)&255,v.color&255,255).setUv(.5f,.5f).setOverlay(overlay).setLight(light).setNormal(x*inv,y*inv,z*inv);
    }
}
