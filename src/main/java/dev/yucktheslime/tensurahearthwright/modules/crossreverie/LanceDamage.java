package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.fml.ModList;

/** Lance damage types looked up by ID, so a missing Tensura falls back to vanilla magic. */
final class LanceDamage {
    private LanceDamage(){}
    static final ResourceKey<DamageType> HOLY=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("tensura","holy_damage"));
    static final ResourceKey<DamageType> DARK=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("tensura","darkness_elemental"));
    static final ResourceKey<DamageType> TRUE=ResourceKey.create(Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","cross_reverie_true"));

    static DamageSource source(ServerLevel level,ServerPlayer p,ResourceKey<DamageType> key){
        var reg=level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        boolean tensura=ModList.get().isLoaded("tensura");
        var holder=(tensura||key==TRUE)?reg.getHolder(key):java.util.Optional.<net.minecraft.core.Holder.Reference<DamageType>>empty();
        DamageSource s=new DamageSource(holder.isPresent()?holder.get():reg.getHolderOrThrow(DamageTypes.MAGIC),p,p);
        if(tensura&&holder.isPresent()){
            try{Tensura.mark(s,key);}catch(LinkageError ignored){}
        }
        return s;
    }
    private static final class Tensura {
        static void mark(DamageSource s,ResourceKey<DamageType> key){
            if(!(s instanceof io.github.manasmods.tensura.damage.TensuraDamageSource t))return;
            if(key==HOLY)t.tensura$setElement(io.github.manasmods.tensura.ability.magic.Element.HOLY);
            else if(key==DARK)t.tensura$setElement(io.github.manasmods.tensura.ability.magic.Element.DARKNESS);
            else if(key==TRUE){t.tensura$setResistanceBypassLevel(1f);t.tensura$setBarrierBypassLevel(1f);}
        }
    }
}
