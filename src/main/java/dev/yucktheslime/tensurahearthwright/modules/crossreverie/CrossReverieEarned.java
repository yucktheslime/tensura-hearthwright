package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.modules.chaos.ChaosRitualRules;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitHandler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Natural-spawn provenance and actual loaded structure-piece dwell. No fake summoned bosses,
 * no force-loaded structure search, no location IDs accepted from client text.
 */
public final class CrossReverieEarned {
    private CrossReverieEarned(){}
    private record Visit(String site,ServerLevel level,long since){}
    private static final Map<ServerPlayer,Visit> VISITS=new WeakHashMap<>();
    private static final ClassValue<Boolean> BOSS_BAR=new ClassValue<>(){
        @Override protected Boolean computeValue(Class<?> c){
            for(Class<?> k=c;k!=null;k=k.getSuperclass())for(var field:k.getDeclaredFields())
                if(BossEvent.class.isAssignableFrom(field.getType()))return true;
            return false;
        }
    };
    static boolean boss(net.minecraft.world.entity.LivingEntity e){
        if(e.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES))return true;
        return e instanceof Mob mob&&ChaosRitualRules.isBoss(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString(),false,BOSS_BAR.get(mob.getClass()));
    }
    private static boolean earned(ServerPlayer p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&CrossReverieAuthority.current(p).filter(s->s.route()==Route.EARNED).isPresent();}
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e){
        if(e.isCanceled()||!(e.getSource().getEntity() instanceof ServerPlayer p)||!earned(p)||!(e.getEntity() instanceof Mob mob)
            ||!WeaponTraitHandler.eligibleEnemy(p,mob)||mob.level()!=p.level())return;
        // NeoForge 1.21.1 Mob patch persists the actual finalizeSpawn type in native NBT.
        // Null and everything outside these three genuine categories fail closed, including command, spawn egg, spawner and summoned.
        var type=mob.getSpawnType();
        if(type==null||!Set.of("NATURAL","STRUCTURE","CHUNK_GENERATION").contains(type.name()))return;
        String key=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        if(!ChaosRitualRules.isBoss(key,false,BOSS_BAR.get(mob.getClass())))return;
        // Refuse a forged generic hostile or weak easy mob posing as a boss.
        double enemy=TensuraBridge.getEp(mob).orElse(Double.NaN);
        if(!Double.isFinite(enemy)||enemy<10_000)return;
        CrossReverieSavedData.get(p).update(p.getUUID(),s->s.creditBoss(mob.getUUID(),key,true,true,false));
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.tickCount%20!=0)return;
        if(!earned(p)){VISITS.remove(p);return;}
        var data=CrossReverieSavedData.get(p);
        // At this stage none of the recovered items grant EP stats. Native EP excludes any
        // self-granted Cross Reverie modifiers because they are not applied. Future Curios stat
        // integration must replace this with a gear-free EP read before enabling its modifiers.
        double ep=TensuraBridge.getEp(p).orElse(Double.NaN);
        data.update(p.getUUID(),s->s.measureBareEp(ep));
        String site=site(p);if(site==null){VISITS.remove(p);return;}
        long now=p.level().getGameTime();Visit old=VISITS.get(p);
        if(old==null||old.level()!=p.serverLevel()||!old.site().equals(site)){VISITS.put(p,new Visit(site,p.serverLevel(),now));return;}
        if(now-old.since()<60)return;
        VISITS.remove(p);
        data.update(p.getUUID(),s->s.creditSite(site,true,false));
    }
    private static String site(ServerPlayer p){
        ServerLevel level=p.serverLevel();BlockPos pos=p.blockPosition();
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if(chunk==null)return null;
        var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        // Existing references only. Resolve their origin only with getChunkNow; no getChunk/locate.
        for(var entry:chunk.getAllReferences().entrySet()){
            Structure structure=entry.getKey();var id=registry.getKey(structure);if(id==null)continue;
            for(long packed:entry.getValue()){
                ChunkPos loc=new ChunkPos(packed);
                var origin=level.getChunkSource().getChunkNow(loc.x,loc.z);
                if(origin==null)continue;
                var start=origin.getStartForStructure(structure);
                if(start!=null&&start.isValid()&&start.getPieces().stream().anyMatch(piece->piece.getBoundingBox().isInside(pos)))
                    return level.dimension().location()+"/"+id+"/"+loc.x+"/"+loc.z;
            }
        }
        return null;
    }
}
