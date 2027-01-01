package dev.yucktheslime.tensurahearthwright.client.models;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightAnchorMath;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyProfile;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearance;
import dev.yucktheslime.tensurahearthwright.data.ModularTraitCatalog;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.List;
import java.util.Map;

/**
 * Client-only adapter for Player and MCA RenderLayers (217 native ModelPart meshes).
 * Resolves the HearthwrightBodyLayer visibility conflict and anchors tails, wings, and limb
 * traits flush onto the live morphed geometry when Hearthwright body mode is active.
 */
public final class RaceTraitRenderer {
    private final Map<String, ModelPart> models = TraitModelRegistry.bakeAll();
    private dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.Kind reptileKind=dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.Kind.NONE;
    public void setReptileKind(dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.Kind k){reptileKind=k;}
    private dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.Pose wingMotion=dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.Pose.GROUND;
    private boolean hideHorns;
    /** Worn Cross Reverie horns take the place of racial horns for this one draw. */
    public void setHideHorns(boolean hide){hideHorns=hide;}
    public void setWingMotion(dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.Pose motion){wingMotion=motion;}

    /** Legacy overload retained for migration compatibility. */
    public void render(HumanoidModel<?> model, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay, String race, String subtype, String secondary,
                       boolean humanoid, String hairStyle, int skin, int hair, int eye, int accent,
                       float ticks, boolean gliding, boolean helmet, boolean drawHair) {
        List<TraitModelRegistry.Spec> specs = TraitModelRegistry.resolve(race, subtype, secondary, humanoid, hairStyle);
        boolean blob = !humanoid && subtype.startsWith("slime:");
        if (blob) {
            pose.pushPose();
            pose.translate(0, 1.5, 0);
            float wave = (float) Math.sin(ticks * 0.18);
            pose.scale(1f + 0.04f * wave, 1f - 0.05f * wave, 1f + 0.04f * wave);
            pose.translate(0, -1.5, 0);
            for (var spec : coreSpecFirst(specs)) draw(spec, null, HearthwrightAnchorMath.AnchorOffset.ZERO, pose, buffers, light, overlay, skin, hair, eye, accent, ticks, gliding);
            pose.popPose();
            return;
        }
        for (var spec : specs) {
            if (spec.slot().equals("hair") || spec.slot().equals("gel")) {
                if (!drawHair || helmet) continue;
            }
            if (helmet && spec.slot().equals("ears")) continue;
            switch (spec.anchor()) {
                case "head" -> { if (model.head.visible) draw(spec, model.head, HearthwrightAnchorMath.AnchorOffset.ZERO, pose, buffers, light, overlay, skin, hair, eye, accent, ticks, gliding); }
                case "body" -> { if (model.body.visible) draw(spec, model.body, HearthwrightAnchorMath.AnchorOffset.ZERO, pose, buffers, light, overlay, skin, hair, eye, accent, ticks, gliding); }
                case "limbs" -> {
                    for (ModelPart part : List.of(model.leftArm, model.rightArm, model.leftLeg, model.rightLeg)) {
                        if (spec.slot().startsWith("feet") && (part == model.leftArm || part == model.rightArm)) continue; // feet_ parts
                        if (part.visible) draw(spec, part, HearthwrightAnchorMath.AnchorOffset.ZERO, pose, buffers, light, overlay, skin, hair, eye, accent, ticks, gliding);
                    }
                }
                default -> draw(spec, null, HearthwrightAnchorMath.AnchorOffset.ZERO, pose, buffers, light, overlay, skin, hair, eye, accent, ticks, gliding);
            }
        }
    }

    /** Standard modular render overload (no active Hearthwright body swap). */
    public void renderModular(HumanoidModel<?> model, PoseStack pose, MultiBufferSource buffers,
                              int light, int overlay, String race, String subtype, String secondary,
                              boolean humanoid, boolean adult, ModularAppearance appearance,
                              int skin, int hair, int eye, int accent, float ticks, boolean gliding, boolean helmet) {
        renderModular(model, pose, buffers, light, overlay, race, subtype, secondary,
                humanoid, adult, appearance, skin, hair, eye, accent, ticks, gliding, helmet, null, false);
    }

