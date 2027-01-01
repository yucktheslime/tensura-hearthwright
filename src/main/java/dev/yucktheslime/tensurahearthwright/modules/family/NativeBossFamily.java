package dev.yucktheslime.tensurahearthwright.modules.family;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.procreation.ProcreationHookHandler;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.Answer;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.entity.ai.relationship.Gender;
import net.conczin.mca.entity.ai.relationship.RelationshipState;
import net.conczin.mca.server.world.data.FamilyTree;
import net.conczin.mca.server.world.data.FamilyTreeNode;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Uses the real pinned MCA FamilyTree, including player spouse UUID and existing orphan parent links.
 * These actors are not VillagerEntityMCA; the only extra record is per-player courtship progress. */
final class NativeBossFamily {
    private static final String BOND = "hw_boss_family_courtship", BIRTH = "hw_luminous_family_birth_day";
    private NativeBossFamily() {}

    private static FamilyTree tree(ServerPlayer p) { return FamilyTree.get(p.serverLevel()); }
    private static FamilyTreeNode node(FamilyTree t, Entity e) {
        return t.getOrCreate(e.getUUID(),e.getName().getString(),Gender.FEMALE);
    }
    private static boolean partnered(FamilyTreeNode n) {
        return n.getRelationshipState() != RelationshipState.SINGLE && n.getRelationshipState() != RelationshipState.WIDOW;
    }
    private static boolean married(FamilyTreeNode a, FamilyTreeNode b) {
        return a.getRelationshipState().isMarried() && b.getRelationshipState().isMarried()
            && a.partner().equals(b.id()) && b.partner().equals(a.id());
    }
    private static boolean canPropose(FamilyTreeNode a, FamilyTreeNode b) {
        return !a.isDeceased() && !b.isDeceased() && !a.isBloodRelative(b.id()) && !b.isBloodRelative(a.id())
            && (!partnered(a) || b.id().equals(a.partner())) && (!partnered(b) || a.id().equals(b.partner()));
    }
    private static CompoundTag courtship(Entity e, ServerPlayer p) {
        return e.getPersistentData().getCompound(BOND).getCompound(p.getUUID().toString());
    }
    private static long day(ServerPlayer p) { return p.serverLevel().getServer().overworld().getDayTime()/24000L + 1; }
    private static int hearts(Entity e, ServerPlayer p) { return Math.min(100,Math.max(0,courtship(e,p).getInt("hearts"))); }
    private static void court(Entity e, ServerPlayer p) {
        CompoundTag data=e.getPersistentData().getCompound(BOND), progress=courtship(e,p);
        if(progress.getLong("day") == day(p)) return;
        progress.putLong("day",day(p)); progress.putInt("hearts",Math.min(100,hearts(e,p)+10));
        data.put(p.getUUID().toString(),progress); e.getPersistentData().put(BOND,data);
    }
    private static void row(List<Answer> rows,String id,String label,String hint) {
        rows.add(new Answer("family:"+id,Component.literal(label),Component.literal(hint)));
    }
    private static ItemStack ring(ServerPlayer p, boolean marry) {
        String name=marry?"wedding_ring":"engagement_ring";
        for(int i=0;i<p.getInventory().getContainerSize();i++){
            ItemStack stack=p.getInventory().getItem(i);
            String id=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
            if(id.equals("mca:"+name)||id.equals("mca:"+name+"_rg")) return stack;
        }
        return ItemStack.EMPTY;
    }
    private static List<VillagerEntityMCA> orphans(ServerPlayer p, Entity e, FamilyTree t) {
        return p.serverLevel().getEntitiesOfClass(VillagerEntityMCA.class,p.getBoundingBox().inflate(10),v ->
            v.isAlive() && v.isBaby() && !McaBridge.isMcaVillagerAdult(v)
            && v.distanceToSqr(e)<=100 && orphan(t,v))
            .stream().sorted(Comparator.comparingDouble(p::distanceToSqr)).limit(5).toList();
    }
    private static boolean orphan(FamilyTree t, VillagerEntityMCA v) {
        FamilyTreeNode n=t.getOrCreate(v);
        return !n.isDeceased() && !FamilyTreeNode.isValid(n.father()) && !FamilyTreeNode.isValid(n.mother())
            && !partnered(n) && n.children().isEmpty();
    }
    private static boolean canAdopt(FamilyTree t, VillagerEntityMCA child, FamilyTreeNode a, FamilyTreeNode b) {
        FamilyTreeNode n=t.getOrCreate(child);
        return married(a,b) && child.isAlive() && child.isBaby() && !McaBridge.isMcaVillagerAdult(child)
            && orphan(t,child) && !n.isBloodRelative(a.id()) && !n.isBloodRelative(b.id())
            && !a.isBloodRelative(n.id()) && !b.isBloodRelative(n.id());
    }
    static void add(List<Answer> rows,ServerPlayer p,Entity e) {
        FamilyTree t=tree(p); FamilyTreeNode a=t.getOrCreate(p),b=node(t,e);
        if(married(a,b)) {
            if(BossFamily.naturalBirthAllowed(e)) row(rows,"procreate","Procreate","Have a baby through MCA, subject to race compatibility and family cooldown.");
            List<VillagerEntityMCA> candidates=orphans(p,e,t);
            for(VillagerEntityMCA child:candidates) if(canAdopt(t,child,a,b))
                row(rows,"adopt:"+child.getUUID(),"Adopt "+child.getName().getString(),"Give this parentless MCA child a home together.");
            if(candidates.isEmpty()) row(rows,"adoption_info","Adoption","Find a parentless child nearby to adopt.");
            row(rows,"separate","Divorce (with papers)","Requires MCA divorce papers. Children remain family.");
        } else if(canPropose(a,b)) {
            int h=hearts(e,p);
            row(rows,"courtship","Spend time together ("+h+"/100)","Build affection through time together, once per Minecraft day.");
            if(h>=50&&!a.getRelationshipState().isMarried()) row(rows,"engage","Offer engagement ring","Requires an MCA engagement ring and at least 50 relationship hearts.");
            if(h>=100) row(rows,"marry","Offer wedding ring","Requires an MCA wedding ring and 100 relationship hearts.");
        }
    }
    static Component answer(ServerPlayer p,Entity e,String action) {
        FamilyTree t=tree(p); FamilyTreeNode a=t.getOrCreate(p),b=node(t,e);
        if(!BossFamily.allowed(p,e))return msg("Not now.");
        switch(action) {
            case "family:courtship":
                if(!canPropose(a,b)||married(a,b))return msg("This isn't the time.");
                court(e,p);return msg("I value the time we share. ("+hearts(e,p)+"/100 hearts)");
            case "family:engage":
            case "family:marry":
                boolean wedding=action.equals("family:marry");
                if(!canPropose(a,b)||married(a,b)||hearts(e,p)<(wedding?100:50))return msg("I am not ready for that.");
                if(ring(p,wedding).isEmpty())return msg("Bring the proper MCA ring.");
                if(wedding){ a.updatePartner(b); b.updatePartner(a); if(!married(a,b))return msg("The family register could not record our marriage."); }
                else {a.updatePartner(e,RelationshipState.ENGAGED);b.updatePartner(p,RelationshipState.ENGAGED);}
                t.setDirty();
                ring(p,wedding).consume(1,p);
                return msg(wedding?"I accept your vows.":"I accept your promise.");
            case "family:procreate":
                if(!BossFamily.naturalBirthAllowed(e)||!married(a,b))return msg("That option is not available.");
                if(e.getPersistentData().contains(BIRTH) && p.serverLevel().getServer().overworld().getGameTime()-e.getPersistentData().getLong(BIRTH)<72000L)return msg("Let us wait a little longer.");
                if(p.getInventory().getFreeSlot()<0)return msg("Make room in your inventory first.");
                ItemStack baby=ProcreationHookHandler.createLuminousFamilyBaby(p,e);
                if(baby.isEmpty())return msg("Our races cannot have a biological child; we can adopt.");
                if(!p.addItem(baby))return msg("Make room in your inventory first.");
                e.getPersistentData().putLong(BIRTH,p.serverLevel().getServer().overworld().getGameTime());
                return msg("Our family is growing.");
            case "family:adoption_info":
                return msg("Let's find a child who has no parents and needs a home.");
            case "family:separate":
                if(!married(a,b))return msg("We are not married.");
                ItemStack papers=ItemStack.EMPTY;
                for(int i=0;i<p.getInventory().getContainerSize();i++){
                    ItemStack st=p.getInventory().getItem(i);
                    if(BuiltInRegistries.ITEM.getKey(st.getItem()).toString().equals("mca:divorce_papers")){papers=st;break;}
                }
                if(papers.isEmpty())return msg("Bring MCA divorce papers.");
                a.updatePartner((Entity)null,RelationshipState.SINGLE);
                b.updatePartner((Entity)null,RelationshipState.SINGLE);
                t.setDirty();papers.consume(1,p);
                return msg("Our marriage has ended. Our children remain family.");
            default:
                if(action.startsWith("family:adopt:")){
                    if(!married(a,b))return msg("We must form a family first.");
                    UUID id;
                    try {id=UUID.fromString(action.substring("family:adopt:".length()));}
                    catch(IllegalArgumentException ex){return msg("That child is not available.");}
                    Entity target=p.serverLevel().getEntity(id);
                    if(!(target instanceof VillagerEntityMCA child)||p.distanceToSqr(child)>100||e.distanceToSqr(child)>100||!canAdopt(t,child,a,b))
                        return msg("That child is not eligible for adoption.");
                    FamilyTreeNode c=t.getOrCreate(child);
                    // No existing parent overwritten, no gene mixing or spawn. Keep the child's exact UUID and identity.
                    c.assignParent(a); c.assignParent(b); t.setDirty();
                    if(!c.isParent(a.id())||!c.isParent(b.id()))return msg("The adoption could not be registered.");
                    McaBridge.modHearts(child,p,100);
                    return msg("Welcome to our family, "+child.getName().getString()+".");
                }
                return msg("That option is not available.");
        }
    }
    private static Component msg(String s){return Component.literal(s);}
}
