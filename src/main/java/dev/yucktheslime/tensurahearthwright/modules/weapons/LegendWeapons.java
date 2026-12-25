package dev.yucktheslime.tensurahearthwright.modules.weapons;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

/**
 * Which items count as weapons, vanilla or from any other mod. Nothing here names another mod:
 * it looks at what the item is and does, at the shared weapon tags, and at two tags of our own that a pack can add to.
 */
public final class LegendWeapons {
    private LegendWeapons() {}
    /** Put an item in here if it should be able to become a legend and is not recognised by itself. */
    public static final TagKey<Item> WEAPONS = tag("legend_weapons");
    /** Bows, guns, staves: what they shoot or cast counts as a hit with the weapon. */
    public static final TagKey<Item> SHOOTERS = tag("legend_shooters");
    private static TagKey<Item> tag(String path) { return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("tensura_hearthwright", path)); }

    public static boolean isWeapon(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (stack.getMaxDamage() > 0 || item instanceof SwordItem || item instanceof AxeItem || item instanceof TridentItem || item instanceof ProjectileWeaponItem) return true;
        if (item instanceof ArmorItem || stack.getMaxStackSize() > 1 && !stack.is(WEAPONS)) return false;
        return stack.is(WEAPONS) || shoots(stack) || addsDamage(stack);
    }
    /** Many modded weapons have no durability but do raise attack damage. */
    private static boolean addsDamage(ItemStack stack) {
        try {
            return stack.getAttributeModifiers().modifiers().stream()
                .anyMatch(e -> e.attribute().value() == Attributes.ATTACK_DAMAGE.value() && e.modifier().amount() > 0);
        } catch (RuntimeException brokenItem) {
            return false;
        }
    }
    public static boolean shoots(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item instanceof TridentItem) return false; // its throw is recognised by the trident itself
        if (item instanceof ProjectileWeaponItem || stack.is(SHOOTERS)) return true;
        if (item instanceof SwordItem || item instanceof DiggerItem || item instanceof ArmorItem || stack.getMaxStackSize() > 1) return false;
        return LegacyWeaponRules.shooterName(BuiltInRegistries.ITEM.getKey(item).getPath());
    }
}
