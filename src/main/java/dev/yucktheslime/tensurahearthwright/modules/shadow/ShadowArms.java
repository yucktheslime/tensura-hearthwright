package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.registry.ModItems;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponLegendHandler;
import net.minecraft.world.inventory.AnvilMenu;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import java.util.UUID;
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
    // A new manifestation token invalidates stale chest/old inventory copies without changing the weapon's legend identity.
    private static final String MANIFEST = "hearthwright_blade_manifest";
    private static final double REACH = 9;

    public static boolean isBlade(ItemStack s) { return s.is(ModItems.SHADOW_SLIME_BLADE.get()); }

    static boolean ownedBy(ItemStack s, ServerPlayer p) {
        CompoundTag t = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return t.hasUUID(OWNER) && t.getUUID(OWNER).equals(p.getUUID());
    }

    private static ItemStack stored(ServerPlayer p) { return p.getData(ModAttachments.SHADOW_BLADE.get()); }

    private static CompoundTag data(ItemStack b) {
        return b.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    static boolean currentBlade(ItemStack b, ServerPlayer p) {
        if (!isBlade(b) || b.getCount()!=1 || !ownedBy(b,p)) return false;
        CompoundTag current=data(b);
        ItemStack saved=stored(p);
        // Migrate the actual old-version owner blade, if one survives, before minting anything.
        if (saved.isEmpty()) return !current.hasUUID(MANIFEST);
        CompoundTag expected=data(saved);
        return current.hasUUID(MANIFEST) && expected.hasUUID(MANIFEST)
            && current.getUUID(MANIFEST).equals(expected.getUUID(MANIFEST));
    }

    public static boolean activeOwnerBlade(ItemStack b,ServerPlayer p) {
        return ShadowSlime.owner(p)&&ShadowSlime.of(p).armed()&&currentBlade(b,p);
    }

    /** Native weapon progression changed the exact materialization; checkpoint it immediately. */
    public static void checkpoint(ServerPlayer p,ItemStack b) {
        if(activeOwnerBlade(b,p)) remember(p,b);
    }

    private static void remember(ServerPlayer p, ItemStack b) {
        if (currentBlade(b,p) && !ItemStack.matches(stored(p),b)) p.setData(ModAttachments.SHADOW_BLADE.get(),b.copy());
    }

    private static ItemStack blade(ServerPlayer p, ShadowState s) {
        ItemStack b = stored(p).copy();
        if (!isBlade(b) || !ownedBy(b,p)) b = new ItemStack(ModItems.SHADOW_SLIME_BLADE.get());
        CompoundTag t = data(b);
        t.putUUID(OWNER, p.getUUID());
        t.putUUID(MANIFEST,UUID.randomUUID());
        b.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        if(!b.has(DataComponents.UNBREAKABLE)) b.set(DataComponents.UNBREAKABLE, new Unbreakable(false));
        // Replace only our dynamic base attributes; retain every other item component and attribute.
        ItemAttributeModifiers old=b.getAttributeModifiers();
        ItemAttributeModifiers.Builder mods=ItemAttributeModifiers.builder();
        for(var entry:old.modifiers()) {
            ResourceLocation id=entry.modifier().id();
            if(!id.equals(Item.BASE_ATTACK_DAMAGE_ID)&&!id.equals(Item.BASE_ATTACK_SPEED_ID)&&!id.equals(SUIT.withSuffix("_reach")))
                mods.add(entry.attribute(),entry.modifier(),entry.slot());
        }
        b.set(DataComponents.ATTRIBUTE_MODIFIERS, mods
            .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, ShadowRules.blade(ShadowSlime.power(p), s.whole()), AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -2.2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(SUIT.withSuffix("_reach"), 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
            .build().withTooltip(old.showInTooltip()));
        p.setData(ModAttachments.SHADOW_BLADE.get(), b.copy());
        WeaponLegendHandler.reserveOwnerBlade(p,b);
        return b;
    }

    /** False, with a word to the player, when it is not possible now. */
    public static boolean summon(ServerPlayer p) {
        ShadowState s = ShadowSlime.of(p);
        if (!ShadowSlime.owner(p) || s.armed() || s.choosing() || !s.has(ShadowRules.BLADE)) return false;
        if (s.slime() || SlimeForm.changing(p)) {
            p.displayClientMessage(ShadowSlime.text("no_hands"), true);
            return false;
        }
        dismiss(p,false); // finish any old materialization before claiming a new one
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
        ShadowSlime.sound(p, "blade", 1, 1);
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
        // Record the actual latest stack before removing its physical manifestation.
        ItemStack actual=findAndClean(p,true);
        if (!actual.isEmpty()) remember(p,actual);
        ItemStack saved=stored(p).copy();
        if(isBlade(saved)&&ownedBy(saved,p)) {
            CompoundTag tag=data(saved);tag.remove(MANIFEST);
            saved.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
            p.setData(ModAttachments.SHADOW_BLADE.get(),saved);
            WeaponLegendHandler.reserveOwnerBlade(p,saved);
        }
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
        ItemStack actual=findAndClean(p,false);
        if (actual.isEmpty()) { dismiss(p,true); return; }
        remember(p,actual);
        if (p.tickCount % 20 != 0) return;
        suit(p, s);
        if (!p.isCreative() && !TensuraBridge.spendMagicules(p, ShadowSlime.power(p) * 0.0015)) {
            dismiss(p, true);
            p.displayClientMessage(ShadowSlime.text("spent"), true);
        }
    }

    /**
     * Keep one materialization: selected, cursor, other inventory, or the legitimate anvil input.
     * Anvil output is provisional until the rename is paid and taken. Other external slots
     * are cleared, not allowed as storage; recover from the latest private snapshot.
     */
    private static ItemStack findAndClean(ServerPlayer p,boolean dismiss) {
        Inventory bag=p.getInventory();
        ItemStack chosen=ItemStack.EMPTY;
        if(currentBlade(bag.getSelected(),p)) chosen=bag.getSelected();
        if(chosen.isEmpty()&&currentBlade(p.containerMenu.getCarried(),p)) chosen=p.containerMenu.getCarried();
        for(int i=0;i<bag.getContainerSize()&&chosen.isEmpty();i++)
            if(currentBlade(bag.getItem(i),p)) chosen=bag.getItem(i);
        Slot anvilInput=p.containerMenu instanceof AnvilMenu ? p.containerMenu.getSlot(0) : null;
        Slot anvilPreview=p.containerMenu instanceof AnvilMenu ? p.containerMenu.getSlot(2) : null;
        if(chosen.isEmpty()&&anvilInput!=null&&currentBlade(anvilInput.getItem(),p)) chosen=anvilInput.getItem();

        // In a forbidden slot (e.g. chest) save the latest valid manifestation before deletion.
        if(chosen.isEmpty())
            for(Slot slot:p.containerMenu.slots)
                if(slot.container!=bag&&slot!=anvilPreview&&currentBlade(slot.getItem(),p)) {
                    remember(p,slot.getItem());break;
                }
        ItemStack result=chosen.copy();
        for(int i=0;i<bag.getContainerSize();i++)
            if(isBlade(bag.getItem(i))&&(dismiss||bag.getItem(i)!=chosen))bag.setItem(i,ItemStack.EMPTY);
        if(isBlade(p.containerMenu.getCarried())&&(dismiss||p.containerMenu.getCarried()!=chosen))p.containerMenu.setCarried(ItemStack.EMPTY);
        for(Slot slot:p.containerMenu.slots)
            if(slot.container!=bag&&isBlade(slot.getItem())) {
                if(!dismiss&&slot==anvilInput&&slot.getItem()==chosen)continue;
                if(!dismiss&&slot==anvilPreview&&anvilInput!=null&&anvilInput.getItem()==chosen&&!chosen.isEmpty())continue;
                slot.set(ItemStack.EMPTY);
            }
        return result;
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if(event.getEntity() instanceof ServerPlayer p) dismiss(p,false);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if(event.getEntity() instanceof ServerPlayer p) dismiss(p,false);
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void onAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        if(event.getEntity() instanceof ServerPlayer p&&isBlade(p.getMainHandItem())&&!activeOwnerBlade(p.getMainHandItem(),p)) {
            event.setCanceled(true);p.getInventory().setItem(p.getInventory().selected,ItemStack.EMPTY);
        }
    }

    /** Right click. */
    static boolean longCut(ServerPlayer p, ItemStack blade) {
        ShadowState s = ShadowSlime.of(p);
        if (!s.armed() || !activeOwnerBlade(blade, p) || p.getCooldowns().isOnCooldown(blade.getItem())) return false;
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
            if (e.hurt(ShadowBladeDamage.source(p,p.damageSources().playerAttack(p)), hurt)) e.knockback(0.5, -look.x, -look.z);
        }
        p.getCooldowns().addCooldown(blade.getItem(), 40);
        ShadowSlime.show(p, "shadow_cut", false, tip, far);
        ShadowSlime.sound(p, "cut", 1.2f, 1);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onJoin(EntityJoinLevelEvent event) { if (!event.getLevel().isClientSide() && event.getEntity() instanceof ItemEntity i && isBlade(i.getItem())) event.setCanceled(true); }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) { event.getDrops().removeIf(i -> isBlade(i.getItem())); }
}
