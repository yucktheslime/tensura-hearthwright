package dev.yucktheslime.tensurahearthwright;

import com.mojang.logging.LogUtils;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightEditorCategories;
import dev.yucktheslime.tensurahearthwright.client.HearthwrightClientInit;
import dev.yucktheslime.tensurahearthwright.compat.IronsSpellsBridge;
import dev.yucktheslime.tensurahearthwright.compat.KingdomCompatBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.mixin.SuperPatchMixinPlugin;
import dev.yucktheslime.tensurahearthwright.modules.combat.DescendantCombatHandler;
import dev.yucktheslime.tensurahearthwright.modules.heirloom.HeirloomBladeAuraHandler;
import dev.yucktheslime.tensurahearthwright.modules.pvp.PvpGuardDefenseHandler;
import dev.yucktheslime.tensurahearthwright.modules.reputation.DescendantReputationHandler;
import dev.yucktheslime.tensurahearthwright.network.HearthwrightBodySyncHandler;
import dev.yucktheslime.tensurahearthwright.network.SyncDescendantTensuraPayload;
import dev.yucktheslime.tensurahearthwright.network.SyncHearthwrightBodyPayload;
import dev.yucktheslime.tensurahearthwright.network.SyncModularAppearancePayload;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import dev.yucktheslime.tensurahearthwright.network.SyncBossVfxPayload;
import dev.yucktheslime.tensurahearthwright.network.SyncReputationReactionPayload;
import dev.yucktheslime.tensurahearthwright.network.SyncSpellCirclePayload;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import dev.yucktheslime.tensurahearthwright.registry.ModCreativeTabs;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;

@Mod(TensuraHearthwrightMod.MOD_ID)
public final class TensuraHearthwrightMod {
    public static final String MOD_ID = "tensura_hearthwright";
    public static final Logger LOGGER = LogUtils.getLogger();
    private final String modVersion;

