package dev.yucktheslime.tensurahearthwright.modules.shadow;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** The few things only Tensura itself can do. Its classes are not touched here; {@code tensura.NativeShadow} takes this place when it is installed. */
public class ShadowLink {
    static volatile ShadowLink now = new ShadowLink();

    public static void set(ShadowLink link) { now = link; }

    /** Spirit, magicules and aura never sink below what they were when the cocoon closed. */
    public double[] energy(ServerPlayer p) { return new double[3]; }
    public void hold(ServerPlayer p, double[] least) {}
    public void refill(ServerPlayer p) {}

    /** Gives the skills that fit to where the player stands on their path. */
    public void teach(ServerPlayer p) {}

    /** Takes the skills away again. */
    public void forget(ServerPlayer p) {}

    /** The spirit of somebody who was healed is whole too. */
    public void mend(LivingEntity e) {}

    /** Whether a spirit of every one of Tensura's common elements belongs to them: earth, flame, space, water and wind. */
    public boolean spirits(LivingEntity e) { return false; }

    /** A new life as a common slime, for operators who want to test. */
    public boolean rebirth(ServerPlayer p) { return false; }
}
