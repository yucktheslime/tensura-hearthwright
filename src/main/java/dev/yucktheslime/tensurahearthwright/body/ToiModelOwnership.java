package dev.yucktheslime.tensurahearthwright.body;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.data.UndeadAppearance;
import dev.yucktheslime.tensurahearthwright.network.SyncHearthwrightBodyPayload;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** One authoritative body mode, independent of native MCA genetics and racial anatomy.
 * New NPCs only: defer the one-time choice through childhood and initial race assignment.
 * Saved or explicitly edited body attachments always win. Unmanaged TOI companions and hybrids
 * retain their own mod's existing pipeline. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class ToiModelOwnership {
    private ToiModelOwnership() {}
    private static final String PENDING="hearthwright_body_mode_pending", SEEN="hearthwright_body_mode_seen";
    public static boolean managed(Entity entity) {
        return entity instanceof LivingEntity living
            && (living instanceof Player || McaModularAppearanceBridge.isVillagerLike(living));
    }
    public static boolean permitsToi(Entity entity) {
        if (!managed(entity)) return true;
        LivingEntity living=(LivingEntity)entity;
        return living.hasData(ModAttachments.HEARTHWRIGHT_BODY.get())
            && living.getData(ModAttachments.HEARTHWRIGHT_BODY.get()).mode()==HearthwrightBodyProfile.Mode.TRADE_OF_IMMERSION
            && !nativeAnatomy(living);
    }
    private static boolean nativeAnatomy(LivingEntity living) {
        if (!living.hasData(ModAttachments.DESCENDANT_TENSURA.get())) return false;
        var appearance=living.getData(ModAttachments.DESCENDANT_TENSURA.get()).appearance();
        if (appearance==null) return false;
        String race=appearance.raceId(), subtype=appearance.subtypeId();
        return !appearance.humanoidForm() || UndeadAppearance.nativeAnatomy(race)
            || "lizardman:scaled".equals(subtype) || (subtype!=null && subtype.startsWith("dragonewt:"));
    }
    private static boolean nativeNpc(LivingEntity living) {
        return !(living instanceof Player) && McaModularAppearanceBridge.isVillagerLike(living)
            && living.getClass().getName().equals("net.conczin.mca.entity.VillagerEntityMCA")
            && !(living instanceof net.conczin.mca.entity.VillagerEntityMCA v && dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels.isAuthoredSkin(v.getSkin()));
    }
    public static HearthwrightBodyProfile.Mode choose(int draw,boolean toiAvailable) {
        return switch (draw) {
            case 1 -> HearthwrightBodyProfile.Mode.HEARTHWRIGHT;
            case 2 -> toiAvailable ? HearthwrightBodyProfile.Mode.TRADE_OF_IMMERSION : HearthwrightBodyProfile.Mode.OG_MCA;
            default -> HearthwrightBodyProfile.Mode.OG_MCA;
        };
    }
    @SubscribeEvent
    public static void onNewNpc(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()
            || !(event.getEntity() instanceof LivingEntity living) || !nativeNpc(living)) return;
        var tag=living.getPersistentData();
        if (tag.getBoolean(SEEN)) return;
        tag.putBoolean(SEEN,true);
        if (event.loadedFromDisk() || living.hasData(ModAttachments.HEARTHWRIGHT_BODY.get())) return;
        tag.putBoolean(PENDING,true);
    }
    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity living) || living.level().isClientSide
            || living.tickCount%40!=0 || !living.getPersistentData().getBoolean(PENDING)) return;
        if (!nativeNpc(living) || !HearthwrightAgeGate.isShapeableAdult(living)) return;
        // If the owner edited the NPC before maturity, never replace that explicit setting.
        if (living.hasData(ModAttachments.HEARTHWRIGHT_BODY.get())) {
            living.getPersistentData().remove(PENDING);
            return;
        }
        // Preserve native skeletal/reptile/beast anatomy. This exception can acquire a normal
        // humanoid body mode later on legitimate evolution, without changing its actual race.
        if (nativeAnatomy(living)) return;
        boolean toi=ModList.get().isLoaded("mcabodyshapes");
        var data=HearthwrightBodyData.DEFAULT.withMode(choose(living.getRandom().nextInt(toi?3:2),toi));
        living.setData(ModAttachments.HEARTHWRIGHT_BODY.get(),data);
        living.getPersistentData().remove(PENDING);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(living,new SyncHearthwrightBodyPayload(living.getId(),data));
    }
}
