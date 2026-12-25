package dev.yucktheslime.tensurahearthwright.modules.roleplay;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.roleplay.DialogueTree.*;

/** Common code has no MCA or client class references. Native MCA packets are sent by a gated adapter. */
public final class RoleplayDialogueService {
    public static final String MENU = "hearthwright_events";
    private static final Map<MinecraftServer,Map<UUID,DialogueSession>> sessions=new WeakHashMap<>();
    public record View(String question,String line,List<String> answers){}
    private RoleplayDialogueService(){}
    public static boolean eligible(ServerPlayer player,Mob npc) {
        return player.isAlive() && !player.isSpectator() && npc.isAlive() && !npc.isBaby()
                && npc.level()==player.level() && npc.distanceToSqr(player)<=64
                && npc.getTarget()==null && McaBridge.isMcaVillagerAdult(npc)
                && McaBridge.getHearts(npc,player)>-40 && npc.hasLineOfSight(player);
    }
    public static boolean canOpen(ServerPlayer p,Mob npc) {
        if(!eligible(p,npc))return false;
        RoleplaySavedData data=RoleplaySavedData.get(p.serverLevel());
        DialogueTree tree=RoleplayCatalog.get(data.binding(npc.getUUID()));
        return tree!=null && (McaAddonRoleplayBridge.questsInstalled() || data.canUpdate(new RoleplaySavedData.Key(p.getUUID(),npc.getUUID(),tree.id())));
    }
    public static View open(ServerPlayer p,Mob npc) {
        if(!McaAddonRoleplayBridge.useStandaloneQuestEngine()||!canOpen(p,npc))return null;
        RoleplaySavedData data=RoleplaySavedData.get(p.serverLevel());
        DialogueTree tree=RoleplayCatalog.get(data.binding(npc.getUUID()));
        QuestProgress progress=data.get(new RoleplaySavedData.Key(p.getUUID(),npc.getUUID(),tree.id()));
        return view(p,npc,tree,tree.entry(progress.phase(),progress.terminalNode()),progress);
    }
    public static View choose(ServerPlayer p,Mob npc,String question,String answer) {
        if(!McaAddonRoleplayBridge.useStandaloneQuestEngine()||!canOpen(p,npc)){clear(p);return null;}
        DialogueSession session=map(p).get(p.getUUID());
        if(session==null)return null;
        Optional<Choice> option=session.validate(npc.getUUID(),question,answer,p.serverLevel().getGameTime());
        if(option.isEmpty())return null;
        clear(p); // consume before processing; duplicate clicks cannot commit.
        RoleplaySavedData data=RoleplaySavedData.get(p.serverLevel());
        DialogueTree tree=RoleplayCatalog.get(data.binding(npc.getUUID()));
        if(!session.tree().equals(tree.id()))return null;
        Choice selected=option.get();
        Node old=tree.nodes().get(session.node());
        // Reload may have changed this node; don't execute a stale authoring contract.
        if(old==null || !old.choices().contains(selected))return null;
        var key=new RoleplaySavedData.Key(p.getUUID(),npc.getUUID(),tree.id());
        QuestProgress current=data.get(key);
        if(!selected.phases().contains(current.phase()))return open(p,npc);
        if(selected.action()==Action.LEAVE)return new View("main","",List.of());
        QuestProgress next=current.choose(tree,selected);
        if(!next.equals(current) && !data.update(key,next))return null;
        Node destination=tree.nodes().get(selected.next());
        return view(p,npc,tree,destination,next);
    }
    private static View view(ServerPlayer p,Mob npc,DialogueTree tree,Node node,QuestProgress progress) {
        DialogueSession s=DialogueSession.create(npc.getUUID(),tree,node,progress.phase(),p.serverLevel().getGameTime());
        if(s.options().isEmpty())return new View("main","",List.of());
        map(p).put(p.getUUID(),s);
        String line=node.line().replace("{kills}",Integer.toString(progress.kills()))
                .replace("{required}",Integer.toString(tree.objective().count()));
        return new View(s.nonce(),line,List.copyOf(s.options().keySet()));
    }
    private static Map<UUID,DialogueSession> map(ServerPlayer p) {
        return sessions.computeIfAbsent(p.getServer(),ignored->new HashMap<>());
    }
    public static void clear(ServerPlayer p){map(p).remove(p.getUUID());}
    public static void clear(MinecraftServer server){sessions.remove(server);}
}