    /**
     * Full modular render with HearthwrightBodyLayer visibility & live-morphed anchor support:
     * - When bodySwapped == true, body/limb-anchored traits are NOT skipped when vanilla
     *   model.body / limbs were hidden for the Hearthwright voxel body swap.
     * - When liveMorphedGeometry != null, tails, wings, and limb traits translate flush onto
     *   the morphed covered back/hips/limbs across 1..500 (0x..5x).
     */
    public void renderModular(HumanoidModel<?> model, PoseStack pose, MultiBufferSource buffers,
                              int light, int overlay, String race, String subtype, String secondary,
                              boolean humanoid, boolean adult, ModularAppearance appearance,
                              int skin, int hair, int eye, int accent, float ticks, boolean gliding, boolean helmet,
                              HearthwrightBodyProfile.Geometry liveMorphedGeometry, boolean bodySwapped) {
        renderModular(model, pose, buffers, light, overlay, race, subtype, secondary,
                humanoid, adult, appearance, skin, hair, eye, accent, ticks, gliding, helmet,
                liveMorphedGeometry, bodySwapped, adult);
    }

    /**
     * Full modular render with an explicit gender beard gate: every trait in the "beard" slot
     * (beard_dwarf_braided and all other beards) is skipped unless {@code allowBeard} is true, i.e.
     * the entity is an adult MALE MCA villager (see McaModularAppearanceBridge.allowsBeard).
     */
    public void renderModular(HumanoidModel<?> model, PoseStack pose, MultiBufferSource buffers,
                              int light, int overlay, String race, String subtype, String secondary,
                              boolean humanoid, boolean adult, ModularAppearance appearance,
                              int skin, int hair, int eye, int accent, float ticks, boolean gliding, boolean helmet,
                              HearthwrightBodyProfile.Geometry liveMorphedGeometry, boolean bodySwapped,
                              boolean allowBeard) {
        renderModular(model,pose,buffers,light,overlay,race,subtype,secondary,humanoid,adult,appearance,skin,hair,eye,accent,
                ticks,gliding,helmet,liveMorphedGeometry,bodySwapped,allowBeard,hair);
    }
    /** Displayed hair color is provided by native MCA's hair layer; isolated from other trait colors. */
    public void renderModular(HumanoidModel<?> model, PoseStack pose, MultiBufferSource buffers,
                              int light, int overlay, String race, String subtype, String secondary,
                              boolean humanoid, boolean adult, ModularAppearance appearance,
                              int skin, int hair, int eye, int accent, float ticks, boolean gliding, boolean helmet,
                              HearthwrightBodyProfile.Geometry liveMorphedGeometry, boolean bodySwapped,
                              boolean allowBeard,int displayHair) {
        List<String> ids = ModularTraitCatalog.resolve(race, subtype, secondary, humanoid, adult,
                appearance.selected(), appearance.nativeHair(), appearance.nativeHairId());
        // Restrict only undead overlay slots; never cancel native MCA or equipment layers.
        if(dev.yucktheslime.tensurahearthwright.data.UndeadAppearance.skeletal(
                dev.yucktheslime.tensurahearthwright.data.UndeadAppearance.kind(race))
                ||dev.yucktheslime.tensurahearthwright.data.UndeadAppearance.lich(race))
            ids=ids.stream().filter(id->dev.yucktheslime.tensurahearthwright.data.UndeadAppearance.visibleModularSlot(
                race, ModularTraitCatalog.slot(id))).toList();
        if(reptileKind!=dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.Kind.NONE)
            ids=ids.stream().filter(id->!id.equals("face_dragon_scales")&&!id.equals("face_lizard_eyes")&&!id.equals("crest_lizard_ridges")).toList();
        else if (allowBeard) ids = dragonewtMen(ids); // allowBeard is only true for grown men
        boolean blob = ids.contains("slime_blob_core");
        if (blob) {
            pose.pushPose();
            pose.translate(0, 1.5, 0);
            float wave = (float) Math.sin(ticks * 0.18);
            pose.scale(1f + 0.04f * wave, 1f - 0.05f * wave, 1f + 0.04f * wave);
            pose.translate(0, -1.5, 0);
        }
        if (blob) ids = coreBeforeGel(ids);
        for (String id : ids) {
            var spec = TraitModelRegistry.specs().get(id);
            if (spec == null) continue;
            if (helmet && List.of("hair", "gel", "ears").contains(spec.slot())) continue;
            if (!allowBeard && "beard".equals(spec.slot())) continue;
            if (reptileKind == dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.Kind.FULL_REPTILE && "hair".equals(spec.slot())) continue;
            float stageScale=dev.yucktheslime.tensurahearthwright.data.BaseRaceStageAppearance.partScale(race,spec.slot());
            int tails=(subtype.equals("beastfolk:fox")&&(spec.slot().equals("tail")||spec.slot().equals("tail_detail")))
                    ?dev.yucktheslime.tensurahearthwright.data.AscensionAppearance.tailCount(race):1;
            int color = appearance.tintFor(id, skin, hair, eye, accent);
            if (spec.slot().equals("tail") || spec.slot().equals("tail_detail")) {
                // Scaled species have skin, not a fur/hair tail. Match the same coordinated
                // scale dye used by the integrated head/limb anatomy. All hairy and other
                // established tails continue to use the native MCA displayed hair color.
                color = reptileKind != dev.yucktheslime.tensurahearthwright.client.reptile.ReptileVisuals.Kind.NONE
                        ? 0xff000000 | (appearance.scaleRgb() & 0xffffff)
                        : TailHairColor.match(id,displayHair);
            }
            if (blob) {
                drawColor(spec, null, HearthwrightAnchorMath.AnchorOffset.ZERO, pose, buffers, light, overlay, color, ticks, gliding,stageScale,tails);
                continue;
            }
            switch (spec.anchor()) {
                case "head" -> {
                    if (model.head.visible) {
                        drawColor(spec, model.head, HearthwrightAnchorMath.AnchorOffset.ZERO, pose, buffers, light, overlay, color, ticks, gliding,stageScale,tails);
                    }
                }
                case "body" -> {
                    if (HearthwrightAnchorMath.shouldRenderAnchor(model.body.visible, bodySwapped, false)) {
                        var offset = HearthwrightAnchorMath.computeBodyTraitOffset(liveMorphedGeometry, spec.slot(), spec.id());
                        drawColor(spec, model.body, offset, pose, buffers, light, overlay, color, ticks, gliding,stageScale,tails);
                    }
                }
                case "limbs" -> {
                    drawLimbIfVisible(spec, model.leftArm, true, true, liveMorphedGeometry, bodySwapped, pose, buffers, light, overlay, color, ticks, gliding);
                    drawLimbIfVisible(spec, model.rightArm, false, true, liveMorphedGeometry, bodySwapped, pose, buffers, light, overlay, color, ticks, gliding);
                    drawLimbIfVisible(spec, model.leftLeg, true, false, liveMorphedGeometry, bodySwapped, pose, buffers, light, overlay, color, ticks, gliding);
                    drawLimbIfVisible(spec, model.rightLeg, false, false, liveMorphedGeometry, bodySwapped, pose, buffers, light, overlay, color, ticks, gliding);
                }
                default -> drawColor(spec, null, HearthwrightAnchorMath.AnchorOffset.ZERO, pose, buffers, light, overlay, color, ticks, gliding,stageScale,tails);
            }
        }
        if (blob) pose.popPose();
    }

