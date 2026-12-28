package dev.yucktheslime.tensurahearthwright.modules.text;

import java.util.UUID;

/** Transient, per-contact mode/request state. Generic never probes or sends to the optional provider. */
public final class TextMode {
    private TextMode() {}
    public static final int TIMEOUT_TICKS = 600;
    public enum Status {
        GENERIC, READY, UNAVAILABLE, ERROR, PENDING, TIMEOUT;
        public boolean offersTyping() { return this != GENERIC; }
    }
    public enum Request { OPEN, GENERIC, TOI, TYPED, POLL }
    public static final class Session {
        private Status status = Status.UNAVAILABLE;
        private boolean opened, generic, correlated;
        private UUID pending, abandoned;
        private long deadline;

        public Status status() { return status; }
        public boolean opened() { return opened; }
        public boolean generic() { return generic; }
        public boolean awaitingLegacy() { return abandoned != null; }
        public UUID pending() { return pending; }
        public void genericMode() {
            if (pending != null) return;
            opened = true;
            generic = true;
            status = Status.GENERIC;
        }
        public void providerMode(Status readiness) {
            opened = true;
            generic = false;
            if (pending != null) return;
            status = abandoned != null ? Status.TIMEOUT : readiness;
        }
        public UUID begin(long tick) { return begin(tick, TIMEOUT_TICKS, false); }
        public UUID begin(long tick, int timeout, boolean correlated) {
            if (generic || status != Status.READY || pending != null || abandoned != null) return null;
            pending = UUID.randomUUID();
            this.correlated = correlated;
            deadline = tick + Math.max(1, timeout);
            status = Status.PENDING;
            return pending;
        }
        public UUID expire(long tick) {
            if (pending != null && tick >= deadline) {
                UUID expired = pending;
                abandonPending();
                status = Status.TIMEOUT;
                return expired;
            }
            return null;
        }
        /** A false return promises no reply; an exception may have dispatched before failing. */
        public boolean failed(UUID token, boolean mayReply) {
            if (token == null || !token.equals(pending)) return false;
            if (mayReply) abandonPending();
            else pending = null;
            status = Status.ERROR;
            return true;
        }
        private void abandonPending() {
            if (pending != null) { if (!correlated) abandoned = pending; pending = null; }
        }
        /**
         * Legacy callbacks cannot identify a request; after cancellation or timeout they may
         * never be attributed to a newer request. Quarantine until the old callback is discarded.
         * Modern callbacks can include the token; stale and duplicate tokens are harmless.
         */
        public boolean accept(UUID token) {
            if (abandoned != null && (token == null || abandoned.equals(token))) {
                abandoned = null;
                return false;
            }
            if (generic || pending == null || (correlated && token == null) || (token != null && !pending.equals(token))) return false;
            pending = null;
            status = Status.READY;
            return true;
        }
    }
}
