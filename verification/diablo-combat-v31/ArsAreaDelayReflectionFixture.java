package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** Disposable proof of native Ars 5.14.0 entity-target area pulses and queued Delay.
 * No new production interception required if all controls pass. */
final class ArsAreaDelayReflectionFixture {
    private static final String API="com.hollingsworth.arsnouveau.api.";
    private static final String COMMON="com.hollingsworth.arsnouveau.common.";
    private ArsAreaDelayReflectionFixture(){}

    static String verify(ServerPlayer p){
        if(!net.neoforged.fml.ModList.get().isLoaded("ars_nouveau"))return "FAIL Ars area/delay fixture missing Ars";
        var oldMain=p.getMainHandItem().copy();var oldOff=p.getOffhandItem().copy();
        var priorSlow=p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        priorSlow=priorSlow==null?null:new MobEffectInstance(priorSlow);
        var originalVelocity=p.getDeltaMovement();
        float original=p.getHealth();Mob caster=null,bystander=null;
        try{
            if(!p.isAlive()||p.isCreative()||p.isSpectator()||p.isInvulnerable()||p.getAbilities().invulnerable||original<8)
                return "FAIL Ars area/delay requires susceptible survival holder";
            caster=spawn(p,p.getX()+8,p.getY(),p.getZ());
            bystander=spawn(p,p.getX(),p.getY(),p.getZ()+2);
            if(caster==null||bystander==null)return "FAIL Ars area fixture mobs not added";
            var data=io.github.manasmods.tensura.storage.TensuraStorages.getPlayerDataFrom(p);
            int dodge=data==null?-1:data.getDodgeInvulnerability();
            if(data!=null){data.setDodgeInvulnerability(0);data.markDirty();}
            try{
                for(String kind:List.of("Linger","Wall","Delay")){
                    boolean area=!kind.equals("Delay");
                    for(boolean ring:new boolean[]{false,true}){
                        p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
                        p.setItemSlot(EquipmentSlot.OFFHAND,ring?new ItemStack(ModItems.DEMON_LORDS_RING.get()):ItemStack.EMPTY);
                        if(CrossReverieReflection.equipped(p)!=ring)return "FAIL Ars area/delay actual ring state "+ring;
                        p.setHealth(original);caster.setHealth(caster.getMaxHealth());bystander.setHealth(bystander.getMaxHealth());
                        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);caster.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                        bystander.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                        p.invulnerableTime=0;caster.invulnerableTime=0;bystander.invulnerableTime=0;
                        float hp=p.getHealth(),enemy=caster.getHealth(),other=bystander.getHealth();
                        if(area)areaPulse(kind,p,caster);else delayedImpact(p,caster);
                        boolean pSlow=p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
                        boolean cSlow=caster.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
                        boolean otherSlow=bystander.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
                        System.out.println("DIABLO_REFLECTION Ars "+kind+" ring="+ring
                            +" holder="+hp+"->"+p.getHealth()+" caster="+enemy+"->"+caster.getHealth()
                            +" bystander="+other+"->"+bystander.getHealth()+" holderSlow="+pSlow
                            +" casterSlow="+cSlow+" bystanderSlow="+otherSlow);
                        if(area&&(bystander.getHealth()>=other||!otherSlow))return "FAIL Ars "+kind+" ordinary bystander native impact";
                        if(!area&&(bystander.getHealth()!=other||otherSlow))return "FAIL Ars Delay altered unrelated bystander";
                        if(!ring&&(p.getHealth()>=hp||!pSlow||caster.getHealth()!=enemy||cSlow))
                            return "FAIL Ars "+kind+" ringless susceptibility";
                        if(ring&&(p.getHealth()!=hp||pSlow||caster.getHealth()>=enemy||!cSlow))
                            return "FAIL Ars "+kind+" reflected damage/status";
                    }
                }
                return "PASS Ars native Linger Wall area pulse and queued Delay Harm+Freeze ringless/reflected controls";
            }finally{
                if(data!=null&&dodge>0){data.setDodgeInvulnerability(dodge);data.markDirty();}
            }
        }catch(ReflectiveOperationException|RuntimeException ex){
            return "FAIL native Ars area/delay fixture "+ex+" cause="+ex.getCause();
        }finally{
            if(caster!=null)caster.discard();if(bystander!=null)bystander.discard();
            if(p.isAlive())p.setHealth(original);
            p.setDeltaMovement(originalVelocity);
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if(priorSlow!=null)p.addEffect(priorSlow);
            p.setItemSlot(EquipmentSlot.MAINHAND,oldMain);p.setItemSlot(EquipmentSlot.OFFHAND,oldOff);
        }
    }

    private static Mob spawn(ServerPlayer p,double x,double y,double z){
        Mob mob=EntityType.ZOMBIE.create(p.serverLevel());
        if(mob==null)return null;
        mob.moveTo(x,y,z,0,0);mob.setNoAi(true);mob.setNoGravity(true);mob.setSilent(true);
        return p.serverLevel().addFreshEntity(mob)?mob:null;
    }

    private static Object resolver(LivingEntity caster,String special)throws ReflectiveOperationException{
        Class<?> spell=Class.forName(API+"spell.Spell");
        Class<?> ctx=Class.forName(API+"spell.SpellContext");
        Class<?> resolver=Class.forName(API+"spell.SpellResolver");
        Object projectile=Class.forName(COMMON+"spell.method.MethodProjectile").getField("INSTANCE").get(null);
        Object glyph=Class.forName(COMMON+"spell.effect.Effect"+special).getField("INSTANCE").get(null);
        Object harm=Class.forName(COMMON+"spell.effect.EffectHarm").getField("INSTANCE").get(null);
        Object freeze=Class.forName(COMMON+"spell.effect.EffectFreeze").getField("INSTANCE").get(null);
        Object recipe=spell.getConstructor(List.class).newInstance(List.of(projectile,glyph,harm,freeze));
        Object context=ctx.getMethod("fromEntity",spell,LivingEntity.class,ItemStack.class).invoke(null,recipe,caster,ItemStack.EMPTY);
        return resolver.getConstructor(ctx).newInstance(context);
    }

    private static void areaPulse(String kind,ServerPlayer p,LivingEntity caster)throws ReflectiveOperationException{
        Class<?> field=Class.forName(COMMON+"entity.Entity"+(kind.equals("Linger")?"Lingering":"Wall")+"Spell");
        var level=p.serverLevel();var bounds=new AABB(p.blockPosition()).inflate(6);
        List<Entity> before=level.getEntities((Entity)null,bounds,field::isInstance);
        List<Entity> newFields=new ArrayList<>();
        try{
            Object r=resolver(caster,kind);
            // Native initial block impact creates the persistent spell entity; direct ring
            // adapter sees BlockHitResult, and only the later actual area pulse targets p.
            r.getClass().getMethod("onResolveEffect",Level.class,HitResult.class)
                .invoke(r,level,new BlockHitResult(p.position(),Direction.UP,BlockPos.containing(p.position()),false));
            for(Entity e:level.getEntities((Entity)null,bounds,field::isInstance))if(!before.contains(e))newFields.add(e);
            if(newFields.size()!=1)throw new IllegalStateException("native "+kind+" field count "+newFields.size());
            Entity entity=newFields.get(0);
            if(kind.equals("Wall"))field.getMethod("setDirection",Direction.class).invoke(entity,Direction.NORTH);
            field.getMethod("setShouldFall",boolean.class).invoke(entity,false);
            // Native 5.14.0 castSpells builds an independent child context for each entity.
            // New field age is 0 and the real pulse schedule admits zero.
            field.getMethod("castSpells").invoke(entity);
        }finally{
            // Do not remove pre-existing fields, only the controlled fixture's new instance(s).
            for(Entity e:level.getEntities((Entity)null,bounds,field::isInstance))if(!before.contains(e))e.discard();
        }
    }

    @SuppressWarnings("unchecked")
    private static void delayedImpact(ServerPlayer p,LivingEntity caster)throws ReflectiveOperationException{
        Class<?> queue=Class.forName(API+"event.EventQueue");
        Class<?> eventType=Class.forName(API+"event.DelayedSpellEvent");
        Object serverQueue=queue.getMethod("getServerInstance").invoke(null);
        Field eventsField=queue.getDeclaredField("events");eventsField.setAccessible(true);
        List<Object> events=(List<Object>)eventsField.get(serverQueue);
        List<Object> before=new ArrayList<>(events),own=new ArrayList<>();
        float hp=p.getHealth(),enemy=caster.getHealth();
        try{
            Object r=resolver(caster,"Delay");
            Class<?> projectile=Class.forName(COMMON+"entity.EntityProjectileSpell");
            Entity entity=(Entity)projectile.getConstructor(Level.class,Class.forName(API+"spell.SpellResolver")).newInstance(p.serverLevel(),r);
            entity.setPos(p.getX()+.3,p.getY()+1,p.getZ());
            if(!p.serverLevel().addFreshEntity(entity))throw new IllegalStateException("native delayed projectile not added");
            try{
                var onHit=projectile.getDeclaredMethod("onHit",HitResult.class);onHit.setAccessible(true);
                onHit.invoke(entity,new EntityHitResult(p));
            }finally{entity.discard();}
            for(Object event:events)if(!before.contains(event))own.add(event);
            if(own.size()!=1||!eventType.isInstance(own.get(0)))throw new IllegalStateException("native Delay event count "+own.size());
            if(p.getHealth()!=hp||caster.getHealth()!=enemy||p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                ||caster.hasEffect(MobEffects.MOVEMENT_SLOWDOWN))throw new IllegalStateException("Delay resolved prematurely");
            Object event=own.get(0);
            int duration=eventType.getField("duration").getInt(event);
            if(duration<=0||duration>1200)throw new IllegalStateException("invalid native Delay duration "+duration);
            // Advance only this actual queued event, using native tick(true) and native duration.
            // No fabricated hit, forced damage, game-clock change, or unrelated queue execution.
            var tick=eventType.getMethod("tick",boolean.class);
            for(int i=0;i<duration;i++)tick.invoke(event,true);
            if(!Boolean.TRUE.equals(eventType.getMethod("isExpired").invoke(event)))
                throw new IllegalStateException("native Delay did not expire");
        }finally{
            // Remove only newly generated controlled Delay events to avoid a second future resolution.
            events.removeIf(e->!before.contains(e)&&eventType.isInstance(e));
        }
    }
}
