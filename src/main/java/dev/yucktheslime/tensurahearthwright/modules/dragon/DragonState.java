package dev.yucktheslime.tensurahearthwright.modules.dragon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationRules.*;

public final class DragonState {
    private DragonState(){}
    public static final String KEY="tensura_hearthwright:dragon_humanization_v1";
    static final String CLIENT="tensura_hearthwright:dragon_humanization_visual_v1";
    public static final String TRUE_DRAGON="tensura_hearthwright:true_dragon";
    public static String id(LivingEntity e){return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();}
    public static Species species(LivingEntity e){return DragonHumanizationRules.species(id(e));}
    public static boolean isNativeTrueDragon(LivingEntity e){return TRUE_DRAGON.equals(id(e));}
    public static CompoundTag read(LivingEntity e){return e.getPersistentData().getCompound(KEY);}
    public static void write(LivingEntity e,CompoundTag t){if(!e.level().isClientSide)e.getPersistentData().put(KEY,t);}
    public static CompoundTag visual(LivingEntity e){return e.getPersistentData().getCompound(CLIENT);}
    public static Ascension ascension(LivingEntity e){
        try{return Ascension.valueOf(read(e).getString("ascension"));}catch(IllegalArgumentException ex){return Ascension.UNROLLED;}
    }
    public static Aptitude aptitude(LivingEntity e){
        try{return Aptitude.valueOf(read(e).getString("aptitude"));}catch(IllegalArgumentException ex){return null;}
    }
}
