package dev.yucktheslime.tensurahearthwright.modules.procreation;

import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.data.PendingInheritanceData;
import dev.yucktheslime.tensurahearthwright.data.PendingInheritanceSavedData;
import dev.yucktheslime.tensurahearthwright.modules.inheritance.MagicInheritanceService;
import dev.yucktheslime.tensurahearthwright.modules.race.RaceCompatibilityService;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import it.unimi.dsi.fastutil.objects.Object2LongArrayMap;
import net.conczin.mca.entity.VillagerEntityMCA;
import dev.yucktheslime.tensurahearthwright.modules.family.BossFamily;
import net.conczin.mca.item.BabyItem;
import net.conczin.mca.item.components.BabyParentsComponent;
import net.conczin.mca.registry.DataComponentsMCA;
import net.conczin.mca.server.world.data.FamilyTree;
import net.conczin.mca.server.world.data.FamilyTreeNode;
import net.conczin.mca.server.world.data.PlayerSaveData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Static delegation target for all Phase 2 MCA Reborn Mixins.
 * Hardened against adoption double-fires, full-inventory baby loss, twins/triplets collision,
 * FamilyTree parent overwrites, and premature multiplayer /mca procreate snapshotting.
 */
public final class ProcreationHookHandler {
    /** Short-tick idempotency window preventing duplicate Adoption grants for the same interaction. */
    private static final long ADOPTION_GUARD_TICKS = 20L;
    private static final Map<String, Long> RECENT_ADOPTIONS = new ConcurrentHashMap<>();
    /** Tracks player-player pairs that just accepted /mca procreate so TAIL tags natural-birth babies at acceptance time. */
    private static final Set<String> ACCEPTING_NATURAL_PLAYER_PAIRS = ConcurrentHashMap.newKeySet();

    private ProcreationHookHandler() {}

    /**
     * Player-to-Player procreation gate (ServerInteractionManager#procreate HEAD).
     * Only intercepts or snapshots when the spouse has an active pending request in procreateMap
     * (the actual conception/acceptance moment, NOT when the initial request is sent).
     * Returns true if natural procreation should be cancelled.
     */
    public static boolean handlePlayerPlayerProcreateHead(ServerPlayer sender, Object2LongArrayMap<UUID> procreateMap) {
        if (!ModCompat.isMcaLoaded() || sender == null) {
            return false;
        }
        PlayerSaveData senderData = PlayerSaveData.get(sender);
        if (!senderData.isMarried()) return false;
        Optional<ServerPlayer> optSpouse = senderData.getPartner()
            .filter(ServerPlayer.class::isInstance)
            .map(ServerPlayer.class::cast);
        if (optSpouse.isEmpty()) return false;

        ServerPlayer spouse = optSpouse.get();
        // Check if this call is the ACCEPTANCE moment (spouse already sent /mca procreate within timeout)
        if (procreateMap == null || !procreateMap.containsKey(spouse.getUUID())) {
            return false; // Initial request only: let MCA send the normal request without snapshotting
        }
        long expiresAt = procreateMap.getLong(spouse.getUUID());
        if (expiresAt > 0L && expiresAt < System.currentTimeMillis()) {
            return false; // Expired request: let MCA handle normally
        }

        String pairKey = PendingInheritanceSavedData.pairKey(sender.getUUID(), spouse.getUUID());
        if (!SuperPatchConfig.RACE_COMPATIBILITY_ENABLED.get()) {
            ACCEPTING_NATURAL_PLAYER_PAIRS.add(pairKey);
            return false;
        }

        // Evaluate compatibility & snapshot at actual acceptance moment
        RaceCompatibilityService.ProcreationOutcome outcome = evaluatePair(sender, spouse);
        if (outcome != RaceCompatibilityService.ProcreationOutcome.ADOPTION_ONLY) {
            ACCEPTING_NATURAL_PLAYER_PAIRS.add(pairKey);
            return false;
        }

        long nowTick = sender.serverLevel().getGameTime();
        if (isDuplicateAdoption(pairKey, nowTick)) {
            procreateMap.removeLong(spouse.getUUID());
            return true;
        }

        // Check inventory space BEFORE cancelling natural conception so no baby is silently lost
        if (!hasInventorySpace(spouse) && !hasInventorySpace(sender)) {
            Component fullMsg = Component.literal(
                "[Tensura Hearthwright] Both parents' inventories are full — clear at least one slot and run /mca procreate again to receive your Adopted Baby."
            ).withStyle(ChatFormatting.RED);
            sender.sendSystemMessage(fullMsg);
            spouse.sendSystemMessage(fullMsg);
            return true;
        }

        procreateMap.removeLong(spouse.getUUID());
        recordAdoption(pairKey, nowTick);

        ItemStack adoptedBaby = createTaggedBaby(spouse, sender, "ADOPTION");
        if (!spouse.addItem(adoptedBaby)) {
            sender.addItem(adoptedBaby);
        }

        Component notice = Component.literal(
            "[Tensura Hearthwright] Your Tensura races are biologically incompatible for natural birth — an Adoption Certificate (Baby) linked to both parents' FamilyTree has been granted instead!"
        ).withStyle(ChatFormatting.GOLD);
        sender.sendSystemMessage(notice);
        spouse.sendSystemMessage(notice);
        return true;
    }

