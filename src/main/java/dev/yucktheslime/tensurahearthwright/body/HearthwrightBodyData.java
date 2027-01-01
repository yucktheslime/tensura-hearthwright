package dev.yucktheslime.tensurahearthwright.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistent NeoForge Data Attachment for Hearthwright's 3-mode adult body selector:
 * - OG_MCA: Vanilla MCA Reborn body (unmodified)
 * - TRADE_OF_IMMERSION: Existing TOI body shapes (unmodified)
 * - HEARTHWRIGHT: Fully covered angular Minecraft-style voxel body with 1..500 (0x..5x) sliders
 */
public record HearthwrightBodyData(
        HearthwrightBodyProfile.Mode mode,
        HearthwrightDirectSliders sliders,
        float motionAmount,
        HearthwrightMorphState.OutfitFit outfitFit) {

    public static final HearthwrightBodyData DEFAULT = new HearthwrightBodyData(
            HearthwrightBodyProfile.Mode.OG_MCA,
            HearthwrightDirectSliders.initial(),
            1.0f,
            HearthwrightMorphState.OutfitFit.CLOTHED
    );

    public HearthwrightBodyData {
        if (mode == null) mode = HearthwrightBodyProfile.Mode.OG_MCA;
        if (sliders == null) sliders = HearthwrightDirectSliders.initial();
        motionAmount = Float.isFinite(motionAmount) ? Math.max(0f, Math.min(1f, motionAmount)) : 1.0f;
        if (outfitFit == null) outfitFit = HearthwrightMorphState.OutfitFit.CLOTHED;
    }

    public HearthwrightBodyData withMode(HearthwrightBodyProfile.Mode newMode) {
        return new HearthwrightBodyData(newMode, sliders, motionAmount, outfitFit);
    }

    public HearthwrightBodyData withSliders(HearthwrightDirectSliders newSliders) {
        return new HearthwrightBodyData(mode, newSliders, motionAmount, outfitFit);
    }

    public HearthwrightBodyData withMotionAmount(float newMotion) {
        return new HearthwrightBodyData(mode, sliders, newMotion, outfitFit);
    }

    public HearthwrightBodyData withOutfitFit(HearthwrightMorphState.OutfitFit newFit) {
        return new HearthwrightBodyData(mode, sliders, motionAmount, newFit);
    }

    public HearthwrightMorphState.Resolved resolveGeometry() {
        return sliders.build(motionAmount, outfitFit);
    }

    private List<Integer> sliderList() {
        int[] raw = sliders.toRawArray();
        List<Integer> list = new ArrayList<>(raw.length);
        for (int v : raw) list.add(v);
        return list;
    }

    private static HearthwrightDirectSliders fromSliderList(List<Integer> list, int linkPercent, int legLinkPercent) {
        HearthwrightDirectSliders.Axis[] axes = HearthwrightDirectSliders.Axis.values();
        int[] raw = new int[axes.length];
        for (int i = 0; i < raw.length; i++) {
            int fallback = (axes[i] == HearthwrightDirectSliders.Axis.EXTENDED_FIT)
                    ? HearthwrightDirectSliders.MIN : HearthwrightDirectSliders.DEFAULT_VALUE;
            raw[i] = (list != null && i < list.size()) ? list.get(i) : fallback;
        }
        return HearthwrightDirectSliders.ofRaw(raw, linkPercent, legLinkPercent);
    }

    public static final Codec<HearthwrightBodyData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.STRING.optionalFieldOf("mode", HearthwrightBodyProfile.Mode.OG_MCA.id)
                    .forGetter(d -> d.mode().id),
            Codec.INT.listOf().optionalFieldOf("sliders", List.of())
                    .forGetter(HearthwrightBodyData::sliderList),
            Codec.INT.optionalFieldOf("link_percent", 0)
                    .forGetter(d -> d.sliders().linkPercent()),
            Codec.INT.optionalFieldOf("leg_link_percent", 100)
                    .forGetter(d -> d.sliders().legLinkPercent()),
            Codec.FLOAT.optionalFieldOf("motion_amount", 1.0f)
                    .forGetter(HearthwrightBodyData::motionAmount),
            Codec.STRING.optionalFieldOf("outfit_fit", HearthwrightMorphState.OutfitFit.CLOTHED.name())
                    .forGetter(d -> d.outfitFit().name())
    ).apply(inst, (modeId, sliderList, linkPct, legLinkPct, motion, fitName) -> {
        HearthwrightBodyProfile.Mode parsedMode = HearthwrightBodyProfile.Mode.OG_MCA;
        for (var m : HearthwrightBodyProfile.Mode.values()) {
            if (m.id.equals(modeId)) {
                parsedMode = m;
                break;
            }
        }
        HearthwrightDirectSliders sl = sliderList.isEmpty()
                ? HearthwrightDirectSliders.initial().withLink(linkPct).withLegLink(legLinkPct)
                : fromSliderList(sliderList, linkPct, legLinkPct);
        return new HearthwrightBodyData(parsedMode, sl, motion, HearthwrightMorphState.OutfitFit.read(fitName));
    }));

    public static final StreamCodec<ByteBuf, HearthwrightBodyData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public HearthwrightBodyData decode(ByteBuf buf) {
            String modeId = ByteBufCodecs.STRING_UTF8.decode(buf);
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            if (count < 0 || count > 64) throw new io.netty.handler.codec.DecoderException("Bad slider count " + count);
            int[] raw = new int[HearthwrightDirectSliders.Axis.values().length];
            for (int i = 0; i < count; i++) {
                int v = ByteBufCodecs.VAR_INT.decode(buf);
                if (i < raw.length) raw[i] = v;
            }
            int linkPct = ByteBufCodecs.VAR_INT.decode(buf);
            int legLinkPct = ByteBufCodecs.VAR_INT.decode(buf);
            float motion = buf.readFloat();
            String fitName = ByteBufCodecs.STRING_UTF8.decode(buf);

            HearthwrightBodyProfile.Mode parsedMode = HearthwrightBodyProfile.Mode.OG_MCA;
            for (var m : HearthwrightBodyProfile.Mode.values()) {
                if (m.id.equals(modeId)) {
                    parsedMode = m;
                    break;
                }
            }
            return new HearthwrightBodyData(
                    parsedMode,
                    HearthwrightDirectSliders.ofRaw(raw, linkPct, legLinkPct),
                    motion,
                    HearthwrightMorphState.OutfitFit.read(fitName)
            );
        }

        @Override
        public void encode(ByteBuf buf, HearthwrightBodyData data) {
            ByteBufCodecs.STRING_UTF8.encode(buf, data.mode().id);
            int[] raw = data.sliders().toRawArray();
            ByteBufCodecs.VAR_INT.encode(buf, raw.length);
            for (int v : raw) ByteBufCodecs.VAR_INT.encode(buf, v);
            ByteBufCodecs.VAR_INT.encode(buf, data.sliders().linkPercent());
            ByteBufCodecs.VAR_INT.encode(buf, data.sliders().legLinkPercent());
            buf.writeFloat(data.motionAmount());
            ByteBufCodecs.STRING_UTF8.encode(buf, data.outfitFit().name());
        }
    };
}
