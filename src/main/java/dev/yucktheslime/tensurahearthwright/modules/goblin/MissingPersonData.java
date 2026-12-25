package dev.yucktheslime.tensurahearthwright.modules.goblin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/**
 * Immutable Missing Person Poster record preserving original villager identity & snapshot
 * for Rescue Order recovery with zero entity duplication.
 */
public record MissingPersonData(
    String villagerUuid,
    String name,
    String gender,
    String profession,
    String originalRace,
    String entityTypeId,
    CompoundTag entityNbt,
    int abductedX,
    int abductedY,
    int abductedZ,
    boolean rescued
) {
    public static final MissingPersonData EMPTY = new MissingPersonData(
        new UUID(0L, 0L).toString(),
        "Unknown Villager",
        "Unknown",
        "villager",
        "tensura:human",
        "minecraft:villager",
        new CompoundTag(),
        0, 64, 0,
        false
    );

    public static final Codec<MissingPersonData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
        Codec.STRING.fieldOf("villagerUuid").forGetter(MissingPersonData::villagerUuid),
        Codec.STRING.fieldOf("name").forGetter(MissingPersonData::name),
        Codec.STRING.fieldOf("gender").forGetter(MissingPersonData::gender),
        Codec.STRING.fieldOf("profession").forGetter(MissingPersonData::profession),
        Codec.STRING.fieldOf("originalRace").forGetter(MissingPersonData::originalRace),
        Codec.STRING.fieldOf("entityTypeId").forGetter(MissingPersonData::entityTypeId),
        CompoundTag.CODEC.optionalFieldOf("entityNbt", new CompoundTag()).forGetter(MissingPersonData::entityNbt),
        Codec.INT.optionalFieldOf("abductedX", 0).forGetter(MissingPersonData::abductedX),
        Codec.INT.optionalFieldOf("abductedY", 64).forGetter(MissingPersonData::abductedY),
        Codec.INT.optionalFieldOf("abductedZ", 0).forGetter(MissingPersonData::abductedZ),
        Codec.BOOL.optionalFieldOf("rescued", false).forGetter(MissingPersonData::rescued)
    ).apply(inst, MissingPersonData::new));

    public static final StreamCodec<ByteBuf, MissingPersonData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MissingPersonData decode(ByteBuf buf) {
            String uuid = ByteBufCodecs.STRING_UTF8.decode(buf);
            String name = ByteBufCodecs.STRING_UTF8.decode(buf);
            String gender = ByteBufCodecs.STRING_UTF8.decode(buf);
            String profession = ByteBufCodecs.STRING_UTF8.decode(buf);
            String race = ByteBufCodecs.STRING_UTF8.decode(buf);
            String typeId = ByteBufCodecs.STRING_UTF8.decode(buf);
            CompoundTag nbt = ByteBufCodecs.COMPOUND_TAG.decode(buf);
            int x = ByteBufCodecs.VAR_INT.decode(buf);
            int y = ByteBufCodecs.VAR_INT.decode(buf);
            int z = ByteBufCodecs.VAR_INT.decode(buf);
            boolean rescued = ByteBufCodecs.BOOL.decode(buf);
            return new MissingPersonData(uuid, name, gender, profession, race, typeId, nbt, x, y, z, rescued);
        }

        @Override
        public void encode(ByteBuf buf, MissingPersonData d) {
            ByteBufCodecs.STRING_UTF8.encode(buf, d.villagerUuid());
            ByteBufCodecs.STRING_UTF8.encode(buf, d.name());
            ByteBufCodecs.STRING_UTF8.encode(buf, d.gender());
            ByteBufCodecs.STRING_UTF8.encode(buf, d.profession());
            ByteBufCodecs.STRING_UTF8.encode(buf, d.originalRace());
            ByteBufCodecs.STRING_UTF8.encode(buf, d.entityTypeId());
            ByteBufCodecs.COMPOUND_TAG.encode(buf, d.entityNbt() == null ? new CompoundTag() : d.entityNbt());
            ByteBufCodecs.VAR_INT.encode(buf, d.abductedX());
            ByteBufCodecs.VAR_INT.encode(buf, d.abductedY());
            ByteBufCodecs.VAR_INT.encode(buf, d.abductedZ());
            ByteBufCodecs.BOOL.encode(buf, d.rescued());
        }
    };

    public boolean isValid() {
        return villagerUuid != null && !villagerUuid.isBlank()
            && !villagerUuid.equals(new UUID(0L, 0L).toString())
            && name != null && !name.isBlank();
    }

    public UUID parsedUuid() {
        try {
            return UUID.fromString(villagerUuid);
        } catch (Exception e) {
            return new UUID(0L, 0L);
        }
    }

    public MissingPersonData markRescued() {
        return new MissingPersonData(
            villagerUuid, name, gender, profession, originalRace, entityTypeId,
            entityNbt == null ? new CompoundTag() : entityNbt.copy(),
            abductedX, abductedY, abductedZ, true
        );
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("villagerUuid", villagerUuid == null ? "" : villagerUuid);
        tag.putString("name", name == null ? "Unknown Villager" : name);
        tag.putString("gender", gender == null ? "Unknown" : gender);
        tag.putString("profession", profession == null ? "villager" : profession);
        tag.putString("originalRace", originalRace == null ? "tensura:human" : originalRace);
        tag.putString("entityTypeId", entityTypeId == null ? "minecraft:villager" : entityTypeId);
        tag.put("entityNbt", entityNbt == null ? new CompoundTag() : entityNbt.copy());
        tag.putInt("abductedX", abductedX);
        tag.putInt("abductedY", abductedY);
        tag.putInt("abductedZ", abductedZ);
        tag.putBoolean("rescued", rescued);
        return tag;
    }

    public static MissingPersonData fromTag(CompoundTag tag) {
        if (tag == null || !tag.contains("villagerUuid")) return EMPTY;
        return new MissingPersonData(
            tag.getString("villagerUuid"),
            tag.getString("name"),
            tag.getString("gender"),
            tag.getString("profession"),
            tag.getString("originalRace"),
            tag.getString("entityTypeId"),
            tag.contains("entityNbt") ? tag.getCompound("entityNbt").copy() : new CompoundTag(),
            tag.getInt("abductedX"),
            tag.getInt("abductedY"),
            tag.getInt("abductedZ"),
            tag.getBoolean("rescued")
        );
    }
}
