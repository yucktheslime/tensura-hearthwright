package dev.yucktheslime.tensurahearthwright.modules.rescue;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisData;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisHandler;
import dev.yucktheslime.tensurahearthwright.modules.reawakening.ReawakeningHandler;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendHandler;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Module K: Subordinate Corpse Rescue & Betrayal Theft.
 * Captures player drops at LOWEST priority so Corpse/Gravestone/Soulbound/Curios mods run first.
 * Aborts if canceled, keepInventory is true, or drops are empty; skips Soulbound/Curios KEEP items;
 * and removes every captured stack from drops to guarantee zero duplication or loss.
 */
public final class CorpseRescueHandler {
    private static int tickCounter = 0;

    private CorpseRescueHandler() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDrops(LivingDropsEvent event) {
        if (event.isCanceled()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!SuperPatchConfig.CORPSE_RESCUE_ENABLED.get()) return;
        if (!ModCompat.isMcaLoaded()) return;

        ServerLevel level = player.serverLevel();
        if (level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        if (event.getDrops().isEmpty()) return;

        LivingEntity rescuer = findEligibleRescuer(level, player);
        if (rescuer == null) return;

        executeRescueCapture(level, player, event.getDrops(), rescuer, -1.0);
    }

    /**
     * Checks whether a stack is protected by Soulbound, Curios KEEP, or keep-on-death enchantments/tags/NBT
     * so subordinate rescue or betrayal theft never steals or duplicates protected items.
     */
    public static boolean isProtectedKeepOnDeath(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;

        // 1) Enchantments & stored enchantments (Soulbound / keep-on-death)
        if (hasProtectedEnchantment(stack.get(DataComponents.ENCHANTMENTS))
            || hasProtectedEnchantment(stack.get(DataComponents.STORED_ENCHANTMENTS))) {
            return true;
        }

        // 2) CustomData NBT markers (Soulbound / Curios KEEP / keep_on_death)
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null && !customData.isEmpty() && isProtectedCustomTag(customData.copyTag())) {
            return true;
        }

        // 3) Item tags (e.g., soulbound / keep_on_death)
        return stack.getTags().anyMatch(tagKey -> {
            String path = tagKey.location().getPath().toLowerCase(Locale.ROOT);
            return path.contains("soulbound") || path.contains("soul_bound") || path.contains("keep_on_death");
        });
    }

    private static boolean hasProtectedEnchantment(ItemEnchantments enchants) {
        if (enchants == null || enchants.isEmpty()) return false;
        for (Holder<Enchantment> holder : enchants.keySet()) {
            String id = holder.unwrapKey()
                .map(k -> k.location().toString().toLowerCase(Locale.ROOT))
                .orElse("");
            if (isProtectedIdentifier(id)) return true;
        }
        return false;
    }

    public static boolean isProtectedIdentifier(String id) {
        if (id == null || id.isBlank()) return false;
        String lower = id.toLowerCase(Locale.ROOT);
        return lower.contains("soulbound")
            || lower.contains("soul_bound")
            || lower.contains("soulbinding")
            || lower.contains("keep_on_death")
            || lower.contains("keepondeath")
            || lower.contains("curios_keep");
    }

    public static boolean isProtectedCustomTag(CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return false;
        for (String key : tag.getAllKeys()) {
            String lowerKey = key.toLowerCase(Locale.ROOT);
            if (isProtectedIdentifier(lowerKey) || lowerKey.equals("always_keep") || lowerKey.equals("grave_keep")) {
                if (tag.getBoolean(key)) return true;
                String s = tag.getString(key).toUpperCase(Locale.ROOT);
                if (s.equals("KEEP") || s.equals("ALWAYS_KEEP") || s.equals("TRUE")) return true;
            }
            if (lowerKey.contains("curios") || lowerKey.equals("drop_rule") || lowerKey.equals("droprule")) {
                String s = tag.getString(key).toUpperCase(Locale.ROOT);
                if (s.equals("KEEP") || s.equals("ALWAYS_KEEP")) return true;
            }
        }
        return false;
    }

