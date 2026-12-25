package dev.yucktheslime.tensurahearthwright.modules.weapons;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisData;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisHandler;
import dev.yucktheslime.tensurahearthwright.modules.reawakening.ReawakeningHandler;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.bus.api.EventPriority;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Module L: Named Weapon Legends & Unlosable Relics.
 * Tracks kills on custom-named weapons without stripping Apotheosis or vanilla enchants,
 * awakens them into Unbreakable Legends at threshold, preserves them ONLY on genuine item
 * destruction/despawn (never on chunk unload, dimension change, or pickup),
 * resurfaces strictly LOST relics on Tier-2 NPCs / returning Nemeses, and lets MCA villagers react.
 */
public final class WeaponLegendHandler {
    private static final Map<UUID, Long> RECENT_PICKUPS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> RECENT_EXPLODED_ITEMS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> VILLAGER_REACTION_COOLDOWN = new ConcurrentHashMap<>();
    private static int tickCounter = 0;

    private WeaponLegendHandler() {}

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (event.isCanceled() || WeaponTraitHandler.chaining() || !SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)) return;

        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.getCount()!=1 || !WeaponLegendComponent.isEligibleNamedWeapon(weapon)) return;

        LivingEntity victim = event.getEntity();
        boolean isBoss = WeaponTraitHandler.boss(victim) || victim.getMaxHealth() >= 100.0f;
        boolean killedInnocent = McaBridge.isMcaVillager(victim);
        boolean crit=WeaponTraitHandler.consumeCriticalKill(attacker, victim, weapon, event.getSource());
        recordWeaponKill(level, attacker, weapon, isBoss, killedInnocent, victim, WeaponTraitHandler.isDirectMelee(event.getSource(),attacker));
        if (crit) WeaponTraitHandler.queueGenocide(level,attacker,event);
    }

    public static WeaponLegendComponent recordWeaponKill(
        ServerLevel level,
        LivingEntity holder,
        ItemStack weapon,
        boolean isBoss,
        boolean killedInnocent
    ) {
        return recordWeaponKill(level,holder,weapon,isBoss,killedInnocent,null,false);
    }

    private static WeaponLegendComponent recordWeaponKill(ServerLevel level,LivingEntity holder,ItemStack weapon,
        boolean isBoss,boolean killedInnocent,LivingEntity victim,boolean directMelee) {
        String holderName = ReawakeningHandler.stripTitlePrefix(holder.getDisplayName().getString());
        WeaponLegendComponent current = weapon.get(ModDataComponents.WEAPON_LEGEND.get());
        if (current == null) {
            current = WeaponLegendComponent.fresh(holderName);
        }

        WeaponLegendComponent updated = current.recordKill(isBoss, holderName, killedInnocent);
        int threshold = SuperPatchConfig.WEAPON_LEGENDS_AWAKEN_KILLS.get();
        boolean justAwakened = false;

        if (!updated.awakened() && updated.kills() >= threshold) {
            // Authentically preserve the identity of the threshold-crossing victim in the permanent title.
            updated=awakenWeapon(level,holder,weapon,updated,victim,false,"");
            justAwakened=true;
        } else {
            weapon.set(ModDataComponents.WEAPON_LEGEND.get(),updated);
        }
        WeaponTraitHandler.onLegendKill(holder,weapon,updated,victim,justAwakened,directMelee);
        if(updated.awakened()) persistLegend(level,holder,weapon,updated);
        if(justAwakened) announceAwakening(level,holder,weapon,updated);
        return updated;
    }

    private static WeaponLegendComponent awakenWeapon(ServerLevel level, LivingEntity holder, ItemStack weapon,
            WeaponLegendComponent current, LivingEntity victim, boolean admin, String requestedPower) {
        var existing=weapon.getOrDefault(ModDataComponents.WEAPON_TRAITS.get(),WeaponTraitsComponent.EMPTY);
        String power=LegacyWeaponRules.existingMajor(existing.traits());
        // Automatic powers obey the ordinary trait-progression toggle; explicit OP selection is a test override.
        if (power.isEmpty() && WeaponTraitHandler.majorEnabled()
            && (WeaponTraitConfig.get(WeaponTraitConfig.PROGRESSION) || admin && !requestedPower.isEmpty())) {
            String type = victim == null ? "" : WeaponTraitHandler.exactType(victim);
            String variant = victim == null ? "" : WeaponTraitHandler.exactVariant(victim);
            String selected=requestedPower.isEmpty()?LegacyWeaponRules.select(current.legendId(),type,variant):requestedPower;
            if (WeaponTraitHandler.grantMajor(holder,weapon,current,selected)) power=selected;
        }
        String title=LegendTitles.of(current.legendId(),victim==null?"":WeaponTraitHandler.exactType(victim),
            victim==null?"":WeaponTraitHandler.exactVariant(victim),WeaponTraitHandler.legacyVictimName(victim),famousName(victim),
            power,current.alignment(),admin);
        WeaponLegendComponent awakened=current.awaken(title);
        // Modify only Hearthwright's own legend/traits and the vanilla unbreakable marker.
        if (!weapon.has(DataComponents.UNBREAKABLE)) weapon.set(DataComponents.UNBREAKABLE,new Unbreakable(true));
        weapon.set(ModDataComponents.WEAPON_LEGEND.get(),awakened);
        return awakened;
    }

    /** Players and True Dragons are remembered by name. A True Dragon's name comes first: "Varkesh, Storm True Dragon". */
    private static String famousName(LivingEntity victim) {
        if (victim instanceof net.minecraft.world.entity.player.Player player) return player.getGameProfile().getName();
        if (victim instanceof dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity && victim.getCustomName()!=null) {
            String full=victim.getCustomName().getString();
            int comma=full.indexOf(',');
            return comma>0?full.substring(0,comma):"";
        }
        return "";
    }

    private static void announceAwakening(ServerLevel level,LivingEntity holder,ItemStack weapon,WeaponLegendComponent awakened) {
        level.sendParticles(ParticleTypes.END_ROD, holder.getX(), holder.getY() + 1.2, holder.getZ(), 32, 0.6, 0.8, 0.6, 0.08);
        level.playSound(null, holder.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.1f);
        if (holder instanceof ServerPlayer sp) {
            sp.sendSystemMessage(Component.literal(weapon.getHoverName().getString()+" has awakened as an Unbreakable Legend ("+awakened.legendTitle()+")!")
                .withStyle(ChatFormatting.GOLD,ChatFormatting.BOLD));
        }
        TensuraHearthwrightMod.LOGGER.debug("[WeaponLegends] Awakened {} ({}) at {} real kills",weapon.getHoverName().getString(),awakened.legendId(),awakened.kills());
    }

    private static boolean persistLegend(ServerLevel level, LivingEntity holder, ItemStack weapon, WeaponLegendComponent legend) {
        boolean heldByNemesis = !(holder instanceof ServerPlayer) && holder.getData(ModAttachments.NEMESIS_DATA.get()).isBetrayed();
        Optional<CompoundTag> snap = NemesisHandler.TagHelper.saveStack(level, weapon);
        if (snap.isEmpty()) {
            // Never replace a prior intact recovery record with an empty, failed serialization.
            TensuraHearthwrightMod.LOGGER.warn("[WeaponLegends] Could not serialize active legend {}; kept existing registry record",legend.legendId());
            return false;
        }
        WeaponLegendRegistry.get(level).upsert(new WeaponLegendRegistry.LegendRecord(
            legend.legendId(),snap.get(),legend.kills(),legend.legendTitle(),legend.alignment(),legend.originalOwnerName(),
            heldByNemesis?LegendState.NEMESIS:LegendState.HELD,0L));
        return true;
    }

    /** Registered by the already registered WeaponLegendHandler, so no shared dragon/MCA command file edits are needed. */
    @SubscribeEvent
    public static void registerLegendAwaken(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hearthwright")
            .then(Commands.literal("legend").requires(src->src.hasPermission(2))
                .then(Commands.literal("awaken")
                    .executes(ctx->commandAwaken(ctx.getSource(),""))
                    .then(Commands.argument("power",StringArgumentType.word())
                        .suggests((ctx,builder)->SharedSuggestionProvider.suggest(LegacyWeaponRules.MAJOR_IDS,builder))
                        .executes(ctx->commandAwaken(ctx.getSource(),StringArgumentType.getString(ctx,"power")))))));
    }

    private static int commandAwaken(CommandSourceStack source,String power) {
        if(!source.hasPermission(2) || !(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Use this OP-only command as a player holding your named weapon."));
            return 0;
        }
        if(!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) {
            source.sendFailure(Component.literal("Weapon Legends is disabled in the server config."));
            return 0;
        }
        ItemStack weapon=player.getMainHandItem();
        if(weapon.getCount()!=1 || !WeaponLegendComponent.isEligibleNamedWeapon(weapon) || weapon.getItem() instanceof net.minecraft.world.item.ArmorItem) {
            source.sendFailure(Component.literal("Hold one eligible custom-named weapon in your main hand."));
            return 0;
        }
        if(!power.isEmpty() && (!LegacyWeaponRules.isMajor(power)||!WeaponTraitHandler.majorEnabled())) {
            source.sendFailure(Component.literal("Unknown major power, or the major-power module is disabled."));
            return 0;
        }
        WeaponLegendComponent current=weapon.get(ModDataComponents.WEAPON_LEGEND.get());
        if(current!=null&&current.awakened()) {
            source.sendFailure(Component.literal("This weapon is already awakened; its original legacy remains intact."));
            return 0;
        }
        var existing=weapon.getOrDefault(ModDataComponents.WEAPON_TRAITS.get(),WeaponTraitsComponent.EMPTY);
        if(!power.isEmpty() && (!LegacyWeaponRules.existingMajor(existing.traits()).isEmpty()
            || existing.traits().size()>=WeaponTraitsComponent.MAX_TRAITS)) {
            source.sendFailure(Component.literal("This weapon already contains a major power or all trait slots are occupied."));
            return 0;
        }
        if(current==null) current=WeaponLegendComponent.fresh(ReawakeningHandler.stripTitlePrefix(player.getDisplayName().getString()));
        // Ensure the exact original stack, including other mods' components, is serializable before mutating it.
        if(NemesisHandler.TagHelper.saveStack(player.serverLevel(),weapon).isEmpty()) {
            source.sendFailure(Component.literal("This item could not be serialized; no awakening was performed."));
            return 0;
        }
        // Explicit test awakening never modifies any real kill counters or invents a threshold-crossing victim.
        ItemStack candidate=weapon.copy();
        var result=awakenWeapon(player.serverLevel(),player,candidate,current,null,true,power);
        if(!persistLegend(player.serverLevel(),player,candidate,result)) {
            source.sendFailure(Component.literal("The recovery snapshot could not be saved; your original weapon was not changed."));
            return 0;
        }
        player.setItemSlot(EquipmentSlot.MAINHAND,candidate);
        announceAwakening(player.serverLevel(),player,candidate,result);
        source.sendSuccess(()->Component.literal("Awakened held weapon. Real kill count: "+result.kills()+". Legacy: "+result.legendTitle()),true);
        return 1;
    }

    @SubscribeEvent
    public static void onItemPickupPost(ItemEntityPickupEvent.Post event) {
        if (!(event.getItemEntity().level() instanceof ServerLevel level)) return;
        ItemStack stack = event.getOriginalStack();
        WeaponLegendComponent comp = stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if (comp != null && comp.awakened()) {
            long now = level.getServer().overworld().getGameTime();
            RECENT_PICKUPS.put(comp.legendId(), now);
            WeaponLegendRegistry.get(level).markHeld(comp.legendId());
        }
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) return;
        long now = level.getServer().overworld().getGameTime();
        for (Entity e : event.getAffectedEntities()) {
            if (e instanceof ItemEntity ie) {
                WeaponLegendComponent comp = ie.getItem().get(ModDataComponents.WEAPON_LEGEND.get());
                if (comp != null && comp.awakened()) {
                    RECENT_EXPLODED_ITEMS.put(ie.getUUID(), now);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onItemExpire(ItemExpireEvent event) {
        ItemEntity ie = event.getEntity();
        if (!(ie.level() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) return;
        markLostIfAwakened(level, ie.getItem());
    }

    /**
     * Pure classifier deciding whether an ItemEntity leaving a level represents genuine destruction
     * (lava/fire/cactus/void/explosion/KILLED) rather than chunk unload, dimension change, pickup, or merge.
     */
    public static boolean isGenuineItemDestruction(
        Entity.RemovalReason reason,
        boolean inLavaOrFire,
        boolean belowWorld,
        boolean inCactus,
        boolean inExplosion,
        boolean recentlyPickedUp,
        boolean stackEmpty
    ) {
        if (reason == null) return false;
        if (reason == Entity.RemovalReason.UNLOADED_TO_CHUNK
            || reason == Entity.RemovalReason.UNLOADED_WITH_PLAYER
            || reason == Entity.RemovalReason.CHANGED_DIMENSION) {
            return false;
        }
        if (recentlyPickedUp || stackEmpty) return false;
        if (reason == Entity.RemovalReason.KILLED) return true;
        if (reason == Entity.RemovalReason.DISCARDED) {
            return inLavaOrFire || belowWorld || inCactus || inExplosion;
        }
        return false;
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) return;
        if (!(event.getEntity() instanceof ItemEntity ie)) return;

        Entity.RemovalReason reason = ie.getRemovalReason();
        ItemStack stack = ie.getItem();
        WeaponLegendComponent comp = stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if (comp == null || !comp.awakened()) return;

        long now = level.getServer().overworld().getGameTime();
        Long pickedTick = RECENT_PICKUPS.get(comp.legendId());
        boolean recentlyPickedUp = pickedTick != null && (now - pickedTick) <= 5L;

        Long explodedTick = RECENT_EXPLODED_ITEMS.remove(ie.getUUID());
        boolean inExplosion = explodedTick != null && (now - explodedTick) <= 5L;

        boolean inLavaOrFire = ie.isOnFire() || ie.isInLava();
        boolean belowWorld = ie.getY() < level.getMinBuildHeight() - 16;
        boolean inCactus = isTouchingCactus(level, ie);

        if (!isGenuineItemDestruction(reason, inLavaOrFire, belowWorld, inCactus, inExplosion, recentlyPickedUp, stack.isEmpty())) {
            return;
        }

        markLostIfAwakened(level, stack);
    }

    private static boolean isTouchingCactus(ServerLevel level, ItemEntity ie) {
        BlockPos pos = ie.blockPosition();
        if (level.getBlockState(pos).is(Blocks.CACTUS)) return true;
        for (BlockPos adj : new BlockPos[]{pos.north(), pos.south(), pos.east(), pos.west(), pos.below()}) {
            if (level.getBlockState(adj).is(Blocks.CACTUS)) return true;
        }
        return false;
    }

    public static boolean markLostIfAwakened(ServerLevel level, ItemStack stack) {
        if (level == null || stack == null || stack.isEmpty()) return false;
        WeaponLegendComponent comp = stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if (comp == null || !comp.awakened()) return false;

        long now = level.getServer().overworld().getGameTime();
        WeaponLegendRegistry reg = WeaponLegendRegistry.get(level);
        // Resurface the actual final stack, including spent/stored magicules and any latest native affixes.
        // Never revive an older snapshot when serialization fails.
        Optional<CompoundTag> snap = NemesisHandler.TagHelper.saveStack(level, stack);
        if (snap.isEmpty()) return false;
        reg.upsert(new WeaponLegendRegistry.LegendRecord(
            comp.legendId(), snap.get(), comp.kills(), comp.legendTitle(), comp.alignment(), comp.originalOwnerName(), LegendState.LOST, now
        ));
        return true;
    }

    public static boolean markNemesisIfAwakened(ServerLevel level, ItemStack stack) {
        if (level == null || stack == null || stack.isEmpty()) return false;
        WeaponLegendComponent comp = stack.get(ModDataComponents.WEAPON_LEGEND.get());
        if (comp == null || !comp.awakened()) return false;

        WeaponLegendRegistry reg = WeaponLegendRegistry.get(level);
        Optional<CompoundTag> snap = NemesisHandler.TagHelper.saveStack(level, stack);
        if (snap.isEmpty()) return false;
        reg.upsert(new WeaponLegendRegistry.LegendRecord(
            comp.legendId(), snap.get(), comp.kills(), comp.legendTitle(), comp.alignment(), comp.originalOwnerName(), LegendState.NEMESIS, 0L
        ));
        return true;
    }

    /**
     * Attempts to resurface a strictly LOST Legendary Weapon onto a Tier-2 Reawakened NPC or returning Nemesis.
     * Refuses to resurface any legend whose state is HELD or NEMESIS.
     */
    public static Optional<WeaponLegendRegistry.LegendRecord> tryResurfaceOnNpc(ServerLevel level, LivingEntity npc, boolean force) {
        if (level == null || npc == null || !SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) return Optional.empty();
        if (!force && npc.getRandom().nextDouble() > SuperPatchConfig.WEAPON_LEGENDS_RESURFACE_CHANCE.get()) {
            return Optional.empty();
        }
        boolean isNemesis = npc.getData(ModAttachments.NEMESIS_DATA.get()).isBetrayed();
        LegendState targetState = isNemesis ? LegendState.NEMESIS : LegendState.HELD;

        WeaponLegendRegistry reg = WeaponLegendRegistry.get(level);
        Optional<WeaponLegendRegistry.LegendRecord> claimed = reg.claimNextLost(targetState);
        if (claimed.isEmpty()) return Optional.empty();

        WeaponLegendRegistry.LegendRecord rec = claimed.get();
        ItemStack stack = ItemStack.parseOptional(level.registryAccess(), rec.itemSnapshot());
        if (stack.isEmpty()) {
            reg.markLost(rec.legendId(), level.getServer().overworld().getGameTime());
            return Optional.empty();
        }

        npc.setItemSlot(EquipmentSlot.MAINHAND, stack);
        String npcName = ReawakeningHandler.stripTitlePrefix(npc.getDisplayName().getString());
        String wName = stack.getHoverName().getString();

        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(npc) <= 48.0 * 48.0) {
                player.sendSystemMessage(Component.literal("The lost Legend " + wName + " has resurfaced in the hands of " + npcName + "!")
                    .withStyle(ChatFormatting.GOLD));
            }
        }
        return claimed;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get() || !ModCompat.isMcaLoaded()) return;
        tickCounter++;
        if (tickCounter % 40 != 0) return;

        MinecraftServer server = event.getServer();
        long gameTime = server.overworld().getGameTime();
        long cooldown = SuperPatchConfig.WEAPON_LEGENDS_VILLAGER_REACTION_COOLDOWN_TICKS.get();

        // Periodically prune stale pickup/explosion caches
        if (tickCounter % 400 == 0) {
            RECENT_PICKUPS.entrySet().removeIf(e -> (gameTime - e.getValue()) > 100L);
            RECENT_EXPLODED_ITEMS.entrySet().removeIf(e -> (gameTime - e.getValue()) > 100L);
        }

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            checkVillagerRecognition(player, gameTime, cooldown);
        }
    }

    /**
     * Checks nearby MCA villagers for recognition of an awakened Legendary Weapon in the player's main hand.
     * Returns the number of villagers that reacted.
     */
    public static int checkVillagerRecognition(ServerPlayer player, long gameTime, long cooldownTicks) {
        ItemStack held = player.getMainHandItem();
        WeaponLegendComponent comp = held.get(ModDataComponents.WEAPON_LEGEND.get());
        if (comp == null || !comp.awakened()) return 0;

        ServerLevel level = player.serverLevel();
        AABB box = player.getBoundingBox().inflate(10.0);
        int reacted = 0;

        for (LivingEntity villager : level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e.isAlive() && McaBridge.isMcaVillager(e))) {
            Long last = VILLAGER_REACTION_COOLDOWN.get(villager.getUUID());
            if (last != null && (gameTime - last) < cooldownTicks) continue;

            VILLAGER_REACTION_COOLDOWN.put(villager.getUUID(), gameTime);
            String vName = ReawakeningHandler.stripTitlePrefix(villager.getDisplayName().getString());
            String wName = held.getHoverName().getString();
            String line = switch (comp.alignment()) {
                case VALOR -> vName + ": \"Is that truly " + wName + "? Legends speak of its " + comp.kills() + " victories!\"";
                case MALICE -> vName + ": \"Keep " + wName + " away from us... everyone has heard of the blood on that blade!\"";
                case NEUTRAL -> vName + ": \"I recognize " + wName + "—a fabled relic with " + comp.kills() + " foes felled.\"";
            };
            ChatFormatting color = comp.alignment() == WeaponAlignment.MALICE ? ChatFormatting.RED : ChatFormatting.GOLD;
            player.sendSystemMessage(Component.literal(line).withStyle(color));
            reacted++;
            break;
        }
        return reacted;
    }
}
