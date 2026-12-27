package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegacyWeaponRules;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Consumer;

/** Server to nearby players: show the effect of a legendary power. Only for the eyes; no client classes are linked here. */
public record LegendVfxPayload(LegendVfxCue cue) implements CustomPacketPayload {
    public static final Type<LegendVfxPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "legend_vfx"));
    private static volatile Consumer<LegendVfxCue> receiver = cue -> {};

    public static void setClientReceiver(Consumer<LegendVfxCue> r) { receiver = r == null ? cue -> {} : r; }

    public static final StreamCodec<FriendlyByteBuf, LegendVfxPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public LegendVfxPayload decode(FriendlyByteBuf b) {
            int id = b.readVarInt();
            int own = id - LegacyWeaponRules.MAJOR_IDS.size();
            String power = id >= 0 && own < 0 ? LegacyWeaponRules.MAJOR_IDS.get(id) : own >= 0 && own < LegendVfxCue.SHADOW.size() ? LegendVfxCue.SHADOW.get(own) : "";
            int phase = b.readVarInt(), holder = b.readVarInt() - 1, follow = b.readVarInt() - 1;
            double x = b.readDouble(), y = b.readDouble(), z = b.readDouble();
            float hh = b.readFloat(), tx = b.readFloat(), ty = b.readFloat(), tz = b.readFloat(), h = b.readFloat(), w = b.readFloat(), r = b.readFloat(), yaw = b.readFloat();
            int seed = b.readInt(), n = b.readVarInt();
            if (n < 0 || n > LegendVfxCue.MAX_POINTS) throw new IllegalArgumentException("legend_vfx points: " + n);
            double[] p = new double[n * 3];
            for (int i = 0; i < n; i++) { p[i * 3] = x + b.readFloat(); p[i * 3 + 1] = y + b.readFloat(); p[i * 3 + 2] = z + b.readFloat(); }
            return new LegendVfxPayload(new LegendVfxCue(power, phase, holder, follow, x, y, z, hh, x + tx, y + ty, z + tz, h, w, r, yaw, seed, p));
        }

        @Override
        public void encode(FriendlyByteBuf b, LegendVfxPayload payload) {
            LegendVfxCue c = payload.cue();
            int own = LegendVfxCue.SHADOW.indexOf(c.power());
            b.writeVarInt(own >= 0 ? LegacyWeaponRules.MAJOR_IDS.size() + own : Math.max(0, LegacyWeaponRules.MAJOR_IDS.indexOf(c.power())));
            b.writeVarInt(c.phase());
            b.writeVarInt(c.holder() + 1);
            b.writeVarInt(c.follow() + 1);
            b.writeDouble(c.fx()); b.writeDouble(c.fy()); b.writeDouble(c.fz());
            b.writeFloat(c.holderHeight());
            b.writeFloat((float) (c.tx() - c.fx())); b.writeFloat((float) (c.ty() - c.fy())); b.writeFloat((float) (c.tz() - c.fz()));
            b.writeFloat(c.height()); b.writeFloat(c.width()); b.writeFloat(c.radius()); b.writeFloat(c.yaw());
            b.writeInt(c.seed());
            int n = Math.min(LegendVfxCue.MAX_POINTS, c.points().length / 3);
            b.writeVarInt(n);
            for (int i = 0; i < n; i++) {
                b.writeFloat((float) (c.points()[i * 3] - c.fx())); b.writeFloat((float) (c.points()[i * 3 + 1] - c.fy())); b.writeFloat((float) (c.points()[i * 3 + 2] - c.fz()));
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void sendNear(ServerLevel level, LegendVfxCue cue) { sendNear(level, cue, 80); }

    public static void sendNear(ServerLevel level, LegendVfxCue cue, double far) { PacketDistributor.sendToPlayersNear(level, null, cue.tx(), cue.ty(), cue.tz(), far, new LegendVfxPayload(cue)); }

    public static void receive(LegendVfxPayload payload, IPayloadContext context) {
        if (context.flow().isServerbound()) return;
        context.enqueueWork(() -> receiver.accept(payload.cue()));
    }
}
