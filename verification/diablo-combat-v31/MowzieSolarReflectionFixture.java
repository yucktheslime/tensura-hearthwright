package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Native Mowzie 1.8.2 Sun's Blessing spell impact fixture. Only run in disposable test world. */
final class MowzieSolarReflectionFixture {
    private MowzieSolarReflectionFixture(){}
    static String verify(ServerPlayer p){
        if(!net.neoforged.fml.ModList.get().isLoaded("mowziesmobs"))return "FAIL Mowzie required for solar fixture";
        var oldMain=p.getMainHandItem().copy();var oldOff=p.getOffhandItem().copy();
        float playerHealth=p.getHealth();int oldFire=p.getRemainingFireTicks();Vec3 oldVelocity=p.getDeltaMovement();
        Mob caster=null;
        try {
            if(!p.isAlive()||p.isCreative()||p.isSpectator()||p.isInvulnerable()||p.getAbilities().invulnerable||p.getHealth()<10)
                return "FAIL Mowzie solar requires susceptible survival holder";
            caster=EntityType.ZOMBIE.create(p.serverLevel());
            if(caster==null)return "FAIL Mowzie solar caster spawn";
            caster.moveTo(p.getX()+8,p.getY(),p.getZ(),0,0);
            caster.setNoAi(true);caster.setNoGravity(true);caster.setSilent(true);
            if(!p.serverLevel().addFreshEntity(caster))return "FAIL Mowzie solar caster not added";
            var data=io.github.manasmods.tensura.storage.TensuraStorages.getPlayerDataFrom(p);
            int dodge=data==null?-1:data.getDodgeInvulnerability();
            if(data!=null){data.setDodgeInvulnerability(0);data.markDirty();}
            try{
                for(String kind:new String[]{"sunstrike","solar_beam","super_nova"}){
                    boolean ignite=!kind.equals("solar_beam");
                    for(boolean ring:new boolean[]{false,true}){
                        p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
                        p.setItemSlot(EquipmentSlot.OFFHAND,ring?new ItemStack(ModItems.DEMON_LORDS_RING.get()):ItemStack.EMPTY);
                        if(CrossReverieReflection.equipped(p)!=ring)return "FAIL Mowzie solar actual equipped state "+ring;
                        p.setHealth(playerHealth);caster.setHealth(caster.getMaxHealth());
                        p.clearFire();caster.clearFire();p.invulnerableTime=0;caster.invulnerableTime=0;
                        p.setDeltaMovement(Vec3.ZERO);caster.setDeltaMovement(Vec3.ZERO);
                        float hp=p.getHealth(),enemy=caster.getHealth();
                        impact(kind,p,caster);
                        System.out.println("DIABLO_REFLECTION Mowzie "+kind+" ring="+ring+" holder="+hp+"->"+p.getHealth()
                            +" caster="+enemy+"->"+caster.getHealth()+" holderFire="+p.isOnFire()+" casterFire="+caster.isOnFire());
                        if(!ring&&(p.getHealth()>=hp||caster.getHealth()!=enemy||caster.isOnFire()||(ignite&&!p.isOnFire())))
                            return "FAIL native "+kind+" ringless susceptibility";
                        if(ring&&(p.getHealth()!=hp||p.isOnFire()||caster.getHealth()>=enemy||(ignite&&!caster.isOnFire())))
                            return "FAIL native "+kind+" reflection health/fire";
                    }
                }
                return "PASS Mowzie native Sunstrike Solar Beam Supernova damage+ignition ringless and reflected controls";
            }finally{
                if(data!=null&&dodge>0){data.setDodgeInvulnerability(dodge);data.markDirty();}
            }
        }catch(ReflectiveOperationException|RuntimeException ex){
            return "FAIL native Mowzie solar fixture "+ex+" cause="+ex.getCause();
        }finally{
            if(caster!=null)caster.discard();
            if(p.isAlive())p.setHealth(playerHealth);
            p.setRemainingFireTicks(oldFire);p.setDeltaMovement(oldVelocity);
            p.setItemSlot(EquipmentSlot.MAINHAND,oldMain);
            p.setItemSlot(EquipmentSlot.OFFHAND,oldOff);
        }
    }
    private static void impact(String kind,ServerPlayer p,LivingEntity caster)throws ReflectiveOperationException{
        String namespace="com.bobmowzie.mowziesmobs.server.entity.effects.";
        var level=p.serverLevel();
        var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mowziesmobs:"+kind));
        if(type==null)throw new IllegalStateException("native spell entity type absent "+kind);
        Entity effect;
        if(kind.equals("sunstrike")){
            Class<?> c=Class.forName(namespace+"EntitySunstrike");
            effect=(Entity)c.getConstructor(EntityType.class,Level.class,LivingEntity.class,int.class,int.class,int.class)
                .newInstance(type,level,caster,(int)Math.floor(p.getX()),(int)Math.floor(p.getY())-1,(int)Math.floor(p.getZ()));
            try{
                // Actual two native hurt calls and actual ignition, no fabricated sources.
                c.getMethod("damageEntityLivingBaseNearby",double.class).invoke(effect,1.5d);
            }finally{effect.discard();}
            return;
        }
        if(kind.equals("solar_beam")){
            Class<?> c=Class.forName(namespace+"EntitySolarBeam");
            effect=(Entity)c.getConstructor(EntityType.class,Level.class,LivingEntity.class,double.class,double.class,double.class,float.class,float.class,int.class)
                .newInstance(type,level,caster,caster.getX(),p.getY()+.9,p.getZ(),(float)Math.PI,0f,40);
            effect.tickCount=21;
        }else{
            Class<?> c=Class.forName(namespace+"EntitySuperNova");
            effect=(Entity)c.getConstructor(EntityType.class,Level.class,LivingEntity.class,double.class,double.class,double.class)
                .newInstance(type,level,caster,p.getX(),p.getY(),p.getZ());
            effect.tickCount=36;
        }
        effect.xo=effect.getX();effect.yo=effect.getY();effect.zo=effect.getZ();
        if(!level.addFreshEntity(effect))throw new IllegalStateException("native spell entity not added "+kind);
        try{effect.tick();}finally{effect.discard();}
    }
}
