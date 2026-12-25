package dev.yucktheslime.tensurahearthwright.modules.weapons;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisData;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

import java.util.UUID;

/**
 * Module L DataComponentType on ItemStack: tracks Named Weapon Legend kills, awakening state,
 * alignment (VALOR / MALICE / NEUTRAL), and lineage without stripping Apotheosis or vanilla enchants.
 */
public record WeaponLegendComponent(
    UUID legendId,
    int kills,
    int bossKills,
    boolean awakened,
    String legendTitle,
    WeaponAlignment alignment,
    String originalOwnerName,
    String lastHolderName
) {
    public static final UUID ZERO_UUID = new UUID(0L, 0L);

    public static final Codec<WeaponLegendComponent> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.optionalFieldOf("legend_id", ZERO_UUID.toString()).forGetter(c -> c.legendId.toString()),
        Codec.INT.optionalFieldOf("kills", 0).forGetter(WeaponLegendComponent::kills),
        Codec.INT.optionalFieldOf("boss_kills", 0).forGetter(WeaponLegendComponent::bossKills),
        Codec.BOOL.optionalFieldOf("awakened", false).forGetter(WeaponLegendComponent::awakened),
        Codec.STRING.optionalFieldOf("legend_title", "").forGetter(WeaponLegendComponent::legendTitle),
        Codec.STRING.optionalFieldOf("alignment", "neutral").forGetter(c -> c.alignment.getSerializedName()),
        Codec.STRING.optionalFieldOf("original_owner_name", "").forGetter(WeaponLegendComponent::originalOwnerName),
        Codec.STRING.optionalFieldOf("last_holder_name", "").forGetter(WeaponLegendComponent::lastHolderName)
    ).apply(instance, (idStr, kills, bossKills, awakened, title, alignStr, owner, holder) ->
        new WeaponLegendComponent(
            NemesisData.parseUuid(idStr).orElse(ZERO_UUID),
            kills,
            bossKills,
            awakened,
            title,
            WeaponAlignment.fromString(alignStr),
            owner,
            holder
        )
    ));

    public static final StreamCodec<ByteBuf, WeaponLegendComponent> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public WeaponLegendComponent decode(ByteBuf buf) {
            UUID id = NemesisData.parseUuid(ByteBufCodecs.STRING_UTF8.decode(buf)).orElse(ZERO_UUID);
            int kills = ByteBufCodecs.VAR_INT.decode(buf);
            int bossKills = ByteBufCodecs.VAR_INT.decode(buf);
            boolean awakened = ByteBufCodecs.BOOL.decode(buf);
            String title = ByteBufCodecs.STRING_UTF8.decode(buf);
            WeaponAlignment alignment = WeaponAlignment.fromString(ByteBufCodecs.STRING_UTF8.decode(buf));
            String owner = ByteBufCodecs.STRING_UTF8.decode(buf);
            String holder = ByteBufCodecs.STRING_UTF8.decode(buf);
            return new WeaponLegendComponent(id, kills, bossKills, awakened, title, alignment, owner, holder);
        }

        @Override
        public void encode(ByteBuf buf, WeaponLegendComponent val) {
            ByteBufCodecs.STRING_UTF8.encode(buf, val.legendId.toString());
            ByteBufCodecs.VAR_INT.encode(buf, val.kills);
            ByteBufCodecs.VAR_INT.encode(buf, val.bossKills);
            ByteBufCodecs.BOOL.encode(buf, val.awakened);
            ByteBufCodecs.STRING_UTF8.encode(buf, val.legendTitle);
            ByteBufCodecs.STRING_UTF8.encode(buf, val.alignment.getSerializedName());
            ByteBufCodecs.STRING_UTF8.encode(buf, val.originalOwnerName);
            ByteBufCodecs.STRING_UTF8.encode(buf, val.lastHolderName);
        }
    };

    public WeaponLegendComponent {
        legendId = legendId == null ? ZERO_UUID : legendId;
        kills = Math.max(0, kills);
        bossKills = Math.max(0, bossKills);
        legendTitle = legendTitle == null ? "" : legendTitle;
        alignment = alignment == null ? WeaponAlignment.NEUTRAL : alignment;
        originalOwnerName = originalOwnerName == null ? "" : originalOwnerName;
        lastHolderName = lastHolderName == null ? "" : lastHolderName;
    }

    public static WeaponLegendComponent fresh(String ownerName) {
        String safeOwner = ownerName == null ? "" : ownerName;
        return new WeaponLegendComponent(UUID.randomUUID(), 0, 0, false, "", WeaponAlignment.NEUTRAL, safeOwner, safeOwner);
    }

    public WeaponLegendComponent recordKill(boolean isBoss, String holderName, boolean killedInnocent) {
        UUID id = legendId.equals(ZERO_UUID) ? UUID.randomUUID() : legendId;
        String safeHolder = holderName == null ? lastHolderName : holderName;
        String owner = originalOwnerName.isBlank() ? safeHolder : originalOwnerName;
        WeaponAlignment nextAlign = alignment;
        if (killedInnocent) {
            nextAlign = WeaponAlignment.MALICE;
        } else if (nextAlign == WeaponAlignment.NEUTRAL && (isBoss || kills + 1 >= 5)) {
            nextAlign = WeaponAlignment.VALOR;
        }
        return new WeaponLegendComponent(
            id,
            kills + 1,
            bossKills + (isBoss ? 1 : 0),
            awakened,
            legendTitle,
            nextAlign,
            owner,
            safeHolder
        );
    }

    public WeaponLegendComponent awaken(String title) {
        UUID id = legendId.equals(ZERO_UUID) ? UUID.randomUUID() : legendId;
        return new WeaponLegendComponent(
            id,
            kills,
            bossKills,
            true,
            title == null || title.isBlank() ? defaultTitleFor(alignment) : title,
            alignment,
            originalOwnerName,
            lastHolderName
        );
    }

    public static String defaultTitleFor(WeaponAlignment align) {
        return switch (align) {
            case VALOR -> "Oathkeeper's Legend";
            case MALICE -> "Calamity's Fang";
            case NEUTRAL -> "Fabled Relic";
        };
    }

    public static boolean isEligibleNamedWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (!stack.has(DataComponents.CUSTOM_NAME)) return false;
        // Unbreakable legendary items can report isDamageableItem() == false even though
        // their original weapon has durability; keep named modded weapons eligible after awakening.
        return stack.getMaxDamage() > 0
            || stack.getItem() instanceof SwordItem
            || stack.getItem() instanceof AxeItem
            || stack.getItem() instanceof TridentItem
            || stack.getItem() instanceof ProjectileWeaponItem;
    }
}
