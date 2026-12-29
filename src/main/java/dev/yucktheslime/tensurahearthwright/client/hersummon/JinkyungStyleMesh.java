package dev.yucktheslime.tensurahearthwright.client.hersummon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import org.joml.Matrix3f;

/** UV-authored, angular tall model variants. Native MCA pose bones remain the animation source. */
final class JinkyungStyleMesh{
    private record Vertex(float x,float y,float z,float nx,float ny,float nz,float u,float v){}
    private final Map<String,Vertex[]> parts;
    private JinkyungStyleMesh(Map<String,Vertex[]> parts){this.parts=Map.copyOf(parts);}
    static JinkyungStyleMesh load(int stage){
        try(var source=JinkyungStyleMesh.class.getResourceAsStream("/assets/tensura_hearthwright/models/entity/jinkyung_style_"+stage+".mesh.gz")){
            if(source==null)throw new IOException("missing style mesh");
            try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(source)))){
                if(in.readInt()!=0x4a4b5331||in.readUnsignedByte()!=6)throw new IOException("style header");
                Map<String,Vertex[]> parts=new HashMap<>();int total=0;
                for(int p=0;p<6;p++){
                    int len=in.readUnsignedByte();if(len<1||len>16)throw new IOException("bone length");
                    String bone=new String(in.readNBytes(len),java.nio.charset.StandardCharsets.US_ASCII);
                    if(!Set.of("head","body","rightArm","leftArm","rightLeg","leftLeg").contains(bone)||parts.containsKey(bone))throw new IOException("bone");
                    int count=in.readUnsignedShort();if(count<4||count%4!=0||(total+=count)>4000)throw new IOException("vertex budget");
                    Vertex[] vs=new Vertex[count];
                    for(int i=0;i<count;i++)vs[i]=new Vertex(in.readShort()/4096f,in.readShort()/4096f,in.readShort()/4096f,in.readByte()/127f,in.readByte()/127f,in.readByte()/127f,in.readUnsignedShort()/65535f,in.readUnsignedShort()/65535f);
                    parts.put(bone,vs);
                }
                if(in.read()!=-1)throw new IOException("trailing style");
                return new JinkyungStyleMesh(parts);
            }
        }catch(Exception e){dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.error("Jinkyung style {} unavailable",stage,e);return null;}
    }
    void render(String bone,PoseStack.Pose pose,VertexConsumer consumer,int light,int overlay){
        Vertex[] vs=parts.get(bone);if(vs==null)return;Matrix3f m=pose.normal();
        for(Vertex v:vs){
            float x=m.m00()*v.nx+m.m10()*v.ny+m.m20()*v.nz,y=m.m01()*v.nx+m.m11()*v.ny+m.m21()*v.nz,z=m.m02()*v.nx+m.m12()*v.ny+m.m22()*v.nz;
            float inv=(float)(1/Math.sqrt(Math.max(1e-8,x*x+y*y+z*z)));
            consumer.addVertex(pose.pose(),v.x,v.y,v.z).setColor(255,255,255,255).setUv(v.u,v.v).setOverlay(overlay).setLight(light).setNormal(x*inv,y*inv,z*inv);
        }
    }
}
