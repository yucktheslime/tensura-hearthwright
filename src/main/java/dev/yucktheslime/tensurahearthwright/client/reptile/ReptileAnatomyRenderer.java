package dev.yucktheslime.tensurahearthwright.client.reptile;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** Integrated scaled head and tapering reptile muzzle; bright slit eyes remain part of anatomy. */
public final class ReptileAnatomyRenderer{
    private static final ResourceLocation DETAILS=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/entity/races/reptile/head_details.png");
    private static final ResourceLocation EYE_PIXEL=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/entity/races/reptile/eye_pixel.png");
    private final ModelPart head=headMesh(),details=detailMesh();
    private record EyeMeshes(ModelPart border,ModelPart iris,ModelPart pupils){}
    // Each mesh contains exactly one pair of sockets, irises, and pupils. A render picks one set only.
    private final EyeMeshes sideEyes=new EyeMeshes(eyeBorderMesh(true),irisMesh(true),pupilMesh(true));
    private final EyeMeshes frontEyes=new EyeMeshes(eyeBorderMesh(false),irisMesh(false),pupilMesh(false));
    private static ModelPart headMesh(){
        var mesh=new MeshDefinition();var root=mesh.getRoot();
        root.addOrReplaceChild("cranium",CubeListBuilder.create()
            .texOffs(0,0).addBox(-4.15f,-8.12f,-4.15f,8.3f,8.24f,8.3f)
            // Raised broad cheeks taper into a longer, narrower upper snout that starts
            // inside the face, not in front of it; low jaw follows the same taper.
            .texOffs(0,23).addBox(-3.62f,-4.75f,-8.65f,7.24f,3.38f,4.97f)
            .texOffs(24,23).addBox(-2.68f,-3.95f,-11.35f,5.36f,2.54f,3.03f)
            .texOffs(0,35).addBox(-3.30f,-1.33f,-8.67f,6.60f,1.25f,4.98f)
            .texOffs(24,35).addBox(-2.48f,-1.21f,-11.06f,4.96f,1.10f,2.70f)
            // Subtle upper brow behind the eye sockets, rather than overpainting the iris.
            .texOffs(40,0).addBox(-4.25f,-7.30f,-3.80f,1.2f,.9f,4.2f)
            .texOffs(40,0).addBox(3.05f,-7.30f,-3.80f,1.2f,.9f,4.2f),PartPose.ZERO);
        var ridge=CubeListBuilder.create().texOffs(46,15).addBox(-.8f,-9.0f,-.8f,1.6f,1.5f,3.4f)
            .texOffs(46,22).addBox(-.6f,-8.65f,2.35f,1.2f,1.25f,2.6f);
        root.addOrReplaceChild("ridge",ridge,PartPose.ZERO);
        return LayerDefinition.create(mesh,64,64).bakeRoot();
    }
    private static ModelPart detailMesh(){
        var mesh=new MeshDefinition();var root=mesh.getRoot();
        var b=CubeListBuilder.create()
            // Nostril, dark mouth slit and small side contours follow the actual longer muzzle.
            .texOffs(24,0).addBox(-2.04f,-3.58f,-11.43f,.85f,.66f,.14f)
            .texOffs(24,0).addBox(1.19f,-3.58f,-11.43f,.85f,.66f,.14f)
            .texOffs(24,0).addBox(-2.42f,-1.40f,-11.10f,4.84f,.24f,.15f)
            .texOffs(24,6).addBox(-3.43f,-1.43f,-8.66f,.17f,.25f,4.89f)
            .texOffs(24,6).addBox(3.26f,-1.43f,-8.66f,.17f,.25f,4.89f)
            .texOffs(24,6).addBox(-2.70f,-1.43f,-11.08f,.17f,.25f,2.76f)
            .texOffs(24,6).addBox(2.53f,-1.43f,-11.08f,.17f,.25f,2.76f);
        root.addOrReplaceChild("nostrils_mouth",b,PartPose.ZERO);return LayerDefinition.create(mesh,64,32).bakeRoot();
    }
    private static ModelPart eyeBorderMesh(boolean side){
        // The rendered MCA skin shell is inflated beyond the vanilla cranium.
        // Keep each plane just outside that actual shell, rather than buried in it.
        return eyePair(side,"eye_sockets",-3.78f,1.03f,-7.06f,-4.78f,2.75f,2.35f,
                -4.78f,4.64f,-4.0f,2.85f,.15f);
    }
    private static ModelPart irisMesh(boolean side){
        // Slightly inset border and a thick enough vertical aperture to be readable at MCA scale.
        return eyePair(side,"iris",-3.61f,1.20f,-6.91f,-4.94f,2.41f,2.03f,
                -4.94f,4.80f,-3.83f,2.51f,.14f);
    }
    private static ModelPart eyePair(boolean side,String name,float lx,float rx,float y,float frontZ,
                                      float w,float h,float sideL,float sideR,float sideZ,float sideD,float depth){
        var mesh=new MeshDefinition();var root=mesh.getRoot();
        var b=CubeListBuilder.create();
        if(side)b.texOffs(0,0).addBox(sideL,y,sideZ,depth,h,sideD)
            .texOffs(0,0).addBox(sideR,y,sideZ,depth,h,sideD);
        else b.texOffs(0,0).addBox(lx,y,frontZ,w,h,depth)
            .texOffs(0,0).addBox(rx,y,frontZ,w,h,depth);
        root.addOrReplaceChild(name,b,PartPose.ZERO);return LayerDefinition.create(mesh,16,16).bakeRoot();
    }
    private static ModelPart pupilMesh(boolean side){
        var mesh=new MeshDefinition();var root=mesh.getRoot();
        var b=CubeListBuilder.create();
        if(side)b.texOffs(0,0).addBox(-5.10f,-6.82f,-2.82f,.13f,1.86f,.48f)
            .texOffs(0,0).addBox(4.96f,-6.82f,-2.82f,.13f,1.86f,.48f);
        else b.texOffs(0,0).addBox(-2.67f,-6.82f,-5.10f,.48f,1.86f,.13f)
            .texOffs(0,0).addBox(2.14f,-6.82f,-5.10f,.48f,1.86f,.13f);
        root.addOrReplaceChild("vertical_slit",b,PartPose.ZERO);return LayerDefinition.create(mesh,16,16).bakeRoot();
    }
    /** Preserve user's eye hue, while preventing a very low contrast all-dark iris. */
    public static int readableEyeColor(int rgb){
        int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255,max=Math.max(r,Math.max(g,b));
        if(max<16)return 0xB8B6A7;
        float gain=max<225?225f/max:1f;
        int rr=Math.min(255,Math.round(r*gain)),gg=Math.min(255,Math.round(g*gain)),bb=Math.min(255,Math.round(b*gain));
        return (rr<<16)|(gg<<8)|bb;
    }
    public void render(HumanoidModel<?> model,PoseStack pose,MultiBufferSource buffers,int light,int overlay,ReptileVisuals.Look look){
        if(look.kind()!=ReptileVisuals.Kind.FULL_REPTILE||!model.head.visible)return;
        pose.pushPose();model.head.translateAndRotate(pose);
        head.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(ReptileSkinTextures.fullTexture(look.pattern()))),light,overlay,0xff000000|look.rgb());
        details.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(DETAILS)),light,overlay,0xffffffff);
        // Render explicit colored geometry instead of depending on tiny fractional cuboid UV+atlas
        // sampling: the slit, iris, and socket each have their own ordinary lit pixel-color pass.
        var eyes=buffers.getBuffer(RenderType.entityCutoutNoCull(EYE_PIXEL));
        EyeMeshes pair=look.eyePlacement()==dev.yucktheslime.tensurahearthwright.data.ReptileEyePlacement.FRONT?frontEyes:sideEyes;
        pair.border().render(pose,eyes,light,overlay,0xff3c2a24);
        pair.iris().render(pose,eyes,light,overlay,0xff000000|readableEyeColor(look.eyeRgb()));
        pair.pupils().render(pose,eyes,light,overlay,0xff1a1514);
        pose.popPose();
    }
}
