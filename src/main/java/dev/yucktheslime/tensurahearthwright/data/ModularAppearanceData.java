package dev.yucktheslime.tensurahearthwright.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persistent NeoForge Data Attachment for ModularAppearance + raceOwnedDwarfism flag.
 * Uses versioned string-map fields (Codec.unboundedMap) so future trait additions default cleanly.
 */
public record ModularAppearanceData(ModularAppearance appearance, boolean raceOwnedDwarfism, boolean seeded) {

    public static final ModularAppearance DEFAULT_APPEARANCE = new ModularAppearance(
            Map.of(), 0x8c6245, 0xe5d8c1, 0x594433, 0x28272b, 0x909da1, 0x649586,
            false, "anime_layered_medium", 1.0f
    );

    public static final ModularAppearanceData EMPTY = new ModularAppearanceData(DEFAULT_APPEARANCE, false, false);

    public ModularAppearanceData {
        if (appearance == null) appearance = DEFAULT_APPEARANCE;
    }

    public static ModularAppearanceData createSeeded(String race, String subtype, String secondary,
                                                     boolean humanoid, long seed, int hairRgb, int accentRgb) {
        return new ModularAppearanceData(
                ModularAppearance.defaults(race, subtype, secondary, humanoid, seed, hairRgb, accentRgb),
                false,
                true
        );
    }

    public ModularAppearanceData withAppearance(ModularAppearance next) {
        return new ModularAppearanceData(next, raceOwnedDwarfism, true);
    }

    /**
     * Gender beard gate for data written to an entity: MCA villagers that are not male never keep a
     * beard trait (forced to "none"). Everything else is returned unchanged.
     */
    public static ModularAppearanceData enforceBeardGender(net.minecraft.world.entity.LivingEntity entity, ModularAppearanceData data) {
        if (data == null || !dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge.beardForbiddenByGender(entity)) return data;
        ModularAppearance stripped = data.appearance().withoutBeard();
        return stripped == data.appearance() ? data : data.withAppearance(stripped);
    }

    public ModularAppearanceData withRaceOwnedDwarfism(boolean owned) {
        return new ModularAppearanceData(appearance, owned, seeded);
    }

    public static final Codec<ModularAppearanceData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.unboundedMap(Codec.STRING, Codec.STRING)
                    .optionalFieldOf("fields", Map.of())
                    .forGetter(d -> d.appearance().toFields()),
            Codec.BOOL.optionalFieldOf("race_owned_dwarfism", false)
                    .forGetter(ModularAppearanceData::raceOwnedDwarfism),
            Codec.BOOL.optionalFieldOf("seeded", false)
                    .forGetter(ModularAppearanceData::seeded)
    ).apply(inst, (fields, owned, isSeeded) -> new ModularAppearanceData(
            ModularAppearance.fromFields(fields, DEFAULT_APPEARANCE),
            owned,
            isSeeded
    )));

    public static final StreamCodec<ByteBuf, ModularAppearanceData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public ModularAppearanceData decode(ByteBuf buf) {
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            Map<String, String> fields = new LinkedHashMap<>();
            for (int i = 0; i < count; i++) {
                String k = ByteBufCodecs.STRING_UTF8.decode(buf);
                String v = ByteBufCodecs.STRING_UTF8.decode(buf);
                fields.put(k, v);
            }
            boolean owned = buf.readBoolean();
            boolean isSeeded = buf.readBoolean();
            return new ModularAppearanceData(
                    ModularAppearance.fromFields(fields, DEFAULT_APPEARANCE),
                    owned,
                    isSeeded
            );
        }

        @Override
        public void encode(ByteBuf buf, ModularAppearanceData data) {
            Map<String, String> fields = data.appearance().toFields();
            ByteBufCodecs.VAR_INT.encode(buf, fields.size());
            for (var e : fields.entrySet()) {
                ByteBufCodecs.STRING_UTF8.encode(buf, e.getKey());
                ByteBufCodecs.STRING_UTF8.encode(buf, e.getValue());
            }
            buf.writeBoolean(data.raceOwnedDwarfism());
            buf.writeBoolean(data.seeded());
        }
    };
}
