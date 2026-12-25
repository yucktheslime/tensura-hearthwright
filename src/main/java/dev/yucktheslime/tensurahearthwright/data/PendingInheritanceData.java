package dev.yucktheslime.tensurahearthwright.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;
import java.util.UUID;

/**
 * 1.21.1 DataComponent payload attached to MCA BabyItem stacks before birthChild().
 * Carries a unique pendingId UUID so twins/triplets, remarriages, and rapid births
 * never collide in PendingInheritanceSavedData.
 * Preserved natively across CribEntity placement/reload via ItemStack#save/parseOptional.
 */
public record PendingInheritanceData(
    UUID pendingId,
    UUID motherUuid,
    UUID fatherUuid,
    String outcome,
    String motherRaceId,
    String fatherRaceId,
    double seededEp,
    double seededMagicules,
    List<String> inheritedSkillIds
) {
    public static final UUID ZERO_UUID = new UUID(0L, 0L);

    public static final Codec<PendingInheritanceData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        UUIDUtil.CODEC.optionalFieldOf("pending_id", ZERO_UUID).forGetter(PendingInheritanceData::pendingId),
        UUIDUtil.CODEC.optionalFieldOf("mother_uuid", ZERO_UUID).forGetter(PendingInheritanceData::motherUuid),
        UUIDUtil.CODEC.optionalFieldOf("father_uuid", ZERO_UUID).forGetter(PendingInheritanceData::fatherUuid),
        Codec.STRING.optionalFieldOf("outcome", "NATURAL_BIRTH").forGetter(PendingInheritanceData::outcome),
        Codec.STRING.optionalFieldOf("mother_race_id", "").forGetter(PendingInheritanceData::motherRaceId),
        Codec.STRING.optionalFieldOf("father_race_id", "").forGetter(PendingInheritanceData::fatherRaceId),
        Codec.DOUBLE.optionalFieldOf("seeded_ep", 0.0).forGetter(PendingInheritanceData::seededEp),
        Codec.DOUBLE.optionalFieldOf("seeded_magicules", 0.0).forGetter(PendingInheritanceData::seededMagicules),
        Codec.STRING.listOf().optionalFieldOf("inherited_skill_ids", List.of()).forGetter(PendingInheritanceData::inheritedSkillIds)
    ).apply(instance, PendingInheritanceData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PendingInheritanceData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public PendingInheritanceData decode(RegistryFriendlyByteBuf buf) {
            UUID pendingId = UUIDUtil.STREAM_CODEC.decode(buf);
            UUID mother = UUIDUtil.STREAM_CODEC.decode(buf);
            UUID father = UUIDUtil.STREAM_CODEC.decode(buf);
            String outcome = ByteBufCodecs.STRING_UTF8.decode(buf);
            String motherRace = ByteBufCodecs.STRING_UTF8.decode(buf);
            String fatherRace = ByteBufCodecs.STRING_UTF8.decode(buf);
            double ep = ByteBufCodecs.DOUBLE.decode(buf);
            double magicules = ByteBufCodecs.DOUBLE.decode(buf);
            List<String> skills = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf);
            return new PendingInheritanceData(pendingId, mother, father, outcome, motherRace, fatherRace, ep, magicules, skills);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, PendingInheritanceData value) {
            UUIDUtil.STREAM_CODEC.encode(buf, value.pendingId());
            UUIDUtil.STREAM_CODEC.encode(buf, value.motherUuid());
            UUIDUtil.STREAM_CODEC.encode(buf, value.fatherUuid());
            ByteBufCodecs.STRING_UTF8.encode(buf, value.outcome());
            ByteBufCodecs.STRING_UTF8.encode(buf, value.motherRaceId());
            ByteBufCodecs.STRING_UTF8.encode(buf, value.fatherRaceId());
            ByteBufCodecs.DOUBLE.encode(buf, value.seededEp());
            ByteBufCodecs.DOUBLE.encode(buf, value.seededMagicules());
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).encode(buf, value.inheritedSkillIds());
        }
    };

    public PendingInheritanceData withFreshId() {
        return new PendingInheritanceData(
            UUID.randomUUID(),
            this.motherUuid,
            this.fatherUuid,
            this.outcome,
            this.motherRaceId,
            this.fatherRaceId,
            this.seededEp,
            this.seededMagicules,
            this.inheritedSkillIds
        );
    }

    public boolean isAdoption() {
        return "ADOPTION".equalsIgnoreCase(this.outcome);
    }
}