    /**
     * v0.2.0 shader safety: guarantees the opaque cutout slime_blob_core is submitted before the
     * translucent slime_blob_outer gel (and any other translucent pass) regardless of list order.
     */
    static List<String> coreBeforeGel(List<String> ids) {
        List<String> out = new java.util.ArrayList<>(ids.size());
        if (ids.contains("slime_blob_core")) out.add("slime_blob_core");
        for (String id : ids) {
            if (!id.equals("slime_blob_core")) out.add(id);
        }
        return out;
    }

    /** Legacy path equivalent of {@link #coreBeforeGel(List)}: opaque slime core spec first. */
    static List<TraitModelRegistry.Spec> coreSpecFirst(List<TraitModelRegistry.Spec> specs) {
        List<TraitModelRegistry.Spec> out = new java.util.ArrayList<>(specs.size());
        for (var spec : specs) if (spec.id().equals("slime_blob_core")) out.add(spec);
        for (var spec : specs) if (!spec.id().equals("slime_blob_core")) out.add(spec);
        return out;
    }

    /** The slime core is a paler version of the body color, which follows the hair color. */
    static int slimeCoreColor(int argb) {
        int r = (argb >> 16) & 255, g = (argb >> 8) & 255, b = argb & 255;
        return 0xFF000000 | (r + (255 - r) * 55 / 100) << 16 | (g + (255 - g) * 55 / 100) << 8 | (b + (255 - b) * 55 / 100);
    }