    /**
     * Core rescue capture logic; also callable from live verification with an explicit rescuer & optional betrayal roll override.
     * Passing theftRollOverride >= 0 forces deterministic betrayal theft check (e.g. 0.0 guarantees theft if eligible, 1.0 skips).
     */
    public static Optional<CorpseRescueSavedData.RescueJob> executeRescueCapture(
        ServerLevel level,
        ServerPlayer player,
        Collection<ItemEntity> drops,
        LivingEntity rescuer,
        double theftRollOverride
    ) {
        if (level == null || player == null || drops == null || drops.isEmpty() || rescuer == null) {
            return Optional.empty();
        }
        if (level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return Optional.empty();
        }

        List<ItemStack> captured = new ArrayList<>();
        List<CompoundTag> capturedTags = new ArrayList<>();
        Iterator<ItemEntity> it = drops.iterator();
        while (it.hasNext()) {
            ItemEntity ie = it.next();
            if (ie == null) continue;
            ItemStack st = ie.getItem();
            if (st.isEmpty()) continue;
            if (isProtectedKeepOnDeath(st)) {
                // Leave Soulbound / Curios KEEP items untouched in drops
                continue;
            }
            // Only take what can really be written down and read back. Anything else drops as normal, so nothing is lost.
            var written = NemesisHandler.TagHelper.saveStack(level, st);
            if (written.isEmpty() || !ItemStack.matches(st, ItemStack.parseOptional(level.registryAccess(), written.get()))) {
                TensuraHearthwrightMod.LOGGER.warn("[CorpseRescue] Left {} on the ground: it can't be saved exactly", st);
                continue;
            }
            captured.add(st.copy());
            // Preserve the exact validated snapshot. Do not serialize a second time after removing a drop.
            capturedTags.add(written.get().copy());
            it.remove(); // Remove captured stack from drops to guarantee zero duplication
        }
        if (captured.isEmpty()) return Optional.empty();

        String rescuerName = ReawakeningHandler.stripTitlePrefix(rescuer.getDisplayName().getString());
        NemesisData nemesis = rescuer.getData(ModAttachments.NEMESIS_DATA.get());
        int hearts = McaBridge.getHearts(rescuer, player);
        boolean resentful = nemesis.resentment() >= 50 || hearts < 0;

        boolean betrayed = false;
        List<ItemStack> stolenStacks = new ArrayList<>();
        List<CompoundTag> stolenTags = new ArrayList<>();
        List<ItemStack> returningStacks = new ArrayList<>(captured);
        List<CompoundTag> returnTags = new ArrayList<>(capturedTags);

        if (SuperPatchConfig.CORPSE_RESCUE_BETRAYAL_THEFT_ENABLED.get() && resentful) {
            double roll = theftRollOverride >= 0.0 ? theftRollOverride : rescuer.getRandom().nextDouble();
            if (roll < SuperPatchConfig.CORPSE_RESCUE_BETRAYAL_THEFT_CHANCE.get()) {
                betrayed = true;
                int bestIdx = pickBestGearIndex(returningStacks);
                if (bestIdx >= 0) {
                    stolenStacks.add(returningStacks.remove(bestIdx));
                    stolenTags.add(returnTags.remove(bestIdx));
                }
            }
        }

        if (betrayed && !stolenStacks.isEmpty()) {
            for (ItemStack st : stolenStacks) {
                WeaponLegendHandler.markNemesisIfAwakened(level, st);
            }
            NemesisData betrayedData = nemesis.withBetrayal(player.getUUID(), "corpse_theft");
            rescuer.setData(ModAttachments.NEMESIS_DATA.get(), betrayedData);
            NemesisHandler.triggerEscape(level, rescuer, stolenTags);

            String stolenName = stolenStacks.get(0).getHoverName().getString();
            player.sendSystemMessage(Component.literal(rescuerName + " betrayed you at your corpse and vanished with " + stolenName + "!")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        } else {
            player.sendSystemMessage(Component.literal(rescuerName + " recovered your belongings from your corpse and is bringing them to you...")
                .withStyle(ChatFormatting.AQUA));
        }

        long readyTick = level.getServer().overworld().getGameTime() + SuperPatchConfig.CORPSE_RESCUE_DELAY_TICKS.get();
        CorpseRescueSavedData.RescueJob job = new CorpseRescueSavedData.RescueJob(
            UUID.randomUUID(),
            player.getUUID(),
            rescuer.getUUID(),
            rescuerName,
            level.dimension().location().toString(),
            player.blockPosition(),
            returnTags,
            readyTick,
            betrayed,
            returnTags.isEmpty()
        );
        CorpseRescueSavedData.get(level).addJob(job);
        TensuraHearthwrightMod.LOGGER.debug("[CorpseRescue] Captured {} items for {} via {} (betrayed={})",
            captured.size(), player.getGameProfile().getName(), rescuerName, betrayed);
        return Optional.of(job);
    }

    public static int pickBestGearIndex(List<ItemStack> stacks) {
        if (stacks == null || stacks.isEmpty()) return -1;
        int bestIdx = 0;
        int bestScore = -1;
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack st = stacks.get(i);
            int score = 0;
            if (st.getItem() instanceof SwordItem || st.getItem() instanceof AxeItem || st.getItem() instanceof TridentItem) {
                score += 50;
            } else if (st.getItem() instanceof ArmorItem) {
                score += 35;
            }
            if (st.has(DataComponents.CUSTOM_NAME)) score += 25;
            if (st.isEnchanted()) score += 20;
            if (st.has(DataComponents.UNBREAKABLE)) score += 30;
            if (score > bestScore) {
                bestScore = score;
                bestIdx = i;
            }
        }
        return bestIdx;
    }

