package dev.yucktheslime.tensurahearthwright.modules.weapons;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure per-hit transaction rules. The runtime reserves real magicules at the last
 * reduction stage and commits them only on a positive final health-damage Post.
 * No delayed health writes, synthetic mana pool, or cross-tick damage multiplier.
 */
public final class ElementalEdgeSettlement {
    private ElementalEdgeSettlement() {}

    public static boolean finitePositive(float damage) { return Float.isFinite(damage) && damage > 0f; }
    public static boolean canAfford(double balance, double cost) {
        return Double.isFinite(balance) && Double.isFinite(cost) && cost > 0 && balance >= cost;
    }

    /** A late cap at/below the known uncharged proposal removes any demonstrable enhancement. */
    public static boolean mayReserve(float finalBeforeAbsorption, float absorptionReduction, float freeProposal) {
        return finitePositive(finalBeforeAbsorption) && Float.isFinite(absorptionReduction)
            && Float.isFinite(freeProposal) && finalBeforeAbsorption > freeProposal
            && finalBeforeAbsorption > absorptionReduction;
    }

    /** Do not raise a late cap, and never leave an unpaid provisional amount above the free proposal. */
    public static float unpaidDamage(float finalBeforeAbsorption, float freeProposal) {
        return Float.isFinite(finalBeforeAbsorption) && Float.isFinite(freeProposal)
            ? Math.max(0f, Math.min(finalBeforeAbsorption, freeProposal)) : 0f;
    }

    /** Preserve preceding reduction modifiers, except their reduction cannot exceed revised damage. */
    public static float unpaidAbsorption(float proposedReduction, float unpaidDamage) {
        return Float.isFinite(proposedReduction) ? Math.min(proposedReduction, unpaidDamage) : 0f;
    }

    /**
     * Identity-based LIFO pairing between the actual Pre DamageContainer and Post's
     * victim/source/original damage fields, because NeoForge 21.1.211 does not expose
     * the container on Post. A nested uncharged Pre still gets a marker while a
     * charged frame is active, so it cannot accidentally settle its outer hit.
     */
    public static final class Ledger<C,T,S,P> {
        private final ArrayDeque<Frame<C,T,S,P>> stack = new ArrayDeque<>();
        public boolean isEmpty() { return stack.isEmpty(); }
        public Frame<C,T,S,P> find(C container) {
            for (Frame<C,T,S,P> frame : stack) if (frame.container == container) return frame;
            return null;
        }
        public Frame<C,T,S,P> begin(C container, T victim, S source, float originalDamage) {
            if (find(container) != null) return null;
            Frame<C,T,S,P> frame = new Frame<>(container,victim,source,originalDamage);
            stack.push(frame);
            return frame;
        }
        public Frame<C,T,S,P> finish(T victim, S source, float originalDamage) {
            Frame<C,T,S,P> top=stack.peek();
            if (top==null || top.victim!=victim || top.source!=source
                    || top.originalBits!=Float.floatToIntBits(originalDamage)) return null;
            return stack.pop();
        }
        /** Fail-safe rollback for an interrupted/foreign unofficial damage sequence. */
        public List<P> abort() {
            List<P> outstanding=new ArrayList<>();
            while(!stack.isEmpty()) {
                P payment=stack.pop().takePayment();
                if(payment!=null) outstanding.add(payment);
            }
            return outstanding;
        }
    }

    public static final class Frame<C,T,S,P> {
        private final C container;
        private final T victim;
        private final S source;
        private final int originalBits;
        private boolean settled;
        private P payment;
        private Frame(C container,T victim,S source,float originalDamage) {
            this.container=container;this.victim=victim;this.source=source;
            this.originalBits=Float.floatToIntBits(originalDamage);
        }
        /** The actual absorption reduction callback may be reached only once for normal vanilla hurt. */
        public boolean trySettle() {
            if(settled)return false;
            settled=true;
            return true;
        }
        public void reserve(P value) {
            if(!settled || payment!=null || value==null) throw new IllegalStateException("Invalid damage escrow");
            payment=value;
        }
        public boolean hasPayment(){return payment!=null;}
        public P takePayment(){P value=payment;payment=null;return value;}
    }
}