    /** Draws only the existing slime blob model, in model space, in the given color. Used by SlimeFormMorph. */
    public void renderSlimeBlob(PoseStack pose, MultiBufferSource buffers, int light, int overlay, int rgb, float ticks) {
        pose.pushPose();
        pose.translate(0, 1.5, 0);
        float wave = (float) Math.sin(ticks * 0.18);
        pose.scale(1f + 0.04f * wave, 1f - 0.05f * wave, 1f + 0.04f * wave);
        pose.translate(0, -1.5, 0);
        for (String id : List.of("slime_blob_core", "slime_blob_outer")) {
            var spec = TraitModelRegistry.specs().get(id);
            if (spec != null) drawColor(spec, null, HearthwrightAnchorMath.AnchorOffset.ZERO, pose, buffers, light, overlay,
                    0xFF000000 | (rgb & 0xFFFFFF), ticks, false);
        }
        pose.popPose();
    }

    /** Draws one racial part on the given body part, in the given color. Used by the True Dragons' human forms. */
    public void renderPart(String id, ModelPart anchor, PoseStack pose, MultiBufferSource buffers, int light, int overlay, int rgb, float ticks) {
        var spec = TraitModelRegistry.specs().get(id);
        if (spec != null) drawColor(spec, anchor, HearthwrightAnchorMath.AnchorOffset.ZERO, pose, buffers, light, overlay,
                0xFF000000 | (rgb & 0xFFFFFF), ticks, false);
    }

    private void drawLimbIfVisible(TraitModelRegistry.Spec spec, ModelPart part, boolean leftSide, boolean isArm,
                                   HearthwrightBodyProfile.Geometry g, boolean bodySwapped,
                                   PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                   int color, float ticks, boolean gliding) {
        if (isArm && spec.slot().startsWith("feet")) return; // feet_ parts go on legs only
        if (!HearthwrightAnchorMath.shouldRenderAnchor(part.visible, bodySwapped, false)) return;
        var offset = HearthwrightAnchorMath.computeLimbTraitOffset(g, leftSide, isArm);
        drawColor(spec, part, offset, pose, buffers, light, overlay, color, ticks, gliding);
    }

    private void draw(TraitModelRegistry.Spec spec, ModelPart anchor, HearthwrightAnchorMath.AnchorOffset offset,
                      PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                      int skin, int hair, int eye, int accent, float ticks, boolean gliding) {
        drawColor(spec, anchor, offset, pose, buffers, light, overlay,
                TraitModelRegistry.tint(spec.tint(), skin, hair, eye, accent), ticks, gliding);
    }

