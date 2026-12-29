package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Draws worn Cross Reverie relics on the wearer's own bone poses (vanilla and MCA). */
public final class CrossReverieCurioRenderer implements ICurioRenderer {
    private enum Mount { HORNS, CROWN, CREST, BAND, RING }
    private final Mount mount;
    private CrossReverieCurioRenderer(Mount mount){this.mount=mount;}

    public static void register(){
        CuriosRendererRegistry.register(ModItems.ABYSSAL_SINGULARITY_HORN.get(),()->new CrossReverieCurioRenderer(Mount.HORNS));
        CuriosRendererRegistry.register(ModItems.ASTROLABE_GEAR_CIRCLET.get(),()->new CrossReverieCurioRenderer(Mount.CROWN));
        CuriosRendererRegistry.register(ModItems.OBSIDIAN_STAR_SIGIL_CREST.get(),()->new CrossReverieCurioRenderer(Mount.CREST));
        CuriosRendererRegistry.register(ModItems.PRISMATIC_RUNE_BAND.get(),()->new CrossReverieCurioRenderer(Mount.BAND));
        CuriosRendererRegistry.register(ModItems.DEMON_LORDS_RING.get(),()->new CrossReverieCurioRenderer(Mount.RING));
    }

    public static boolean wearingHorns(LivingEntity e){
        var inv=CuriosApi.getCuriosInventory(e).orElse(null);
        if(inv==null)return false;
        return inv.findFirstCurio(ModItems.ABYSSAL_SINGULARITY_HORN.get()).map(r->{
            SlotContext s=r.slotContext();
            return inv.getStacksHandler(s.identifier()).map(h->h.getRenders().size()<=s.index()||h.getRenders().get(s.index())).orElse(true);
        }).orElse(false);
    }

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext slot, PoseStack pose,
            RenderLayerParent<T, M> parent, MultiBufferSource buffers, int light, float limb, float limbAmount,
            float partial, float age, float headYaw, float headPitch){
        LivingEntity e=slot.entity();
        if(e==null||e.isInvisible()||!(parent.getModel() instanceof HumanoidModel<?> model))return;
        boolean slim=model instanceof PlayerModel<?> && e instanceof AbstractClientPlayer p && p.getSkin().model()==PlayerSkin.Model.SLIM;
        float armX=slim?0.5f:1f;
        ModelPart bone=switch(mount){
            case HORNS,CROWN->model.head;
            case CREST->model.body;
            case BAND->model.leftArm;
            case RING->slot.index()%2==0?model.rightArm:model.leftArm;
        };
        pose.pushPose();
        try{
            bone.translateAndRotate(pose);
            boolean right=bone==model.rightArm;
            switch(mount){
                // Model space is y-down; -z is the face. Item models have their front at -z.
                case HORNS->{px(pose,0,-6.6f,-0.6f);flip(pose);scale(pose,1.18f);}
                case CROWN->{px(pose,0,-7.0f,0);flip(pose);}
                case CREST->{px(pose,0,4.0f,-2.6f);flip(pose);scale(pose,0.8f);}
                case BAND->{px(pose,armX,8.0f,0);flip(pose);float s=slim?0.95f:1.08f;pose.scale(s,1.6f,s);}
                case RING->{
                    px(pose,right?-armX:armX,9.4f,0);
                    flip(pose);
                    // Wrap the shank around the hand with the gem and bull horns facing out.
                    pose.mulPose(Axis.YP.rotationDegrees(right?90:-90));
                    pose.mulPose(Axis.XP.rotationDegrees(90));
                    float s=slim?1.05f:1.2f;
                    scale(pose,s);
                }
            }
            Minecraft.getInstance().getItemRenderer().renderStatic(e,stack,ItemDisplayContext.NONE,false,pose,buffers,e.level(),light,OverlayTexture.NO_OVERLAY,e.getId());
        }finally{pose.popPose();}
    }
    private static void px(PoseStack p,float x,float y,float z){p.translate(x/16f,y/16f,z/16f);}
    /** Turn item space (y up) into entity space while keeping the item front toward the face. */
    private static void flip(PoseStack p){p.mulPose(Axis.ZP.rotationDegrees(180));}
    private static void scale(PoseStack p,float s){p.scale(s,s,s);}
}
