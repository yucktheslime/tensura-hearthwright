package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.data.CultivationEyeEffects;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerEditAccess;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Sends only the independently selected eye effect. No MCA genes, dyes, race, wardrobe or other data are overwritten. */
public record SyncCultivationEyeEffectPayload(int entityId,String effect) implements CustomPacketPayload {
    public static final Type<SyncCultivationEyeEffectPayload> TYPE=new Type<>(
        ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","cultivation_eye_effect"));
    public static final StreamCodec<ByteBuf,SyncCultivationEyeEffectPayload> STREAM_CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,SyncCultivationEyeEffectPayload::entityId,
        ByteBufCodecs.stringUtf8(32),SyncCultivationEyeEffectPayload::effect,SyncCultivationEyeEffectPayload::new);
    @Override public Type<SyncCultivationEyeEffectPayload> type(){return TYPE;}
    public static void register(PayloadRegistrar registrar){
        registrar.playBidirectional(TYPE,STREAM_CODEC, (payload,context)->{
            if(context.flow().isServerbound())handleServer(payload,context);else handleClient(payload,context);
        });
    }
    private static boolean cultivar(LivingEntity entity){
        if(entity instanceof Player player)
            return CultivationEyeEffects.supports(TensuraBridge.getRaceId(player).map(Object::toString).orElse(""),true);
        if(!McaModularAppearanceBridge.isVillagerLike(entity)||!entity.hasData(ModAttachments.DESCENDANT_TENSURA.get()))return false;
        var data=entity.getData(ModAttachments.DESCENDANT_TENSURA.get());
        if(!data.seeded()||data.appearance()==null)return false;
        return CultivationEyeEffects.supports(data.appearance().raceId(),data.appearance().humanoidForm());
    }
    private static void handleServer(SyncCultivationEyeEffectPayload payload,IPayloadContext context){
        context.enqueueWork(()->{
            if(!(context.player() instanceof ServerPlayer sender)||sender.isSpectator()||!CultivationEyeEffects.valid(payload.effect))return;
            if(!(sender.level().getEntity(payload.entityId) instanceof LivingEntity target)||!target.isAlive()||!cultivar(target))return;
            if(target!=sender&&(target instanceof Player||!VillagerEditAccess.mayEdit(sender,target)||!VillagerEditAccess.inRange(sender,target)))return;
            target.setData(ModAttachments.CULTIVATION_EYE_EFFECT.get(),payload.effect);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(target,payload);
        });
    }
    private static void handleClient(SyncCultivationEyeEffectPayload payload,IPayloadContext context){
        context.enqueueWork(()->{
            if(context.player()!=null&&CultivationEyeEffects.valid(payload.effect)
                &&context.player().level().getEntity(payload.entityId) instanceof LivingEntity target)
                target.setData(ModAttachments.CULTIVATION_EYE_EFFECT.get(),payload.effect);
        });
    }
    public static void syncTo(ServerPlayer observer,LivingEntity target){
        if(target.hasData(ModAttachments.CULTIVATION_EYE_EFFECT.get()))
            PacketDistributor.sendToPlayer(observer,new SyncCultivationEyeEffectPayload(target.getId(),
                CultivationEyeEffects.style(target.getData(ModAttachments.CULTIVATION_EYE_EFFECT.get())).id()));
    }
}
