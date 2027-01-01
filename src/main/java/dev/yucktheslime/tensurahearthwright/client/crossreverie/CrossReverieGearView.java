package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/** Optional Curios bridge; never links Curios classes when the mod is absent. */
public final class CrossReverieGearView {
    private CrossReverieGearView(){}
    private static final boolean CURIOS=ModList.get()!=null&&ModList.get().isLoaded("curios");
    public static void register(){if(CURIOS)CrossReverieCurioRenderer.register();}
    public static boolean wearingHorns(LivingEntity e){return CURIOS&&e instanceof net.minecraft.world.entity.player.Player&&CrossReverieCurioRenderer.wearingHorns(e);}
}
