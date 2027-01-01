package dev.yucktheslime.tensurahearthwright.modules.weapons;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import java.util.Optional;

/** Optional, read-only APIs. No static link to either add-on, no new attachments. */
final class WeaponTraitCompat {
    private WeaponTraitCompat(){}
    static boolean affixed(ItemStack stack){
        if(!WeaponTraitConfig.get(WeaponTraitConfig.APOTHEOSIS)||!ModList.get().isLoaded("apotheosis"))return false;
        try {
            Class<?> helper=Class.forName("dev.shadowsoffire.apotheosis.affix.AffixHelper");
            return Boolean.TRUE.equals(helper.getMethod("hasAffixes",ItemStack.class).invoke(null,stack));
        } catch (Throwable ignored) {}
        for(var type:stack.getComponents().keySet()){
            var id=BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
            if(id!=null&&id.getNamespace().equals("apotheosis")&&id.getPath().equals("affixes"))return true;
        }
        return false;
    }
    static int hostility(LivingEntity e){
        if(!WeaponTraitConfig.get(WeaponTraitConfig.L2)||!ModList.get().isLoaded("l2hostility"))return 0;
        try{
            Class<?> misc=Class.forName("dev.xkmc.l2hostility.init.registrate.LHMiscs");
            Object val=misc.getField("MOB").get(null);
            Object holder=Class.forName("dev.xkmc.l2core.init.reg.simple.AttVal$CapVal").getMethod("type").invoke(val);
            var cap=Class.forName("dev.xkmc.l2core.capability.attachment.GeneralCapabilityHolder");
            Object result=cap.getMethod("getExisting",IAttachmentHolder.class).invoke(holder,e);
            if(!(result instanceof Optional<?> present)||present.isEmpty())return 0;
            Object data=present.get();
            Class<?> mobCap=Class.forName("dev.xkmc.l2hostility.content.capability.mob.MobTraitCap");
            if(!Boolean.TRUE.equals(mobCap.getMethod("isInitialized").invoke(data)))return 0;
            return Math.max(0,Math.min(10000,((Number)mobCap.getMethod("getLevel").invoke(data)).intValue()));
        }catch(Throwable ignored){return 0;}
    }
}
