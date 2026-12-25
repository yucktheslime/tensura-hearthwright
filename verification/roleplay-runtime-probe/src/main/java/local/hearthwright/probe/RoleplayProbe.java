package local.hearthwright.probe;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.routing.*;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryCatalog;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.McaAddonRoleplayBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.NativePatrolPublication;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import com.mojang.authlib.GameProfile;
import net.neoforged.neoforge.common.util.FakePlayer;
@Mod("hearthwright_runtime_probe")
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class RoleplayProbe {
    @GameTest(template="floor",timeoutTicks=120)
    public static void nativeStoryResourcesAndCommands(GameTestHelper helper){
        helper.assertTrue(QuestsLink.ready(),"MCA Quests native story adapter not registered");
        helper.assertTrue(StoryCatalog.all().size()==7,"Expected 7 runtime story scripts");
        for(String id:new String[]{"goblin_names","gilded_scale","border_ransom","midnight_wake","captains_return","ironclad_toll_bridge","metal_slime_smugglers"}){
            helper.assertTrue(StoryCatalog.get(id)!=null,"Story missing "+id);
            try {
                var cls=Class.forName("dev.otectus.mcaquests.quest.situation.QuestDefinitions");
                var resolved=(java.util.Optional<?>)cls.getMethod("resolve",ResourceLocation.class).invoke(null,ResourceLocation.parse("tensura_hearthwright:"+id));
                helper.assertTrue(resolved.isPresent(),"Native add-on refused quest "+id);
            }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        }
        var root=helper.getLevel().getServer().getCommands().getDispatcher().getRoot();
        helper.assertTrue(root.getChild("hearthwright_story")!=null,"Story command missing");
        helper.assertTrue(root.getChild("hearthwright_event_routes")!=null,"Encounter command missing");
        helper.assertTrue(NativeEncounterRouting.registered("mca:male_villager"),"MCA registry not present");
        helper.assertTrue(!NativeEncounterRouting.registered("mowziesmobs:umvuthi"),"Unexpected optional mod present");
        try{
            var routing=WorldEventRouting.bundled();
            helper.assertTrue(routing.routeCount()==272,"Routing resources not loaded");
            helper.assertTrue(routing.lookup("mowziesmobs:umvuthi",NativeEncounterRouting::registered).status()==WorldEventRouting.Status.DORMANT_MOD_ABSENT,"Missing mod not dormant");
            helper.assertTrue(routing.lookup("tensura_hearthwright:true_dragon",NativeEncounterRouting::registered).status()==WorldEventRouting.Status.CANDIDATE,"Registered True Dragon route not found");
        }catch(java.io.IOException ex){throw new IllegalStateException(ex);}
        helper.succeed();
    }
    @GameTest(template="floor",timeoutTicks=160)
    public static void actualNativeDeathEvidence(GameTestHelper helper){
        var level=helper.getLevel();
        var id=ResourceLocation.parse("born_in_chaos_v1:fallen_chaos_knight");
        helper.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(id),"Pinned Born in Chaos boss ID absent");
        var entity=BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
        helper.assertTrue(entity instanceof LivingEntity,"Native boss fixture not living");
        var boss=(LivingEntity)entity;
        if(boss instanceof Mob mob)mob.setNoAi(true);
        var pos=helper.absolutePos(new BlockPos(4,1,4));boss.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5);
        helper.assertTrue(level.addFreshEntity(boss),"Could not add actual boss fixture");
        var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"RouteProbe"));
        try{
            player.setPos(pos.getX(),pos.getY(),pos.getZ()+2);
            boss.hurt(level.damageSources().playerAttack(player),100000f);
            helper.assertTrue(!boss.isAlive(),"Fixture boss did not die from actual damage");
            var ledger=EncounterEvidenceData.get(level);
            helper.assertTrue(ledger.recent().stream().anyMatch(x->x.entity().equals(boss.getUUID())&&x.player().equals(player.getUUID())&&x.entityType().equals(id.toString())),"Actual native boss death was not recorded");
            var sheep=helper.spawn(EntityType.SHEEP,new BlockPos(2,1,2));
            sheep.hurt(level.damageSources().playerAttack(player),100000f);
            helper.assertTrue(ledger.recent().stream().noneMatch(x->x.entity().equals(sheep.getUUID())),"Ordinary sheep death polluted evidence");
            helper.succeed();
        }finally{boss.discard();player.discard();}
    }
    @GameTest(template="floor",timeoutTicks=400,batch="village_probe")
    public static void actualMcaVillageOpportunity(GameTestHelper helper){
        var level=helper.getLevel();
        try{
            // Real in-world enclosed home, not just a villager spawned in a field.
            for(int x=1;x<=7;x++)for(int z=1;z<=7;z++)for(int y=0;y<=4;y++){
                if(y==0||y==4||x==1||x==7||z==1||z==7)
                    level.setBlockAndUpdate(helper.absolutePos(new BlockPos(x,y,z)),Blocks.OAK_PLANKS.defaultBlockState());
                else level.setBlockAndUpdate(helper.absolutePos(new BlockPos(x,y,z)),Blocks.AIR.defaultBlockState());
            }
            var door=helper.absolutePos(new BlockPos(4,1,1));
            level.setBlockAndUpdate(door,Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER));
            level.setBlockAndUpdate(door.above(),Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
            var bed=helper.absolutePos(new BlockPos(3,1,4));
            level.setBlockAndUpdate(bed,Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST).setValue(BedBlock.PART,BedPart.FOOT));
            level.setBlockAndUpdate(bed.east(),Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST).setValue(BedBlock.PART,BedPart.HEAD));
            var cls=Class.forName("net.conczin.mca.server.world.data.VillageManager");
            var manager=cls.getMethod("get",net.minecraft.server.level.ServerLevel.class).invoke(null,level);
            var result=cls.getMethod("processBuilding",BlockPos.class).invoke(manager,bed);
            System.out.println("[ROLEPLAY_VILLAGE_TEST] native building scan: "+result);
            var entity=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
            helper.assertTrue(entity instanceof AgeableMob,"MCA resident fixture missing");
            var npc=(AgeableMob)entity;
            npc.setAge(0);
            var pos=helper.absolutePos(new BlockPos(4,1,3));npc.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5);
            helper.assertTrue(level.addFreshEntity(npc),"MCA resident could not be added");
            npc.getBrain().setMemory(MemoryModuleType.HOME,GlobalPos.of(level.dimension(),bed.east()));
            var residency=npc.getClass().getMethod("getResidency").invoke(npc);
            residency.getClass().getMethod("seekHome").invoke(residency);
            var home=(java.util.Optional<?>)residency.getClass().getMethod("getHomeVillage").invoke(residency);
            helper.assertTrue(home.isPresent(),"Native fixture did not create recognized MCA home village");
            var publication=McaAddonRoleplayBridge.publishPatrolRequest(level,npc);
            helper.assertTrue(publication.accepted(),"Watch patrol native circumstance not accepted: "+publication);
            helper.runAfterDelay(220,()->{
                try {
                    var api=Class.forName("dev.otectus.mcaquests.api.narrative.NarrativeApi");
                    var all=(java.util.List<?>)api.getMethod("availableOpportunities",net.minecraft.server.MinecraftServer.class).invoke(null,level.getServer());
                    Object found=null;
                    for(Object row:all)if(row.getClass().getMethod("questDefinitionId").invoke(row).toString().equals("tensura_hearthwright:watch_patrol")
                        &&npc.getUUID().equals(row.getClass().getMethod("giverNpcUuid").invoke(row)))found=row;
                    helper.assertTrue(found!=null,"Native opportunity not created for the actual resident");
                    var opportunity=(UUID)found.getClass().getMethod("opportunityId").invoke(found);
                    var player=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"QuestProbe"));
                    try{
                        player.setPos(npc.getX(),npc.getY(),npc.getZ()+1);
                        var managerType=Class.forName("dev.otectus.mcaquests.quest.QuestManager");
                        var playerType=net.minecraft.server.level.ServerPlayer.class;
                        boolean accepted=Boolean.TRUE.equals(managerType.getMethod("acceptOpportunity",playerType,UUID.class).invoke(null,player,opportunity));
                        helper.assertTrue(accepted,"Native quest did not accept the opportunity for test player");
                        var questId=ResourceLocation.parse("tensura_hearthwright:watch_patrol");
                        for(int i=0;i<3;i++){
                            var zombie=helper.spawn(EntityType.ZOMBIE,new BlockPos(8,1,4));
                            zombie.setNoAi(true);
                            zombie.hurt(level.damageSources().playerAttack(player),100000f);
                            helper.assertTrue(!zombie.isAlive(),"Actual zombie kill failed");
                            zombie.discard();
                        }
                        managerType.getMethod("settleProgress",playerType).invoke(null,player);
                        int before=player.totalExperience;
                        var turnIn=managerType.getMethod("turnIn",playerType,net.minecraft.world.entity.Entity.class,ResourceLocation.class);
                        helper.assertTrue(Boolean.TRUE.equals(turnIn.invoke(null,player,npc,questId)),"Native quest did not turn in after three actual zombie kills");
                        int after=player.totalExperience;
                        helper.assertTrue(after-before==15,"Expected one exact XP payout, delta "+(after-before));
                        helper.assertTrue(!Boolean.TRUE.equals(turnIn.invoke(null,player,npc,questId)),"Duplicate turn-in accepted");
                        helper.assertTrue(player.totalExperience==after,"Duplicate reward");
                        System.out.println("[ROLEPLAY_VILLAGE_TEST] native quest three deaths, one 15 XP payout; duplicate refused");
                        helper.succeed();
                    }finally{player.discard();npc.discard();}
                }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
            });
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
    @GameTest(template="floor",timeoutTicks=120)
    public static void actualNbtRoundTripAndBound(GameTestHelper helper){
        var level=helper.getLevel();
        var data=new EncounterEvidenceData();
        var player=UUID.randomUUID();var victim=UUID.randomUUID();
        var initial=new EncounterEvidenceData.ObservedDeath(victim,player,"cataclysm:ignis","minecraft:overworld",1);
        helper.assertTrue(data.record(initial),"Fixture record not accepted");
        helper.assertTrue(!data.record(initial),"Duplicate UUID counted twice");
        var saved=data.save(new CompoundTag(),level.registryAccess());
        var restored=EncounterEvidenceData.load(saved,level.registryAccess());
        helper.assertTrue(restored.recent().size()==1&&restored.recent().getFirst().equals(initial),"Real NBT identity lost");
        helper.assertTrue(!restored.record(initial),"Duplicate after load accepted");
        for(int i=0;i<129;i++)restored.record(new EncounterEvidenceData.ObservedDeath(UUID.randomUUID(),player,"cataclysm:ignis","minecraft:overworld",i+2));
        helper.assertTrue(restored.recent().size()==128,"Evidence cap violated");
        helper.assertTrue(restored.recent().stream().noneMatch(x->x.entity().equals(victim)),"Oldest record not compacted");
        helper.assertTrue(EncounterEvidenceData.get(level)==EncounterEvidenceData.get(level.getServer().overworld()),"World ledger not shared through overworld");
        helper.succeed();
    }
}
