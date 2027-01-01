package dev.yucktheslime.tensurahearthwright.modules.awareness;
import java.util.*;
/** Pure presentation rules. They never assign targets, alter reputation, or fabricate an event. */
public final class AwarenessRules {
    private AwarenessRules(){}
    public enum Risk { ATTACK, CAUTION, ALLY, NEUTRAL }
    public enum Attitude { HOSTILE, RESERVED, WARM, FAMILIAR, NEUTRAL, UNKNOWN }
    public record Seen(String label,Risk risk) {
        public Seen {label=safeLabel(label);risk=risk==null?Risk.NEUTRAL:risk;}
    }
    public static String safeLabel(String value) {
        if(value==null)return "";
        // Only preselected registry path / authored label; no user-supplied commands, NBT or raw prompts.
        String text=value.toLowerCase(Locale.ROOT).replaceFirst("^[a-z0-9_.-]+:","").replace('_',' ')
            .replaceAll("[^a-z0-9 .-]"," ").replaceAll(" +"," ").strip();
        return text.length()>42?text.substring(0,42).strip():text;
    }
    public static Attitude attitude(boolean known,boolean hostile,boolean cold,boolean family,int hearts,int villageRep){
        if(!known)return Attitude.UNKNOWN;
        if(hostile)return Attitude.HOSTILE;
        if(cold||hearts<=-20||villageRep<=-40)return Attitude.RESERVED;
        if(family)return Attitude.FAMILIAR;
        if(hearts>=30)return Attitude.WARM;
        return Attitude.NEUTRAL;
    }
    public static String judgment(Attitude a){
        return switch(a){
            case HOSTILE->"I consider you an adversary.";
            case RESERVED->"I am wary of you.";
            case FAMILIAR->"You are family to me.";
            case WARM->"I feel friendly toward you.";
            case NEUTRAL->"I am still getting to know you.";
            default->"I cannot judge our relationship yet.";
        };
    }
    public static String observations(Collection<Seen> facts,boolean guard){
        List<Seen> sorted=facts.stream().filter(e->!e.label().isBlank()).sorted(Comparator.comparingInt(e->e.risk().ordinal())).toList();
        List<String> attacks=labels(sorted,Risk.ATTACK),danger=labels(sorted,Risk.CAUTION),allies=labels(sorted,Risk.ALLY),neutral=labels(sorted,Risk.NEUTRAL);
        if(!attacks.isEmpty())return "I noticed an active threat: "+String.join(", ",attacks)+(guard?". I would keep watch.":". I would keep my distance.");
        if(!danger.isEmpty())return "I can see potential danger: "+String.join(", ",danger)+(guard?". I would keep watch.":". I would be careful.");
        if(!allies.isEmpty())return "I can see allies nearby: "+String.join(", ",allies)+".";
        if(!neutral.isEmpty())return "I can see "+String.join(", ",neutral)+" nearby.";
        return "I have not noticed anything unusual nearby.";
    }
    private static List<String> labels(List<Seen> facts,Risk risk){return facts.stream().filter(e->e.risk()==risk).map(Seen::label).distinct().limit(2).toList();}
    public static String compact(String observation,String event,String relation,String race,int limit){
        // Append complete facts; don't truncate into a misleading sentence. Most salient first.
        StringBuilder out=new StringBuilder();
        for(String part:List.of(observation,event,relation,race)){
            if(part==null||part.isBlank())continue;
            if(out.length()+part.length()+(out.length()==0?0:1)>limit)continue;
            if(out.length()>0)out.append(' ');out.append(part);
        }
        return out.isEmpty()?"No reliable current observations.":out.toString();
    }
}
