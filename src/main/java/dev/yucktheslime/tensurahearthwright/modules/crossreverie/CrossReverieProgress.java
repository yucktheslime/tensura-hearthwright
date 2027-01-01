package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;

/** Immutable per-holder entitlement state. Never stores fake current magicules, items, or native skill instances. */
public record CrossReverieProgress(Origin origin, boolean facade, Route route,double peakBareEp,
    Set<UUID> earlyCasts, Set<UUID> survivedEncounters, Map<UUID,String> bosses,Set<String> visitedSites,int tier) {
    public CrossReverieProgress {
        Objects.requireNonNull(origin);Objects.requireNonNull(route);
        if(!finiteNonnegative(peakBareEp)||tier<0||tier>MAX_TIER)throw new IllegalArgumentException("invalid progression");
        earlyCasts=Set.copyOf(earlyCasts);survivedEncounters=Set.copyOf(survivedEncounters);
        bosses=Map.copyOf(bosses);visitedSites=Set.copyOf(visitedSites);
        if(earlyCasts.size()>MAX_PROOF_CASTS||survivedEncounters.size()>MAX_PROOF_RECORDS||bosses.size()>MAX_PROOF_RECORDS||visitedSites.size()>MAX_PROOF_RECORDS)
            throw new IllegalArgumentException("too many proofs");
        if(facade!=unlockFacade(peakBareEp,earlyCasts.size(),survivedEncounters.size()) || !facade && route!=Route.UNCHOSEN || route==Route.UNCHOSEN && tier!=0 || route==Route.INSTANT&&tier!=MAX_TIER
            ||route!=Route.EARNED&&(!bosses.isEmpty()||!visitedSites.isEmpty())
            ||route==Route.EARNED&&tier!=earnedTier(peakBareEp,bosses.size(),visitedSites.size())
            ||new HashSet<>(bosses.values()).size()!=bosses.size()
            ||bosses.values().stream().anyMatch(v->!validKey(v))||visitedSites.stream().anyMatch(v->!validKey(v)))
            throw new IllegalArgumentException("incoherent progression");
    }
    public static CrossReverieProgress first(Origin origin){
        return new CrossReverieProgress(origin,false,Route.UNCHOSEN,0,Set.of(),Set.of(),Map.of(),Set.of(),0);
    }
    /** The first kit never evolves into or disappears when second skill is awarded. */
    public boolean ownsFraud(){return true;}
    public boolean ownsFacade(){return facade;}
    public boolean hasEarly(EarlyMove move){return move!=null;}
    public boolean canChoose(){return facade&&route==Route.UNCHOSEN;}
    public boolean hasRelic(Relic relic){return relic!=null&&facade&&(relic==Relic.DEMON_LORD_RING||route!=Route.UNCHOSEN&&tier>=relic.tier);}
    public boolean hasPage(Page page){return page!=null&&facade&&routeAllows(route,page)&&tier>=page.tier;}
    public boolean mangaSlotReserved(MangaSlot slot){return slot!=null&&route==Route.EARNED&&tier==MAX_TIER;}
    public boolean mangaSlotCastable(MangaSlot slot){return false;} // exact verified technique needed
    public CrossReverieProgress measureBareEp(double ep){
        if(!finiteNonnegative(ep)||ep<=peakBareEp)return this;
        return advance(ep,earlyCasts,survivedEncounters,bosses,visitedSites);
    }
    /** Inputs originate only from settled native cast and high-threat encounter adapters, never packets. */
    public CrossReverieProgress creditCast(UUID id,boolean genuineSuccessfulCast,boolean creativeOrSpectator){
        if(facade||id==null||!genuineSuccessfulCast||creativeOrSpectator||earlyCasts.contains(id)||earlyCasts.size()>=FACADE_CASTS)return this;
        var next=new HashSet<>(earlyCasts);next.add(id);
        return advance(peakBareEp,next,survivedEncounters,bosses,visitedSites);
    }
    public CrossReverieProgress creditSurvival(UUID id,boolean authenticatedHighThreat,boolean survived,boolean creativeOrSpectator){
        if(facade||id==null||!authenticatedHighThreat||!survived||creativeOrSpectator||survivedEncounters.contains(id)||survivedEncounters.size()>=FACADE_SURVIVALS)return this;
        var next=new HashSet<>(survivedEncounters);next.add(id);
        return advance(peakBareEp,earlyCasts,next,bosses,visitedSites);
    }
    public CrossReverieProgress choose(Route selected){
        if(!canChoose()||selected==null||selected==Route.UNCHOSEN)return this;
        return new CrossReverieProgress(origin,true,selected,peakBareEp,earlyCasts,survivedEncounters,bosses,visitedSites,selected==Route.INSTANT?MAX_TIER:0);
    }
    /** Canonical content boss key and entity UUID both must be distinct. Existing legitimate boss
     * registry, hostile qualification and actual kill-credit are adapter responsibilities. */
    public CrossReverieProgress creditBoss(UUID entity,String key,boolean authenticHostile,boolean holderCredited,boolean summonedOrCreative){
        if(route!=Route.EARNED||entity==null||!validKey(key)||!authenticHostile||!holderCredited||summonedOrCreative
            ||bosses.containsKey(entity)||bosses.containsValue(key)||bosses.size()>=MAX_PROOF_RECORDS)return this;
        var next=new HashMap<>(bosses);next.put(entity,key);
        return advance(peakBareEp,earlyCasts,survivedEncounters,next,visitedSites);
    }
    /** Site key should be canonical dimension/structure/position from an existing loaded structure,
     * not client text, forced locate or mere chunk discovery. */
    public CrossReverieProgress creditSite(String canonicalSite,boolean meaningfulLoadedVisit,boolean creativeOrSpectator){
        if(route!=Route.EARNED||!validKey(canonicalSite)||!meaningfulLoadedVisit||creativeOrSpectator||visitedSites.contains(canonicalSite)||visitedSites.size()>=MAX_PROOF_RECORDS)return this;
        var next=new HashSet<>(visitedSites);next.add(canonicalSite);
        return advance(peakBareEp,earlyCasts,survivedEncounters,bosses,next);
    }
    private CrossReverieProgress advance(double ep,Set<UUID> cast,Set<UUID> survived,Map<UUID,String> defeated,Set<String> visited){
        boolean unlock=facade||unlockFacade(ep,cast.size(),survived.size());
        int next=route==Route.EARNED?Math.max(tier,earnedTier(ep,defeated.size(),visited.size())):tier;
        return new CrossReverieProgress(origin,unlock,route,ep,cast,survived,defeated,visited,next);
    }
    private static boolean validKey(String key){return key!=null&&!key.isBlank()&&key.length()<=256;}
}
