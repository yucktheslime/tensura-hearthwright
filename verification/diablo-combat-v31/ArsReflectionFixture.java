package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import java.util.List;

/** Native Ars 5.14.0 verification. Compile without a hard dependency; run with pinned real jar. */
final class ArsReflectionFixture {
    private ArsReflectionFixture(){}
    static String verify(ServerPlayer p){
        if(!net.neoforged.fml.ModList.get().isLoaded("ars_nouveau"))return "FAIL Ars optional fixture requires installed Ars";
        var oldMain=p.getMainHandItem().copy();var oldOff=p.getOffhandItem().copy();
        var priorSlow=p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        priorSlow=priorSlow==null?null:new MobEffectInstance(priorSlow);
        Mob caster=null;
        float original= p.getHealth();
        try {
            caster=EntityType.ZOMBIE.create(p.serverLevel());
            if(caster==null)return "FAIL Ars caster spawn";
            caster.moveTo(p.getX()+3,p.getY(),p.getZ(),0,0);
            caster.setNoAi(true);caster.setNoGravity(true);caster.setSilent(true);
            if(!p.serverLevel().addFreshEntity(caster))return "FAIL Ars caster not added";
            if(p.isCreative()||p.isSpectator()||p.isInvulnerable()||p.getAbilities().invulnerable||p.getHealth()<8)
                return "FAIL Ars requires susceptible survival holder";
            var data=io.github.manasmods.tensura.storage.TensuraStorages.getPlayerDataFrom(p);
            int dodge=data==null?-1:data.getDodgeInvulnerability();
            if(data!=null){data.setDodgeInvulnerability(0);data.markDirty();}
            try{
                // Control: remove both hand-ring slots. Fixture is not a production save.
                p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
                p.setItemSlot(EquipmentSlot.OFFHAND,ItemStack.EMPTY);
                if(CrossReverieReflection.equipped(p))return "FAIL Ars ringless control still equipped";
                p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                float before=p.getHealth(),enemy=caster.getHealth();
                p.invulnerableTime=0;caster.invulnerableTime=0;
                impact(p,caster);
                System.out.println("DIABLO_REFLECTION Ars ringOFF holder="+before+"->"+p.getHealth()
                    +" caster="+enemy+"->"+caster.getHealth()+" holderSlow="+p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN));
                if(p.getHealth()>=before||!p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                    ||caster.getHealth()!=enemy||caster.hasEffect(MobEffects.MOVEMENT_SLOWDOWN))
                    return "FAIL Ars native ringless Harm+Freeze did not apply solely to holder";
                p.setHealth(before);p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(ModItems.DEMON_LORDS_RING.get()));
                if(!CrossReverieReflection.equipped(p))return "FAIL Ars entitled ring offhand";
                p.invulnerableTime=0;caster.invulnerableTime=0;
                impact(p,caster);
                System.out.println("DIABLO_REFLECTION Ars ringON holder="+before+"->"+p.getHealth()
                    +" caster="+enemy+"->"+caster.getHealth()+" holderSlow="+p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                    +" casterSlow="+caster.hasEffect(MobEffects.MOVEMENT_SLOWDOWN));
                if(p.getHealth()!=before||p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                    ||caster.getHealth()>=enemy||!caster.hasEffect(MobEffects.MOVEMENT_SLOWDOWN))
                    return "FAIL Ars native reflected Harm+Freeze missing caster damage/status or leaked to wearer";
                return "PASS Ars actual native projectile Harm+Freeze ringless susceptibility and reflected caster damage+status";
            }finally{
                if(data!=null&&dodge>0){data.setDodgeInvulnerability(dodge);data.markDirty();}
            }
        }catch(ReflectiveOperationException|RuntimeException ex){
            return "FAIL native Ars fixture "+ex+" cause="+ex.getCause();
        }finally{
            if(caster!=null)caster.discard();
            if(p.isAlive())p.setHealth(original);
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if(priorSlow!=null)p.addEffect(priorSlow);
            p.setItemSlot(EquipmentSlot.MAINHAND,oldMain);p.setItemSlot(EquipmentSlot.OFFHAND,oldOff);
        }
    }
    private static void impact(ServerPlayer target,LivingEntity caster)throws ReflectiveOperationException{
        String api="com.hollingsworth.arsnouveau.api.spell.";
        String common="com.hollingsworth.arsnouveau.common.";
        Class<?> spell=Class.forName(api+"Spell");
        Class<?> ctx=Class.forName(api+"SpellContext");
        Class<?> resolver=Class.forName(api+"SpellResolver");
        Object projectileGlyph=Class.forName(common+"spell.method.MethodProjectile").getField("INSTANCE").get(null);
        Object harm=Class.forName(common+"spell.effect.EffectHarm").getField("INSTANCE").get(null);
        Object freeze=Class.forName(common+"spell.effect.EffectFreeze").getField("INSTANCE").get(null);
        Object recipe=spell.getConstructor(List.class).newInstance(List.of(projectileGlyph,harm,freeze));
        Object context=ctx.getMethod("fromEntity",spell,LivingEntity.class,ItemStack.class).invoke(null,recipe,caster,ItemStack.EMPTY);
        Object nativeResolver=resolver.getConstructor(ctx).newInstance(context);
        Class<?> projectile=Class.forName(common+"entity.EntityProjectileSpell");
        Entity entity=(Entity)projectile.getConstructor(Level.class,resolver).newInstance(target.serverLevel(),nativeResolver);
        entity.setPos(target.getX()+.3,target.getY()+1,target.getZ());
        if(!target.serverLevel().addFreshEntity(entity))throw new IllegalStateException("native projectile entity not added");
        try{
            // Native projectile hit method calls actual SpellResolver.onResolveEffect,
            // runs native glyph data/calculation, sends resolve particles, and removes projectile.
            var onHit=projectile.getDeclaredMethod("onHit",HitResult.class);onHit.setAccessible(true);
            onHit.invoke(entity,new EntityHitResult(target));
        }finally{entity.discard();}
    }
}
