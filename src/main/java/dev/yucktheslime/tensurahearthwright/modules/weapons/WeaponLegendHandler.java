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

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.WEAPON_LEGENDS_ENABLED.get()) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)) return;

        ItemStack weapon = attacker.getMainHandItem();
        if (!WeaponLegendComponent.isEligibleNamedWeapon(weapon)) return;

        LivingEntity victim = event.getEntity();
        boolean isBoss = victim.getMaxHealth() >= 100.0f;
        boolean killedInnocent = McaBridge.isMcaVillager(victim);
        recordWeaponKill(level, attacker, weapon, isBoss, killedInnocent, victim, WeaponTraitHandler.isDirectMelee(event.getSource(),attacker));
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
            updated = updated.awaken(WeaponLegendComponent.defaultTitleFor(updated.alignment()));
            // Preserve all existing vanilla & Apotheosis components; only add UNBREAKABLE
            if (!weapon.has(DataComponents.UNBREAKABLE)) {
                weapon.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
            }
            justAwakened = true;
        }

        weapon.set(ModDataComponents.WEAPON_LEGEND.get(), updated);
        WeaponTraitHandler.onLegendKill(holder,weapon,updated,victim,justAwakened,directMelee);

        if (updated.awakened()) {
            boolean heldByNemesis = !(holder instanceof ServerPlayer)
                && holder.getData(ModAttachments.NEMESIS_DATA.get()).isBetrayed();
            LegendState state = heldByNemesis ? LegendState.NEMESIS : LegendState.HELD;
            Optional<CompoundTag> snap = NemesisHandler.TagHelper.saveStack(level, weapon);
            WeaponLegendRegistry.get(level).upsert(new WeaponLegendRegistry.LegendRecord(
                updated.legendId(),
                snap.orElseGet(CompoundTag::new),
                updated.kills(),
                updated.legendTitle(),
                updated.alignment(),
                updated.originalOwnerName(),
                state,
                0L
            ));
        }

        if (justAwakened) {
            level.sendParticles(ParticleTypes.END_ROD, holder.getX(), holder.getY() + 1.2, holder.getZ(), 32, 0.6, 0.8, 0.6, 0.08);
            level.playSound(null, holder.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.1f);
            if (holder instanceof ServerPlayer sp) {
                String wName = weapon.getHoverName().getString();
                sp.sendSystemMessage(Component.literal(wName + " has awakened as an Unbreakable Legend (" + updated.legendTitle() + ")!")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            }
            TensuraHearthwrightMod.LOGGER.debug("[WeaponLegends] Awakened {} ({}) at {} kills",
                weapon.getHoverName().getString(), updated.legendId(), updated.kills());
        }

        return updated;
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
