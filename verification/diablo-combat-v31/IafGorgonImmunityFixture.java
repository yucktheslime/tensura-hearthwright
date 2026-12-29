package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.List;

/** Disposable fixture only. Call verify(p) inside the existing entitled survival ring reflection fixture.
 * Must run with native pinned IAF 2.2.3; no production source dependencies on this test. */
final class IafGorgonImmunityFixture {
    private static final ResourceLocation GORGON=ResourceLocation.parse("iceandfire:gorgon");
    private static final ResourceLocation HEAD=ResourceLocation.parse("iceandfire:gorgon_head");
    private static final ResourceLocation STATUE=ResourceLocation.parse("iceandfire:stone_statue");
    private IafGorgonImmunityFixture(){}
    static String verify(ServerPlayer p) {
        if(!CrossReverieReflection.equipped(p))return "FAIL IAF native fixture ring not equipped";
        Vec3 start=p.position();
        AABB area=new AABB(start.add(-15,-5,-15),start.add(15,12,15));
        List<Entity> prior=statues(p,area);
        Mob gorgon=null,pig=null,attacker=null;
        try{
            var type=BuiltInRegistries.ENTITY_TYPE.get(GORGON);
            if(type==null)return "FAIL IAF Gorgon absent";
            gorgon=spawn(p,type,start.add(0,0,3));
            if(gorgon==null)return "FAIL IAF native Gorgon spawn";
            var uuid=p.getUUID();float hp=p.getHealth();
            p.invulnerableTime=0;
            gaze(gorgon,p);
            if(!p.isAlive()||p.isRemoved()||p.serverLevel().getEntity(uuid)!=p||p.getHealth()!=hp
                ||statues(p,area).size()!=prior.size())return "FAIL IAF gaze changed player or spawned statue";
            gorgon.discard();gorgon=null;
            attacker=spawn(p,EntityType.ZOMBIE,start.add(0,0,3));
            if(attacker==null)return "FAIL IAF head attacker fixture";
            head(attacker,p);
            if(!p.isAlive()||p.isRemoved()||p.serverLevel().getEntity(uuid)!=p||p.getHealth()!=hp
                ||statues(p,area).size()!=prior.size())return "FAIL IAF head changed player or spawned statue";
            attacker.discard();attacker=null;

            // Actual susceptible non-player controls verify both native paths otherwise petrify.
            pig=spawn(p,EntityType.PIG,start.add(8,0,0));
            gorgon=spawn(p,type,start.add(8,0,3));
            if(pig==null||gorgon==null)return "FAIL IAF gaze control spawns";
            gaze(gorgon,pig);
            if(!pig.isRemoved()||statues(p,area).size()!=prior.size()+1)
                return "FAIL IAF gaze positive control not petrified";
            gorgon.discard();gorgon=null;pig=null;
            clearNew(p,area,prior);

            pig=spawn(p,EntityType.PIG,start.add(8,0,0));
            attacker=spawn(p,EntityType.ZOMBIE,start.add(8,0,3));
            if(pig==null||attacker==null)return "FAIL IAF head control spawns";
            head(attacker,pig);
            if(!pig.isRemoved()||statues(p,area).size()!=prior.size()+1)
                return "FAIL IAF head positive control not petrified";
            return "PASS IAF actual Gorgon gaze and head ring immunity, original player unchanged/no statue, susceptible controls";
        }catch(ReflectiveOperationException|RuntimeException ex){
            return "FAIL IAF native fixture "+ex;
        }finally{
            if(gorgon!=null)gorgon.discard();if(pig!=null)pig.discard();if(attacker!=null)attacker.discard();
            clearNew(p,area,prior);
        }
    }
    private static Mob spawn(ServerPlayer p,EntityType<?> type,Vec3 position){
        Entity e=type.create(p.serverLevel());
        if(!(e instanceof Mob m))return null;
        m.moveTo(position.x,position.y,position.z,0,0);m.setNoAi(true);m.setNoGravity(true);
        m.setSilent(true);m.setPersistenceRequired();
        return p.serverLevel().addFreshEntity(m)?m:null;
    }
    private static void aim(LivingEntity actor,LivingEntity target){
        actor.lookAt(EntityAnchorArgument.Anchor.EYES,target.getEyePosition());
        actor.yRotO=actor.getYRot();actor.xRotO=actor.getXRot();
        actor.yHeadRot=actor.getYRot();actor.yHeadRotO=actor.getYRot();
    }
    private static void gaze(Mob gorgon,LivingEntity target) throws ReflectiveOperationException {
        gorgon.setTarget(target);aim(gorgon,target);aim(target,gorgon);
        Class<?> util=Class.forName("com.iafenvoy.iceandfire.entity.util.IafEntityUtil");
        Method looking=util.getMethod("isEntityLookingAt",LivingEntity.class,LivingEntity.class,double.class);
        if(!Boolean.TRUE.equals(looking.invoke(null,gorgon,target,.4))
            ||!Boolean.TRUE.equals(looking.invoke(null,target,gorgon,.4)))
            throw new IllegalStateException("Gorgon fixture mutual gaze not aligned");
        Class<?> type=gorgon.getClass();
        Object animation=type.getField("ANIMATION_SCARE").get(null);
        for(Method m:type.getMethods())if(m.getName().equals("setAnimation")&&m.getParameterCount()==1){
            m.invoke(gorgon,animation);break;
        }
        type.getMethod("setAnimationTick",int.class).invoke(gorgon,11);
        gorgon.aiStep();
    }
    private static void head(Mob attacker,LivingEntity target){
        aim(attacker,target);
        ItemStack stack=new ItemStack(BuiltInRegistries.ITEM.get(HEAD));
        stack.getItem().releaseUsing(stack,attacker.level(),attacker,71980);
    }
    private static List<Entity> statues(ServerPlayer p,AABB area){
        return p.serverLevel().getEntities((Entity)null,area,e->BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).equals(STATUE));
    }
    private static void clearNew(ServerPlayer p,AABB area,List<Entity> prior){
        statues(p,area).stream().filter(e->!prior.contains(e)).forEach(Entity::discard);
    }
}
