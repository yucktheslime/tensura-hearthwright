package dev.yucktheslime.tensurahearthwright.modules.evolution;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/** Material-independent genuine equipped armor; clothing, vanity hats and elytra do not qualify. */
public final class DeathKnightArmorPolicy {
    public static final String ID = "ascension:death_knight";
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    private DeathKnightArmorPolicy(){}
    public static boolean allows(LivingEntity entity,String destination){
        return !ID.equals(destination) || complete(entity);
    }
    public static boolean complete(LivingEntity entity){return equippedCount(entity)==SLOTS.length;}
    public static int equippedCount(LivingEntity entity){
        if(entity==null)return 0;
        int count=0;
        for(EquipmentSlot slot:SLOTS){
            ItemStack stack=entity.getItemBySlot(slot);
            if(stack.isEmpty())continue;
            if(stack.getItem() instanceof ArmorItem item && item.getEquipmentSlot()==slot){count++;continue;}
            // NeoForge modded armor may use an equippable custom Item rather than ArmorItem.
            // Only a real positive armor attribute on the actual slot counts.
            boolean[] real={false};
            stack.forEachModifier(slot,(attribute,modifier)->{
                if(attribute.equals(Attributes.ARMOR)&&modifier.amount()>0)real[0]=true;
            });
            if(real[0])count++;
        }
        return count;
    }
}