    private void drawColor(TraitModelRegistry.Spec spec, ModelPart anchor, HearthwrightAnchorMath.AnchorOffset offset,
                           PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                           int argb, float ticks, boolean gliding) {
        drawColor(spec,anchor,offset,pose,buffers,light,overlay,argb,ticks,gliding,1,1);
    }
    private void drawColor(TraitModelRegistry.Spec spec, ModelPart anchor, HearthwrightAnchorMath.AnchorOffset offset,
                           PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                           int argb, float ticks, boolean gliding,float stageScale,int tailCopies) {
        ModelPart part = models.get(spec.id());
        if (part == null) return;
        if (hideHorns && "horns".equals(spec.slot())) return;
        if(wingMotion==dev.yucktheslime.tensurahearthwright.modules.race.flight.RacialFlightPolicy.Pose.GROUND)
            TraitModelRegistry.animate(spec,part,ticks,gliding);
        else TraitModelRegistry.animate(spec,part,ticks,gliding,wingMotion);
        pose.pushPose();
        if (anchor != null) anchor.translateAndRotate(pose);
        if (offset != null && (offset.dxPx() != 0f || offset.dyPx() != 0f || offset.dzPx() != 0f)) {
            pose.translate(offset.dxPx() / 16f, offset.dyPx() / 16f, offset.dzPx() / 16f);
        }
        var type = spec.pass().equals("translucent")
                ? RenderType.entityTranslucentCull(spec.texture())
                : RenderType.entityCutoutNoCull(spec.texture());
        if (spec.id().equals("slime_blob_core")) argb = slimeCoreColor(argb);
        // Scale each existing native root at its attachment pivot, not the whole player body.
        // Tail detail follows the same pivot and factor as its matching base model.
        var scaled=new java.util.ArrayList<ModelPart>();var original=new java.util.ArrayList<float[]>();
        if(stageScale!=1f){
            String[] roots=switch(spec.slot()){
                case "tail","tail_detail"->new String[]{"tail_0"};
                case "horns"->new String[]{"horn_r_0","horn_l_0","horn_c_0"};
                case "wings"->new String[]{"wing_r_0","wing_l_0"};
                case "ears"->new String[]{"ear_r","ear_l"};
                default->new String[0];
            };
            for(String root:roots)if(part.hasChild(root)){
                ModelPart child=part.getChild(root);
                scaled.add(child);original.add(new float[]{child.xScale,child.yScale,child.zScale});
                child.xScale*=stageScale;child.yScale*=stageScale;child.zScale*=stageScale;
            }
        }
        try{
            if(tailCopies>1&&part.hasChild("tail_0")){
                // Reuse the same original pixel mesh and color. Fan tails at their local
                // root pivot, not around the entire actor. Base and tip passes match.
                ModelPart tail=part.getChild("tail_0");
                float yaw=tail.yRot,pitch=tail.xRot,rootX=tail.x,rootY=tail.y;
                float xs=tail.xScale,ys=tail.yScale,zs=tail.zScale;
                try{
                    int n=Math.min(9,tailCopies);
                    // A compact fur fan: preserve full base tail on ordinary foxes, progressively
                    // thin the multiple tails and lift interior prongs. Every tip uses the
                    // identical transform; no copied color or independently animated tip.
                    float width=n<=3?.83f:n<=6?.62f:.48f;
                    int lower=n<=3?n:n==6?4:5;
                    for(int i=0;i<n;i++){
                        boolean upper=i>=lower;
                        int count=upper?n-lower:lower, index=upper?i-lower:i;
                        float f=count<=1?0:2f*index/(count-1)-1f,center=1f-Math.abs(f);
                        // Separate long, upright inner tails from wider, outward lower tails.
                        // The alternating root offsets form real distinct prongs, not extra bodies.
                        tail.yRot=yaw+f*(upper?.80f:1.33f);
                        tail.xRot=pitch+(upper?.95f:.10f)+(upper?.08f:.29f)*center;
                        tail.x=rootX+f*(upper?1.0f:1.7f);tail.y=rootY-(upper?.8f:0f);
                        tail.xScale=xs*width;tail.yScale=ys*width;
                        tail.zScale=zs*(upper?1.04f:.83f+center*.06f);
                        part.render(pose,buffers.getBuffer(type),light,overlay,argb);
                    }
                }finally{tail.yRot=yaw;tail.xRot=pitch;tail.x=rootX;tail.y=rootY;
                    tail.xScale=xs;tail.yScale=ys;tail.zScale=zs;}
            }else part.render(pose, buffers.getBuffer(type), light, overlay, argb);
        }
        finally{for(int i=0;i<scaled.size();i++){ModelPart child=scaled.get(i);float[] old=original.get(i);child.xScale=old[0];child.yScale=old[1];child.zScale=old[2];}pose.popPose();}
    }

    /** Grown dragonewt men stay lizard-headed and only gain wings. Women keep the human look with horns, wings and tail. */
    static List<String> dragonewtMen(List<String> ids) {
        if (!ids.contains("horns_dragon_swept") || !ids.contains("tail_dragon_scaled")) return ids;
        List<String> out = new java.util.ArrayList<>(List.of("crest_lizard_ridges", "face_lizard_eyes", "feet_lizard_webbed"));
        for (String id : ids) {
            var spec = TraitModelRegistry.specs().get(id);
            if (spec != null && !id.startsWith("horns_dragon_swept") && !List.of("hair", "gel", "ears", "beard", "markings").contains(spec.slot()) && !out.contains(id)) out.add(id);
        }
        if (!out.contains("wings_dragon_leathery")) out.add("wings_dragon_leathery");
        return out;
    }
}
