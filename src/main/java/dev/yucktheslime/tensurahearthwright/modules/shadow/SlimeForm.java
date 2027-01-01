package dev.yucktheslime.tensurahearthwright.modules.shadow;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Slime players have two bodies: the slime, small, wide and fast, and the human one slightly shorter than a regular human with no combat or movement drawbacks. Tensura gives its slime races
 * one size for everything; what it takes away is given back here with our own modifiers, its own ones are never touched.
 */
public final class SlimeForm {
    private SlimeForm() {}

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("tensura_hearthwright", "slime_form"), FAST = ID.withSuffix("_speed");
    /** The name Tensura gives to everything a race changes. */
    private static final ResourceLocation RACE = ResourceLocation.fromNamespaceAndPath("tensura", "race_stats");
    /** One change takes this long. The body sinks first and shrinks when nothing of it is left to see; the other way it grows when the slime pops. */
    public static final int CHANGE = 30;
    private static final int SUNK = 11, POPPED = 22;
    /** When the new size begins to count. */
    private static final Map<ServerPlayer, Integer> LATER = new WeakHashMap<>();

    /** False when there is no room to stand up. */
    public static boolean toggle(ServerPlayer p) {
        ShadowState s = ShadowSlime.of(p);
        if (s.choosing() || s.color()<0 || LATER.containsKey(p)) return false;
        if(s.slime()&&!s.knowsHumanBody()){p.displayClientMessage(ShadowSlime.text("body.locked"),true);return false;}
        boolean slime = !s.slime();
        if (!slime && !p.level().noCollision(p, Player.STANDING_DIMENSIONS.makeBoundingBox(p.position()).deflate(1.0E-7))) {
            p.displayClientMessage(ShadowSlime.text("no_room"), true);
            return false;
        }
        if (slime && s.armed()) ShadowArms.dismiss(p, false);
        if (slime) ShadowMoves.wings(p, false);
        LATER.put(p, p.tickCount + (slime ? SUNK : POPPED));
        ShadowSlime.set(p, ShadowSlime.of(p).withSlime(slime));
        return true;
    }

    /** Called every tick for slime players; cheap unless a change is due. */
    static void tick(ServerPlayer p) {
        Integer due = LATER.get(p);
        if (due == null || p.tickCount < due && p.tickCount >= due - CHANGE) return;
        LATER.remove(p);
        refresh(p);
    }

    static boolean changing(ServerPlayer p) { return LATER.containsKey(p); }

    static void refresh(ServerPlayer p) {
        if (changing(p)) return;
        ShadowState s = ShadowSlime.of(p);
        if (s.color() < 0) { clear(p); return; } // nothing changes before the color is picked
        boolean slime = s.slime(); // The separate choice cocoon never changes the held form or hitbox.
        AttributeInstance scale = p.getAttribute(Attributes.SCALE), wide = tensura(p, "width_multiplier"), walk = p.getAttribute(Attributes.MOVEMENT_SPEED);
        double small = race(scale), broad = race(wide), slow = race(walk);
        boolean moved = put(scale, ID, slime ? small < -0.5 ? 0 : -0.7 - small : -0.06 - small, AttributeModifier.Operation.ADD_VALUE);
        moved |= put(wide, ID, slime ? broad > 2 ? 0 : 3.2 - broad : -broad, AttributeModifier.Operation.ADD_VALUE);
        put(walk, ID, slow < 0 ? -slow : 0, AttributeModifier.Operation.ADD_VALUE);
        put(walk, FAST, slime ? 0.35 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (moved) p.refreshDimensions();
    }

    static void clear(ServerPlayer p) {
        LATER.remove(p);
        boolean moved = put(p.getAttribute(Attributes.SCALE), ID, 0, AttributeModifier.Operation.ADD_VALUE);
        moved |= put(tensura(p, "width_multiplier"), ID, 0, AttributeModifier.Operation.ADD_VALUE);
        put(p.getAttribute(Attributes.MOVEMENT_SPEED), ID, 0, AttributeModifier.Operation.ADD_VALUE);
        put(p.getAttribute(Attributes.MOVEMENT_SPEED), FAST, 0, AttributeModifier.Operation.ADD_VALUE);
        if (moved) p.refreshDimensions();
    }

    private static double race(AttributeInstance a) {
        AttributeModifier m = a == null ? null : a.getModifier(RACE);
        return m == null ? 0 : m.amount();
    }

    static AttributeInstance tensura(ServerPlayer p, String name) {
        Holder<Attribute> h = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("tensura", name)).orElse(null);
        return h == null ? null : p.getAttribute(h);
    }

    /** Sets a modifier, or removes it at 0. True when something changed. */
    static boolean put(AttributeInstance a, ResourceLocation id, double amount, AttributeModifier.Operation how) {
        if (a == null) return false;
        AttributeModifier old = a.getModifier(id);
        if (Math.abs(amount) < 1.0E-6) {
            if (old == null) return false;
            a.removeModifier(id);
            return true;
        }
        if (old != null && old.operation() == how && Math.abs(old.amount() - amount) < 1.0E-6) return false;
        a.addOrUpdateTransientModifier(new AttributeModifier(id, amount, how));
        return true;
    }
}
