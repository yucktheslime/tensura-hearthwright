package dev.yucktheslime.tensurahearthwright.entity.dragon;

import software.bernie.geckolib.animation.RawAnimation;

/** Per controller (per entity); no unbounded static cache or client-only dependencies. */
final class DragonAnimationPlayback {
    private final DragonMovementLatch movement = new DragonMovementLatch();
    private String prefix, suffix;
    private boolean loop;
    private RawAnimation current;

    boolean walking(boolean moving, int tick) { return movement.update(moving, tick); }

    RawAnimation clip(String requestedPrefix, String requestedSuffix, boolean requestedLoop) {
        if (current == null || !requestedPrefix.equals(prefix) || !requestedSuffix.equals(suffix) || requestedLoop != loop) {
            prefix = requestedPrefix; suffix = requestedSuffix; loop = requestedLoop;
            String name = prefix + suffix;
            current = loop ? RawAnimation.begin().thenLoop(name) : RawAnimation.begin().thenPlay(name);
        }
        return current;
    }
}
