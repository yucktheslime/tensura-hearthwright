package dev.yucktheslime.tensurahearthwright.modules.roleplay.road;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;

import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Reuse MCA's actual built-in Adventurer profession, never register a competing ID.
 * Verified in MCA 7.7.36-beta.3: ProfessionsMCA.ADVENTURER is mca:adventurer,
 * with native important/no-trade/no-home behavior, native adventurer task package,
 * family-tree occupation, existing Adventurer translation and map icon.
 */
final class McaAdventurerCareer {
    static final ResourceLocation ID=ResourceLocation.parse("mca:adventurer");
    private static final ResourceLocation NONE=ResourceLocation.parse("minecraft:none");
    private static final ResourceLocation NITWIT=ResourceLocation.parse("minecraft:nitwit");
    private McaAdventurerCareer(){}

    static boolean nativeCareer(Entity entity){
        return entity!=null&&McaBridge.isMcaVillager(entity)
            &&McaBridge.getProfessionId(entity).filter(ID::equals).isPresent();
    }
    static boolean unemployed(Entity entity){
        return McaBridge.getProfessionId(entity).filter(id->NONE.equals(id)||NITWIT.equals(id)).isPresent();
    }
    private static Optional<VillagerProfession> profession(){
        if(!BuiltInRegistries.VILLAGER_PROFESSION.containsKey(ID))return Optional.empty();
        try {
            Object nativeValue=Class.forName("net.conczin.mca.registry.ProfessionsMCA").getField("ADVENTURER").get(null);
            VillagerProfession registered=BuiltInRegistries.VILLAGER_PROFESSION.get(ID);
            return nativeValue==registered?Optional.of(registered):Optional.empty();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return Optional.empty();}
    }

    /** Only called after the role layer's adult/family/chore/raid/home/trade safety gate. */
    static boolean adoptIfUnemployed(Entity entity){
        if(nativeCareer(entity))return true;
        if(!(entity instanceof Villager npc)||!(entity.level() instanceof ServerLevel)||!unemployed(entity)
            ||npc.getVillagerXp()!=0||npc.getVillagerData().getLevel()!=1)return false;
        var wanted=profession();
        if(wanted.isEmpty())return false;
        VillagerProfession old=npc.getVillagerData().getProfession();
        Method set=null,clothesSetter=null;
        String clothes=null;
        Optional<GlobalPos> bed=Optional.empty();
        boolean attempted=false;
        try {
            // Even an unemployed villager may have a pending job site; leave their native job process alone.
            if(npc.getBrain().getMemory(MemoryModuleType.JOB_SITE).isPresent()
                ||npc.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE).isPresent())return false;
            Object residency=npc.getClass().getMethod("getResidency").invoke(npc);
            Method homeVillage=residency.getClass().getMethod("getHomeVillage");
            Object villageBefore=homeVillage.invoke(residency);
            if(!(villageBefore instanceof Optional<?>))return false;
            bed=npc.getBrain().getMemory(MemoryModuleType.HOME);
            Object cosmetic=npc.getClass().getMethod("getClothes").invoke(npc);
            if(!(cosmetic instanceof String current))return false;
            clothes=current;
            set=npc.getClass().getMethod("setProfession",VillagerProfession.class);
            clothesSetter=npc.getClass().getMethod("setClothes",String.class);
            var uuid=npc.getUUID();
            attempted=true;
            // Exact native setter updates VillagerData + saved family occupation and refreshes the brain.
            set.invoke(npc,wanted.get());
            // Native profession change may select a new uniform; preserve the existing actor's visual identity.
            clothesSetter.invoke(npc,clothes);
            if(!nativeCareer(npc)||!uuid.equals(npc.getUUID())
                ||!villageBefore.equals(homeVillage.invoke(residency))
                ||!bed.equals(npc.getBrain().getMemory(MemoryModuleType.HOME)))
                throw new IllegalStateException("Native Adventurer change did not preserve identity or existing home");
            Object relationships=npc.getClass().getMethod("getRelationships").invoke(npc);
            Object family=relationships.getClass().getMethod("getFamilyEntry").invoke(relationships);
            Object familyProfession=family.getClass().getMethod("getProfessionId").invoke(family);
            if(!ID.equals(familyProfession))throw new IllegalStateException("Native family occupation did not update");
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            if(attempted&&set!=null&&npc.getVillagerData().getProfession()==wanted.get()){
                // Roll back only our own attempted change; do not write any new home or assignment.
                try {
                    set.invoke(npc,old);
                    if(clothesSetter!=null&&clothes!=null)clothesSetter.invoke(npc,clothes);
                    if(bed.isPresent())npc.getBrain().setMemory(MemoryModuleType.HOME,bed.get());
                    else npc.getBrain().eraseMemory(MemoryModuleType.HOME);
                }catch(ReflectiveOperationException|RuntimeException|LinkageError rollback){
                    TensuraHearthwrightMod.LOGGER.warn("[Road adventurers] Native job rollback failed: {}",rollback.toString());
                }
            }
            return false;
        }
    }
}
