package dev.yucktheslime.tensurahearthwright.modules.roleplay.trader;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.neoforged.fml.ModList;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Fail-closed guard for an optional MCA Wandering Trader Compat JAR.
 * No third-party package, class, or method names are guessed here.
 * Until an exact JAR is verified and bound, this probe reports unavailable.
 */
public final class WanderingTraderCompatProbe {
    public static final String UNVERIFIED_CANDIDATE_MOD_ID = "mca_wandering_trader_compat";
    private static final AtomicBoolean LOGGED = new AtomicBoolean(false);

    private WanderingTraderCompatProbe() {}

    public static boolean isOptionalCompatLoaded() {
        return ModList.get().isLoaded(UNVERIFIED_CANDIDATE_MOD_ID);
    }

    public static boolean isVerifiedApiBound() {
        if (isOptionalCompatLoaded() && LOGGED.compareAndSet(false, true)) {
            TensuraHearthwrightMod.LOGGER.info(
                    "[WanderingTraderLane] Optional mod '{}' detected, but no verified JAR API binding is configured; staying on native read-only observer.",
                    UNVERIFIED_CANDIDATE_MOD_ID
            );
        }
        return false;
    }
}
