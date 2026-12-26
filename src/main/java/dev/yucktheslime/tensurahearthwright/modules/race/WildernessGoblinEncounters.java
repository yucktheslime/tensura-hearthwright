package dev.yucktheslime.tensurahearthwright.modules.race;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

/** Rare self-standing MCA people with the existing goblin/hobgoblin appearance lineage.
 * Never replaces or edits a native Tensura monster, creates an owner, or invents a name/evolution event. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class WildernessGoblinEncounters {
    private static final String KEY="hearthwright_wilderness_goblin";
    public static final String GOBLIN="tensura:goblin", HOBGOBLIN="tensura:hobgoblin";
    private static final ResourceLocation MALE=ResourceLocation.parse("mca:male_villager"),
        FEMALE=ResourceLocation.parse("mca:female_villager");
    private WildernessGoblinEncounters(){}

    public static boolean available(){
        return ModCompat.isMcaLoaded()&&ModCompat.isTensuraLoaded()
            &&BuiltInRegistries.ENTITY_TYPE.containsKey(MALE)&&BuiltInRegistries.ENTITY_TYPE.containsKey(FEMALE);
    }
    public static boolean isEncounter(Entity e){
        if(e==null||!e.getPersistentData().contains(KEY,Tag.TAG_COMPOUND)||!McaBridge.isMcaVillager(e))return false;
        CompoundTag mark=e.getPersistentData().getCompound(KEY);
        return mark.hasUUID("identity")&&e.getUUID().equals(mark.getUUID("identity"))&&mark.contains("anchor",Tag.TAG_LONG);
    }
    private static BlockPos anchor(Entity e){return BlockPos.of(e.getPersistentData().getCompound(KEY).getLong("anchor"));}
    @SubscribeEvent public static void onJoin(EntityJoinLevelEvent e){
        if(e.getLevel() instanceof ServerLevel level&&isEncounter(e.getEntity()))
            WildernessGoblinLedger.get(level).observe(e.getEntity().getUUID(),anchor(e.getEntity()));
    }
    @SubscribeEvent public static void onLeave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel level)||!isEncounter(e.getEntity()))return;
        var why=e.getEntity().getRemovalReason();
        if(why==Entity.RemovalReason.KILLED||why==Entity.RemovalReason.DISCARDED)
            WildernessGoblinLedger.get(level).removed(e.getEntity().getUUID());
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        ServerLevel level=e.getServer().overworld();
        if(level.getGameTime()%200!=0||!SuperPatchConfig.WILDERNESS_GOBLINS_ENABLED.get()||!available()||!level.isDay())return;
        List<ServerPlayer> players=level.players();
        if(players.isEmpty())return;
        WildernessGoblinLedger book=WildernessGoblinLedger.get(level);
        long now=level.getGameTime();
        if(now<book.nextAttempt())return;
        book.defer(now,SuperPatchConfig.WILDERNESS_GOBLIN_INTERVAL.get());
        if(book.size()>=SuperPatchConfig.WILDERNESS_GOBLIN_CAP.get()||level.random.nextDouble()>=SuperPatchConfig.WILDERNESS_GOBLIN_CHANCE.get())return;
        // One selected online player and at most one candidate site per world roll.
        ServerPlayer player=players.get(level.random.nextInt(players.size()));
        if(!player.isAlive()||player.isSpectator()||player.isCreative())return;
        attemptNear(player,chooseRace(level));
    }
    private static String chooseRace(ServerLevel level){return level.random.nextInt(5)==0?HOBGOBLIN:GOBLIN;}
    private static Optional<Mob> attemptNear(ServerPlayer player,String race){
        ServerLevel level=player.serverLevel();
        double angle=level.random.nextDouble()*Math.PI*2;
        int radius=48+level.random.nextInt(25);
        BlockPos position=player.blockPosition().offset((int)Math.round(Math.cos(angle)*radius),0,(int)Math.round(Math.sin(angle)*radius));
        return tryAt(player,position,race);
    }
    /** The same physical entry used by the rare tick and operator diagnostic. Only the chance is bypassed by the operator. */
    public static Optional<Mob> tryAt(ServerPlayer p,BlockPos column,String race){
        if(p==null||column==null||(!GOBLIN.equals(race)&&!HOBGOBLIN.equals(race))
            ||!SuperPatchConfig.WILDERNESS_GOBLINS_ENABLED.get()||!available()||!p.isAlive()||p.isSpectator())return Optional.empty();
        ServerLevel level=p.serverLevel();
        if(!level.getServer().isSameThread()||!level.dimension().equals(Level.OVERWORLD)||!level.isDay())return Optional.empty();
        long dx=(long)column.getX()-p.getBlockX(),dz=(long)column.getZ()-p.getBlockZ();
        if(dx*dx+dz*dz<40L*40L||dx*dx+dz*dz>80L*80L)return Optional.empty();
        WildernessGoblinLedger book=WildernessGoblinLedger.get(level);
        int cap=SuperPatchConfig.WILDERNESS_GOBLIN_CAP.get();
        if(!book.mayReserve(column,cap))return Optional.empty();
        BlockPos site=safeSite(level,column);
        if(site==null)return Optional.empty();
        for(ServerPlayer nearby:level.players())if(!nearby.isSpectator()&&nearby.distanceToSqr(site.getX()+.5,site.getY(),site.getZ()+.5)<40*40)return Optional.empty();
        // A tracked wanderer who traveled still prevents another encounter nearby. UUID lookup is loaded-only and strictly capped.
        for(UUID id:book.ids()){Entity npc=level.getEntity(id);if(npc!=null&&npc.isAlive()&&npc.distanceToSqr(site.getX()+.5,site.getY(),site.getZ()+.5)<96*96)return Optional.empty();}
        EntityType<?> type=BuiltInRegistries.ENTITY_TYPE.get(level.random.nextBoolean()?MALE:FEMALE);
        Entity created=type.create(level);
        if(!(created instanceof AgeableMob mob)||!McaBridge.isMcaVillager(mob))return Optional.empty();
        if(!book.reserve(mob.getUUID(),site,cap))return Optional.empty();
        try {
            mob.moveTo(site.getX()+.5,site.getY(),site.getZ()+.5,level.random.nextFloat()*360,0);
            // Exact native MCA finalizeSpawn initializes native name, family, genetics, brain, clothes and hairstyle.
            mob.finalizeSpawn(level,level.getCurrentDifficultyAt(site),MobSpawnType.EVENT,null);
            mob.setAge(0);
            mob.setPersistenceRequired();
            if(!McaBridge.isMcaVillagerAdult(mob)||!level.noCollision(mob))return reject(book,mob);
            CompoundTag mark=new CompoundTag();
            mark.putUUID("identity",mob.getUUID());mark.putLong("anchor",site.asLong());
            mob.getPersistentData().put(KEY,mark);
            if(!level.addFreshEntity(mob))return reject(book,mob);
            // Existing race editor changes only the lineage/appearance attachments on this newly created genuine MCA entity.
            VillagerRaceChange.apply(mob,race);
            if(!race.equals(VillagerRaceChange.current(mob))||!McaBridge.isMcaVillagerAdult(mob))return reject(book,mob);
            return Optional.of(mob);
        }catch(RuntimeException|LinkageError ex){
            TensuraHearthwrightMod.LOGGER.warn("Wilderness MCA encounter could not be initialized; no replacement was attempted",ex);
            return reject(book,mob);
        }
    }
    private static Optional<Mob> reject(WildernessGoblinLedger book,Mob mob){
        book.removed(mob.getUUID());mob.discard();return Optional.empty();
    }

    /** Verify already loaded terrain and both native/vanilla village evidence, never locate or load a structure. */
    static BlockPos safeSite(ServerLevel level,BlockPos column){
        int cx=column.getX()>>4,cz=column.getZ()>>4;
        // At most nine loaded lookups. Any known structure reference is treated conservatively as not wilderness.
        for(int x=cx-1;x<=cx+1;x++)for(int z=cz-1;z<=cz+1;z++){
            LevelChunk chunk=level.getChunkSource().getChunkNow(x,z);
            if(chunk==null||chunk.getFullStatus()==FullChunkStatus.INACCESSIBLE
                ||(x==cx&&z==cz&&chunk.getFullStatus()!=FullChunkStatus.ENTITY_TICKING))return null;
            if(chunk.getAllReferences().values().stream().anyMatch(refs->!refs.isEmpty())
                ||chunk.getAllStarts().values().stream().anyMatch(start->start!=null&&start.isValid()))return null;
        }
        BlockPos p=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,column);
        if(!level.getWorldBorder().isWithinBounds(p)||!level.canSeeSky(p)||level.isVillage(p)||level.isRaided(p))return null;
        String biome=level.getBiome(p).unwrapKey().map(k->k.location().getPath()).orElse("");
        if(!biome.contains("forest")&&!biome.contains("plains")&&!biome.contains("taiga")&&!biome.contains("meadow")&&!biome.contains("grove")&&!biome.contains("jungle"))return null;
        var ground=level.getBlockState(p.below());
        if(!(ground.is(Blocks.GRASS_BLOCK)||ground.is(Blocks.DIRT)||ground.is(Blocks.COARSE_DIRT)||ground.is(Blocks.PODZOL)||ground.is(Blocks.ROOTED_DIRT)||ground.is(Blocks.MOSS_BLOCK))
            ||!ground.isFaceSturdy(level,p.below(),Direction.UP)||!ground.getFluidState().isEmpty()
            ||!level.getBlockState(p).isAir()||!level.getBlockState(p.above()).isAir())return null;
        // Avoid built/occupied ground and settlements even with no generated structure metadata.
        if(!level.getEntities((Entity)null,new AABB(p).inflate(2,2,2)).isEmpty())return null;
        try {
            Class<?> cls=Class.forName("net.conczin.mca.server.world.data.VillageManager");
            Object manager=cls.getMethod("get",ServerLevel.class).invoke(null,level);
            Object nearest=cls.getMethod("findNearestVillage",BlockPos.class,int.class).invoke(manager,p,96);
            if(!(nearest instanceof Optional<?> opt)||opt.isPresent())return null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
        return p;
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("hearthwright_goblin_encounter").requires(s->s.hasPermission(2))
            .then(Commands.literal("test").executes(c->{
                ServerPlayer p=c.getSource().getPlayerOrException();
                Optional<Mob> actor=attemptNear(p,chooseRace(p.serverLevel()));
                if(actor.isEmpty()){c.getSource().sendFailure(Component.literal("No eligible loaded wilderness encounter site/cap. No chunks or replacement entities were created."));return 0;}
                c.getSource().sendSuccess(()->Component.literal("Native MCA wilderness encounter: "+actor.get().getName().getString()+" at "+actor.get().blockPosition()),false);
                return 1;
            })));
    }
}
