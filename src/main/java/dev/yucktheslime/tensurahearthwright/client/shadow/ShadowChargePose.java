package dev.yucktheslime.tensurahearthwright.client.shadow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms;
import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Cosmetic-only one-time fifteen-tick raise, full overhead sweep, settle.
 * Renders the genuinely held blade; no item, ability, camera or entity mutation. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ShadowChargePose {
    private ShadowChargePose(){}
    public static final double LENGTH=15, RAISE=4, SWEPT=12;
    private static double clamp(double v){return Math.max(0,Math.min(1,v));}
    private static double ease(double v){v=clamp(v);return v*v*(3-2*v);}
    public static double arc(double time){return clamp((time-RAISE)/(SWEPT-RAISE));}
    private static double blend(double time){return ease(time/RAISE)*(1-ease((time-SWEPT)/(LENGTH-SWEPT)));}
    public static HumanoidArm bladeArm(Player p){
        if(ShadowArms.isBlade(p.getMainHandItem()))return p.getMainArm();
        if(ShadowArms.isBlade(p.getOffhandItem()))return p.getMainArm().getOpposite();
        return null;
    }
    private static double age(Player p){
        return ShadowGlow.flourishAge(p,Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
    }
    /** Native model pose and native item-in-hand layer use the same arm. */
    public static boolean applyModel(HumanoidModel<?> model, LivingEntity entity){
        if(!(entity instanceof Player p))return false;
        if(almighty(model,p))return true;
        HumanoidArm arm=bladeArm(p);double t=age(p);
        if(arm==null||t<0||t>=LENGTH)return false;
        apply(model,p,arm,t);
        return true;
    }
    /** The world buster: his arms hold the strings, then the ball over him, then the point, and then let go. Same arms for both player models. */
    private static boolean almighty(HumanoidModel<?> model, Player p){
        double[] a=ShadowStage.almighty(p,Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        if(a==null||a[4]<=0)return false;
        float k=(float)a[4];
        model.rightArm.xRot+=((float)a[0]-model.rightArm.xRot)*k;model.rightArm.yRot*=1-k;model.rightArm.zRot+=((float)a[1]-model.rightArm.zRot)*k;
        model.leftArm.xRot+=((float)a[2]-model.leftArm.xRot)*k;model.leftArm.yRot*=1-k;model.leftArm.zRot+=(-(float)a[3]-model.leftArm.zRot)*k;
        if(model instanceof PlayerModel<?> m){m.rightSleeve.copyFrom(model.rightArm);m.leftSleeve.copyFrom(model.leftArm);}
        return true;
    }
    private static void apply(HumanoidModel<?> model, Player p, HumanoidArm arm, double t){
        double b=blend(t), angle=2*Math.PI*arc(t), sign=arm==HumanoidArm.RIGHT?1:-1;
        ModelPart part=arm==HumanoidArm.RIGHT?model.rightArm:model.leftArm;
        // Raised arm axis circles around vertical, with the actual sword carried by the hand.
        // Absolute values are idempotent if a native MCA setupAnim invokes the superclass pose.
        part.xRot=(float)(b*(-Math.PI+.56*Math.cos(angle)));
        part.yRot=(float)(b*sign*.72*Math.sin(angle));
        part.zRot=(float)(b*sign*.56*Math.sin(angle));
        if(model instanceof PlayerModel<?> m){
            if(arm==HumanoidArm.RIGHT)m.rightSleeve.copyFrom(part);
            else m.leftSleeve.copyFrom(part);
        }
    }
    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event){
        var item=ModItems.SHADOW_SLIME_BLADE.get();
        if(event.isItemRegistered(item))return;
        event.registerItem(new IClientItemExtensions(){
            @Override public boolean applyForgeHandTransform(PoseStack stack,LocalPlayer p,HumanoidArm arm,ItemStack item,float partial,float equip,float swing){
                if(!ShadowArms.isBlade(item)||bladeArm(p)!=arm)return false;
                double t=ShadowGlow.flourishAge(p,partial);if(t<0||t>=LENGTH)return false;
                double b=blend(t), q=2*Math.PI*arc(t), sign=arm==HumanoidArm.RIGHT?1:-1;
                // Add a camera-relative sweep to this hand only. Vanilla draws the actual item and
                // provides its ordinary equip transform; no global camera or pose-stack mutation.
                stack.translate(sign*.30*b*Math.sin(q),.18*b*(1+.45*Math.cos(q)),0);
                stack.mulPose(Axis.ZP.rotationDegrees((float)(sign*70*b*Math.sin(q))));
                stack.mulPose(Axis.XP.rotationDegrees((float)(-64*b+20*b*Math.cos(q))));
                return false;
            }
        },item);
    }
}
