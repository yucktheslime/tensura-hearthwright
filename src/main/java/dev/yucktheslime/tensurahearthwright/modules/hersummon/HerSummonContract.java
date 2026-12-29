package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import java.util.*;
import java.util.random.RandomGenerator;

/** Persistent world-exclusive contract. Returning early never refills a utility. */
public final class HerSummonContract {
    public enum Phase { UNBOUND, PREPARING_FIRST, MANIFESTED, DISMISSED, PREPARING_RETURN, LOCKED }
    public enum LearnedMove { MAGICAL_BLADE, MANA_STRIKE }
    public enum EarthItem { LASER_POINTER, LIGHTER, BANDAGE, PHARMACY_KIT, SPRAY, BATTERY_MOUSE, MOSQUITO_COIL, ENERGY_TONIC }
    // Gameplay adaptation based on established story utility objects; order and durability are not canon numbers.
    public static final List<EarthItem> ORDER=List.of(EarthItem.SPRAY,EarthItem.BATTERY_MOUSE,EarthItem.LIGHTER,EarthItem.BANDAGE,EarthItem.LASER_POINTER,EarthItem.PHARMACY_KIT,EarthItem.MOSQUITO_COIL,EarthItem.ENERGY_TONIC);
    public static final int MAX_TIER=ORDER.size()+1;
    public static int durability(EarthItem item){return switch(item){case SPRAY->8;case BATTERY_MOUSE->6;case LIGHTER->10;case BANDAGE->5;case LASER_POINTER->6;case PHARMACY_KIT->3;case MOSQUITO_COIL->4;case ENERGY_TONIC->5;};}
    public record State(Phase phase,UUID owner,UUID actor,long generation,List<EarthItem> supplies,int tier,int uses,boolean legendary,boolean permanent) {
        public State {
            Objects.requireNonNull(phase);supplies=List.copyOf(supplies);
            if(generation<0||tier<0||tier>MAX_TIER||uses<0||supplies.size()>ORDER.size())throw new IllegalArgumentException("invalid contract");
            if(phase==Phase.UNBOUND&&(owner!=null||actor!=null||generation!=0||tier!=0||uses!=0||!supplies.isEmpty()||legendary||permanent))throw new IllegalArgumentException("unbound state");
            if(phase!=Phase.UNBOUND&&phase!=Phase.LOCKED&&(owner==null||actor==null||owner.equals(actor)))throw new IllegalArgumentException("missing identity");
            if(phase==Phase.PREPARING_FIRST&&(generation!=0||tier!=0||uses!=0||!supplies.isEmpty()))throw new IllegalArgumentException("first cast");
            if(EnumSet.of(Phase.MANIFESTED,Phase.DISMISSED,Phase.PREPARING_RETURN).contains(phase)){
                if(generation==0||tier<1)throw new IllegalArgumentException("uncommitted");
                if(tier==MAX_TIER){if(!legendary||uses!=0||!supplies.equals(ORDER))throw new IllegalArgumentException("invalid mastery");}
                else if(uses==0?!supplies.isEmpty():!supplies.equals(List.of(ORDER.get(tier-1)))||uses>durability(ORDER.get(tier-1)))throw new IllegalArgumentException("invalid utility");
            }
            if(permanent&&tier!=MAX_TIER)throw new IllegalArgumentException("permanent without mastery");
        }
        public static State empty(){return new State(Phase.UNBOUND,null,null,0,List.of(),0,0,false,false);}
        public static State locked(UUID owner,UUID actor){return new State(Phase.LOCKED,owner,actor,0,List.of(),0,0,false,false);}
        public boolean owns(UUID id){return id!=null&&id.equals(owner)&&phase!=Phase.LOCKED;}
        public boolean matches(UUID caster,UUID entity){return owns(caster)&&entity!=null&&entity.equals(actor);}
        public boolean pending(){return phase==Phase.PREPARING_FIRST||phase==Phase.PREPARING_RETURN;}
        public boolean mastered(){return tier==MAX_TIER;}
        public int appearance(){return Math.max(1,tier);}
        public boolean randomReturnEligible(){return phase==Phase.MANIFESTED&&!mastered()&&uses==0;}
    }
    /** Upgrade the prior seven-stage mastered contract without resetting gear, generation or stay. */
    public static State restore(int schema,Phase phase,UUID owner,UUID actor,long generation,List<EarthItem> items,int tier,int uses,boolean legendary,boolean permanent){
        // Schema 0 predates the battery stage; keep existing migration but recognize genuine old mastery.
        if(schema==0&&tier>=2){tier++;if(tier==7&&legendary&&uses==0)items=ORDER.subList(0,6);}
        if(schema<3&&tier==7&&legendary&&uses==0&&items.equals(ORDER.subList(0,6))){
            tier=MAX_TIER;items=ORDER;
        }
        return new State(phase,owner,actor,generation,items,tier,uses,legendary,permanent);
    }
    private static State copy(State s,Phase p){return new State(p,s.owner,s.actor,s.generation,s.supplies,s.tier,s.uses,s.legendary,s.permanent);}
    public static State start(State s,UUID owner,UUID actor,boolean eligible){
        if(!eligible||owner==null||actor==null||owner.equals(actor))return s;
        if(s.phase==Phase.UNBOUND)return new State(Phase.PREPARING_FIRST,owner,actor,0,List.of(),0,0,false,false);
        if(s.phase==Phase.DISMISSED&&s.matches(owner,actor))return copy(s,Phase.PREPARING_RETURN);
        return s;
    }
    public static State commit(State s,UUID owner,UUID actor,RandomGenerator unused){
        if(!s.pending()||!s.matches(owner,actor)||s.generation==Long.MAX_VALUE)return s;
        int tier=s.tier;int uses=s.uses;List<EarthItem> supply=s.supplies;
        if(tier==0||(!s.mastered()&&uses==0&&tier<ORDER.size())){
            tier++;EarthItem item=ORDER.get(tier-1);uses=durability(item);supply=List.of(item);
        }
        return masterIfReady(new State(Phase.MANIFESTED,owner,actor,s.generation+1,supply,tier,uses,s.legendary,s.permanent));
    }
    public static State abort(State s,UUID owner,UUID actor){
        if(!s.pending()||!s.matches(owner,actor))return s;
        return s.phase==Phase.PREPARING_FIRST?State.empty():copy(s,Phase.DISMISSED);
    }
    public static State dismiss(State s,UUID owner,UUID actor){return s.phase==Phase.MANIFESTED&&s.matches(owner,actor)?copy(s,Phase.DISMISSED):s;}
    public static State spend(State s,UUID actor,EarthItem item){
        if(s.phase!=Phase.MANIFESTED||!Objects.equals(s.actor,actor)||!s.supplies.contains(item)||s.mastered())return s;
        int remaining=s.uses-1;
        return masterIfReady(new State(s.phase,s.owner,s.actor,s.generation,remaining==0?List.of():s.supplies,s.tier,remaining,s.legendary,s.permanent));
    }
    public static State grantLegendary(State s,UUID actor){
        if(s.phase!=Phase.MANIFESTED||!Objects.equals(s.actor,actor)||s.legendary)return s;
        return masterIfReady(new State(s.phase,s.owner,s.actor,s.generation,s.supplies,s.tier,s.uses,true,s.permanent));
    }
    private static State masterIfReady(State s){
        if(s.phase==Phase.MANIFESTED&&s.tier==ORDER.size()&&s.uses==0&&s.legendary)
            return new State(s.phase,s.owner,s.actor,s.generation,ORDER,MAX_TIER,0,true,false);
        return s;
    }
    public static State stay(State s,UUID owner){
        if(s.phase!=Phase.MANIFESTED||!s.mastered()||!s.owns(owner)||s.permanent)return s;
        return new State(s.phase,s.owner,s.actor,s.generation,s.supplies,s.tier,s.uses,true,true);
    }
    /** Pure random check, only after exhaustion and never after mastery/permanent stay. */
    public static boolean randomReturn(State s,RandomGenerator random){return s.randomReturnEligible()&&random.nextInt(30)==0;}
    /** User-approved native EP balance. Actual max magicule/aura are set by native attributes. */
    public static double baseEp(int tier){return switch(Math.max(1,tier)){case 1->500000;case 2->800000;case 3->1250000;case 4->2000000;case 5->3000000;case 6->4000000;case 7->4350000;case 8->4650000;default->5000000;};}
    public static double resistance(double attackerEp,double actorEp){
        if(!Double.isFinite(attackerEp)||!Double.isFinite(actorEp)||actorEp<=0)return 1;
        double ratio=Math.max(0,attackerEp)/actorEp;
        return Math.max(.025,Math.min(1,Math.pow(ratio,.72)));
    }
    private HerSummonContract(){}
}
