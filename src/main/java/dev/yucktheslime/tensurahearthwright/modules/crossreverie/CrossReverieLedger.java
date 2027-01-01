package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import java.util.*;
import java.util.function.UnaryOperator;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Pure world-global ownership ledger. One claim shared across origins, independent of Shadow ownership.
 * The persisted locked flag also prevents a second reservation if a save contains damaged holder state.
 */
public final class CrossReverieLedger {
    public enum Claim { CLAIMED, ALREADY_OWNER, NOT_ELIGIBLE, ALREADY_ROLLED, MISSED, WORLD_RESERVED }
    public record Snapshot(boolean locked,UUID holder,Set<UUID> attempted,CrossReverieProgress progress) {
        public Snapshot {
            attempted=Set.copyOf(attempted);
            if(holder!=null&&!locked || progress!=null&&holder==null)throw new IllegalArgumentException("invalid holder");
            if(holder!=null&&!attempted.contains(holder))throw new IllegalArgumentException("claim not recorded");
        }
    }
    private boolean locked;
    private UUID holder;
    private Set<UUID> attempted=new HashSet<>();
    private CrossReverieProgress progress;
    public CrossReverieLedger(){}
    public CrossReverieLedger(Snapshot snapshot){locked=snapshot.locked();holder=snapshot.holder();attempted=new HashSet<>(snapshot.attempted());progress=snapshot.progress();}
    public synchronized Snapshot snapshot(){return new Snapshot(locked,holder,attempted,progress);}
    public synchronized Claim tryClaim(UUID actor,Origin origin,boolean overworld,boolean genuineFirstStart,boolean creative,boolean spectator,double chance,double draw) {
        if(actor==null)return Claim.NOT_ELIGIBLE;
        if(actor.equals(holder)&&progress!=null)return Claim.ALREADY_OWNER;
        if(!canClaim(origin,overworld,genuineFirstStart,creative,spectator)||!Double.isFinite(chance)||chance<0||chance>1||!Double.isFinite(draw)||draw<0||draw>=1)return Claim.NOT_ELIGIBLE;
        if(locked)return Claim.WORLD_RESERVED;
        if(!attempted.add(actor))return Claim.ALREADY_ROLLED;
        if(!winsRoll(chance,draw))return Claim.MISSED;
        locked=true;holder=actor;progress=CrossReverieProgress.first(origin);
        return Claim.CLAIMED;
    }
    public synchronized Optional<CrossReverieProgress> progress(UUID actor){return actor!=null&&actor.equals(holder)?Optional.ofNullable(progress):Optional.empty();}
    /** Package-private authoritative transition, never transport callable. */
    synchronized boolean update(UUID actor,UnaryOperator<CrossReverieProgress> action){
        if(actor==null||!actor.equals(holder)||progress==null)return false;
        CrossReverieProgress next=Objects.requireNonNull(action.apply(progress));
        if(next.origin()!=progress.origin()||progress.ownsFacade()&&!next.ownsFacade()||progress.route()!=Route.UNCHOSEN&&next.route()!=progress.route()||next.tier()<progress.tier())throw new IllegalArgumentException("regression");
        if(next.equals(progress))return false;
        progress=next;return true;
    }
}