    /**
     * Player-to-Player natural birth tagging (ServerInteractionManager#procreate TAIL).
     * Snapshots race, EP, and skills at the actual acceptance moment onto the newly created BabyItem.
     */
    public static void handlePlayerPlayerProcreateTail(ServerPlayer sender) {
        if (!ModCompat.isMcaLoaded() || sender == null) return;
        PlayerSaveData senderData = PlayerSaveData.get(sender);
        if (!senderData.isMarried()) return;
        Optional<ServerPlayer> optSpouse = senderData.getPartner()
            .filter(ServerPlayer.class::isInstance)
            .map(ServerPlayer.class::cast);
        if (optSpouse.isEmpty()) return;

        ServerPlayer spouse = optSpouse.get();
        String pairKey = PendingInheritanceSavedData.pairKey(sender.getUUID(), spouse.getUUID());
        if (!ACCEPTING_NATURAL_PLAYER_PAIRS.remove(pairKey)) {
            return;
        }

        ServerLevel serverLevel = sender.serverLevel();
        ResourceLocation motherRace = TensuraBridge.getRaceId(spouse).orElse(null);
        ResourceLocation fatherRace = TensuraBridge.getRaceId(sender).orElse(null);
        RaceCompatibilityService.ProcreationOutcome outcome = evaluatePair(spouse, sender);
        PendingInheritanceData template = MagicInheritanceService.buildPendingData(
            spouse, sender, outcome.name(), motherRace, fatherRace
        );

        int tagged = tagUntaggedBabiesInContainer(spouse.getInventory(), spouse.getUUID(), sender.getUUID(), template, serverLevel);
        tagged += tagUntaggedBabiesInContainer(sender.getInventory(), spouse.getUUID(), sender.getUUID(), template, serverLevel);
        if (tagged == 0) {
            PendingInheritanceSavedData.get(serverLevel).put(template, serverLevel.getGameTime());
        }
    }

