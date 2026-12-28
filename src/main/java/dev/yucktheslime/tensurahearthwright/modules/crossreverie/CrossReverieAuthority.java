package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import java.util.Optional;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Server authority seam. Human first-start and native registration are wired; special Daemon body/spawn,
 * earned-path equipment-free EP, boss/structure proofs, archive, Curios and anime spells remain gated. Keep them server-authoritative.
 */
public final class CrossReverieAuthority {
    private CrossReverieAuthority(){}
    public static CrossReverieLedger.Claim finalizedFirstStart(ServerPlayer p,boolean validatedNativeNewStart){
        if(p==null||!p.serverLevel().getServer().isSameThread()||!validatedNativeNewStart||!TensuraBridge.isAvailable())return CrossReverieLedger.Claim.NOT_ELIGIBLE;
        var origin=TensuraBridge.getRaceId(p).map(id->Origin.fromRace(id.toString())).orElse(null);
        // Daemon physical vessel and native Overworld spawn must be atomically established
        // from the verified Tensura start hook before rolling the shared slot. Do not burn
        // a Daemon's roll in Hell, fake a body, or mutate the native race globally.
        if(!nativeStartReady(origin,false))return CrossReverieLedger.Claim.NOT_ELIGIBLE;
        // Exactly the same rarity setting as Shadow but independent reservation and attempts.
        var claim=CrossReverieSavedData.get(p).tryClaim(p.getUUID(),origin,p.level().dimension().equals(Level.OVERWORLD),
            true,p.isCreative(),p.isSpectator(),SuperPatchConfig.SHADOW_OWNER_CHANCE.get(),p.getRandom().nextDouble());
        if(claim==CrossReverieLedger.Claim.CLAIMED)NativeCrossReverie.reconcile(p);
        return claim;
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
