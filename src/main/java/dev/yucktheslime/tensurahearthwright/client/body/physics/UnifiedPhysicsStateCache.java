package dev.yucktheslime.tensurahearthwright.client.body.physics;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * v0.6.3 per-entity bounded physics state cache keyed by entity id.
 * Hard cap + timeout eviction => zero memory leaks. Pure Java (no Minecraft types).
 */
public final class UnifiedPhysicsStateCache {
    public static final int DEFAULT_MAX_ENTRIES = 512;
    public static final long DEFAULT_TIMEOUT_NANOS = 10_000_000_000L; // 10 s unseen

    public static final class State {
        public final SpringDamper vertical = new SpringDamper();
        public final SpringDamper lateral = new SpringDamper();
        /** Clothed hip/glute region springs (lower torso), lagging slightly behind the chest. */
        public final SpringDamper lowerVertical = new SpringDamper();
        public final SpringDamper lowerLateral = new SpringDamper();
        public long lastNanos = -1L;
        public String lastMode = "";
        public long lastSeenNanos = 0L;
        public float lastYaw = Float.NaN;
        public boolean wasOnGround = true;
        public float lastFallDistance = 0f;
        public int lastTick = -1;
        public float outVertical, outLateral;
        public float outLowerVertical, outLowerLateral;
        public float prevUpperTargetV, prevUpperTargetL;
        public long samples = 0L;
        public boolean hitFlip = false;
        public int lastHurtTime = 0;

        public void resetMotion() {
            vertical.reset();
            lateral.reset();
            lowerVertical.reset();
            lowerLateral.reset();
            outVertical = 0f;
            outLateral = 0f;
            outLowerVertical = 0f;
            outLowerLateral = 0f;
            prevUpperTargetV=0; prevUpperTargetL=0; lastFallDistance=0; wasOnGround=true; lastHurtTime=0;
        }
    }

    private final int maxEntries;
    private final long timeoutNanos;
    private final LinkedHashMap<Integer, State> states = new LinkedHashMap<>(64, 0.75f, true);
    private long evictions = 0L;

    public UnifiedPhysicsStateCache() {
        this(DEFAULT_MAX_ENTRIES, DEFAULT_TIMEOUT_NANOS);
    }

    public UnifiedPhysicsStateCache(int maxEntries, long timeoutNanos) {
        this.maxEntries = Math.max(1, maxEntries);
        this.timeoutNanos = Math.max(1L, timeoutNanos);
    }

    public State getOrCreate(int entityId, long nowNanos) {
        State s = states.get(entityId);
        if (s == null) {
            s = new State();
            states.put(entityId, s);
            evictOverflow();
        }
        s.lastSeenNanos = nowNanos;
        return s;
    }

    public State peek(int entityId) {
        return states.get(entityId);
    }

    public void remove(int entityId) {
        if (states.remove(entityId) != null) evictions++;
    }

    /** Removes entries not seen within the timeout. Returns number evicted. */
    public int evictExpired(long nowNanos) {
        int n = 0;
        Iterator<Map.Entry<Integer, State>> it = states.entrySet().iterator();
        while (it.hasNext()) {
            State s = it.next().getValue();
            if (nowNanos - s.lastSeenNanos > timeoutNanos) {
                it.remove();
                n++;
            }
        }
        evictions += n;
        return n;
    }

    private void evictOverflow() {
        Iterator<Integer> it = states.keySet().iterator();
        while (states.size() > maxEntries && it.hasNext()) {
            it.next();
            it.remove();
            evictions++;
        }
    }

    public void clear() {
        states.clear();
    }

    public int size() {
        return states.size();
    }

    public int maxEntries() {
        return maxEntries;
    }

    public long evictions() {
        return evictions;
    }
}
