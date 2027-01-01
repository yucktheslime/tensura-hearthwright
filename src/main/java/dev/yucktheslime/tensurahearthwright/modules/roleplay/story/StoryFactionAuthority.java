package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import java.util.Set;

/** Exact existing native story stage evidence, not generated lore or guessed entity IDs. */
public final class StoryFactionAuthority {
    private StoryFactionAuthority(){}
    public static boolean isLeader(Entity e){
        StoryRecord r=StoryStage.of(e);
        return r!=null&&!r.cleared&&!r.leaderDown&&e.getUUID().equals(r.leader);
    }
    private static final Set<String> SIDE=Set.of("border_ransom","captains_return","rival_warlord_challenge","direwolf_pack_war");
    /** Only actual staged leader and small explicitly selected side factions; other side stories remain unaffiliated. */
    public static String factionId(Entity e){
        StoryRecord r=StoryStage.of(e);if(r==null||!isLeader(e)||!StoryWeb.rules().links().containsKey(r.story))return "";
        if(StoryWeb.rules().of(r.story).scope()==StoryWebRules.Scope.WORLD)return "main:"+r.story;
        return SIDE.contains(r.story)?"side:"+r.story:"";
    }
    public static boolean opposes(Entity e,ServerPlayer p){
        StoryRecord r=StoryStage.of(e);
        return r!=null&&r.phase==StoryRules.Phase.RUNNING&&r.hostile&&!r.cleared&&!r.leaderDown
            &&e.getUUID().equals(r.leader)&&p.getUUID().equals(r.player)&&p.level()==e.level();
    }
}
