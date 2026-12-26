package dev.yucktheslime.tensurahearthwright.modules.shadow;

import net.minecraft.server.level.ServerPlayer;

/** The few things only Tensura itself can do. Its classes are not touched here; {@code tensura.NativeShadow} takes this place when it is installed. */
public class ShadowLink {
    static volatile ShadowLink now = new ShadowLink();

    public static void set(ShadowLink link) { now = link; }

    /** Spirit, magicules and aura never sink below what they were when the cocoon closed. */
    public double[] energy(ServerPlayer p) { return new double[3]; }
    public void hold(ServerPlayer p, double[] least) {}
    public void refill(ServerPlayer p) {}

    /** Gives the skill of the path. With whole the hidden race too, unless the player already became something greater. */
    public boolean awaken(ServerPlayer p, boolean whole) { return false; }

    /** Takes the skills away again. */
    public void forget(ServerPlayer p) {}

    /** A new life as a common slime, for operators who want to test. */
    public boolean rebirth(ServerPlayer p) { return false; }
}
