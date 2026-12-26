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
        rt.death(child);h.assertTrue(rt.faction("side:test").orElseThrow().fallen()&&!rt.hostile("side:test",outsider,101),"Dead owner left active hostility");
        h.assertTrue(rt.claim("side:test",member)&&rt.owner(member).isPresent()&&rt.member(member).isEmpty(),"Explicit legitimate succession failed");
        for(int i=0;i<8;i++)h.assertTrue(rt.ensure("wild:test"+i,"Emergent "+i),"Unexpected emergent cap");
        h.assertTrue(!rt.ensure("wild:overflow","Overflow"),"Emergent cap exceeded");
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
}
