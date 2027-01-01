package dev.yucktheslime.tensurahearthwright.modules.evolution;

import dev.yucktheslime.tensurahearthwright.data.ModularTraitCatalog;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import java.lang.reflect.Method;
import java.util.*;

/** Soft binding to verified ManasCore 4.0.0.2 RaceAPI; no replacement or teleport. */
public final class NativeNpcEvolution {
    private NativeNpcEvolution(){}
    private record Api(Method from,Method get,Method id,Method set,Method next,Method previous,Method progress,Method defaultEvolution,Method name,Method evolve){}
    private static final Api API=bind();
    private static Api bind(){
        try {
            String p="io.github.manasmods.manascore.race.api.";
            Class<?> api=Class.forName(p+"RaceAPI"), races=Class.forName(p+"Races"), instance=Class.forName(p+"ManasRaceInstance"), race=Class.forName(p+"ManasRace");
            return new Api(api.getMethod("getRaceFrom",LivingEntity.class),races.getMethod("getRace"),instance.getMethod("getRaceId"),
                races.getMethod("setRace",ResourceLocation.class,boolean.class),instance.getMethod("getNextEvolutions",LivingEntity.class),instance.getMethod("getPreviousEvolutions",LivingEntity.class),
                instance.getMethod("getEvolutionProgress",LivingEntity.class,race),instance.getMethod("getDefaultEvolution",LivingEntity.class),
                race.getMethod("getRegistryName"),races.getMethod("evolveRace",ResourceLocation.class));
        } catch(ReflectiveOperationException|LinkageError ex){return null;}
    }
    private static Object storage(LivingEntity e)throws ReflectiveOperationException{return API.from.invoke(null,e);}
    private static Object instance(Object storage)throws ReflectiveOperationException{
        if(storage==null)return null; Object value=API.get.invoke(storage);
        return value instanceof Optional<?> o?o.orElse(null):null;
    }
    public static String current(LivingEntity e){
        if(API==null||e==null)return "";
        try{Object i=instance(storage(e));return i==null?"":String.valueOf(API.id.invoke(i));}catch(ReflectiveOperationException|RuntimeException ex){return "";}
    }
    /** Bind only an explicitly established Hearthwright race when native storage is empty. */
    public static boolean initialize(LivingEntity e,String visual){
        if(API==null||e==null||e.level().isClientSide||!ModularTraitCatalog.raceIds().contains(visual))return false;
        try{
            Object s=storage(e);if(s==null)return false;
            Object i=instance(s);
            if(i!=null)return visual.equals(String.valueOf(API.id.invoke(i))); // never overwrite a native race already present
            if(dev.yucktheslime.tensurahearthwright.compat.McaBridge.isMcaVillager(e)
                    &&(dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.beast(visual)||dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.needsBody(visual)))return false;
            return Boolean.TRUE.equals(API.set.invoke(s,ResourceLocation.parse(visual),false))&&visual.equals(current(e));
        }catch(ReflectiveOperationException|RuntimeException ex){return false;}
    }
    public static boolean follows(LivingEntity e,String previous){
        if(API==null||previous==null||previous.isBlank())return false;
        try{
            Object i=instance(storage(e));if(i==null)return false;
            Object v=API.previous.invoke(i,e);
            if(v instanceof List<?> races)for(Object race:races)if(previous.equals(String.valueOf(API.name.invoke(race))))return true;
        }catch(ReflectiveOperationException|RuntimeException ignored){}
        return false;
    }
    /** Native branch ordering: default qualifying evolution first, then stable registry ID. */
    public static List<String> ready(LivingEntity e) {
        if(API==null||e==null||e.level().isClientSide)return List.of();
        try{
            Object i=instance(storage(e));if(i==null)return List.of();
            Object next=API.next.invoke(i,e); if(!(next instanceof List<?> candidates))return List.of();
            Object preferred=API.defaultEvolution.invoke(i,e);
            String defaultId=preferred==null?"":String.valueOf(API.name.invoke(preferred));
            SortedSet<String> result=new TreeSet<>();String current=current(e);
            for(Object candidate:candidates){
                if(candidate==null)continue;String id=String.valueOf(API.name.invoke(candidate));
                if(current.equals(id)||!DeathKnightArmorPolicy.allows(e,id))continue;
                // Preserve native player branches. MCA auto-evolution cannot create unsupported bodies.
                if(dev.yucktheslime.tensurahearthwright.compat.McaBridge.isMcaVillager(e)
                        &&(dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.beast(id)
                        ||dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.needsBody(id)))continue;
                Object raw=API.progress.invoke(i,e,candidate);
                if(raw instanceof Number n&&Float.isFinite(n.floatValue())&&n.floatValue()>=100f)result.add(id);
            }
            List<String> ordered=new ArrayList<>(result);if(ordered.remove(defaultId))ordered.add(0,defaultId);
            return List.copyOf(ordered);
        }catch(ReflectiveOperationException|RuntimeException ex){return List.of();}
    }
    public static boolean evolve(LivingEntity e,String next){
        if(API==null||!DeathKnightArmorPolicy.allows(e,next)||!ready(e).contains(next))return false;
        try{Object s=storage(e);return Boolean.TRUE.equals(API.evolve.invoke(s,ResourceLocation.parse(next)))&&next.equals(current(e));}
        catch(ReflectiveOperationException|RuntimeException ex){return false;}
    }
    /** Distinct, owner-confirmed server NPC regalia rite; ordinary native evolution remains unchanged.
     * Native evolveRace(target) uses SET_RACE with isEvolution=true and teleport=false,
     * retaining serialized race-instance state. The native event can reject the rite.
     */
    static boolean evolveByRegalia(LivingEntity npc,net.minecraft.server.level.ServerPlayer owner,String next){
        if(API==null||!MonkeyRegaliaRitual.authorized(owner,npc)||!MonkeyRegaliaRitual.equipped(npc)
            ||next==null||next.isBlank()||!next.equals(MonkeyRegaliaPolicy.ritualTarget(current(npc)))
            ||!ModularTraitCatalog.raceIds().contains(next))return false;
        try{
            // Optional Ascension explicitly exposes enabled races in its config. Respect it
            // even though this alternate rite does not traverse its player-only stat gates.
            if(next.startsWith("ascension:")&&!Boolean.TRUE.equals(Class.forName("com.simplygray.tensuraaddon.AddonRaceConfig")
                    .getMethod("isEnabled",String.class).invoke(null,next.substring("ascension:".length()))))return false;
            Object s=storage(npc);
            return s!=null&&Boolean.TRUE.equals(API.evolve.invoke(s,ResourceLocation.parse(next)))&&next.equals(current(npc));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return false;}
    }
}