    /**
     * Player-to-Villager procreation gate (VillagerCommandHandler#handle case "procreate").
     * Returns true if natural procreation was intercepted and redirected to Adoption (or blocked due to full inventory).
     */
    public static boolean handlePlayerVillagerProcreate(ServerPlayer player, VillagerEntityMCA villager) {
        if (!ModCompat.isMcaLoaded() || !SuperPatchConfig.RACE_COMPATIBILITY_ENABLED.get()) {
            return false;
        }
        RaceCompatibilityService.ProcreationOutcome outcome = evaluatePair(player, villager);
        if (outcome != RaceCompatibilityService.ProcreationOutcome.ADOPTION_ONLY) {
            return false;
        }

        String pairKey = PendingInheritanceSavedData.pairKey(player.getUUID(), villager.getUUID());
        long nowTick = player.serverLevel().getGameTime();
        if (isDuplicateAdoption(pairKey, nowTick)) {
            return true;
        }

        // Check inventory space BEFORE cancelling natural conception
        if (!hasInventorySpace(player) && !hasContainerSpace(villager.getInventory())) {
            player.sendSystemMessage(Component.literal(
                "[Tensura Hearthwright] Your inventory (and your spouse's) is full — clear a slot before adopting so your Adopted Baby isn't lost!"
            ).withStyle(ChatFormatting.RED));
            return true;
        }

        recordAdoption(pairKey, nowTick);

        ItemStack adoptedBaby = createTaggedBaby(villager, player, "ADOPTION");
        if (!player.addItem(adoptedBaby)) {
            villager.getInventory().addItem(adoptedBaby);
        }

        player.sendSystemMessage(Component.literal(
            "[Tensura Hearthwright] Your Tensura races cannot naturally conceive — an Adopted Baby linked to both parents' FamilyTree has been granted instead!"
        ).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /**
     * Attaches distinct PendingInheritanceData (with unique pendingId per baby) to every newly created
     * BabyItem stack after Pregnancy#procreate completes (twins/triplets safe across player & mother inventories).
     */
    public static void tagNaturalBirthBabies(VillagerEntityMCA mother, Entity spouse) {
        if (!ModCompat.isMcaLoaded() || !(mother.level() instanceof ServerLevel serverLevel)) return;

        ResourceLocation motherRace = TensuraBridge.getRaceId(mother).orElse(null);
        ResourceLocation fatherRace = spouse instanceof LivingEntity le ? TensuraBridge.getRaceId(le).orElse(null) : null;
        RaceCompatibilityService.ProcreationOutcome outcome = evaluatePair(mother, spouse);
        PendingInheritanceData template = MagicInheritanceService.buildPendingData(
            mother, spouse, outcome.name(), motherRace, fatherRace
        );

        UUID spouseUuid = spouse != null ? spouse.getUUID() : PendingInheritanceData.ZERO_UUID;
        int taggedCount = 0;

        if (spouse instanceof ServerPlayer sp) {
            taggedCount += tagUntaggedBabiesInContainer(sp.getInventory(), mother.getUUID(), spouseUuid, template, serverLevel);
        }
        taggedCount += tagUntaggedBabiesInContainer(mother.getInventory(), mother.getUUID(), spouseUuid, template, serverLevel);

        if (taggedCount == 0) {
            PendingInheritanceSavedData.get(serverLevel).put(template, serverLevel.getGameTime());
        }
    }

    /**
     * Runs right after BabyItem#birthChild spawns the VillagerEntityMCA.
     * Consumes the pendingId/FIFO record, verifies FamilyTree links without overwriting existing parents,
     * attaches DescendantTensuraData (seeded=true), seeds EP/Magicules once, and live-copies eligible skills.
     */
    public static void onChildBorn(ItemStack stack, ServerLevel level, ServerPlayer player, VillagerEntityMCA child) {
        if (child == null || stack == null) return;

        long nowTick = level.getGameTime();
        PendingInheritanceSavedData savedData = PendingInheritanceSavedData.get(level);
        PendingInheritanceData pending = stack.get(ModDataComponents.PENDING_INHERITANCE.get());
        BabyParentsComponent parents = stack.get(DataComponentsMCA.BABY_PARENTS);

        if (pending != null) {
            savedData.markConsumed(pending.pendingId(), nowTick);
        } else if (parents != null) {
            pending = savedData.consumeNextForPair(parents.mother(), parents.father(), nowTick).orElse(null);
        }

        if (pending == null && parents != null) {
            // Fallback for legacy baby items without pre-tagged component or SavedData record
            Entity mother = level.getEntity(parents.mother());
            Entity father = level.getEntity(parents.father());
            ResourceLocation motherRace = mother instanceof LivingEntity le ? TensuraBridge.getRaceId(le).orElse(null) : null;
            ResourceLocation fatherRace = father instanceof LivingEntity le ? TensuraBridge.getRaceId(le).orElse(null) : null;
            pending = MagicInheritanceService.buildPendingData(mother, father, "NATURAL_BIRTH", motherRace, fatherRace);
        }

        if (pending != null) {
            // Ensure validated MCA FamilyTree links for adopted children WITHOUT duplicating or overwriting
            // parents already assigned by MCA's BabyItem#birthChild.
            if (pending.isAdoption()) {
                FamilyTree tree = FamilyTree.get(level);
                FamilyTreeNode childNode = child.getRelationships().getFamilyEntry();
                ensureParentLinked(tree, childNode, pending.motherUuid());
                ensureParentLinked(tree, childNode, pending.fatherUuid());
            }
            MagicInheritanceService.applyOnChildBirth(level, child, pending);
        }
    }

    /**
     * Runs right after MCA Pregnancy#createChild(gender, father) creates a naturally gestated child
     * (player<->villager or villager<->villager). Consumes the pending record stored at conception
     * (tagNaturalBirthBabies stores it in SavedData when no BabyItem exists) and applies inheritance.
     */
    public static void onNaturalGestationChildBorn(VillagerEntityMCA mother, VillagerEntityMCA father, VillagerEntityMCA child) {
        if (child == null || mother == null) return;
        if (!(mother.level() instanceof ServerLevel) && !(child.level() instanceof ServerLevel)) return;
        ServerLevel serverLevel = mother.level() instanceof ServerLevel sl ? sl : (ServerLevel) child.level();
        try {
            long nowTick = serverLevel.getGameTime();
            PendingInheritanceSavedData savedData = PendingInheritanceSavedData.get(serverLevel);
            UUID fatherUuid = father != null ? father.getUUID() : PendingInheritanceData.ZERO_UUID;
            PendingInheritanceData pending = savedData.consumeNextForPair(mother.getUUID(), fatherUuid, nowTick).orElse(null);
            if (pending == null) {
                ResourceLocation motherRace = TensuraBridge.getRaceId(mother).orElse(null);
                ResourceLocation fatherRace = father != null ? TensuraBridge.getRaceId(father).orElse(null) : null;
                pending = MagicInheritanceService.buildPendingData(mother, father, "NATURAL_BIRTH", motherRace, fatherRace);
            }
            MagicInheritanceService.applyOnChildBirth(serverLevel, child, pending);
        } catch (Throwable t) {
            dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod.LOGGER.warn(
                "[Tensura Hearthwright] Failed to apply inheritance to naturally gestated child", t);
        }
    }

    private static void ensureParentLinked(FamilyTree tree, FamilyTreeNode childNode, UUID parentUuid) {
        if (parentUuid == null || parentUuid.equals(PendingInheritanceData.ZERO_UUID)) return;
        if (childNode.isParent(parentUuid)) return; // Already linked by MCA BabyItem#birthChild — never overwrite
        tree.getOrEmpty(parentUuid).ifPresent(childNode::assignParent);
    }

    private static int tagUntaggedBabiesInContainer(
        Container container,
        UUID parentA,
        UUID parentB,
        PendingInheritanceData template,
        ServerLevel serverLevel
    ) {
        int tagged = 0;
        String expectedPair = PendingInheritanceSavedData.pairKey(parentA, parentB);
        long nowTick = serverLevel.getGameTime();
        PendingInheritanceSavedData savedData = PendingInheritanceSavedData.get(serverLevel);

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!(stack.getItem() instanceof BabyItem) || stack.has(ModDataComponents.PENDING_INHERITANCE.get())) {
                continue;
            }
            BabyParentsComponent parents = stack.get(DataComponentsMCA.BABY_PARENTS);
            if (parents != null && !expectedPair.isEmpty()) {
                String stackPair = PendingInheritanceSavedData.pairKey(parents.mother(), parents.father());
                if (!expectedPair.equals(stackPair)) {
                    continue;
                }
            }
            PendingInheritanceData perBaby = template.withFreshId();
            stack.set(ModDataComponents.PENDING_INHERITANCE.get(), perBaby);
            savedData.put(perBaby, nowTick);
            tagged++;
        }
        return tagged;
    }