    public TensuraHearthwrightMod(IEventBus modEventBus, ModContainer modContainer) {
        ModDataComponents.register(modEventBus);
        ModAttachments.register(modEventBus);
        ModEntities.register(modEventBus);
        ModItems.register(modEventBus);
        dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonModels.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        dev.yucktheslime.tensurahearthwright.modules.roleplay.web.StoryRelics.register(modEventBus);
        this.modVersion = modContainer.getModInfo().getVersion().toString();
        dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationItems.register(modEventBus);
        dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinSocietyRegistry.register(modEventBus);
        dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKingEffects.register(modEventBus);
        dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowGift.register(modEventBus);
        if (ModCompat.isTensuraLoaded()) dev.yucktheslime.tensurahearthwright.modules.shadow.tensura.NativeShadow.register(); // its skills belong to Tensura's own registries
        if (ModCompat.isTensuraLoaded()) dev.yucktheslime.tensurahearthwright.modules.crossreverie.NativeCrossReverie.register();
        if (ModCompat.isTensuraLoaded() && ModCompat.isMcaLoaded()) dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonRegistration.register();

        modContainer.registerConfig(ModConfig.Type.SERVER, SuperPatchConfig.SPEC, "tensura_hearthwright-server.toml");
        modContainer.registerConfig(ModConfig.Type.SERVER, dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonScale.SPEC, "tensura_hearthwright-her-summon.toml");
        modContainer.registerConfig(ModConfig.Type.SERVER, dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningConfig.SPEC, "tensura_hearthwright-spell-learning.toml");
        modContainer.registerConfig(ModConfig.Type.SERVER, dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitConfig.SPEC, "tensura_hearthwright-weapon-traits.toml");
        modEventBus.addListener(this::onCommonSetup);
        modEventBus.addListener(this::onRegisterPayloads);

        // Phase 1-3 Server/Common Gameplay Modules (zero entity replacement)
        NeoForge.EVENT_BUS.register(HeirloomBladeAuraHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.roleplay.RoleplayEvents.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryEvents.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.roleplay.web.StoryWitness.class);
        NeoForge.EVENT_BUS.register(DescendantCombatHandler.class);
        NeoForge.EVENT_BUS.register(PvpGuardDefenseHandler.class);
        NeoForge.EVENT_BUS.register(DescendantReputationHandler.class);
        NeoForge.EVENT_BUS.register(HearthwrightBodySyncHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.appearance.RaceColorLockHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.appearance.RaceHeightLockHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.appearance.VisualRefreshHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.command.HearthwrightCommands.class);
        // Phase 5 (v0.3.0) Living World Modules (zero entity replacement)
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.reawakening.ReawakeningHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.rescue.CorpseRescueHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.family.FamilyDramaHandler.class);
        // Phase 6 (v0.4.0) Advanced Boss & True Dragon AI Modules (zero entity replacement)
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.boss.ElementalAffinityHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.boss.GluttonyEscalationHandler.class);
        dev.yucktheslime.tensurahearthwright.network.StoryAnswerPayload.alsoFor((player, story, choice) -> dev.yucktheslime.tensurahearthwright.modules.dragon.DragonTalk.answer(player, story, choice)
            || dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk.answer(player, story, choice)
            || dev.yucktheslime.tensurahearthwright.modules.boss.mercy.YieldTalk.answer(player, story, choice)
            || dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryBoard.answer(player, story, choice)
            || ModCompat.isTensuraLoaded() && dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieChoice.answer(player, story, choice));
        // Phase 7 (v0.5.0) Reputation Reactions & Add-on Coexistence (zero entity replacement)
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.reputation.ReputationReactionHandler.class);
        // Phase 8 (v0.6.0) Dragon Humanization, Empty Soul Vessel, Ice & Fire Stage-5 Ascension & Humanoid Social Gate
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.dragon.IafWyvernAscension.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.social.TensuraSocialCallbackBridge.class);
        dev.yucktheslime.tensurahearthwright.compat.learned.SpellLearningEvents.registerOptionalHooks();
        // v0.6.1 Chaos Dragon: non-natural spawn guard + player-only Ender Dragon Egg charging ritual
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.chaos.ChaosNaturalSpawnGuard.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.chaos.ChaosDragonEggRitualHandler.class);
        // v0.6.2 Clean-Room Tensura Goblin Society (camps, raids, kidnapping/rescue, scepter, inheritance)
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinSocietyEventHandler.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.goblin.NativeTensuraGoblinSociety.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowArms.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.shadow.Atomic.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.shadow.LightBox.class);
        NeoForge.EVENT_BUS.register(dev.yucktheslime.tensurahearthwright.modules.shadow.SlowWorld.class);
        NeoForge.EVENT_BUS.addListener(this::onServerStarted);

        // Phase 4 Module H + rc5 Body & Racial Visuals: Strictly client-isolated
        if (FMLEnvironment.dist.isClient()) {
            ClientInit.register(modEventBus);
        }
    }

    private void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        // Raise this whenever a message below gains or loses a field, so a client and server with different jars refuse each other cleanly.
        // 2: LegendVfxPayload carries the holder.
        PayloadRegistrar registrar = event.registrar("2");
        dev.yucktheslime.tensurahearthwright.network.HerSummonCastPayload.register(registrar);
        dev.yucktheslime.tensurahearthwright.network.HerSummonLearnedPayload.register(registrar);
        dev.yucktheslime.tensurahearthwright.network.SetVillagerRacePayload.register(registrar);
        dev.yucktheslime.tensurahearthwright.network.SyncCultivationEyeEffectPayload.register(registrar);
        registrar.playToClient(
                dev.yucktheslime.tensurahearthwright.network.SyncWyvernAscensionPayload.TYPE,
                dev.yucktheslime.tensurahearthwright.network.SyncWyvernAscensionPayload.STREAM_CODEC,
                dev.yucktheslime.tensurahearthwright.network.SyncWyvernAscensionPayload::receive
        );
        registrar.playToClient(
                dev.yucktheslime.tensurahearthwright.network.LegendVfxPayload.TYPE,
                dev.yucktheslime.tensurahearthwright.network.LegendVfxPayload.STREAM_CODEC,
                dev.yucktheslime.tensurahearthwright.network.LegendVfxPayload::receive
        );
        registrar.playBidirectional(
                SyncHearthwrightBodyPayload.TYPE,
                SyncHearthwrightBodyPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.flow().isServerbound()) {
                        SyncHearthwrightBodyPayload.handleOnServer(payload, context);
                    } else {
                        SyncHearthwrightBodyPayload.handleOnClient(payload, context);
                    }
                }
        );
        registrar.playBidirectional(
                SyncDescendantTensuraPayload.TYPE,
                SyncDescendantTensuraPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.flow().isServerbound()) {
                        SyncDescendantTensuraPayload.handleOnServer(payload, context);
                    } else {
                        SyncDescendantTensuraPayload.handleOnClient(payload, context);
                    }
                }
        );
        registrar.playBidirectional(
                SyncModularAppearancePayload.TYPE,
                SyncModularAppearancePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.flow().isServerbound()) {
                        SyncModularAppearancePayload.handleOnServer(payload, context);
                    } else {
                        SyncModularAppearancePayload.handleOnClient(payload, context);
                    }
                }
        );
        registrar.playBidirectional(
                SyncSpellCirclePayload.TYPE,
                SyncSpellCirclePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.flow().isServerbound()) {
                        SyncSpellCirclePayload.handleOnServer(payload, context);
                    } else {
                        SyncSpellCirclePayload.handleOnClient(payload, context);
                    }
                }
        );
        registrar.playBidirectional(
                SyncBossVfxPayload.TYPE,
                SyncBossVfxPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.flow().isServerbound()) {
                        SyncBossVfxPayload.handleOnServer(payload, context);
                    } else {
                        SyncBossVfxPayload.handleOnClient(payload, context);
                    }
                }
        );
        registrar.playBidirectional(
                SyncReputationReactionPayload.TYPE,
                SyncReputationReactionPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.flow().isServerbound()) {
                        SyncReputationReactionPayload.handleOnServer(payload, context);
                    } else {
                        SyncReputationReactionPayload.handleOnClient(payload, context);
                    }
                }
        );
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        dev.yucktheslime.tensurahearthwright.compat.ftb.QuestBook.install();
        event.enqueueWork(() -> {
            ModItems.registerDispenserBehaviors();
            // Only now: in the constructor this would load Tensura classes before its races and skills are registered.
            dev.yucktheslime.tensurahearthwright.modules.social.TensuraSocialCallbackBridge.registerOptionalHooks();
            // Before any quest file is read, on servers and clients: MCA: Quests learns the words our stories use.
            dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryQuestTypes.register();
            HearthwrightEditorCategories.validate();
            LOGGER.info("[Tensura Hearthwright] Loaded NeoForge 1.21.1 Super Patch v{}. Core stack: tensura={}, mca={}, toi={}, minecolonies={}, irons_spellbooks={}, kubejs={}, ftbquests={}",
                this.modVersion,
                ModCompat.isTensuraLoaded(),
                ModCompat.isMcaLoaded(),
                ModCompat.isToiLoaded(),
                ModCompat.isMineColoniesLoaded(),
                ModCompat.isIronsSpellbooksLoaded(),
                ModCompat.isKubeJsLoaded(),
                ModCompat.isFtbQuestsLoaded()
            );
            KingdomCompatBridge.init();
            KingdomCompatBridge.logEcosystemSummary();
            IronsSpellsBridge.initAddonDetection();
            IronsSpellsBridge.logAddonStackSummary();
            LOGGER.info("[Tensura Hearthwright] v{} Add-on Coexistence: mca_social_expansion={}, irons_pockets={} (soft_reflection_only=true), smallcolonies={} (citizen_detection_only=true), mca_colony_integration={} (sneak_interact_untouched=true), apotheosis={}, iceandfire={}",
                this.modVersion,
                ModCompat.isMcaSocialExpansionLoaded(),
                ModCompat.isIronsPocketsLoaded(),
                ModCompat.isSmallColoniesLoaded(),
                ModCompat.isMcaColonyIntegrationLoaded(),
                ModCompat.isApotheosisLoaded(),
                ModCompat.isIceAndFireLoaded()
            );
        });
    }

    private void onServerStarted(ServerStartedEvent event) {
        SuperPatchMixinPlugin.reportUnappliedMixinsOnce();
    }

    /**
     * Separate static holder class so the JVM verifier on a dedicated server never resolves
     * any client-only classes when loading TensuraHearthwrightMod.
     */
    private static final class ClientInit {
        private static void register(IEventBus modEventBus) {
            HearthwrightClientInit.register(modEventBus);
        }
    }
}

