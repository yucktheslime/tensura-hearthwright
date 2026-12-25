package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisData;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisHandler;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisRank;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.title.*;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class WorldTitleProbe {
    @GameTest(template="floor",timeoutTicks=140,batch="world_title_real_mca")
    public static void realMcaChampionAndPersistentTitle(GameTestHelper h) {
        var npc=NamedStrengthProbe.target(h,0);
        var other=NamedStrengthProbe.target(h,2);
        var player=NamedStrengthProbe.player(h);
        UUID id=npc.getUUID();
        String name=npc.getName().getString(), race=VillagerRaceChange.current(npc);
        int hearts=McaBridge.getHearts(npc,player);
        var level=h.getLevel();
        var ledger=WorldTitleLedger.get(level);
        try {
            // Real native damage/death, no fabricated quest or direct victory call.
            for(int i=0;i<TitleProgression.CHAMPION_KILLS;i++){
                Mob zombie=EntityType.HUSK.create(level);
                LegendaryExpansionProbe.position(h,zombie,7,1,6);zombie.setNoAi(true);
                h.assertTrue(level.addFreshEntity(zombie),"hostile death fixture did not join");
                zombie.setHealth(.1f);
                zombie.hurt(level.damageSources().mobAttack(npc),Float.MAX_VALUE);
                h.assertTrue(!zombie.isAlive(),"native MCA-sourced death failed");
                zombie.discard();
            }
            var record=ledger.find(id).orElseThrow();
            h.assertTrue(record.activeTitle()&&record.role()==TitleProgression.Role.CHAMPION
                &&record.victories()==TitleProgression.CHAMPION_KILLS,"12 confirmed native deaths did not appoint champion");
            h.assertTrue(id.equals(npc.getUUID())&&level.getEntity(id)==npc&&name.equals(npc.getName().getString())
                &&race.equals(VillagerRaceChange.current(npc))&&hearts==McaBridge.getHearts(npc,player),
                "same MCA identity/name/race/native hearts were not preserved");
            var modifier=npc.getAttribute(Attributes.MAX_HEALTH).getModifier(ResourceLocation.parse("tensura_hearthwright:world_title_power"));
            h.assertTrue(modifier!=null&&modifier.amount()==80,"title health modifier not attached exactly");
            h.assertTrue(!WorldTitleEvents.appointChampion(other,true),"duplicate living title holder");
            var restored=WorldTitleLedger.load(ledger.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            h.assertTrue(restored.holder(TitleProgression.Role.CHAMPION).orElseThrow().equals(record),"title/UUID/power evidence did not NBT round-trip");
            h.assertTrue(!restored.appoint(other.getUUID(),"Other",TitleProgression.Role.CHAMPION,null,true,
                level.getGameTime()).isPresent(),"unloaded holder title was incorrectly released");
            h.assertTrue(NemesisHandler.triggerEscape(level,npc,List.of())==null&&npc.isAlive()&&level.getEntity(id)==npc,
                "title holder was discarded by nemesis escape");
            h.assertTrue(McaBridge.getCurrentAttackTarget(npc)!=player,"friendly title invented hostility");
            System.out.println("[WORLD_TITLE_PROBE] actual 12 native mob deaths, same MCA UUID/name/race/hearts, +80 HP, one slot, NBT round-trip, no escape replacement");
            h.succeed();
        } finally {
            ledger.recordDeath(id,level.getGameTime());
            npc.discard();other.discard();player.discard();
        }
    }

    @GameTest(template="floor",timeoutTicks=140,batch="world_title_captain_gate")
    public static void realCaptainGateAndInteraction(GameTestHelper h) {
        var npc=NamedStrengthProbe.target(h,0);
        var player=NamedStrengthProbe.player(h);var bystander=NamedStrengthProbe.player(h);
        var level=h.getLevel();var ledger=WorldTitleLedger.get(level);UUID id=npc.getUUID();
        LegendaryExpansionProbe.position(h,player,4,1,3);
        LegendaryExpansionProbe.position(h,bystander,4,1,3);
        try {
            h.assertTrue(!WorldTitleEvents.appointCaptain(npc,player),"ordinary villager was promoted without native hostility");
            // Explicit fixture setup for the verified-existing native grudge, not a claim that betrayal occurred naturally.
            NemesisData data=npc.getData(ModAttachments.NEMESIS_DATA.get())
                .withAllegiance(Optional.empty(),"Probe",NemesisRank.GENERAL)
                .withBetrayal(player.getUUID(),"probe_existing_grudge");
            npc.setData(ModAttachments.NEMESIS_DATA.get(),data);
            McaBridge.modHearts(npc,player,-80);
            h.assertTrue(McaBridge.getHearts(npc,player)<-20,"native hostile hearts fixture failed");
            h.assertTrue(WorldTitleEvents.appointCaptain(npc,player),"qualified existing native grudge did not appoint captain");
            var rec=ledger.find(id).orElseThrow();
            h.assertTrue(rec.role()==TitleProgression.Role.RAID_CAPTAIN&&player.getUUID().equals(rec.grudge()),"captain exact grudge not preserved");
            var neutral=new PlayerInteractEvent.EntityInteract(bystander,InteractionHand.MAIN_HAND,npc);
            WorldTitleEvents.click(neutral);
            h.assertTrue(!neutral.isCanceled(),"neutral bystander lost native MCA interaction");
            var hostile=new PlayerInteractEvent.EntityInteract(player,InteractionHand.MAIN_HAND,npc);
            WorldTitleEvents.click(hostile);
            h.assertTrue(hostile.isCanceled()&&McaBridge.getCurrentAttackTarget(npc)==player,
                "hostile interaction did not route directly to native combat target");
            var round=WorldTitleLedger.load(ledger.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            h.assertTrue(round.holder(TitleProgression.Role.RAID_CAPTAIN).orElseThrow().equals(rec),"captain title/grudge not persistent");
            ledger.recordDeath(id,level.getGameTime());
            h.assertTrue(ledger.holder(TitleProgression.Role.RAID_CAPTAIN).isEmpty()&&ledger.find(id).orElseThrow().dead(),
                "confirmed death did not release title and preserve record");
            System.out.println("[WORLD_TITLE_PROBE] actual MCA entity + precondition fixture: unqualified denied, exact grudge promoted, bystander not blocked, hostile interaction native target, NBT and death release");
            h.succeed();
        } finally {
            ledger.recordDeath(id,level.getGameTime());npc.discard();player.discard();bystander.discard();
        }
    }

    @GameTest(template="floor",timeoutTicks=120,batch="world_title_limits")
    public static void boundedTitleLedgerAndDedup(GameTestHelper h) {
        var level=h.getLevel();var l=new WorldTitleLedger();long now=level.getGameTime();
        UUID actor=UUID.randomUUID(), victim=UUID.randomUUID();
        var first=l.recordVictory(actor,"A",victim,now).orElseThrow();
        h.assertTrue(l.recordVictory(actor,"A",victim,now).orElseThrow().equals(first),"duplicate death counted");
        h.assertTrue(l.appoint(actor,"A",TitleProgression.Role.CHAMPION,null,true,now).isPresent(),"fixture appointment failed");
        for(int i=0;i<TitleProgression.MAX_RECORDS+50;i++)l.recordVictory(UUID.randomUUID(),"B",UUID.randomUUID(),now);
        h.assertTrue(l.records().size()==TitleProgression.MAX_RECORDS,"unbounded ledger");
        var restored=WorldTitleLedger.load(l.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
        h.assertTrue(restored.records().size()==TitleProgression.MAX_RECORDS
            &&restored.holder(TitleProgression.Role.CHAMPION).orElseThrow().npc().equals(actor),"bounded save lost active holder");
        h.assertTrue(restored.recordVictory(actor,"A",victim,now).orElseThrow().victories()==1,"reload dedup was lost");
        h.succeed();
    }
}
