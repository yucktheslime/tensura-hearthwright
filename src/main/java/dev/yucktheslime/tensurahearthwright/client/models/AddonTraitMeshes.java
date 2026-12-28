package dev.yucktheslime.tensurahearthwright.client.models;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

/** Restrained, pixel-scale original geometry, anchored to the existing MCA model.
 * No changes to approved dragon assets, native base entity, hitbox or equipped items. */
final class AddonTraitMeshes {
    private AddonTraitMeshes(){}
    static LayerDefinition bake(String id){
        String[] split=id.split("__",2);String key=split[0],v=split.length==2?split[1]:"base";
        float scale=v.equals("compact")?.72f:v.equals("broad")?1.2f:1f;
        MeshDefinition m=new MeshDefinition();PartDefinition root=m.getRoot();
        switch(key){
            case "addon_machine_temples" -> {
                for(int s:new int[]{-1,1}){
                    var pod=CubeListBuilder.create().texOffs(0,0).addBox(s<0?-1.4f:0,-1.7f,-1.3f,1.4f,3.4f,2.6f)
                        .texOffs(12,0).addBox(s<0?-1.9f:1.2f,-.85f,-.9f,.7f,1.7f,1.8f);
                    root.addOrReplaceChild(s<0?"ear_r":"ear_l",pod,PartPose.offset(s*4.1f,-4.2f,.1f));
                }
            }
            case "addon_machine_back" -> {
                var b=CubeListBuilder.create();for(int i=0;i<4;i++)b.texOffs(0,14).addBox(-1.3f*scale,1.5f+i*2.0f,2.25f,2.6f*scale,1.5f,.8f);
                root.addOrReplaceChild("spine",b,PartPose.ZERO);
            }
            case "addon_fairy_wings","addon_insect_wings","addon_flugel_wings" -> {
                boolean fairy=key.contains("fairy"),insect=key.contains("insect");
                float y=key.contains("flugel")?8.0f:3.5f;
                for(int s:new int[]{-1,1}){
                    String dir=s<0?"r":"l";float w=(fairy?6.8f:insect?6f:8f)*scale;
                    var p=root.addOrReplaceChild("wing_"+dir+"_0",CubeListBuilder.create().texOffs(0,20)
                        .addBox(s<0?-w:0,-1.1f,0,w,2.2f,.38f),PartPose.offsetAndRotation(s*1.7f,y,2.5f,0,s*.30f,s*-.19f));
                    var b=CubeListBuilder.create();
                    if(fairy||insect){
                        b.texOffs(0,28).addBox(s<0?-w*.8f:0,-3.5f*scale,0,w*.8f,5.8f*scale,.22f)
                            .texOffs(0,40).addBox(s<0?-w*.52f:0,2.1f*scale,.15f,w*.52f,3.6f*scale,.25f)
                            .texOffs(24,0).addBox(s<0?-w*.65f:0,-.23f,-.05f,w*.65f,.45f,.40f);
                    }else{
                        for(int i=0;i<5;i++)b.texOffs(20,20).addBox(s<0?-(i+1)*1.25f:i*1.25f,-.3f+i*.35f,.1f,1.4f,5.2f-i*.35f,.55f);
                    }
                    p.addOrReplaceChild("wing_"+dir+"_1",b,PartPose.offsetAndRotation(s*w*.65f,0,0,0,0,s*.13f));
                }
            }
            case "addon_insect_antennae" -> {
                for(int s:new int[]{-1,1}){
                    var p=root.addOrReplaceChild(s<0?"ear_r":"ear_l",CubeListBuilder.create().texOffs(0,0).addBox(-.43f,-3*scale,-.4f,.86f,3*scale,.8f),
                        PartPose.offsetAndRotation(s*2.35f,-7.1f,-1.7f,-.2f,0,s*.18f));
                    p.addOrReplaceChild("tip",CubeListBuilder.create().texOffs(4,0).addBox(-.3f,-2*scale,-.35f,.6f,2*scale,.7f),PartPose.offsetAndRotation(0,-2.7f*scale,0,.6f,0,s*.2f));
                }
            }
            case "addon_insect_carapace" -> {
                var b=CubeListBuilder.create();
                for(int s:new int[]{-1,1})b.texOffs(0,0).addBox(s<0?-3.2f*scale:.3f,1.2f,2.1f,2.9f*scale,8.0f*scale,.9f);
                root.addOrReplaceChild("shell",b,PartPose.ZERO);
            }
            case "addon_scorpion_tail" -> {
                PartDefinition parent=root;
                for(int i=0;i<5;i++){
                    float w=(1.65f-i*.19f)*scale,len=2.8f*scale;
                    parent=parent.addOrReplaceChild("tail_"+i,CubeListBuilder.create().texOffs(0,14).addBox(-w/2,-w/2,0,w,w,len),
                        PartPose.offsetAndRotation(0,i==0?10.6f:0,i==0?2.35f:len*.92f,i==0?.30f:-.35f,0,0));
                }
                parent.addOrReplaceChild("sting",CubeListBuilder.create().texOffs(0,0).addBox(-.4f,-.45f,0,.8f,.9f,1.8f),PartPose.offsetAndRotation(0,0,2.0f*scale,-.8f,0,0));
            }
            case "addon_elemental_crest","addon_aspect_crest","addon_lithoid_crest" -> {
                // Integrated tiny crest crystals, not crowns or wearable equipment.
                var b=CubeListBuilder.create();float h=key.contains("lithoid")?2.7f:key.contains("aspect")?1.8f:1.35f;
                b.texOffs(0,0).addBox(-.65f*scale,-7.2f-h*scale,-3.8f,1.3f*scale,h*scale,1.1f);
                if(key.contains("lithoid"))b.texOffs(12,0).addBox(-2.5f,-8.5f,-.8f,1.25f,1.8f,1.4f).texOffs(12,0).addBox(1.25f,-8.5f,-.8f,1.25f,1.8f,1.4f);
                if(key.contains("aspect"))b.texOffs(12,0).addBox(-1.65f,-6.8f,-4.15f,3.3f,.5f,.55f);
                root.addOrReplaceChild("crystal",b,PartPose.ZERO);
            }
            case "addon_elemental_gem" -> root.addOrReplaceChild("gem",CubeListBuilder.create().texOffs(0,0).addBox(-1.05f*scale,3.5f,-2.3f,2.1f*scale,2.3f*scale,.55f),PartPose.ZERO);
            default -> throw new IllegalArgumentException("unknown addon trait "+id);
        }
        return LayerDefinition.create(m,64,64);
    }
}
