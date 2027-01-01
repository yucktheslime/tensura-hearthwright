package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.*;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.title.*;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class HiddenFactionProbe {
    @GameTest(template="floor",timeoutTicks=120,batch="faction_ledger")
    public static void factionLedgerBoundedAndPersistent(GameTestHelper h){
        var l=new FactionLedger();UUID owner=UUID.randomUUID(),child=UUID.randomUUID(),member=UUID.randomUUID(),outsider=UUID.randomUUID();
        h.assertTrue(l.ensure("main:test","Major")&&l.ensure("side:test","Side")&&l.claim("main:test",owner)&&l.claim("side:test",child),"Faction ownership fixture failed");
        h.assertTrue(!l.claim("side:test",owner)&&!l.join("side:test",owner,NemesisRank.SPY),"One actor became duplicate owner/member");
        h.assertTrue(l.join("side:test",member,NemesisRank.SPY)&&l.link("side:test","main:test")&&l.same(owner,member)&&!l.same(owner,outsider),"Explicit parent/member relation failed");
        l.oppose("side:test",outsider,300,100);h.assertTrue(l.hostile("side:test",outsider,101)&&!l.hostile("main:test",outsider,101),"Conflict wrongly spread to allied faction");
        var rt=FactionLedger.load(l.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
        h.assertTrue(rt.owner(owner).orElseThrow().id().equals("main:test")&&rt.member(member).orElseThrow().rank()==NemesisRank.SPY&&rt.same(owner,member)&&rt.hostile("side:test",outsider,101),"Saved alliance/rank/owner/conflict lost");
        h.assertTrue(!rt.hostile("side:test",outsider,301)&&rt.cold("side:test",outsider,301)&&rt.opponents("side:test",301).isEmpty()&&!rt.cold("side:test",outsider,100+FactionLedger.COLD_MEMORY_TICKS),"Cold memory extended combat or lost expiry");
        rt.death(child);h.assertTrue(rt.faction("side:test").orElseThrow().fallen()&&!rt.hostile("side:test",outsider,101),"Dead owner left active hostility");
        h.assertTrue(rt.claim("side:test",member)&&rt.owner(member).isPresent()&&rt.member(member).isEmpty(),"Explicit legitimate succession failed");
        for(int i=0;i<8;i++)h.assertTrue(rt.ensure("wild:test"+i,"Emergent "+i),"Unexpected emergent cap");
        h.assertTrue(!rt.ensure("wild:overflow","Overflow"),"Emergent cap exceeded");
        var reserved=new FactionLedger();
        h.assertTrue(MajorFactionRoster.CANONICAL.size()==12&&MajorFactionRoster.factionFor("tensura_blade:reinhard_boss").equals(MajorFactionRoster.factionFor("tensura_blade:reinhard_challenge_boss"))&&MajorFactionRoster.factionFor("tensura_veldanava:veldanava_boss").equals("main:veldanava")&&MajorFactionRoster.factionFor("tensura_veldanava:veldanava").isEmpty()&&MajorFactionRoster.factionFor("tensura_veldanava:boss_target").isEmpty(),"Canonical exact boss aliases or NPC exclusion");
        for(int i=0;i<MajorFactionRoster.STORY_SLOTS;i++)h.assertTrue(reserved.ensure("main:story"+i,"Story "+i),"Main story seat rejected");
        h.assertTrue(!reserved.ensure("main:extra_story","Overflow"),"Story factions consumed canonical reservation");
        for(String id:MajorFactionRoster.CANONICAL)h.assertTrue(reserved.ensure(id,id),"Real canonical major seat lost to story quota: "+id);
        h.assertTrue(reserved.factions().size()==20,"Unexpected main faction capacity");
        UUID veteran=UUID.randomUUID(),grudge=UUID.randomUUID();
        h.assertTrue(reserved.ensure("legacy:split","Former")&&reserved.join("legacy:split",veteran,NemesisRank.LIEUTENANT),"Split fixture membership");
        h.assertTrue(!reserved.foundEmergent("wild:"+veteran,"Wrong",veteran,"legacy:wrong",NemesisRank.LIEUTENANT,grudge,100)&&reserved.member(veteran).isPresent()&&reserved.faction("wild:"+veteran).isEmpty(),"Rejected split lost earlier membership or created phantom faction");
        h.assertTrue(reserved.foundEmergent("wild:"+veteran,"New",veteran,"legacy:split",NemesisRank.LIEUTENANT,grudge,100)&&reserved.member(veteran).isEmpty()&&reserved.owner(veteran).isPresent(),"Atomic proven split fixture");
        UUID another=UUID.randomUUID();h.assertTrue(!reserved.foundEmergent("wild:"+veteran,"Owner",veteran,"",NemesisRank.GENERAL,another,101)&&reserved.owner(veteran).isPresent(),"Existing owner was removed by founding");
        h.succeed();
    }
    @SuppressWarnings({"unchecked","rawtypes"})
    private static AgeableMob actor(GameTestHelper h,String age,int x) throws ReflectiveOperationException {
        var level=h.getLevel();var e=(AgeableMob)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("mca:male_villager")).create(level);
        Class cls=Class.forName("net.conczin.mca.entity.ai.relationship.AgeState");Object state=Enum.valueOf(cls,age);
        e.setAge((int)cls.getMethod("toAge").invoke(state));e.setNoAi(true);e.setPersistenceRequired();
        var pos=h.absolutePos(new BlockPos(x,1,5));e.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        h.assertTrue(level.addFreshEntity(e),"Native MCA actor not added");
        h.assertTrue(e.getClass().getMethod("getAgeState").invoke(e)==state,"Actual native age stage incorrect: "+age);
        return e;
    }
    @GameTest(template="floor",timeoutTicks=180,batch="faction_native")
    public static void nativeFactionCombatEditorAndTeen(GameTestHelper h) throws Exception {
        var level=h.getLevel();var p=NamedStrengthProbe.player(h);var other=NamedStrengthProbe.player(h);
        double chance=SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.get();boolean enabled=SuperPatchConfig.FACTION_ENABLED.get();
        SuperPatchConfig.FACTION_ENABLED.set(true);SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.set(0.0);
        List<Entity> actors=new ArrayList<>();var ledger=FactionLedger.get(level);
        try {
            AgeableMob adult=actor(h,"ADULT",4),teen=actor(h,"TEEN",5),child=actor(h,"CHILD",6),neutral=actor(h,"ADULT",7);
            actors.addAll(List.of(adult,teen,child,neutral));
            h.assertTrue(McaBridge.isMcaCombatAge(adult)&&McaBridge.isMcaCombatAge(teen)&&!McaBridge.isMcaCombatAge(child),"Native teen/adult combat boundary failed");
            h.assertTrue(!HiddenFactionService.editor(p,adult.getUUID(),"inspect","",""),"Unheld editor accessed hidden affiliation");
            var editor=BuiltInRegistries.ITEM.get(ResourceLocation.parse("mca:villager_editor"));h.assertTrue(editor!=net.minecraft.world.item.Items.AIR,"Actual MCA editor item unavailable");
            p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(editor));
            h.assertTrue(HiddenFactionService.editor(p,adult.getUUID(),"claim","legacy:crimson_syndicate",""),"Authorized actual editor could not claim legacy faction");
            h.assertTrue(HiddenFactionService.editor(p,teen.getUUID(),"join","legacy:crimson_syndicate","spy"),"Authorized actual editor could not assign teen rank");
            h.assertTrue(!HiddenFactionService.editor(p,child.getUUID(),"join","legacy:crimson_syndicate","general")&&!HiddenFactionService.editor(p,neutral.getUUID(),"join","invalid:made_up","general"),"Child or invented faction accepted");
            h.assertTrue(ledger.owner(adult.getUUID()).isPresent()&&ledger.member(teen.getUUID()).orElseThrow().rank()==NemesisRank.SPY&&HiddenFactionService.sameFaction(adult,teen)&&!HiddenFactionService.sameFaction(adult,neutral),"Native exact membership/neutral relation wrong");
            h.assertTrue(!HiddenFactionService.isHostileTo(teen,p)&&!HiddenFactionService.coldTo(teen,p),"Hidden rank alone triggered hostility");
            float hp=teen.getHealth();teen.hurt(level.damageSources().mobAttack(adult),3f);h.assertTrue(teen.getHealth()==hp,"Actual same-faction hit was not blocked");
            McaBridge.setAttackTarget(adult,p);
            adult.hurt(level.damageSources().playerAttack(p),1f);
            h.assertTrue(HiddenFactionService.isHostileTo(teen,p)&&HiddenFactionService.coldTo(teen,p)&&!HiddenFactionService.isHostileTo(teen,other)&&!HiddenFactionService.isHostileTo(neutral,p)&&!HiddenFactionService.isHostileTo(child,p),"Real owner combat did not scope opposition to exact player/member");
            UUID id=teen.getUUID();String name=teen.getName().getString();CompoundTag saved=teen.saveWithoutId(new CompoundTag());
            teen.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);h.assertTrue(ledger.member(id).isPresent(),"Unloading removed member");
            AgeableMob restored=(AgeableMob)teen.getType().create(level);restored.load(saved);h.assertTrue(level.addFreshEntity(restored),"Native faction member reload failed");actors.add(restored);
            h.assertTrue(restored.getUUID().equals(id)&&restored.getName().getString().equals(name)&&restored.getData(ModAttachments.NEMESIS_DATA.get()).rank()==NemesisRank.SPY&&HiddenFactionService.sameFaction(restored,adult),"Native same UUID/member/rank lost on reload");
            SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.set(1.0);
            var state=Class.forName("net.conczin.mca.entity.ai.relationship.AgeState");
            @SuppressWarnings({"unchecked","rawtypes"}) Object te=Enum.valueOf((Class)state,"TEEN");
            child.setAge((int)state.getMethod("toAge").invoke(te));HiddenFactionService.evaluate(child);
            h.assertTrue(McaBridge.isMcaCombatAge(child)&&ledger.affiliation(child.getUUID()).isPresent(),"Grown child did not become eligible for deterministic hidden assignment");
            h.assertTrue(WorldTitleEvents.appointChampion(restored,true)&&WorldTitleLedger.get(level).find(id).orElseThrow().role()==TitleProgression.Role.CHAMPION,"Native teen not eligible for existing title");
            h.assertTrue(restored.getUUID().equals(id)&&restored.getName().getString().equals(name),"Title changed teen identity");
            Mob boss=EntityType.WITHER.create(level);boss.setNoAi(true);boss.setPersistenceRequired();
            var bp=h.absolutePos(new BlockPos(10,3,10));boss.moveTo(bp.getX()+.5,bp.getY(),bp.getZ()+.5,0,0);actors.add(boss);
            h.assertTrue(level.addFreshEntity(boss)&&ledger.owner(boss.getUUID()).map(x->x.id().equals("main:wither")).orElse(false),"Actual reserved major boss did not own canonical faction");
            h.assertTrue(HiddenFactionService.editor(p,neutral.getUUID(),"join","main:wither","enforcer")&&HiddenFactionService.sameFaction(neutral,boss)&&!HiddenFactionService.isHostileTo(neutral,p),"Actual boss membership not neutral until conflict");
            System.out.println("[HIDDEN_FACTION_PROBE] actual native MCA held editor, teen/adult/child boundaries, exact owner/member and neutral, genuine owner damage opposition/secret cold stance, same faction damage protection, same UUID reload, grown child deterministic eligibility, teen title");
            h.succeed();
        }finally{
            SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.set(chance);SuperPatchConfig.FACTION_ENABLED.set(enabled);
            for(Entity actor:actors){WorldTitleLedger.get(level).recordDeath(actor.getUUID(),level.getGameTime());if(!actor.isRemoved())actor.discard();}
            p.discard();other.discard();
        }
    }
    @GameTest(template="floor",timeoutTicks=180,batch="faction_native_split")
    public static void actualVeteranBetrayalSplitAndLoyalDefense(GameTestHelper h) throws Exception {
        var level=h.getLevel();var p=NamedStrengthProbe.player(h);
        double chance=SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.get(),emerge=SuperPatchConfig.FACTION_EMERGENT_CHANCE.get();
        int cap=SuperPatchConfig.FACTION_EMERGENT_CAP.get();boolean enabled=SuperPatchConfig.FACTION_ENABLED.get();
        SuperPatchConfig.FACTION_ENABLED.set(true);SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.set(0.0);
        SuperPatchConfig.FACTION_EMERGENT_CHANCE.set(1.0);SuperPatchConfig.FACTION_EMERGENT_CAP.set(8);
        List<Entity> actors=new ArrayList<>();var ledger=FactionLedger.get(level);
        try {
            AgeableMob leader=actor(h,"ADULT",4),split=actor(h,"ADULT",5),loyal=actor(h,"TEEN",7);
            actors.addAll(List.of(leader,split,loyal));
            p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mca:villager_editor"))));
            String old="legacy:iron_hand";h.assertTrue(HiddenFactionService.editor(p,leader.getUUID(),"claim",old,"")&&
                HiddenFactionService.editor(p,split.getUUID(),"join",old,"lieutenant")&&HiddenFactionService.editor(p,loyal.getUUID(),"join",old,"general"),"Actual authorized faction setup failed");
            UUID splitId=split.getUUID();String name=split.getName().getString();var parents=McaBridge.getParentUuids(split);
            h.assertTrue(!HiddenFactionService.sameFaction(split,p)&&HiddenFactionService.sameFaction(split,leader)&&!HiddenFactionService.isHostileTo(split,p),"Starting hidden allegiance not neutral");
            // Test preparation only: actual native existing hearts and accumulated resentment; never fabricate betrayal.
            McaBridge.modHearts(split,p,-90);
            var previous=split.getData(ModAttachments.NEMESIS_DATA.get()).withResentment(80);
            split.setData(ModAttachments.NEMESIS_DATA.get(),previous);
            h.assertTrue(!previous.isBetrayed()&&McaBridge.getHearts(split,p)<-20,"Fixture precondition not met");
            split.hurt(level.damageSources().playerAttack(p),1f);
            var actual=split.getData(ModAttachments.NEMESIS_DATA.get());String id="wild:"+splitId;
            h.assertTrue(actual.isBetrayedAgainst(p.getUUID())&&actual.resentment()>=85&&actual.betrayalWarned()&&actual.rank()==NemesisRank.GENERAL,"Real native player damage did not produce expected betrayal/founding");
            var evidence=ledger.founding(id).orElseThrow();
            h.assertTrue(evidence.founder().equals(splitId)&&evidence.formerFaction().equals(old)&&evidence.formerRank()==NemesisRank.LIEUTENANT&&evidence.betrayedPlayer().equals(p.getUUID()),"Exact proven former rank/faction/target history missing");
            h.assertTrue(ledger.owner(splitId).map(x->x.id().equals(id)).orElse(false)&&ledger.member(splitId).isEmpty()&&ledger.owner(leader.getUUID()).map(x->x.id().equals(old)).orElse(false),"Atomic defection displaced prior leader or duplicated membership");
            h.assertTrue(split.getUUID().equals(splitId)&&split.getName().getString().equals(name)&&parents.equals(McaBridge.getParentUuids(split))&&level.getEntity(splitId)==split,"Actual defection changed original MCA identity or family");
            h.assertTrue(!HiddenFactionService.sameFaction(split,leader)&&HiddenFactionService.sameFaction(loyal,leader)&&HiddenFactionService.isHostileTo(split,p)&&!HiddenFactionService.isHostileTo(loyal,p),"Defection incorrectly spread opposition or retained prior alliance");
            long now=level.getGameTime();var rt=FactionLedger.load(ledger.save(new CompoundTag(),level.registryAccess()),level.registryAccess());
            h.assertTrue(rt.founding(id).orElseThrow().equals(evidence)&&rt.cold(id,p.getUUID(),now+1201)&&!rt.hostile(id,p.getUUID(),now+1201)&&rt.opponents(id,now+1201).isEmpty(),"Founding history or persistent noncombat cold memory lost");
            // Actual current faction defense of the same player is loyalty, not a second random departure.
            McaBridge.setAttackTarget(leader,p);leader.hurt(level.damageSources().playerAttack(p),1f);
            h.assertTrue(HiddenFactionService.isHostileTo(loyal,p),"Real leader combat not recorded");
            McaBridge.modHearts(loyal,p,-90);loyal.setData(ModAttachments.NEMESIS_DATA.get(),loyal.getData(ModAttachments.NEMESIS_DATA.get()).withResentment(80));
            loyal.hurt(level.damageSources().playerAttack(p),1f);
            h.assertTrue(loyal.getData(ModAttachments.NEMESIS_DATA.get()).isBetrayedAgainst(p.getUUID())&&ledger.member(loyal.getUUID()).map(x->x.faction().equals(old)&&x.rank()==NemesisRank.GENERAL).orElse(false)&&ledger.owner(loyal.getUUID()).isEmpty(),"Loyal native defense incorrectly split its faction");
            loyal.invulnerableTime=0; // ensure the exact ally damage gate, not vanilla hit immunity, is tested
            float hp=loyal.getHealth();boolean applied=loyal.hurt(level.damageSources().mobAttack(leader),3f);
            h.assertTrue(!applied&&loyal.getHealth()==hp&&HiddenFactionService.sameFaction(loyal,leader),"Same-faction protection lost during loyal defense");
            System.out.println("[HIDDEN_FACTION_SPLIT] actual native personal betrayal -> same UUID/family/saved old rank and founder/grudge; genuine loyal defense did not split; cold persists after combat expiry");
            h.succeed();
        }finally{
            SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.set(chance);SuperPatchConfig.FACTION_EMERGENT_CHANCE.set(emerge);SuperPatchConfig.FACTION_EMERGENT_CAP.set(cap);SuperPatchConfig.FACTION_ENABLED.set(enabled);
            for(Entity e:actors){WorldTitleLedger.get(level).recordDeath(e.getUUID(),level.getGameTime());if(!e.isRemoved())e.discard();}p.discard();
        }
    }

    @GameTest(template="floor",timeoutTicks=120,batch="faction_editor_private")
    public static void actualPrivateEditorProtocol(GameTestHelper h) throws Exception {
        var p=NamedStrengthProbe.player(h);var other=NamedStrengthProbe.player(h);
        double chance=SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.get();boolean enabled=SuperPatchConfig.FACTION_ENABLED.get();
        SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.set(0.0);SuperPatchConfig.FACTION_ENABLED.set(true);
        var a=actor(h,"ADULT",4);var b=actor(h,"TEEN",5);
        var zero=dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.NONE;UUID request=UUID.randomUUID();
        try{
            var open=new dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.Ask(a.getUUID(),request,zero,"open","","");
            var denied=dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.handle(p,open);
            h.assertTrue(!denied.allowed()&&denied.rows().isEmpty()&&denied.current().isEmpty()&&denied.token().equals(zero),"Unheld editor received secret data");
            p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mca:villager_editor"))));
            var view=dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.handle(p,open);
            h.assertTrue(view.allowed()&&!view.rows().isEmpty()&&!view.token().equals(zero),"Authorized private editor read refused");
            var join=new dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.Ask(a.getUUID(),request,view.token(),"join","legacy:fallen_court","spy");
            var wrong=new dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.Ask(b.getUUID(),request,view.token(),"join","legacy:fallen_court","general");
            var wrongResponse=dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.handle(p,wrong);
            h.assertTrue(!wrongResponse.allowed()&&wrongResponse.rows().isEmpty()&&FactionLedger.get(h.getLevel()).member(b.getUUID()).isEmpty(),"Token moved to another target");
            var outsider=dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.handle(other,join);
            h.assertTrue(!outsider.allowed()&&outsider.rows().isEmpty(),"Other player obtained private editor session");
            var joined=dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.handle(p,join);
            h.assertTrue(joined.allowed()&&joined.changed()&&joined.current().equals("legacy:fallen_court")&&joined.rank().equals("spy"),"Actual editor join failed");
            var replay=dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.handle(p,join);
            h.assertTrue(!replay.allowed()&&replay.rows().isEmpty(),"Replayed mutation token accepted");
            p.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            var leave=new dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.Ask(a.getUUID(),request,joined.token(),"leave","","");
            var unheld=dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.handle(p,leave);
            h.assertTrue(!unheld.allowed()&&unheld.rows().isEmpty()&&FactionLedger.get(h.getLevel()).member(a.getUUID()).isPresent(),"Dropped editor retained action authority");
            p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mca:villager_editor"))));
            var savedPos=p.position();p.setPos(savedPos.x+100,savedPos.y,savedPos.z);
            var remote=dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.handle(p,open);
            h.assertTrue(!remote.allowed()&&remote.rows().isEmpty(),"Distant editor obtained private data");p.setPos(savedPos.x,savedPos.y,savedPos.z);
            var again=dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.handle(p,open);
            h.assertTrue(again.allowed(),"Authorized refresh failed");
            other.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("mca:villager_editor"))));
            h.assertTrue(HiddenFactionService.editor(other,a.getUUID(),"join","legacy:fallen_court","general"),"Second authorized editor change failed");
            var stale=new dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.Ask(a.getUUID(),request,again.token(),"leave","","");
            var staleReply=dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload.handle(p,stale);
            h.assertTrue(!staleReply.allowed()&&staleReply.rows().isEmpty()&&FactionLedger.get(h.getLevel()).member(a.getUUID()).orElseThrow().rank()==NemesisRank.GENERAL,"Stale snapshot overrode concurrent editor change");
            var window=dev.yucktheslime.tensurahearthwright.mcaeditor.RowWindow.of(52,5,999);
            h.assertTrue(window.count()==4&&window.first()==48&&!window.canScroll(1)&&window.canScroll(-1),"Faction pagination failed at cap");
            h.succeed();
        }finally{
            SuperPatchConfig.NEMESIS_HIDDEN_ALLEGIANCE_CHANCE.set(chance);SuperPatchConfig.FACTION_ENABLED.set(enabled);
            a.discard();b.discard();p.discard();other.discard();
        }
    }

}
