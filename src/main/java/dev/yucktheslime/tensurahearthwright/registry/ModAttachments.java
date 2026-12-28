package dev.yucktheslime.tensurahearthwright.registry;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyData;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearanceData;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisData;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonIdentityData;
import dev.yucktheslime.tensurahearthwright.modules.reawakening.ReawakeningData;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, TensuraHearthwrightMod.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<String>> CULTIVATION_EYE_EFFECT =
        ATTACHMENTS.register("cultivation_eye_effect", () -> AttachmentType.builder(() -> "none")
            .serialize(com.mojang.serialization.Codec.STRING).copyOnDeath().build());

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<DescendantTensuraData>> DESCENDANT_TENSURA =
        ATTACHMENTS.register(
            "descendant_tensura",
            () -> AttachmentType.builder(() -> DescendantTensuraData.EMPTY)
                .serialize(DescendantTensuraData.CODEC)
                .build()
        );

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<HearthwrightBodyData>> HEARTHWRIGHT_BODY =
        ATTACHMENTS.register(
            "hearthwright_body",
            () -> AttachmentType.builder(() -> HearthwrightBodyData.DEFAULT)
                .serialize(HearthwrightBodyData.CODEC)
                .copyOnDeath()
                .build()
        );

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ModularAppearanceData>> MODULAR_APPEARANCE =
        ATTACHMENTS.register(
            "modular_appearance",
            () -> AttachmentType.builder(() -> ModularAppearanceData.EMPTY)
                .serialize(ModularAppearanceData.CODEC)
                .copyOnDeath()
                .build()
        );

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ReawakeningData>> REAWAKENING_DATA =
        ATTACHMENTS.register(
            "reawakening_data",
            () -> AttachmentType.builder(() -> ReawakeningData.EMPTY)
                .serialize(ReawakeningData.CODEC)
                .build()
        );

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<NemesisData>> NEMESIS_DATA =
        ATTACHMENTS.register(
            "nemesis_data",
            () -> AttachmentType.builder(() -> NemesisData.EMPTY)
                .serialize(NemesisData.CODEC)
                .build()
        );

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<DragonIdentityData>> DRAGON_IDENTITY =
        ATTACHMENTS.register(
            "dragon_identity",
            () -> AttachmentType.builder(() -> DragonIdentityData.EMPTY)
                .serialize(DragonIdentityData.CODEC)
                .copyOnDeath()
                .build()
        );

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ShadowState>> SHADOW_SLIME =
        ATTACHMENTS.register(
            "shadow_slime",
            () -> AttachmentType.builder(() -> ShadowState.NEW)
                .serialize(ShadowState.CODEC)
                .copyOnDeath()
                .build()
        );

    /** Private, owner-only internal manifestation record; never exposed as an inventory slot. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<net.minecraft.world.item.ItemStack>> SHADOW_BLADE =
        ATTACHMENTS.register("shadow_blade", () -> AttachmentType.builder(() -> net.minecraft.world.item.ItemStack.EMPTY)
            .serialize(net.minecraft.world.item.ItemStack.OPTIONAL_CODEC).copyOnDeath().build());

    private ModAttachments() {}

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
    }
}