    /** Only the explicit Luminous adult family route; never converts a boss to an MCA actor. */
    public static ItemStack createLuminousFamilyBaby(ServerPlayer player, Entity mother) {
        if (!BossFamily.naturalBirthAllowed(mother) || !BossFamily.allowed(player,mother)
            || !hasInventorySpace(player)) return ItemStack.EMPTY;
        FamilyTree t=FamilyTree.get(player.serverLevel());
        FamilyTreeNode a=t.getOrCreate(player),b=t.getOrEmpty(mother.getUUID()).orElse(null);
        if(b==null||!a.getRelationshipState().isMarried()||!b.getRelationshipState().isMarried()
            ||!a.partner().equals(b.id())||!b.partner().equals(a.id())) return ItemStack.EMPTY;
        RaceCompatibilityService.ProcreationOutcome outcome=evaluatePair(mother,player);
        if(outcome==RaceCompatibilityService.ProcreationOutcome.ADOPTION_ONLY)return ItemStack.EMPTY;
        ItemStack stack=LuminousBabyTemplate.create(mother,player);
        return tagBaby(stack,mother,player,outcome.name());
    }

    private static ItemStack createTaggedBaby(Entity mother, Entity father, String outcome) {
        ItemStack stack = BabyItem.createItem(mother, father, mother.level().getRandom().nextLong());
        return tagBaby(stack,mother,father,outcome);
    }

