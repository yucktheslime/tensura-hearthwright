package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import java.util.Optional;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Server authority seam. Human first-start and native registration are wired. The Lesser Daemon path
 * uses Tensura's native spiritual-form flag as the physical-body proof: a spiritual-form entity is
 * invisible outside Hell/Labyrinth/Boss Area, so an embodied Daemon is one whose spiritual form is off.
 * Earned-path equipment-free EP, boss/structure proofs, archive, Curios and anime spells remain gated.
 */
public final class CrossReverieAuthority {
    private CrossReverieAuthority(){}
    /** Result of the one genuine first-start check. deferred=true means nothing was rolled or recorded. */
    public record StartOutcome(CrossReverieLedger.Claim claim, boolean deferred) {}

    static boolean daemonPathEnabled(){
        try { return SuperPatchConfig.SPEC.isLoaded() && SuperPatchConfig.CROSS_REVERIE_LESSER_DAEMON.get(); }
        catch (RuntimeException|LinkageError unavailable) { return false; }
    }
    static boolean daemonBodyEnabled(){
        try { return daemonPathEnabled() && SuperPatchConfig.CROSS_REVERIE_DAEMON_BODY.get(); }
        catch (RuntimeException|LinkageError unavailable) { return false; }
    }
    private static Origin origin(ServerPlayer p){
        return TensuraBridge.getRaceId(p).map(id->Origin.fromRace(id.toString())).orElse(null);
    }
    static String dimensionId(ServerPlayer p){
        return p.level().dimension().location().toString();
    }

    public static CrossReverieLedger.Claim finalizedFirstStart(ServerPlayer p,boolean validatedNativeNewStart){
        return finalizedFirstStartOutcome(p,validatedNativeNewStart).claim();
    }

    public static StartOutcome finalizedFirstStartOutcome(ServerPlayer p,boolean validatedNativeNewStart){
        if(p==null||!p.serverLevel().getServer().isSameThread()||!validatedNativeNewStart||!TensuraBridge.isAvailable())
            return new StartOutcome(CrossReverieLedger.Claim.NOT_ELIGIBLE,false);
        var origin=origin(p);
        boolean overworld=p.level().dimension().equals(Level.OVERWORLD);
        boolean daemonPath=daemonPathEnabled();
        boolean verified=false;
        boolean provisioned=false;
        if(origin==Origin.LESSER_DAEMON&&daemonPath){
            // Daemon physical vessel and native Overworld spawn must be established from the verified
            // Tensura start hook before rolling the shared slot. Do not burn a Daemon's roll in Hell,
            // fake a body, or mutate the native race globally.
            Boolean spiritual=TensuraBridge.isSpiritualForm(p).orElse(null);
            if(deferDaemonStart(origin,true,overworld,spiritual))
                return new StartOutcome(CrossReverieLedger.Claim.NOT_ELIGIBLE,true);
            if(Boolean.TRUE.equals(spiritual)){
                // Provision this player's own physical body through Tensura's native flag (the same flag
                // Possession clears when a Daemon takes a body). No clone, no possession, no race change.
                provisioned=TensuraBridge.setSpiritualForm(p,false);
                spiritual=TensuraBridge.isSpiritualForm(p).orElse(null);
            }
            verified=verifiedDaemonPhysicalOverworld(origin,overworld,spiritual);
        }
        if(!nativeStartReady(origin,verified)){
            if(provisioned)TensuraBridge.setSpiritualForm(p,true);
            return new StartOutcome(CrossReverieLedger.Claim.NOT_ELIGIBLE,false);
        }
        // Exactly the same rarity setting as Shadow but independent reservation and attempts.
        var claim=CrossReverieSavedData.get(p).tryClaim(p.getUUID(),origin,overworld,
            true,p.isCreative(),p.isSpectator(),SuperPatchConfig.SHADOW_OWNER_CHANCE.get(),p.getRandom().nextDouble());
        if(claim==CrossReverieLedger.Claim.CLAIMED){
            NativeCrossReverie.reconcile(p);
        } else if(provisioned && CrossReverieSavedData.get(p).progress(p.getUUID()).isEmpty()){
            // Ordinary Daemons keep native rules: undo the temporary body when this player did not win.
            TensuraBridge.setSpiritualForm(p,true);
        }
        return new StartOutcome(claim,false);
    }

    /** Keeps only the Lesser Daemon holder physically embodied outside spiritual worlds. Tensura resets
     * Lesser Daemons to spiritual form on death, which hides them in the Overworld. */
    public static void maintainDaemonOwnerBody(ServerPlayer p){
        if(p==null||!p.serverLevel().getServer().isSameThread()||!p.isAlive()||!TensuraBridge.isAvailable())return;
        var state=current(p);
        if(state.isEmpty()||state.get().origin()!=Origin.LESSER_DAEMON||!daemonBodyEnabled())return;
        if(origin(p)!=Origin.LESSER_DAEMON)return; // evolved or changed race: leave native rules alone
        Boolean spiritual=TensuraBridge.isSpiritualForm(p).orElse(null);
        if(daemonOwnerNeedsBody(Origin.LESSER_DAEMON,true,spiritualWorld(dimensionId(p)),spiritual))
            TensuraBridge.setSpiritualForm(p,false);
    }

    static Optional<CrossReverieProgress> current(ServerPlayer p){
        return p==null?Optional.empty():CrossReverieSavedData.get(p).progress(p.getUUID());
    }
    /** Native EP currently includes unverified gear contributions, so do not use getEp blindly.
     * This is a read-only cost quote; no debit until an actual native spell entry point exists.
     */
    static double quoteMagicules(ServerPlayer p,Page page){
        if(p==null||!p.serverLevel().getServer().isSameThread()||p.isCreative()||p.isSpectator()
            ||current(p).filter(s->s.hasPage(page)).isEmpty())return Double.NaN;
        return magiculeCost(page,TensuraBridge.getMaxMagicules(p).orElse(Double.NaN));
    }
}
