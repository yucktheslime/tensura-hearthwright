package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * The sword and the suit a shadow slime makes out of itself. Real equipment is never touched: the blade is an item bound to its owner that dissolves
 * anywhere else, the suit is only seen and felt. Holding both together costs a little of the magicules every second.
 */
public final class ShadowArms {
    private ShadowArms() {}

    private static final ResourceLocation SUIT = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "shadow_suit");
    private static final String OWNER = "hearthwright_owner";
    private static final double REACH = 9;

    public static boolean isBlade(ItemStack s) { return s.is(ModItems.SHADOW_SLIME_BLADE.get()); }

    static boolean ownedBy(ItemStack s, ServerPlayer p) {
        CompoundTag t = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return t.hasUUID(OWNER) && t.getUUID(OWNER).equals(p.getUUID());
    }

    private static ItemStack blade(ServerPlayer p, ShadowState s) {
        ItemStack b = new ItemStack(ModItems.SHADOW_SLIME_BLADE.get());
        CompoundTag t = new CompoundTag();
        t.putUUID(OWNER, p.getUUID());
        b.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        b.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
        b.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
            .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, ShadowRules.blade(ShadowSlime.power(p), s.wholeQuiet()), AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(SUIT.withSuffix("_reach"), 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .build());
        return b;
    }

    /** False, with a word to the player, when it is not possible now. */
    public static boolean summon(ServerPlayer p) {
        ShadowState s = ShadowSlime.of(p);
        if (s.armed() || s.choosing() || !s.has(ShadowRules.BLADE)) return false;
        if (s.slime() || SlimeForm.changing(p)) {
            p.displayClientMessage(ShadowSlime.text("no_hands"), true);
            return false;
        }
        Inventory bag = p.getInventory();
        int slot = bag.getSelected().isEmpty() ? bag.selected : -1;
        for (int i = 0; i < Inventory.getSelectionSize() && slot < 0; i++) if (bag.getItem(i).isEmpty()) slot = i;
        if (slot < 0) { // everything on the belt is taken: what is in the hand moves into the bag
            int free = bag.getFreeSlot();
            if (free < 0) {
                p.displayClientMessage(ShadowSlime.text("bag_full"), true);
                return false;
            }
            bag.setItem(free, bag.getSelected());
            slot = bag.selected;
        }
        ShadowSlime.set(p, s.withArmed(true));
        bag.setItem(slot, blade(p, s));
        if (slot != bag.selected) {
            bag.selected = slot;
            p.connection.send(new ClientboundSetCarriedItemPacket(slot));
        }
        suit(p, s);
        ShadowSlime.show(p, "shadow_arms", true, p.position(), 1.6);
        ShadowSlime.sound(p, SoundEvents.SLIME_BLOCK_PLACE, 1, 0.7f);
        ShadowSlime.sound(p, SoundEvents.TRIDENT_RETURN, 0.8f, 0.8f);
        return true;
    }

    private static void suit(ServerPlayer p, ShadowState s) {
        boolean on = s.has(ShadowRules.SUIT);
        double power = ShadowSlime.power(p);
        SlimeForm.put(p.getAttribute(Attributes.ARMOR), SUIT, on ? ShadowRules.armor(power) : 0, AttributeModifier.Operation.ADD_VALUE);
        SlimeForm.put(p.getAttribute(Attributes.ARMOR_TOUGHNESS), SUIT, on ? ShadowRules.toughness(power) : 0, AttributeModifier.Operation.ADD_VALUE);
        SlimeForm.put(p.getAttribute(Attributes.KNOCKBACK_RESISTANCE), SUIT, on ? 0.2 : 0, AttributeModifier.Operation.ADD_VALUE);
    }

    public static void dismiss(ServerPlayer p, boolean seen) {
        for (var a : java.util.List.of(Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE)) SlimeForm.put(p.getAttribute(a), SUIT, 0, AttributeModifier.Operation.ADD_VALUE);
        Inventory bag = p.getInventory();
        for (int i = 0; i < bag.getContainerSize(); i++) if (isBlade(bag.getItem(i))) bag.setItem(i, ItemStack.EMPTY);
        if (isBlade(p.containerMenu.getCarried())) p.containerMenu.setCarried(ItemStack.EMPTY);
        ShadowState s = ShadowSlime.of(p);
        if (!s.armed()) return;
        ShadowSlime.set(p, s.withArmed(false));
        if (seen) {
            ShadowSlime.show(p, "shadow_arms", true, p.position(), 1.2);
            ShadowSlime.sound(p, SoundEvents.SLIME_SQUISH, 1, 0.6f);
        }
    }

    /** Every tick while they are out. */
    static void tick(ServerPlayer p) {
        ShadowState s = ShadowSlime.of(p);
        if (p.containerMenu != p.inventoryMenu) for (Slot slot : p.containerMenu.slots) // not even for a moment in a chest
            if (slot.container != p.getInventory() && isBlade(slot.getItem())) slot.set(ItemStack.EMPTY);
        if (p.tickCount % 20 != 0) return;
        int blades = isBlade(p.containerMenu.getCarried()) ? 1 : 0;
        Inventory bag = p.getInventory();
        for (int i = 0; i < bag.getContainerSize(); i++) if (isBlade(bag.getItem(i)) && ++blades > 1) bag.setItem(i, ItemStack.EMPTY);
        if (blades == 0) { dismiss(p, true); return; }
        suit(p, s);
        if (!p.isCreative() && !TensuraBridge.spendMagicules(p, ShadowSlime.power(p) * 0.0015)) {
            dismiss(p, true);
            p.displayClientMessage(ShadowSlime.text("spent"), true);
        }
    }

    /** Right click. */
    static boolean longCut(ServerPlayer p, ItemStack blade) {
        ShadowState s = ShadowSlime.of(p);
        if (!s.armed() || !ownedBy(blade, p) || p.getCooldowns().isOnCooldown(blade.getItem())) return false;
        if (!p.isCreative() && !TensuraBridge.spendMagicules(p, ShadowSlime.power(p) * 0.01)) {
            p.displayClientMessage(ShadowSlime.text("spent"), true);
            return false;
        }
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        HitResult wall = p.level().clip(new ClipContext(eye, eye.add(look.scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double far = wall.getType() == HitResult.Type.MISS ? REACH : wall.getLocation().distanceTo(eye);
        Vec3 tip = eye.add(look.scale(far));
        float hurt = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.7f;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, tip).inflate(1.5), e -> ShadowSlime.enemy(p, e))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double along = to.dot(look);
            if (along < 0 || along > far + e.getBbWidth() || to.subtract(look.scale(along)).length() > 0.9 + Math.max(e.getBbWidth(), e.getBbHeight()) / 2) continue;
            e.invulnerableTime = 0;
            if (e.hurt(p.damageSources().playerAttack(p), hurt)) e.knockback(0.5, -look.x, -look.z);
        }
        p.getCooldowns().addCooldown(blade.getItem(), 40);
        ShadowSlime.show(p, "shadow_cut", false, tip, far);
        ShadowSlime.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.6f);
        ShadowSlime.sound(p, SoundEvents.SLIME_ATTACK, 1, 0.7f);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onJoin(EntityJoinLevelEvent event) { if (!event.getLevel().isClientSide() && event.getEntity() instanceof ItemEntity i && isBlade(i.getItem())) event.setCanceled(true); }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) { event.getDrops().removeIf(i -> isBlade(i.getItem())); }
}
