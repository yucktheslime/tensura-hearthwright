package local.hearthwright.probe;

import com.mojang.authlib.GameProfile;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;
import java.lang.reflect.Method;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class DragonNpcProbe {
    private static final String BASE="dev.yucktheslime.tensurahearthwright.";
    private static final class LoggingFake extends FakePlayer {
        LoggingFake(ServerLevel level, String name){super(level,new GameProfile(UUID.randomUUID(),name));}
        @Override public void displayClientMessage(net.minecraft.network.chat.Component c,boolean actionBar){log("fixture player message: "+c.getString());}
        @Override public void sendSystemMessage(net.minecraft.network.chat.Component c){log("fixture command feedback: "+c.getString());}
    }
    private static boolean fixes(){return Boolean.getBoolean("hearthwright.probe.dragonFixes");}
    private static void log(String s){System.out.println("[HEARTHWRIGHT_RUNTIME_TEST] "+s);}
    private static TrueDragonEntity dragon(GameTestHelper h, String kind, BlockPos p, boolean stationary){
        var d=ModEntities.TRUE_DRAGON.get().create(h.getLevel());
        h.assertTrue(d!=null,"dragon creation failed");d.configureSpecies(kind,false);position(h,d,p);d.setNoAi(stationary);
        h.assertTrue(h.getLevel().addFreshEntity(d),"dragon join failed");return d;
    }
    private static void raisedFloor(GameTestHelper h){
        // GameTest world is superflat with several ground layers ABOVE the structure's minimum Y.
        // Put a real 60x30 platform at relY=20, entirely above terrain and under open sky.
        for(int x=0;x<60;x++)for(int z=0;z<30;z++)h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x,20,z)),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
    }
    private static void position(GameTestHelper h,Entity e,BlockPos p){var a=h.absolutePos(p); e.setPos(a.getX()+.5,a.getY(),a.getZ()+.5);}
    private static Object call(String cls,String method,Class<?>[] types,Object... args){
        try{return Class.forName(BASE+cls).getMethod(method,types).invoke(null,args);}
        catch(ReflectiveOperationException ex){throw new IllegalStateException(cls+"."+method,ex);}
    }
    @GameTest(template="floor",timeoutTicks=100,batch="health_probe")
    public static void actualHealthRoundTrip(GameTestHelper h){
        var d=dragon(h,"storm",new BlockPos(6,1,6),true);float full=d.getMaxHealth();
        if(fixes()) h.assertTrue(Math.abs(full-20000f)<.1,"Expected actual 20k HP with AttributeFix; got "+full);
        else log("baseline Storm HP="+full);
        d.setHealth(full*.35f);UUID id=d.getUUID();CompoundTag state=d.saveWithoutId(new CompoundTag());
        d.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        var copy=ModEntities.TRUE_DRAGON.get().create(h.getLevel());copy.load(state);
        h.assertTrue(h.getLevel().addFreshEntity(copy),"Reload of same UUID failed");
        h.assertTrue(id.equals(copy.getUUID()),"UUID changed on actual unload/reload");
        h.assertTrue(Math.abs(copy.getHealth()/copy.getMaxHealth()-.35)<.001,"Health fraction changed after NBT reload");
        h.assertTrue(Math.abs(copy.getMaxHealth()-full)<.1,"Max health changed on NBT reload");
        log("actual AttributeFix health round-trip: "+copy.getHealth()+"/"+copy.getMaxHealth());copy.kill();h.succeed();
    }
    @GameTest(template="floor",timeoutTicks=100,batch="throne_probe")
    public static void lineageSeatDeathAndUnload(GameTestHelper h){
        if(!fixes()){log("baseline throne test skipped: no DragonThrones API expected");h.succeed();return;}
        var l=h.getLevel();var thrones="modules.dragon.DragonThrones";
        call(thrones,"leave",new Class<?>[]{ServerLevel.class,UUID.class},l,UUID.randomUUID());
        // Clear only test-world seat potentially retained by other explicit admin-spawn fixtures.
        Object table=call(thrones,"get",new Class<?>[]{ServerLevel.class},l);
        try {table.getClass().getMethod("clear",String.class).invoke(table,"storm");}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        var d=dragon(h,"storm",new BlockPos(6,1,6),true); UUID id=d.getUUID(); UUID duplicate=UUID.randomUUID();
        Class<?>[] types={ServerLevel.class,String.class,UUID.class};
        h.assertTrue(call(thrones,"takenBy",types,l,"storm",duplicate)!=null,"Duplicate lineage gate did not reject distinct UUID");
        h.assertTrue(call(thrones,"takenBy",types,l,"storm",id)==null,"Same identity was rejected");
        CompoundTag state=d.saveWithoutId(new CompoundTag());d.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        h.assertTrue(call(thrones,"takenBy",types,l,"storm",duplicate)!=null,"Unload released lineage seat");
        var restored=ModEntities.TRUE_DRAGON.get().create(l);restored.load(state);h.assertTrue(l.addFreshEntity(restored),"Reload failed");
        restored.setHumanoidForm(true);h.assertTrue(call(thrones,"takenBy",types,l,"storm",duplicate)!=null,"Transformation released lineage seat");
        restored.setHumanoidForm(false);restored.hurt(l.damageSources().genericKill(),Float.MAX_VALUE);
        h.runAfterDelay(2,()->{h.assertTrue(!restored.isAlive(),"Confirmed death fixture not dead");h.assertTrue(call(thrones,"takenBy",types,l,"storm",duplicate)==null,"Confirmed death did not release world seat");log("lineage seat survived unload, reload and form; released after actual death");h.succeed();});
    }
    @GameTest(template="flight_floor",timeoutTicks=850,batch="flight_probe")
    public static void activePursuitFlightAndLanding(GameTestHelper h){flight(h,"storm");}
    @GameTest(template="flight_floor",timeoutTicks=850,batch="flight_frost_probe")
    public static void frostPursuitFlightAndLanding(GameTestHelper h){flight(h,"frost");}
    @GameTest(template="flight_floor",timeoutTicks=850,batch="flight_scorch_probe")
    public static void scorchPursuitFlightAndLanding(GameTestHelper h){flight(h,"scorch");}
    @GameTest(template="flight_floor",timeoutTicks=850,batch="flight_elemental_probe")
    public static void elementalPursuitFlightAndLanding(GameTestHelper h){flight(h,"elemental");}
    @GameTest(template="flight_floor",timeoutTicks=850,batch="flight_wind_probe")
    public static void windPursuitFlightAndLanding(GameTestHelper h){flight(h,"elemental_wind");}
    @GameTest(template="flight_floor",timeoutTicks=850,batch="flight_earth_probe")
    public static void earthPursuitFlightAndLanding(GameTestHelper h){flight(h,"elemental_earth");}
    @GameTest(template="flight_floor",timeoutTicks=850,batch="flight_sky_probe")
    public static void skyPursuitFlightAndLanding(GameTestHelper h){flight(h,"elemental_sky");}
    @GameTest(template="flight_floor",timeoutTicks=850,batch="flight_water_probe")
    public static void waterPursuitFlightAndLanding(GameTestHelper h){flight(h,"elemental_water");}
    @GameTest(template="flight_floor",timeoutTicks=850,batch="flight_chaos_admin_probe")
    public static void chaosAdminPursuitFlightAndLanding(GameTestHelper h){flight(h,"chaos");}
    private static void flight(GameTestHelper h,String species){
        var l=h.getLevel();raisedFloor(h);
        var center=new net.minecraft.world.level.ChunkPos(h.absolutePos(new BlockPos(48,21,12)));
        // Native AI circles away from the small GameTest footprint. Keep that legitimate surrounding world ticking.
        java.util.List<net.minecraft.world.level.ChunkPos> added=new java.util.ArrayList<>();
        for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){
            var cp=new net.minecraft.world.level.ChunkPos(center.x+dx,center.z+dz);
            if(!l.getForcedChunks().contains(cp.toLong())){l.setChunkForced(cp.x,cp.z,true);added.add(cp);}
            l.getChunk(cp.x,cp.z);
        }
        var d=dragon(h,species,new BlockPos(8,21,12),false);h.assertTrue(d.getSpecies().equals(species),"Wrong configured dragon lineage");
        // Combat may legitimately choose human form for Self-Shapers. This flight-only fixture
        // explicitly represents a vessel-bound dragon with no corridor or vessel, so the actual AI
        // remains in the correct form instead of randomly testing form switching in this test.
        var formFacts=d.getPersistentData().getCompound("tensura_hearthwright:dragon_humanization_v1");formFacts.putString("aptitude","VESSEL_BOUND");d.getPersistentData().put("tensura_hearthwright:dragon_humanization_v1",formFacts);
        if(fixes())h.assertTrue(!(Boolean)call("modules.dragon.DragonHumanizationService","mayEnterHumanoid",new Class<?>[]{LivingEntity.class},d),"Flight fixture should be ineligible for humanoid form");
        var actor=new LoggingFake(l,"DragonTarget");position(h,actor,new BlockPos(48,21,12)); actor.setGameMode(GameType.SURVIVAL);
        l.addNewPlayer(actor); // official fake server fixture bypasses client-only login packets, not account access
        double[] min={40.0}, maxY={d.getY()};boolean[] saw=new boolean[4];int[] ticks={0};
        double floor=d.getY();
        h.onEachTick(()->{ticks[0]++; if(ticks[0]%50==0){log("flight sample species="+species+" t="+ticks[0]+" entityTicks="+d.tickCount+" pos="+d.position()+" velocity="+d.getDeltaMovement()+" clip="+d.getActiveClip()+" target="+(d.getTarget()!=null)+" airborne="+d.isAirborne()+" collision="+d.horizontalCollision+" grounded="+d.onGround()+" navDone="+d.getNavigation().isDone()+" roof="+l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,d.getBlockX(),d.getBlockZ())+" room="+l.noCollision(d,d.getBoundingBox().move(0,5,0).inflate(1,0,1)));}if(actor.isCreative()&&saw[1]&&!d.isAirborne()&&!d.isNoGravity()&&d.onGround())saw[3]=true;if(!actor.isCreative()){min[0]=Math.min(min[0],Math.sqrt(Math.pow(d.getX()-actor.getX(),2)+Math.pow(d.getZ()-actor.getZ(),2)));maxY[0]=Math.max(maxY[0],d.getY());saw[0]|=d.getTarget()==actor;saw[1]|=d.isAirborne();saw[2]|=d.isNoGravity();}});
        h.runAfterDelay(400,()->{actor.setGameMode(GameType.CREATIVE);d.setTarget(null);});
        h.runAfterDelay(750,()->{try{
            log("observed 40-block pursuit species="+species+": target="+saw[0]+" minHorizontal="+min[0]+" rise="+(maxY[0]-floor)+" airborne="+saw[1]+" gravityOff="+saw[2]+" finalGround="+d.onGround()+" finalGravityOff="+d.isNoGravity());
            if(fixes()) {h.assertTrue(saw[0],species+" failed to autonomously select survival target");h.assertTrue(min[0]<32,species+" never materially approached 40-block target");h.assertTrue(saw[1]&&saw[2]&&maxY[0]>floor+2,species+" never achieved actual flight");h.assertTrue(saw[3],species+" failed to land and restore gravity");}
            h.succeed();
        }finally{actor.remove(Entity.RemovalReason.DISCARDED);d.discard();for(var cp:added)l.setChunkForced(cp.x,cp.z,false);}});
    }
    @GameTest(template="flight_floor",timeoutTicks=160,batch="iaf_probe")
    public static void actualWyvernAscendPersonCommands(GameTestHelper h){
        if(!Boolean.getBoolean("hearthwright.probe.extraStack")){log("IAF skipped; optional stack absent");h.succeed();return;}
        var l=h.getLevel(); raisedFloor(h);var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("iceandfire:fire_dragon"));
        h.assertTrue(type!=null,"Actual Ice and Fire fire dragon absent");var e=(LivingEntity)type.create(l);h.assertTrue(e!=null,"Wyvern creation failed");position(h,e,new BlockPos(20,21,12));
        UUID id=e.getUUID();e.setOnGround(true);h.assertTrue(l.addFreshEntity(e),"Wyvern join failed");
        var asc="modules.dragon.IafWyvernAscension";var entityType=new Class<?>[]{LivingEntity.class};
        h.assertTrue(!(Boolean)call(asc,"permanentlyAscended",entityType,e),"Wild stage-one wyvern already ascended");
        call(asc,"observeStageFive",entityType,e);h.assertTrue(!(Boolean)call(asc,"tryCommitAscension",entityType,e),"Below-stage-five promotion was allowed");
        var actor=new LoggingFake(l,"WyvernCommand");position(h,actor,new BlockPos(20,21,12));
        h.runAfterDelay(5,()->{try{
            if(!fixes()){log("native IAF below-stage-five gate verified; candidate command test skipped");h.succeed();return;}
            var table=call("modules.dragon.DragonThrones","get",new Class<?>[]{ServerLevel.class},l);
            try{table.getClass().getMethod("clear",String.class).invoke(table,"scorch");}catch(ReflectiveOperationException x){throw new IllegalStateException(x);}
            e.setOnGround(true);var c=l.getServer().getCommands();var s=actor.createCommandSourceStack().withPermission(4);
            c.performPrefixedCommand(s,"hearthwright dragon ascend");
            if(!(Boolean)call(asc,"permanentlyAscended",entityType,e)){
                Object cause=call(asc,"ascendForTesting",entityType,e);
                log("IAF command retry diagnostic: "+cause+" grounded="+e.onGround()+" position="+e.position()+" dimensions="+e.getBbWidth()+"x"+e.getBbHeight());
                h.assertTrue(false,"Actual IAF /ascend failed: "+cause);
            }
            h.assertTrue(id.equals(e.getUUID())&&e.getType()==type,"IAF ascension changed entity UUID/type");
            c.performPrefixedCommand(s,"hearthwright dragon person");h.assertTrue((Boolean)call("modules.dragon.DragonLife","isPerson",entityType,e),"Actual IAF /person failed");
            CompoundTag saved=e.saveWithoutId(new CompoundTag());e.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);var copy=(LivingEntity)type.create(l);copy.load(saved);
            h.assertTrue(id.equals(copy.getUUID())&&copy.getType()==type&&(Boolean)call(asc,"permanentlyAscended",entityType,copy),"IAF identity/ascension not persisted");
            h.assertTrue((Boolean)call("modules.dragon.DragonLife","isPerson",entityType,copy),"IAF form not persisted");
            log("actual IAF CE stage gate, ascend/person commands and NBT identity verified");copy.discard();h.succeed();
        }finally{actor.remove(Entity.RemovalReason.DISCARDED);e.discard();}});
    }
    private static Object readNativeName(LivingEntity e){try{return readExistence(existence(e),"getName");}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}}
    private static Object existence(LivingEntity e) throws ReflectiveOperationException {
        return Class.forName("io.github.manasmods.tensura.storage.TensuraStorages").getMethod("getExistenceFrom",LivingEntity.class).invoke(null,e);
    }
    private static Object readExistence(Object state,String method) throws ReflectiveOperationException {
        return Class.forName("io.github.manasmods.tensura.storage.ep.IExistence").getMethod(method).invoke(state);
    }
    @SuppressWarnings("unchecked")
    private static void fund(FakePlayer p,double ep) throws ReflectiveOperationException {
        var attr=Class.forName("io.github.manasmods.tensura.registry.attribute.TensuraAttributes");
        for(String key:new String[]{"MAX_MAGICULE","MAX_AURA"}){
            var value=(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute>)attr.getField(key).get(null);
            p.getAttribute(value).setBaseValue(1000000.0);
        }
        var state=existence(p);var api=Class.forName("io.github.manasmods.tensura.storage.ep.IExistence");
        for(String key:new String[]{"setEP","setMagicule","setAura"})api.getMethod(key,double.class).invoke(state,ep);
        api.getMethod("markDirty").invoke(state);
    }
    @GameTest(template="floor",timeoutTicks=120,batch="tensura_naming_probe")
    @SuppressWarnings({"unchecked","rawtypes"})
    public static void actualNativeNamingAndRejectedCost(GameTestHelper h){
        if(!Boolean.getBoolean("hearthwright.probe.extraStack")){log("Tensura naming skipped: optional stack absent");h.succeed();return;}
        var l=h.getLevel(); var player=new LoggingFake(l,"NamingProbe");position(h,player,new BlockPos(6,1,6));player.setGameMode(GameType.SURVIVAL);
        String[] species={"goblin","orc","lizardman","slime","direwolf","goblin"};
        LivingEntity[] targets=new LivingEntity[species.length];
        try{
            for(int i=0;i<species.length;i++){
                var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("tensura:"+species[i]));
                h.assertTrue(type!=null,"Tensura entity registry missing "+species[i]);targets[i]=(LivingEntity)type.create(l);
                h.assertTrue(targets[i]!=null,"Tensura fixture creation failed "+species[i]);position(h,targets[i],new BlockPos(2+i,1,2));
                if(targets[i] instanceof net.minecraft.world.entity.Mob m){m.finalizeSpawn(l,l.getCurrentDifficultyAt(m.blockPosition()),net.minecraft.world.entity.MobSpawnType.COMMAND,null);m.setNoAi(true);}
                if(species[i].equals("slime") && targets[i].isRemoved()){
                    // Native finalizeSpawn may mark a slime removed (observed in the real 741496f9
                    // server run before addFreshEntity). Select a viable freshly finalized specimen;
                    // never clear the removal flag or bypass naming eligibility/cost.
                    int attempts=1;
                    while(targets[i].isRemoved() && attempts<32){
                        log("native slime fixture removed during initialization, reason="+targets[i].getRemovalReason()+" roll="+attempts);
                        targets[i]=(LivingEntity)type.create(l);
                        h.assertTrue(targets[i]!=null,"Tensura slime fixture recreation failed");
                        position(h,targets[i],new BlockPos(2+i,1,2));
                        var mob=(net.minecraft.world.entity.Mob)targets[i];
                        mob.finalizeSpawn(l,l.getCurrentDifficultyAt(mob.blockPosition()),net.minecraft.world.entity.MobSpawnType.COMMAND,null);
                        mob.setNoAi(true);attempts++;
                    }
                    h.assertTrue(!targets[i].isRemoved(),"No naturally initialized live slime after "+attempts+" attempts");
                    log("native slime fixture selected after "+attempts+" actual finalizeSpawn roll(s)");
                }
                if(species[i].equals("direwolf")) {
                   // Native alpha direwolf's canBeNamed rejects a stranger. Choose a normal naturally initialized
                   // pack member, never override native eligibility or fake committed name.
                   try {var isAlpha=targets[i].getClass().getMethod("isAlpha");int attempts=1;
                     while((Boolean)isAlpha.invoke(targets[i])&&attempts<32){
                       targets[i].discard();targets[i]=(LivingEntity)type.create(l);position(h,targets[i],new BlockPos(2+i,1,2));
                       var mob=(net.minecraft.world.entity.Mob)targets[i];mob.finalizeSpawn(l,l.getCurrentDifficultyAt(mob.blockPosition()),net.minecraft.world.entity.MobSpawnType.COMMAND,null);mob.setNoAi(true);attempts++;
                     }
                     h.assertTrue(!(Boolean)isAlpha.invoke(targets[i]),"No naturally finalized non-alpha direwolf after "+attempts+" attempts");
                     log("native direwolf fixture selected after "+attempts+" actual finalizeSpawn roll(s), isAlpha=false");
                   }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
                }
                h.assertTrue(l.addFreshEntity(targets[i]),"Tensura fixture join failed "+species[i]+" removal="+targets[i].getRemovalReason());targets[i].setHealth(Math.max(0.5f, targets[i].getMaxHealth()*.15f));
            }
            h.runAfterDelay(5,()->{try{
                Class<?> root=Class.forName("io.github.manasmods.tensura.network.c2s.RequestNamingMenuPacket"), type=Class.forName(root.getName()+"$NamingType");
                var naming=root.getMethod("name",LivingEntity.class,net.minecraft.server.level.ServerPlayer.class,type,String.class);
                var canName=Class.forName("io.github.manasmods.tensura.network.c2s.RequestNamingKeyPacket").getMethod("canName",net.minecraft.world.entity.player.Player.class,LivingEntity.class);
                Object low=Enum.valueOf((Class)type,"LOW");
                // Verify rejected expense reaches the true native event rather than merely failing initial eligibility.
                var events=Class.forName("io.github.manasmods.tensura.event.TensuraEntityEvents");var event=events.getField("NAMING_EVENT").get(null);var shape=Class.forName(events.getName()+"$NamingEvent");
                Object pass=Class.forName("dev.architectury.event.EventResult").getMethod("pass").invoke(null);boolean[] rejectedEvent={false};
                var observer=java.lang.reflect.Proxy.newProxyInstance(shape.getClassLoader(),new Class<?>[]{shape},(proxy,method,args)->{
                    if(method.getDeclaringClass()==Object.class)return switch(method.getName()){case "equals"->proxy==args[0];case "hashCode"->System.identityHashCode(proxy);default->"Naming cost test observer";};
                    if(args!=null&&args[0]==targets[5])rejectedEvent[0]=true;return pass;});
                Class.forName("dev.architectury.event.Event").getMethod("register",Object.class).invoke(event,observer);
                fund(player,0);h.assertTrue((Boolean)canName.invoke(null,player,targets[5]),"Rejected-cost fixture did not qualify for naming before cost");
                naming.invoke(null,targets[5],player,low,"RejectedProbe");h.assertTrue(rejectedEvent[0],"Actual native naming event did not fire on rejected cost fixture");
                h.assertTrue(readExistence(existence(targets[5]),"getName")==null,"Insufficient-resource naming unexpectedly committed");
                for(int i=0;i<5;i++){
                    fund(player,1000000);boolean eligible=(Boolean)canName.invoke(null,player,targets[i]);
                    log("native fixture eligibility "+species[i]+"="+eligible+" name="+readExistence(existence(targets[i]),"getName")+" alive="+targets[i].isAlive()+" hp="+targets[i].getHealth()+"/"+targets[i].getMaxHealth()+" summoner="+readExistence(existence(targets[i]),"getSummoner")+" summonedSecond="+readExistence(existence(targets[i]),"getSummonedSecond"));
                    h.assertTrue(eligible,"Native naming eligibility failed for "+species[i]);
                    naming.invoke(null,targets[i],player,low,"Probe"+species[i]);
                    h.assertTrue(("Probe"+species[i]).equals(readExistence(existence(targets[i]),"getName")),"Native name did not commit for "+species[i]);
                    h.assertTrue(player.getUUID().equals(readExistence(existence(targets[i]),"getPermanentOwner")),"Actual native owner not stored for "+species[i]);
                }
                h.runAfterDelay(3,()->{try{
                    var gate="modules.social.HumanoidSocialGate";var types=new Class<?>[]{LivingEntity.class};
                    for(int i=0;i<targets.length;i++){
                        if(i!=5)h.assertTrue(readNativeName(targets[i])!=null,"Native naming disappeared for "+species[i]);
                        boolean social=(Boolean)call(gate,"canUseHumanoidSocial",types,targets[i]);Object stage=call(gate,"getPromotionStage",types,targets[i]);
                        log("native naming species="+species[i]+" stage="+stage+" social="+social+(i==5?" rejected cost":""));
                        if(fixes()){
                            UUID remembered=(UUID)call("compat.learned.SpellLearningEvents","rememberedNamerOf",types,targets[i]);
                            h.assertTrue(i==5?remembered==null:player.getUUID().equals(remembered),"Incorrect committed-namer evidence for "+species[i]);
                            h.assertTrue(i<4?social:!social,"Incorrect humanoid social stage for "+species[i]);
                        }
                    }
                    log("Actual Tensura native naming callback and rejected-cost observation completed; no simulated naming write");h.succeed();
                }finally{for(var m:targets)m.discard();player.remove(Entity.RemovalReason.DISCARDED);}});
            }catch(ReflectiveOperationException ex){throw new IllegalStateException("Native naming API invocation",ex);}});
        }catch(RuntimeException ex){for(var m:targets)if(m!=null)m.discard();player.remove(Entity.RemovalReason.DISCARDED);throw ex;}
    }

    @GameTest(template="floor",timeoutTicks=120,batch="iron_server_registry_probe")
    public static void actualIronSafeServerLookupAndCast(GameTestHelper h){
        if(!Boolean.getBoolean("hearthwright.probe.extraStack")){log("Iron registry skipped: optional stack absent");h.succeed();return;}
        var bridge="compat.IronsSpellsBridge";
        for(String id:new String[]{"irons_spellbooks:firebolt","irons_spellbooks:icicle","irons_spellbooks:lightning_lance"}){
            h.assertTrue((Boolean)call(bridge,"isExactEnabled",new Class<?>[]{String.class},id),"Actual Iron native spell not discoverable: "+id);
            String school=(String)call(bridge,"spellSchool",new Class<?>[]{String.class},id);
            h.assertTrue(!school.isBlank(),"Actual Iron native school missing: "+id);
            log("actual server safe registry spell="+id+" school="+school);
        }
        h.assertTrue(!(Boolean)call(bridge,"isExactEnabled",new Class<?>[]{String.class},"irons_spellbooks:nonexistent_probe"),"Nonexistent spell enabled");
        // A direct low-level bridge cast on a real living mod mob; not a claim that social learning selected it autonomously.
        var l=h.getLevel();var ty=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("tensura:goblin"));
        var caster=(net.minecraft.world.entity.Mob)ty.create(l);position(h,caster,new BlockPos(4,1,6));caster.finalizeSpawn(l,l.getCurrentDifficultyAt(caster.blockPosition()),net.minecraft.world.entity.MobSpawnType.COMMAND,null);caster.setNoAi(true);h.assertTrue(l.addFreshEntity(caster),"Cast fixture could not join");
        var victim=h.spawn(net.minecraft.world.entity.EntityType.SHEEP,new BlockPos(8,1,6));victim.setNoAi(true);caster.setTarget(victim);
        try{
            var attr=Class.forName("io.github.manasmods.tensura.registry.attribute.TensuraAttributes");
            for(String key:new String[]{"MAX_MAGICULE","MAX_AURA"}){
                @SuppressWarnings("unchecked") var value=(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute>)attr.getField(key).get(null);
                caster.getAttribute(value).setBaseValue(1000000.0);
            }
            Object st=existence(caster);Class<?> api=Class.forName("io.github.manasmods.tensura.storage.ep.IExistence");for(String key:new String[]{"setEP","setMagicule","setAura"})api.getMethod(key,double.class).invoke(st,1000000.0);api.getMethod("markDirty").invoke(st);
            double before=((Number)readExistence(st,"getMagicule")).doubleValue();
            double epBefore=((Number)readExistence(st,"getEP")).doubleValue();
            boolean cast=(Boolean)call(bridge,"tryCastExactSpell",new Class<?>[]{LivingEntity.class,LivingEntity.class,String.class,int.class},caster,victim,"irons_spellbooks:firebolt",1);
            double after=((Number)readExistence(st,"getMagicule")).doubleValue(); double epAfter=((Number)readExistence(st,"getEP")).doubleValue();
            var nearby=l.getEntities((Entity)null,caster.getBoundingBox().inflate(10),e->BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("irons_spellbooks"));
            log("actual Iron firebolt direct mob bridge cast="+cast+" native energy "+before+"→"+after+" / EP "+epBefore+"→"+epAfter+" spawned="+nearby.stream().map(e->BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString()).toList());
            h.assertTrue(cast,"Actual native Iron cast did not commit");h.assertTrue(!nearby.isEmpty(),"No actual Iron projectile/entity produced by cast");h.assertTrue(after<before||epAfter<epBefore,"Native cast never spent real energy");
            nearby.forEach(Entity::discard);h.succeed();
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Native magicule fixture",e);}finally{caster.discard();victim.discard();}
    }

    @GameTest(template="flight_floor",timeoutTicks=120,batch="egg_registry_probe")
    public static void actualVariantEggRegistryAndUseGate(GameTestHelper h){
        String[] labels={"storm","frost","scorch","elemental","wind","earth","sky","water"};
        String[] species={"storm","frost","scorch","elemental","elemental_wind","elemental_earth","elemental_sky","elemental_water"};
        for(int i=0;i<labels.length;i++){
            for(String kind:new String[]{"true_dragon","hatchling"}){
                String id="tensura_hearthwright:"+labels[i]+"_"+kind+"_spawn_egg";
                var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
                h.assertTrue(item instanceof dev.yucktheslime.tensurahearthwright.item.DragonVariantSpawnEggItem,"Missing actual registered variant egg "+id);
                var egg=(dev.yucktheslime.tensurahearthwright.item.DragonVariantSpawnEggItem)item;
                h.assertTrue(egg.getVariantId().equals(species[i])&&egg.getKind().name().equals(kind.toUpperCase(java.util.Locale.ROOT)),"Wrong mapped lineage or type "+id);
                log("actual item registry "+id+" => "+egg.getKind()+"/"+egg.getVariantId());
            }
        }
        for(String kind:new String[]{"cave_drake","gale_wyvern","marsh_drake"}){
            String id="tensura_hearthwright:"+kind+"_spawn_egg";var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            h.assertTrue(item instanceof dev.yucktheslime.tensurahearthwright.item.DragonVariantSpawnEggItem,"Missing actual lesser dragon egg "+id);
            var egg=(dev.yucktheslime.tensurahearthwright.item.DragonVariantSpawnEggItem)item;
            h.assertTrue(egg.getVariantId().equals(kind)&&egg.getKind().name().equals("SECONDARY_DRAGON"),"Wrong lesser egg binding "+id);
            log("actual item registry "+id+" => "+egg.getKind()+"/"+egg.getVariantId());
        }
        // An explicit vanilla-style item use on a real block, not a spawnVariant helper; verify duplicate guard.
        var l=h.getLevel();raisedFloor(h);var table=call("modules.dragon.DragonThrones","get",new Class<?>[]{ServerLevel.class},l);
        try{table.getClass().getMethod("clear",String.class).invoke(table,"elemental_wind");}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        var actor=new LoggingFake(l,"EggRegistryProbe");position(h,actor,new BlockPos(20,21,12));actor.setGameMode(GameType.SURVIVAL);
        var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse("tensura_hearthwright:wind_true_dragon_spawn_egg"));actor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,new net.minecraft.world.item.ItemStack(item,2));
        var pos=h.absolutePos(new BlockPos(20,20,12));
        var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),net.minecraft.core.Direction.UP,pos,false);
        var ctx=new net.minecraft.world.item.context.UseOnContext(actor,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
        h.assertTrue(item.useOn(ctx).consumesAction(),"First Wind true-dragon egg use did not spawn");
        var found=l.getEntitiesOfClass(TrueDragonEntity.class,actor.getBoundingBox().inflate(10),d->d.getSpecies().equals("elemental_wind"));
        h.assertTrue(found.size()==1,"Actual egg spawned wrong lineage or quantity");
        h.assertTrue(actor.getMainHandItem().getCount()==1,"First survival egg was not consumed");
        h.assertTrue(item.useOn(ctx)==net.minecraft.world.InteractionResult.FAIL,"Normal second Wind egg did not respect occupied lineage seat");
        h.assertTrue(actor.getMainHandItem().getCount()==1,"Denied duplicate consumed egg");
        found.getFirst().hurt(l.damageSources().genericKill(),Float.MAX_VALUE);
        h.runAfterDelay(2,()->{try{
            h.assertTrue(!found.getFirst().isAlive(),"Egg spawn actual dragon death was not confirmed");
            h.assertTrue(item.useOn(ctx).consumesAction(),"Egg could not spawn after confirmed death released seat");
            h.assertTrue(actor.getMainHandItem().isEmpty(),"Second egg should be consumed after successful post-death spawn");
            l.getEntitiesOfClass(TrueDragonEntity.class,actor.getBoundingBox().inflate(10),d->d.getSpecies().equals("elemental_wind")).forEach(Entity::discard);
            log("Actual Wind egg right-click: correct registered lineage, duplicate rejected without consuming, death opens seat");h.succeed();
        }finally{actor.remove(Entity.RemovalReason.DISCARDED);}});
    }

    @GameTest(template="flight_floor",timeoutTicks=1000,batch="autonomous_form_probe")
    public static void actualAutonomousCombatFormShift(GameTestHelper h){
        if(!fixes()){h.succeed();return;}
        var l=h.getLevel();raisedFloor(h);
        // A legitimate covered arena where the dragon can fight on foot rather than circling into the air.
        for(int x=0;x<60;x++)for(int z=0;z<30;z++)l.setBlockAndUpdate(h.absolutePos(new BlockPos(x,32,z)),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        var d=dragon(h,"chaos",new BlockPos(8,21,12),false);
        call("modules.dragon.DragonHumanizationService","letShapeItself",new Class<?>[]{LivingEntity.class},d);
        h.assertTrue((Boolean)call("modules.dragon.DragonHumanizationService","mayEnterHumanoid",new Class<?>[]{LivingEntity.class},d),"Self-shaper fixture eligible gate did not bind");
        UUID identity=d.getUUID();var actor=new LoggingFake(l,"FormTarget");position(h,actor,new BlockPos(26,21,12));actor.setGameMode(GameType.SURVIVAL);l.addNewPlayer(actor);
        boolean[] saw={false,false,false};int[] ticks={0},first={-1},last={-1};
        h.onEachTick(()->{ticks[0]++;if(d.getTarget()==actor)saw[0]=true;
            if(d.isHumanoidForm()&&!saw[1]){saw[1]=true;first[0]=ticks[0];d.setHealth(d.getMaxHealth()*.25f);log("actual combat self-shaper chose humanoid t="+first[0]+"; fixture applies low health 25% to test tactical return");}
            if(saw[1]&&!d.isHumanoidForm()&&!saw[2]){saw[2]=true;last[0]=ticks[0];}
        });
        h.runAfterDelay(950,()->{try{log("actual combat autonomous form shift target="+saw[0]+" humanoid="+saw[1]+" t="+first[0]+" low-health return="+saw[2]+" t="+last[0]);
            h.assertTrue(saw[0]&&saw[1]&&saw[2],"Self-shaping combat did not complete both tactical forms");h.assertTrue(identity.equals(d.getUUID()),"Combat transformation changed UUID");h.succeed();
        }finally{actor.remove(Entity.RemovalReason.DISCARDED);d.discard();}});
    }

}
