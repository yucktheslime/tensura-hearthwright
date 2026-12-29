package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Disposable real Ars 5.14.0 Explosion entity/packet-motion proof. Terrain KEEP for this test only. */
final class ArsExplosionReflectionFixture {
    private ArsExplosionReflectionFixture(){}
    static String verify(ServerPlayer p){
        if(!net.neoforged.fml.ModList.get().isLoaded("ars_nouveau"))return "FAIL Ars explosion fixture requires installed Ars";
        var oldMain=p.getMainHandItem().copy();var oldOff=p.getOffhandItem().copy();
        Vec3 oldVelocity=p.getDeltaMovement();float original=p.getHealth();
        Mob caster=null,bystander=null;
        try{
            if(!p.isAlive()||p.isCreative()||p.isSpectator()||p.isInvulnerable()||p.getAbilities().invulnerable||original<10)
                return "FAIL Ars explosion requires healthy susceptible survival holder";
            caster=spawn(p,p.getX()+8,p.getY(),p.getZ());
            bystander=spawn(p,p.getX()-1.5,p.getY(),p.getZ());
            if(caster==null||bystander==null)return "FAIL Ars explosion native targets not added";
            var data=io.github.manasmods.tensura.storage.TensuraStorages.getPlayerDataFrom(p);
            int dodge=data==null?-1:data.getDodgeInvulnerability();
            if(data!=null){data.setDodgeInvulnerability(0);data.markDirty();}
            try{
                for(int mode=0;mode<3;mode++){
                    boolean ring=mode!=0,protectedCaster=mode==2;
                    p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
                    p.setItemSlot(EquipmentSlot.OFFHAND,ring?new ItemStack(ModItems.DEMON_LORDS_RING.get()):ItemStack.EMPTY);
                    if(CrossReverieReflection.equipped(p)!=ring)return "FAIL Ars explosion actual ring state "+ring;
                    p.setHealth(original);caster.setHealth(caster.getMaxHealth());bystander.setHealth(bystander.getMaxHealth());
                    p.invulnerableTime=0;caster.invulnerableTime=0;bystander.invulnerableTime=0;
                    p.setDeltaMovement(Vec3.ZERO);caster.setDeltaMovement(Vec3.ZERO);bystander.setDeltaMovement(Vec3.ZERO);
                    // Protection controls change only the disposable caster, not wearer or real damage logic.
                    if(protectedCaster){
                        caster.setInvulnerable(true);
                        var resistance=caster.getAttribute(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE);
                        if(resistance==null)return "FAIL native caster explosion resistance attribute unavailable";
                        resistance.setBaseValue(1);
                    }
                    float hp=p.getHealth(),enemy=caster.getHealth(),other=bystander.getHealth();
                    Explosion blast=explode(p,caster);
                    boolean clientMotion=blast.getHitPlayers().containsKey(p);
                    double pMotion=p.getDeltaMovement().lengthSqr(),cMotion=caster.getDeltaMovement().lengthSqr(),bMotion=bystander.getDeltaMovement().lengthSqr();
                    System.out.println("DIABLO_REFLECTION Ars Explosion ring="+ring+" protectedCaster="+protectedCaster
                        +" wearer="+hp+"->"+p.getHealth()+" caster="+enemy+"->"+caster.getHealth()
                        +" bystander="+other+"->"+bystander.getHealth()+" wearerMotion="+pMotion
                        +" casterMotion="+cMotion+" bystanderMotion="+bMotion+" wearerClientMotion="+clientMotion);
                    if(bystander.getHealth()>=other||bMotion<=1e-8)return "FAIL Ars explosion ordinary bystander affected differently";
                    if(!ring&&(p.getHealth()>=hp||pMotion<=1e-8||!clientMotion||caster.getHealth()!=enemy||cMotion>1e-8))
                        return "FAIL native Ars explosion ringless damage/server/client impulse";
                    if(ring&&(p.getHealth()!=hp||pMotion>1e-8||clientMotion))
                        return "FAIL Ars explosion leaked wearer health or server/client impulse";
                    if(ring&&!protectedCaster&&(caster.getHealth()>=enemy||cMotion<=1e-8))
                        return "FAIL Ars explosion did not return native damage and motion";
                    if(protectedCaster&&(caster.getHealth()!=enemy||cMotion>1e-8))
                        return "FAIL Ars explosion ignored native caster health/knockback defenses";
                }
                return "PASS Ars native Explosion ringless/reflected damage, server/client motion, bystander and protected caster";
            }finally{
                if(data!=null&&dodge>0){data.setDodgeInvulnerability(dodge);data.markDirty();}
            }
        }catch(ReflectiveOperationException|RuntimeException ex){
            return "FAIL native Ars Explosion fixture "+ex+" cause="+ex.getCause();
        }finally{
            if(caster!=null)caster.discard();if(bystander!=null)bystander.discard();
            if(p.isAlive())p.setHealth(original);
            p.setDeltaMovement(oldVelocity);
            p.setItemSlot(EquipmentSlot.MAINHAND,oldMain);p.setItemSlot(EquipmentSlot.OFFHAND,oldOff);
        }
    }
    private static Mob spawn(ServerPlayer p,double x,double y,double z){
        Mob mob=EntityType.ZOMBIE.create(p.serverLevel());
        if(mob==null)return null;
        mob.moveTo(x,y,z,0,0);mob.setNoAi(true);mob.setNoGravity(true);mob.setSilent(true);
        return p.serverLevel().addFreshEntity(mob)?mob:null;
    }
    private static Explosion explode(ServerPlayer target,Entity originalCaster)throws ReflectiveOperationException{
        Class<?> c=Class.forName("com.hollingsworth.arsnouveau.common.spell.effect.EffectExplosion");
        Object instance=c.getField("INSTANCE").get(null);
        // Actual public native glyph explosion helper computes native damage, calls ANExplosion.explode,
        // native finalization and native ClientboundExplodePacket. KEEP protects disposable arena terrain.
        return (Explosion)c.getMethod("explode",Level.class,Entity.class,DamageSource.class,ExplosionDamageCalculator.class,
            double.class,double.class,double.class,float.class,boolean.class,Explosion.BlockInteraction.class,double.class)
            .invoke(instance,target.serverLevel(),originalCaster,null,null,target.getX()+.4,target.getY()+.7,target.getZ(),
                2f,false,Explosion.BlockInteraction.KEEP,0d);
    }
}
