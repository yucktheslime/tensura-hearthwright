package dev.yucktheslime.tensurahearthwright.modules.dragon.water;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.KingdomCompatBridge;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.MineColoniesBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.*;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.DragonHits;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;
import java.util.function.DoubleSupplier;

/** One actual Water True Dragon may guard a nearby ocean horde. No generated replacement, teleport,
 * chunk ticket, forced chunk access, player targeting, or broad destructive attack. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class OceanGuardian {
    public static final String KEY="hearthwright_ocean_guardian_v1";
    static final int SCAN=48, COHORT=32, MAX_ENCOUNTERS=256;
    static final long COOLDOWN=12000, DUTY_LIMIT=2400, WITHDRAW_LIMIT=600;
    private static final int DORMANT=0,DUTY=1,WITHDRAW=2;
    private OceanGuardian(){}

    record Encounter(String dimension, long center, long until, boolean present, List<UUID> members){}
    public static final class Ledger extends SavedData {
        private final List<Encounter> entries=new ArrayList<>();
        public static Ledger get(ServerLevel l){return l.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(Ledger::new,Ledger::load,null),"hearthwright_ocean_guardian_encounters");}
        private int nearby(ServerLevel l,BlockPos p,int radius) {
            String dim=l.dimension().location().toString();
            for(int i=0;i<entries.size();i++){Encounter e=entries.get(i);if(e.dimension.equals(dim)&&flatDistance(p,BlockPos.of(e.center))<=radius*radius)return i;}
            return -1;
        }
        // One encounter/roll until the same area is observed dispersed and its cooldown expires.
        boolean roll(ServerLevel l,BlockPos p,List<UUID> members,DoubleSupplier random){
            long now=l.getServer().overworld().getGameTime();int i=nearby(l,p,72);
            // A moving cohort of the same entities cannot repeatedly roll across region boundaries.
            for(int k=0;k<entries.size();k++){
                Encounter e=entries.get(k);
                if(e.dimension.equals(l.dimension().location().toString())&&OceanGuardianRules.sameCohort(e.members,members)){
                    i=k;break;
                }
            }
            if(i>=0){
                Encounter e=entries.get(i);
                if(!OceanGuardianRules.canRearm(e.present,now,e.until)||OceanGuardianRules.sameCohort(e.members,members)){
                    if(!e.present||e.center!=p.asLong()||!e.members.equals(members)){
                        var tracked=new LinkedHashSet<UUID>(members);tracked.addAll(e.members);
                        entries.set(i,new Encounter(e.dimension,p.asLong(),e.until,true,tracked.stream().limit(OceanGuardianRules.MEMBERS).toList()));setDirty();
                    }
                    return false;
                }
                entries.remove(i);
            }
            if(entries.size()>=MAX_ENCOUNTERS){
                entries.removeIf(e->!e.present&&now>=e.until);
                if(entries.size()>=MAX_ENCOUNTERS)return false;
            }
            entries.add(new Encounter(l.dimension().location().toString(),p.asLong(),now+COOLDOWN,true,List.copyOf(members)));setDirty();
            return OceanGuardianRules.success(random.getAsDouble());
        }
        void absent(ServerLevel l,BlockPos p){
            int i=nearby(l,p,24);if(i<0)return;Encounter e=entries.get(i);
            if(e.present){entries.set(i,new Encounter(e.dimension,e.center,e.until,false,e.members));setDirty();}
        }
        @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider lookup){
            ListTag list=new ListTag();for(Encounter e:entries){CompoundTag v=new CompoundTag();v.putString("dimension",e.dimension);v.putLong("center",e.center);v.putLong("until",e.until);v.putBoolean("present",e.present);ListTag ids=new ListTag();for(UUID id:e.members){CompoundTag member=new CompoundTag();member.putUUID("id",id);ids.add(member);}v.put("members",ids);list.add(v);}t.put("encounters",list);return t;
        }
        public static Ledger load(CompoundTag t,HolderLookup.Provider lookup){
            Ledger out=new Ledger();ListTag list=t.getList("encounters",Tag.TAG_COMPOUND);
            for(int i=0;i<Math.min(list.size(),MAX_ENCOUNTERS);i++){CompoundTag v=list.getCompound(i);ListTag ids=v.getList("members",Tag.TAG_COMPOUND);ArrayList<UUID> members=new ArrayList<>();for(int j=0;j<Math.min(ids.size(),OceanGuardianRules.MEMBERS);j++){CompoundTag member=ids.getCompound(j);if(member.hasUUID("id"))members.add(member.getUUID("id"));}out.entries.add(new Encounter(v.getString("dimension"),v.getLong("center"),v.getLong("until"),v.getBoolean("present"),List.copyOf(members)));}return out;
        }
    }
    private static double flatDistance(BlockPos a,BlockPos b){double x=(double)a.getX()-b.getX(),z=(double)a.getZ()-b.getZ();return x*x+z*z;}
    public static boolean managed(TrueDragonEntity d){return WaterDragon.is(d)&&d.getPersistentData().contains(KEY)&&!d.isPactBound()&&DragonHumanizationService.owner(d)==null;}
    public static boolean hidden(TrueDragonEntity d){return managed(d)&&d.getPersistentData().getCompound(KEY).getInt("phase")==DORMANT&&d.isInvisible();}
    /** Managed ocean duty directs bites by a private validated prey UUID, not Mob.getTarget().
     * Cancel native retaliation/target-selector acquisition before other mods can observe a player,
     * allied creature or rival as an attack target. Ordinary and newly bonded dragons are unchanged. */
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void preventNativeTarget(LivingChangeTargetEvent event){
        if(event.getEntity() instanceof TrueDragonEntity d && d.level() instanceof ServerLevel
            && managed(d) && event.getNewAboutToBeSetTarget()!=null)event.setCanceled(true);
    }

    private static boolean ocean(ServerLevel l,BlockPos p){return l.hasChunkAt(p)&&l.getBiome(p).is(BiomeTags.IS_OCEAN);}
    private static boolean watery(ServerLevel l,BlockPos p){return ocean(l,p)&&l.getFluidState(p).is(FluidTags.WATER);}
    private static boolean protectedTarget(LivingEntity e){
        if(e==null||!e.isAlive()||e instanceof Player||e instanceof TrueDragonEntity||e.isSpectator()
            ||e instanceof OwnableEntity o&&o.getOwnerUUID()!=null||e instanceof TamableAnimal t&&t.isTame()
            ||McaBridge.isMcaVillager(e)||MineColoniesBridge.isColonyCitizen(e)||TensuraBridge.protectedGuardTarget(e))return true;
        return IafWyvernAscension.isIafWyvern(e)&&(IafWyvernAscension.permanentlyAscended(e)||IafWyvernAscension.realOwner(e)!=null);
    }
    public static boolean eligible(ServerLevel l,LivingEntity e){
        if(protectedTarget(e)||e.level()!=l||!ocean(l,e.blockPosition()))return false;
        if(IafWyvernAscension.isIafWyvern(e)){
            // Wild CE dragon alone does not declare a war. Airborne ocean intruder must actually be attacking.
            if(e.isInWater())return IafSoftAccess.aliveDragon(e);
            return IafSoftAccess.aliveDragon(e)&&IafSoftAccess.flying(e)&&e instanceof Mob mob&&mob.getTarget()!=null
                &&mob.getTarget().isAlive()&&ocean(l,mob.getTarget().blockPosition())&&e.distanceToSqr(mob.getTarget())<=48*48;
        }
        return (e instanceof Enemy||WaterDragon.isSerpent(e))&&e.isInWater()&&watery(l,e.blockPosition());
    }
    private static boolean domainClear(ServerLevel l,BlockPos p,TrueDragonEntity me){
        int radius=SuperPatchConfig.OCEAN_GUARDIAN_DOMAIN_RADIUS.get();
        if(!DragonThrones.outsideOtherDomains(l,p,WaterDragon.SPECIES,radius))return false;
        // Also detect currently loaded legacy duplicates / as-yet unrecorded ascended CE dragons.
        return l.getEntitiesOfClass(LivingEntity.class,new AABB(p).inflate(radius,Math.min(radius,96),radius),
            e->e!=me&&e.isAlive()&&(e instanceof TrueDragonEntity||IafWyvernAscension.permanentlyAscended(e))).isEmpty();
    }
    private static List<LivingEntity> horde(ServerLevel l,Vec3 at,int radius){
        return l.getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(radius,24,radius),e->eligible(l,e)&&e.position().distanceToSqr(at)<=radius*radius);
    }
    @SubscribeEvent public static void survey(ServerTickEvent.Post ev){
        var s=ev.getServer();long now=s.overworld().getGameTime();if(now%100!=0||!SuperPatchConfig.BOSS_AI_ENABLED.get())return;
        List<ServerPlayer> players=s.getPlayerList().getPlayers();if(players.isEmpty())return;
        int start=(int)Math.floorMod(now/100*2,players.size());
        for(int k=0;k<Math.min(2,players.size());k++){ServerPlayer p=players.get((start+k)%players.size());if(!p.isSpectator()&&p.level() instanceof ServerLevel l)observe(l,p.position(),()->l.getRandom().nextDouble());}
    }
    /** Same production entry point from the scheduler; supplied random is exactly one draw per eligible cohort. */
    public static boolean observe(ServerLevel l,Vec3 at,double random){return observe(l,at,()->random);}
    private static boolean observe(ServerLevel l,Vec3 at,DoubleSupplier random){
        if(!SuperPatchConfig.BOSS_AI_ENABLED.get())return false;
        List<LivingEntity> candidates=horde(l,at,SCAN);
        Ledger ledger=Ledger.get(l);
        if(!OceanGuardianRules.qualifies(candidates.size())){ledger.absent(l,BlockPos.containing(at));return false;}
        candidates.sort(Comparator.comparingDouble(e->e.position().distanceToSqr(at)));
        LivingEntity center=null;List<UUID> members=List.of();
        for(int i=0;i<Math.min(12,candidates.size());i++){
            LivingEntity a=candidates.get(i);
            List<LivingEntity> group=candidates.stream().filter(e->e.distanceToSqr(a)<=COHORT*COHORT).toList();
            if(OceanGuardianRules.qualifies(group.size())){center=a;members=group.stream().map(Entity::getUUID).limit(OceanGuardianRules.MEMBERS).toList();break;}
        }
        if(center==null){ledger.absent(l,BlockPos.containing(at));return false;}
        BlockPos origin=center.blockPosition();
        DragonThrones.Seat seat=DragonThrones.get(l).seats().get(WaterDragon.SPECIES);
        TrueDragonEntity existing=seat==null?null:l.getEntity(seat.id()) instanceof TrueDragonEntity d?d:null;
        if(seat!=null&&(existing==null||!managed(existing)||!existing.isAlive()||existing.distanceToSqr(center)>96*96
            ||!l.isPositionEntityTicking(existing.blockPosition())||existing.getPersistentData().getCompound(KEY).getInt("phase")!=DORMANT||existing.isVehicle()||existing.isLeashed()))return false;
        if(!domainClear(l,origin,existing))return false;
        Vec3 spawn=existing==null?waterSpot(l,origin,existing,14,24):existing.position();
        if(spawn==null||!ledger.roll(l,origin,members,random))return false;
        TrueDragonEntity guardian=existing;
        if(guardian==null){
            // Explicitly respect the water seat even if the broader test-only uniqueness config is off.
            if(DragonThrones.get(l).seats().containsKey(WaterDragon.SPECIES))return false;
            guardian=ModEntities.TRUE_DRAGON.get().create(l);if(guardian==null)return false;
            guardian.configureSpecies(WaterDragon.SPECIES,false);guardian.moveTo(spawn.x,spawn.y,spawn.z,0,0);guardian.setPersistenceRequired();
            if(!tickingBox(l,guardian.getBoundingBox())||!l.noCollision(guardian,guardian.getBoundingBox()))return false;
            CompoundTag state=new CompoundTag();state.putInt("phase",DORMANT);state.putLong("roost",BlockPos.containing(spawn).asLong());
            guardian.getPersistentData().put(KEY,state);
            if(!l.addFreshEntity(guardian)){DragonThrones.leave(l,guardian.getUUID());return false;}
            DragonThrones.claim(l,WaterDragon.SPECIES,guardian);
        }
        if(guardian.isHumanoidForm()&&!DragonHumanizationService.changeByItself(guardian,false))return false;
        CompoundTag state=guardian.getPersistentData().getCompound(KEY);
        state.putInt("phase",DUTY);state.putLong("center",origin.asLong());state.putLong("until",l.getGameTime()+DUTY_LIMIT);
        state.remove("prey");state.remove("biteAt");state.remove("withdraw");
        guardian.getPersistentData().put(KEY,state);guardian.setInvisible(false);
        guardian.setTarget(null);guardian.setNoGravity(true);guardian.getNavigation().stop();
        l.playSound(null,guardian.blockPosition(),SoundEvents.ENDER_DRAGON_GROWL,SoundSource.HOSTILE,4f,.8f);
        l.sendParticles(ParticleTypes.SPLASH,guardian.getX(),guardian.getY()+1,guardian.getZ(),30,1.5,.6,1.5,.03);
        return true;
    }
    private static Vec3 waterSpot(ServerLevel l,BlockPos center,TrueDragonEntity d,int r1,int r2){
        for(int radius:new int[]{r1,r2})for(int i=0;i<8;i++){
            double a=i*Math.PI/4;BlockPos p=center.offset((int)Math.round(Math.cos(a)*radius),0,(int)Math.round(Math.sin(a)*radius));
            for(int y:new int[]{0,-3,3,-6,6,l.getSeaLevel()-1-p.getY(),l.getSeaLevel()-4-p.getY()}){BlockPos q=p.offset(0,y,0);
                if(!watery(l,q)||!l.isPositionEntityTicking(q)||!DragonThrones.outsideOtherDomains(l,q,WaterDragon.SPECIES,SuperPatchConfig.OCEAN_GUARDIAN_DOMAIN_RADIUS.get()))continue;
                Vec3 dest=Vec3.atBottomCenterOf(q);
                if((d==null||tickingBox(l,d.getBoundingBox().move(dest.subtract(d.position())))&&l.noCollision(d,d.getBoundingBox().move(dest.subtract(d.position()))))&&domainClear(l,q,d))return dest;
            }
        }
        return null;
    }
    private static boolean validPrey(ServerLevel l,TrueDragonEntity d,LivingEntity e,BlockPos center){
        return e!=null&&eligible(l,e)&&!KingdomCompatBridge.areAllied(d,e)&&!d.isAlliedTo(e)
            &&e.position().distanceToSqr(Vec3.atCenterOf(center))<=SCAN*SCAN
            &&DragonThrones.outsideOtherDomains(l,e.blockPosition(),WaterDragon.SPECIES,SuperPatchConfig.OCEAN_GUARDIAN_DOMAIN_RADIUS.get());
    }
    private static void withdraw(ServerLevel l,TrueDragonEntity d,CompoundTag state,BlockPos center){
        state.putInt("phase",WITHDRAW);state.putLong("until",l.getGameTime()+WITHDRAW_LIMIT);state.remove("prey");state.remove("biteAt");
        BlockPos roost=BlockPos.of(state.getLong("roost"));
        Vec3 spot=watery(l,roost)&&l.isPositionEntityTicking(roost)&&domainClear(l,roost,d)&&flatDistance(roost,center)>=24*24?Vec3.atBottomCenterOf(roost):waterSpot(l,center,d,32,40);
        state.putLong("withdraw",spot==null?d.blockPosition().asLong():BlockPos.containing(spot).asLong());
        d.setActiveClip("swim",20);
    }
    private static void hide(ServerLevel l,TrueDragonEntity d,CompoundTag state){
        // Same actual dragon remains in the world save and still owns its seat; can be discovered
        // and reactivated only while its real entity is loaded. No discard/respawn or teleport.
        state.putInt("phase",DORMANT);state.remove("prey");state.remove("biteAt");state.remove("withdraw");
        d.setTarget(null);d.setDeltaMovement(Vec3.ZERO);d.setAirborne(false);d.setNoGravity(true);
        d.setInvisible(true);d.setActiveClip("idle",10);
    }
    private static boolean tickingBox(ServerLevel l,AABB b){
        for(double x:new double[]{b.minX,b.maxX})for(double z:new double[]{b.minZ,b.maxZ}){
            BlockPos p=BlockPos.containing(x,b.minY,z);if(!l.hasChunkAt(p)||!l.isPositionEntityTicking(p))return false;
        }
        return true;
    }
    private static void steer(ServerLevel l,TrueDragonEntity d,Vec3 to){
        Vec3 offset=to.subtract(d.position());Vec3 v=d.getDeltaMovement().scale(.72).add(offset.normalize().scale(.28*.65));
        BlockPos next=BlockPos.containing(d.position().add(v.scale(3)));
        if(!l.hasChunkAt(next)||!l.isPositionEntityTicking(next)||!DragonThrones.outsideOtherDomains(l,next,WaterDragon.SPECIES,SuperPatchConfig.OCEAN_GUARDIAN_DOMAIN_RADIUS.get())
            ||!tickingBox(l,d.getBoundingBox().move(v))||!l.noCollision(d,d.getBoundingBox().move(v))){d.setDeltaMovement(Vec3.ZERO);return;}
        d.setDeltaMovement(v);d.hasImpulse=true;d.setNoGravity(true);d.fallDistance=0;
        d.setAirborne(!d.isInWater());if(d.tickCount%10==0)d.setActiveClip(d.isInWater()?"swim":"flight",12);
        face(d,v);
    }
    private static void face(TrueDragonEntity d,Vec3 direction){
        if(direction.horizontalDistanceSqr()<=.005)return;
        float wanted=(float)Math.toDegrees(Math.atan2(-direction.x,direction.z));
        float yaw=net.minecraft.util.Mth.approachDegrees(d.getYRot(),wanted,14);
        d.setYRot(yaw);d.setYBodyRot(yaw);d.setYHeadRot(yaw);
    }
    /** Called by native dragon tick before any ordinary tactical combat selection. */
    public static boolean tick(ServerLevel l,TrueDragonEntity d){
        if(!WaterDragon.is(d)||!d.getPersistentData().contains(KEY))return false;
        if(!managed(d)){d.getPersistentData().remove(KEY);d.setInvisible(false);d.setNoGravity(false);return false;}
        CompoundTag state=d.getPersistentData().getCompound(KEY);int phase=state.getInt("phase");
        d.setTarget(null);d.getNavigation().stop();d.setAirSupply(d.getMaxAirSupply());
        if(d.isVehicle()||d.isLeashed()){d.setInvisible(false);d.setNoGravity(false);return true;}
        if(phase==DORMANT){d.setDeltaMovement(Vec3.ZERO);d.setNoGravity(true);d.setInvisible(true);return true;}
        long now=l.getGameTime();BlockPos center=BlockPos.of(state.getLong("center"));
        if(phase==WITHDRAW){
            Vec3 to=Vec3.atBottomCenterOf(BlockPos.of(state.getLong("withdraw")));
            if(now>=state.getLong("until")||d.position().distanceToSqr(to)<4||!DragonThrones.outsideOtherDomains(l,d.blockPosition(),WaterDragon.SPECIES,SuperPatchConfig.OCEAN_GUARDIAN_DOMAIN_RADIUS.get())){hide(l,d,state);return true;}
            steer(l,d,to);return true;
        }
        if(!SuperPatchConfig.BOSS_AI_ENABLED.get()||now>=state.getLong("until")||!DragonThrones.outsideOtherDomains(l,d.blockPosition(),WaterDragon.SPECIES,SuperPatchConfig.OCEAN_GUARDIAN_DOMAIN_RADIUS.get())
            ||(d.tickCount+d.getId())%20==0&&!domainClear(l,d.blockPosition(),d)){
            withdraw(l,d,state,center);return true;
        }
        Entity saved=state.hasUUID("prey")?l.getEntity(state.getUUID("prey")):null;
        LivingEntity prey=saved instanceof LivingEntity victim?victim:null;
        if(!validPrey(l,d,prey,center)){
            state.remove("prey");state.remove("biteAt");
            if((d.tickCount+d.getId())%10!=0)return true;
            prey=horde(l,Vec3.atCenterOf(center),SCAN).stream().filter(e->validPrey(l,d,e,center))
                .min(Comparator.comparingDouble(d::distanceToSqr)).orElse(null);
            if(prey==null){withdraw(l,d,state,center);return true;}
            state.putUUID("prey",prey.getUUID());
        }
        Vec3 target=prey.position().add(0,Math.min(1,prey.getBbHeight()*.4),0);
        double reach=3+d.getBbWidth()*.5+prey.getBbWidth()*.5;
        if(d.distanceToSqr(prey)>reach*reach){state.remove("biteAt");steer(l,d,target);return true;}
        d.setDeltaMovement(d.getDeltaMovement().scale(.25));d.setNoGravity(true);face(d,target.subtract(d.position()));
        if(!state.contains("biteAt")){state.putLong("biteAt",now+11);d.setActiveClip("bite_lunge",24);return true;}
        if(now>=state.getLong("biteAt")){
            if(validPrey(l,d,prey,center)&&DragonHits.canHit(d,prey)&&d.distanceToSqr(prey)<=reach*reach&&d.hasLineOfSight(prey)){
                float damage=(float)Math.max(12,d.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE));
                prey.hurt(DragonHits.source(d,d),damage);
                l.sendParticles(ParticleTypes.SPLASH,prey.getX(),prey.getY()+.5,prey.getZ(),12,.6,.3,.6,.02);
                l.playSound(null,prey.blockPosition(),SoundEvents.EVOKER_FANGS_ATTACK,SoundSource.HOSTILE,1.5f,.8f);
            }
            state.putLong("biteAt",now+30);d.setActiveClip("bite_lunge",24);
        }
        return true;
    }
}
