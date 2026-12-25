import dev.yucktheslime.tensurahearthwright.modules.roleplay.trader.WanderingTraderPolicy;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.trader.WanderingTraderPolicy.Decision;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.trader.WanderingTraderPolicy.SourceKind;

public final class WanderingTraderPolicyTest {
    private static void check(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError("FAILED: " + msg);
        }
    }

    public static void main(String[] args) {
        Decision ok = WanderingTraderPolicy.evaluate(
                true, false, 100_000L, -1L, false, true, true, 0, SourceKind.VANILLA_WANDERING_TRADER
        );
        check(ok.allow(), "eligible trader must be allowed");

        Decision noMca = WanderingTraderPolicy.evaluate(
                false, false, 100_000L, -1L, false, true, true, 0, SourceKind.VANILLA_WANDERING_TRADER
        );
        check(!noMca.allow() && "mcaquests_unavailable".equals(noMca.reason()), "must fail closed without mcaquests");

        Decision dup = WanderingTraderPolicy.evaluate(
                true, true, 100_000L, -1L, false, true, true, 1, SourceKind.NATIVE_ROAD_ADVENTURER
        );
        check(!dup.allow() && "entity_already_recorded".equals(dup.reason()), "must deduplicate UUID");

        Decision cd = WanderingTraderPolicy.evaluate(
                true, false, 10_000L, 5_000L, false, true, true, 1, SourceKind.VANILLA_WANDERING_TRADER
        );
        check(!cd.allow() && "village_cooldown_active".equals(cd.reason()), "must enforce village cooldown");

        Decision active = WanderingTraderPolicy.evaluate(
                true, false, 100_000L, -1L, true, true, true, 1, SourceKind.VANILLA_WANDERING_TRADER
        );
        check(!active.allow() && "village_offer_active".equals(active.reason()), "must block overlapping active offer");

        Decision cap = WanderingTraderPolicy.evaluate(
                true, false, 100_000L, -1L, false, true, true, WanderingTraderPolicy.MAX_LEDGER_ENTRIES, SourceKind.VANILLA_WANDERING_TRADER
        );
        check(!cap.allow() && "ledger_capacity_reached".equals(cap.reason()), "must enforce ledger cap");

        check(!WanderingTraderPolicy.evaluate(true,false,100_000L,-1L,false,true,true,0,SourceKind.OPTIONAL_COMPAT_TRADER).allow(), "unverified optional source rejected");
        check(!WanderingTraderPolicy.evaluate(true,false,50L,100L,false,true,true,0,SourceKind.NATIVE_ROAD_ADVENTURER).allow(), "backward world clock fails closed");
        check(!WanderingTraderPolicy.isExpired(100L,50L), "clock rollback never expires a live claim");
        check(!WanderingTraderPolicy.evaluate(true,false,100L,-1L,false,true,false,0,SourceKind.VANILLA_WANDERING_TRADER).allow(), "nearby witness/settlement gate required");
        check(WanderingTraderPolicy.isValidTick(200L), "200 tick must be valid");
        check(!WanderingTraderPolicy.isValidTick(201L), "201 tick must be skipped");
        check(WanderingTraderPolicy.isExpired(0L, WanderingTraderPolicy.RETENTION_TICKS), "retention expiry");
        check(!WanderingTraderPolicy.isExpired(100L, 100L + WanderingTraderPolicy.RETENTION_TICKS - 1), "before expiry");
        check(WanderingTraderPolicy.isOfferActive(500L, 499L), "offer active before end");
        check(!WanderingTraderPolicy.isOfferActive(500L, 500L), "offer inactive at end");

        System.out.println("WanderingTraderPolicyTest: ALL CHECKS PASSED");
    }
}
