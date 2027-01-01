package dev.yucktheslime.tensurahearthwright.modules.nemesis;

import java.util.Map;
import java.util.Set;

/** Only established native main-boss IDs. Multiple battle forms of one character share one owner seat.
 * Leon/Milim/Reinhard: existing BossYield plus exact installed look-smoke manifest.
 * Veldanava: exact 0.0.2 jar SHA256 521a2b86c345139990fb163dc8455557cee65822d5f6aee911b95a691824bbe2,
 * BossEntities.BOSS registers veldanava_boss, NOT the audience NPC, angel or boss target.
 * Other Tensura types are existing verified NativeEncounterRouting boss families. */
public final class MajorFactionRoster {
    private static final Map<String,String> TYPES=Map.ofEntries(
        Map.entry("tensura_neb:luminous_valentine","main:luminous_valentine"),
        Map.entry("tensura_neb:veldora","main:veldora"),
        Map.entry("minecraft:ender_dragon","main:ender_dragon"),
        Map.entry("minecraft:wither","main:wither"),
        Map.entry("foxboss_leon_cromwell:leon_cromwell","main:leon"),
        Map.entry("foxboss:milim","main:milim"),
        Map.entry("tensura_blade:reinhard_boss","main:reinhard"),
        Map.entry("tensura_blade:reinhard_challenge_boss","main:reinhard"),
        Map.entry("tensura_veldanava:veldanava_boss","main:veldanava"),
        Map.entry("tensura_neb:carrion","main:carrion"),
        Map.entry("tensura_neb:rimuru_ogre_fight","main:rimuru"),
        Map.entry("tensura:charybdis","main:charybdis"),
        Map.entry("tensura:orc_lord","main:orc_disaster"),
        Map.entry("tensura:orc_disaster","main:orc_disaster"));
    public static final Set<String> CANONICAL=Set.copyOf(TYPES.values());
    public static final int STORY_SLOTS=8;
    public static String factionFor(String registeredType){return registeredType==null?"":TYPES.getOrDefault(registeredType,"");}
    private MajorFactionRoster(){}
}
