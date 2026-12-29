package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import java.util.UUID;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Pure policy checks for the Lesser Daemon Cross Reverie path. */
public final class LesserDaemonPathTest {
    static int checks;
    static void check(boolean ok,String what){checks++;if(!ok)throw new AssertionError(what);}
    public static void main(String[] args){
        var H=Origin.HUMAN; var D=Origin.LESSER_DAEMON;
        check(Origin.fromRace("tensura:lesser_daemon")==D,"lesser daemon race id");
        check(Origin.fromRace("tensura:greater_daemon")==null,"greater daemon not eligible");
        // Old hard-wired behaviour: daemon never ready.
        check(!nativeStartReady(D,false),"daemon blocked without proof");
        check(nativeStartReady(H,false),"human ready");
        // Proof requires Overworld and native spiritual form off.
        check(verifiedDaemonPhysicalOverworld(D,true,false),"embodied daemon in overworld");
        check(!verifiedDaemonPhysicalOverworld(D,true,true),"spiritual daemon not embodied");
        check(!verifiedDaemonPhysicalOverworld(D,true,null),"unknown body fails closed");
        check(!verifiedDaemonPhysicalOverworld(D,false,false),"hell is not overworld");
        check(!verifiedDaemonPhysicalOverworld(H,true,false),"human is not daemon proof");
        check(nativeStartReady(D,verifiedDaemonPhysicalOverworld(D,true,false)),"daemon ready with proof");
        // Deferral keeps the roll.
        check(deferDaemonStart(D,true,false,true),"hell start deferred");
        check(deferDaemonStart(D,true,true,null),"unknown state deferred");
        check(!deferDaemonStart(D,true,true,true),"overworld spiritual daemon proceeds to body provisioning");
        check(!deferDaemonStart(D,false,false,true),"disabled path not deferred");
        check(!deferDaemonStart(H,true,false,null),"human never deferred");
        // Owner body maintenance.
        check(daemonOwnerNeedsBody(D,true,false,true),"owner spiritual in overworld needs body");
        check(!daemonOwnerNeedsBody(D,true,true,true),"spiritual world untouched");
        check(!daemonOwnerNeedsBody(D,true,false,false),"already physical");
        check(!daemonOwnerNeedsBody(D,false,false,true),"toggle off");
        check(!daemonOwnerNeedsBody(H,true,false,true),"human owner untouched");
        check(spiritualWorld("tensura:hell")&&spiritualWorld("tensura:labyrinth")&&spiritualWorld("tensura:boss_area"),"spiritual worlds");
        check(!spiritualWorld("minecraft:overworld"),"overworld not spiritual world");

        // Ledger: daemon and human share one owner, one roll each, same rarity rule.
        var ledger=new CrossReverieLedger();
        UUID daemon=UUID.randomUUID(), human=UUID.randomUUID();
        check(ledger.tryClaim(daemon,D,false,true,false,false,1.0,0.0)==CrossReverieLedger.Claim.NOT_ELIGIBLE,"daemon outside overworld not eligible");
        check(ledger.snapshot().attempted().isEmpty(),"ineligible daemon roll not recorded");
        check(ledger.tryClaim(daemon,D,true,true,false,false,0.5,0.9)==CrossReverieLedger.Claim.MISSED,"daemon miss");
        check(ledger.tryClaim(daemon,D,true,true,false,false,0.5,0.0)==CrossReverieLedger.Claim.ALREADY_ROLLED,"daemon single roll");
        check(ledger.tryClaim(human,H,true,true,false,false,0.5,0.1)==CrossReverieLedger.Claim.CLAIMED,"human wins shared slot");
        UUID daemon2=UUID.randomUUID();
        check(ledger.tryClaim(daemon2,D,true,true,false,false,1.0,0.0)==CrossReverieLedger.Claim.WORLD_RESERVED,"one owner per world");

        var ledger2=new CrossReverieLedger();
        UUID d3=UUID.randomUUID();
        check(ledger2.tryClaim(d3,D,true,true,false,false,0.5,0.1)==CrossReverieLedger.Claim.CLAIMED,"daemon can win");
        check(ledger2.progress(d3).orElseThrow().origin()==D,"daemon origin stored");
        check(ledger2.tryClaim(UUID.randomUUID(),H,true,true,false,false,1.0,0.0)==CrossReverieLedger.Claim.WORLD_RESERVED,"human blocked after daemon owner");
        check(ledger2.tryClaim(d3,D,true,true,true,false,1.0,0.0)==CrossReverieLedger.Claim.ALREADY_OWNER,"owner stays owner");
        System.out.println("LesserDaemonPathTest passed "+checks+" checks");
    }
}