    public static LivingEntity findEligibleRescuer(ServerLevel level, ServerPlayer player) {
        double radius = SuperPatchConfig.CORPSE_RESCUE_RADIUS.get();
        int minHearts = SuperPatchConfig.CORPSE_RESCUE_MIN_HEARTS.get();
        AABB box = player.getBoundingBox().inflate(radius);
        return level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && McaBridge.isMcaVillager(e) && McaBridge.getHearts(e, player) >= minHearts)
            .stream()
            .min(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
            .orElse(null);
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!SuperPatchConfig.CORPSE_RESCUE_ENABLED.get()) return;
        deliverReadyJobs(player, false);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!SuperPatchConfig.CORPSE_RESCUE_ENABLED.get()) return;
        tickCounter++;
        if (tickCounter % 40 != 0) return;

        MinecraftServer server = event.getServer();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isAlive()) {
                deliverReadyJobs(player, false);
            }
        }
    }

    public static int deliverReadyJobs(ServerPlayer player, boolean ignoreDelay) {
        if (player == null || !player.isAlive()) return 0;
        ServerLevel level = player.serverLevel();
        CorpseRescueSavedData saved = CorpseRescueSavedData.get(level);
        List<CorpseRescueSavedData.RescueJob> pending = saved.getPendingForPlayer(player.getUUID());
        if (pending.isEmpty()) return 0;

        long gameTime = level.getServer().overworld().getGameTime();
        int deliveredJobs = 0;

        for (CorpseRescueSavedData.RescueJob job : pending) {
            if (!ignoreDelay && gameTime < job.readyTick()) continue;
            int count = 0;
            for (CompoundTag tag : job.itemTags()) {
                ItemStack stack = ItemStack.parseOptional(level.registryAccess(), tag);
                if (!stack.isEmpty()) {
                    if (!player.getInventory().add(stack)) {
                        player.drop(stack, false);
                    }
                    count++;
                } else {
                    TensuraHearthwrightMod.LOGGER.error("[CorpseRescue] Could not read back an item of {}: {}", player.getGameProfile().getName(), tag);
                }
            }
            saved.markCompleted(job.jobId());
            deliveredJobs++;

            level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.5, 0.8, 0.5, 0.08);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.2, player.getZ(), 12, 0.5, 0.6, 0.5, 0.02);
            level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.15f);

            if (job.betrayed()) {
                player.sendSystemMessage(Component.literal(job.rescuerName() + " left behind " + count + " of your remaining items before fleeing.")
                    .withStyle(ChatFormatting.YELLOW));
            } else {
                player.sendSystemMessage(Component.literal(job.rescuerName() + " safely delivered " + count + " rescued item(s) back to you!")
                    .withStyle(ChatFormatting.GREEN));
            }
        }

        if (deliveredJobs > 0) {
            saved.pruneCompleted(32);
        }
        return deliveredJobs;
    }
}