    private static ItemStack tagBaby(ItemStack stack,Entity mother,Entity father,String outcome) {
        if(stack.isEmpty()) return ItemStack.EMPTY;
        ResourceLocation motherRace = mother instanceof LivingEntity le ? TensuraBridge.getRaceId(le).orElse(null) : null;
        ResourceLocation fatherRace = father instanceof LivingEntity le ? TensuraBridge.getRaceId(le).orElse(null) : null;
        PendingInheritanceData pending = MagicInheritanceService.buildPendingData(
            mother, father, outcome, motherRace, fatherRace
        );
        stack.set(ModDataComponents.PENDING_INHERITANCE.get(), pending);
        if (mother.level() instanceof ServerLevel sl) {
            PendingInheritanceSavedData.get(sl).put(pending, sl.getGameTime());
        }
        return stack;
    }

    private static boolean isDuplicateAdoption(String pairKey, long nowTick) {
        Long last = RECENT_ADOPTIONS.get(pairKey);
        return last != null && (nowTick - last) >= 0L && (nowTick - last) < ADOPTION_GUARD_TICKS;
    }

    private static void recordAdoption(String pairKey, long nowTick) {
        RECENT_ADOPTIONS.put(pairKey, nowTick);
        if (RECENT_ADOPTIONS.size() > 64) {
            RECENT_ADOPTIONS.entrySet().removeIf(e -> (nowTick - e.getValue()) > 200L);
        }
    }

    private static boolean hasInventorySpace(ServerPlayer player) {
        return player != null && player.getInventory().getFreeSlot() != -1;
    }

    private static boolean hasContainerSpace(Container container) {
        if (container == null) return false;
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).isEmpty()) return true;
        }
        return false;
    }

    private static RaceCompatibilityService.ProcreationOutcome evaluatePair(Entity parentA, Entity parentB) {
        if (!(parentA instanceof LivingEntity livingA) || !(parentB instanceof LivingEntity livingB)) {
            return RaceCompatibilityService.ProcreationOutcome.NATURAL_BIRTH;
        }
        ResourceLocation raceA = TensuraBridge.getRaceId(livingA).orElse(null);
        ResourceLocation raceB = TensuraBridge.getRaceId(livingB).orElse(null);
        Set<String> tagsA = TensuraBridge.getRaceTags(livingA);
        Set<String> tagsB = TensuraBridge.getRaceTags(livingB);
        return RaceCompatibilityService.evaluate(raceA, tagsA, raceB, tagsB);
    }
}
