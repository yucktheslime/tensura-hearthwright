package dev.yucktheslime.tensurahearthwright.modules.evolution;

import java.util.Locale;

/**
 * Hidden work mastery, separate from native race EP and MineColonies' native citizen levels.
 * Modest affinities are Hearthwright game-design choices, not purported canon stats.
 * Credit is issued only by NpcProgression after a proven action; no extra magicule pool.
 */
public final class NpcJobTraining {
    private NpcJobTraining(){}
    public static int affinity(String race, String subtype, NpcProgression.Job job) {
        if (job==null) return 0;
        String r=race==null?"":race.toLowerCase(Locale.ROOT);
        String s=subtype==null?"":subtype.toLowerCase(Locale.ROOT);
        if (r.startsWith("tensura:")) {
            if (r.contains("dwarf")) return switch(job){case BUILDER, MINER, CRAFTER->4;default->0;};
            if (r.contains("elf")) return switch(job){case FARMER, FORESTER->4;case CRAFTER->2;default->0;};
            if (r.contains("merfolk")||r.endsWith("divine_fish")) return job==NpcProgression.Job.FISHER?4:0;
            if (r.contains("orc")||r.endsWith("boar")) return switch(job){case BUILDER->4;case MINER,GUARD->2;default->0;};
            if (r.contains("ogre")||r.contains("oni")||r.contains("kijin")||r.contains("giant"))
                return switch(job){case BUILDER, MINER, GUARD->3;default->0;};
            if (s.startsWith("beastfolk:")||r.contains("beast")||r.contains("harpy")||r.endsWith("_bird"))
                return switch(job){
                    case GUARD -> s.endsWith("bear")||s.endsWith("wolf")||s.endsWith("lion")||s.endsWith("tiger")?4:2;
                    case COURIER -> s.endsWith("fox")||s.endsWith("rabbit")||s.endsWith("bird")||s.endsWith("panther")?4:2;
                    case FORESTER -> s.endsWith("bear")?3:0;
                    default ->0;};
            if (r.contains("dragonewt")||r.contains("daemon")||r.contains("devil_lord")||r.contains("vampire"))
                return job==NpcProgression.Job.GUARD?3:0;
            if (r.contains("lizardman")) return job==NpcProgression.Job.FISHER?3:0;
            if (r.contains("goblin")) return job==NpcProgression.Job.CRAFTER||job==NpcProgression.Job.FARMER?2:0;
        }
        // Original addon paths: measured, conservative job affinities.
        if(r.startsWith("mortal_cultivation:")){
            if(r.contains("talisman")||r.contains("sigil")) return job==NpcProgression.Job.CRAFTER?4:0;
            if(r.contains("monkey")||r.contains("macaque")||r.contains("wukong")||r.contains("ape"))
                return job==NpcProgression.Job.COURIER||job==NpcProgression.Job.GUARD?3:0;
            if(r.contains("demonic")) return job==NpcProgression.Job.GUARD?3:0;
        }
        return 0; // Humans and unrecognized addon races retain normal full progression.
    }
    public static int award(String race,String subtype,NpcProgression.Job job){
        return 10+affinity(race,subtype,job);
    }
    public static int level(long xp) {
        if(xp<100)return 0;
        // Each level needs progressively more confirmed job experience: 100, 300, 600, etc.
        long bounded=Math.min(xp,505000L);
        return Math.min(100,(int)Math.floor((Math.sqrt(1.0+8.0*bounded/100.0)-1.0)/2.0));
    }
}
