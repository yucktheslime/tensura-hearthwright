package dev.yucktheslime.tensurahearthwright.modules.roleplay.routing;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Predicate;

/**
 * Pure, read-only routing contract. Native event adapters supply verified facts and
 * the live entity registry; this class never creates entities, opens UI, awards,
 * scans chunks or modifies a native quest. Presence alone is never a quest trigger.
 */
public final class WorldEventRouting {
    public static final int MAX_WORLD_ACTIVE = 6, MAX_SETTLEMENT_ACTIVE = 2;
    public static final long TICKS_PER_DAY = 24000L;
    private static final String RESOURCE = "/data/tensura_hearthwright/hearthwright_routing/";
    public enum Scope { SETTLEMENT, LINEAGE, REGION, KINGDOM, ACTOR, FAMILY, WORLD, FACTION_PAIR, ELEMENT, STRUCTURE }
    public enum Parley { N, C, S }
    public enum Role { RUMOR_ONLY, TITLE_CANDIDATE }
    public enum Status { CANDIDATE, DORMANT_MOD_ABSENT, UNMAPPED, EXCLUDED }
    public record Family(int number, String key, int cooldownDays, Scope scope, String title) {
        public long cooldownTicks(){return cooldownDays*TICKS_PER_DAY;}
    }
    public record Route(String entityId, Parley tier, Role role, boolean requiresBond, Set<Integer> families) {
        public Route { families=Set.copyOf(families); }
    }
    public record Lookup(Status status, Optional<Route> route) {}
    // Facts must come from a server-side handler with an actual source event/identity.
    public record Evidence(Set<Integer> confirmedFamilies, Set<Integer> cooledFamilies,
                           int worldActive, int settlementActive, boolean activeCombat) {
        public Evidence {
            confirmedFamilies=Set.copyOf(confirmedFamilies);
            cooledFamilies=Set.copyOf(cooledFamilies);
            if(worldActive<0 || settlementActive<0) throw new IllegalArgumentException("negative event count");
        }
        private boolean capacity(){return !activeCombat&&worldActive<MAX_WORLD_ACTIVE&&settlementActive<MAX_SETTLEMENT_ACTIVE;}
    }
    public record ParleyFacts(boolean adult, boolean alive, boolean inCombat, boolean safeArea,
                              boolean withinRange, boolean nativeAdapterVerified, boolean bonded,
                              OptionalInt hostility, int threshold) {
        public ParleyFacts {Objects.requireNonNull(hostility);}
    }

    private final Map<Integer,Family> families;
    private final Map<String,Route> routes;
    private final Set<String> excluded;
    private WorldEventRouting(Map<Integer,Family> f,Map<String,Route> r,Set<String> e){
        families=Map.copyOf(f);routes=Map.copyOf(r);excluded=Set.copyOf(e);
    }
    public static WorldEventRouting bundled() throws IOException {
        try(var f=resource("families.tsv");var r=resource("entities.tsv");var e=resource("excluded.txt")){
            return read(f,r,e);
        }
    }
    private static Reader resource(String name)throws IOException {
        InputStream in=WorldEventRouting.class.getResourceAsStream(RESOURCE+name);
        if(in==null)throw new FileNotFoundException(name);
        return new InputStreamReader(in,StandardCharsets.UTF_8);
    }
    public static WorldEventRouting read(Reader familyReader,Reader routeReader,Reader exclusionReader)throws IOException {
        Map<Integer,Family> f=new HashMap<>();
        Map<String,Route> r=new HashMap<>();
        Set<String> e=new HashSet<>();
        for(String line:lines(exclusionReader,null,128)) {
            require(validId(line),"invalid excluded entity");
            require(e.add(line),"duplicate exclusion");
        }
        for(String line:lines(familyReader,"number\tkey\tcooldown_days\tscope\ttitle",36)){
            String[] p=line.split("\\t",-1);require(p.length==5,"invalid family row");
            try{
                int id=Integer.parseInt(p[0]),days=Integer.parseInt(p[2]);
                require(id>=1&&id<=36&&days>=1&&days<=30&&p[1].matches("[a-z0-9_]{1,64}")&&!p[4].isBlank()&&p[4].length()<=128,"invalid family");
                require(f.putIfAbsent(id,new Family(id,p[1],days,Scope.valueOf(p[3]),p[4]))==null,"duplicate family");
            }catch(IllegalArgumentException ex){throw new IOException("invalid family row",ex);}
        }
        require(f.size()==36&&f.values().stream().map(Family::key).distinct().count()==36,"missing or duplicate family");
        for(String line:lines(routeReader,"entity_id\tparley\trole\trequires_bond\tfamily_candidates",512)){
            String[] p=line.split("\\t",-1);require(p.length==5,"invalid entity row");
            try{
                require(validId(p[0])&&!technical(p[0])&&!e.contains(p[0]),"excluded or malformed entity");
                require(p[3].equals("true")||p[3].equals("false"),"invalid bond field");
                Set<Integer> ids=new LinkedHashSet<>();
                for(String id:p[4].split(",")){int n=Integer.parseInt(id);require(f.containsKey(n)&&ids.add(n),"bad or duplicate family ref");}
                require(!ids.isEmpty(),"empty family candidate set");
                require(r.putIfAbsent(p[0],new Route(p[0],Parley.valueOf(p[1]),Role.valueOf(p[2]),Boolean.parseBoolean(p[3]),ids))==null,"duplicate entity");
            }catch(IllegalArgumentException ex){throw new IOException("invalid entity row",ex);}
        }
        return new WorldEventRouting(f,r,e);
    }
    private static List<String> lines(Reader reader,String header,int max)throws IOException {
        BufferedReader b=new BufferedReader(reader);
        if(header!=null)require(header.equals(b.readLine()),"unexpected routing schema");
        List<String> result=new ArrayList<>();
        for(String line;(line=b.readLine())!=null;){
            if(line.isBlank())continue;
            require(line.length()<=512&&result.size()<max,"routing data limit exceeded");
            result.add(line);
        }
        return result;
    }
    private static boolean validId(String s){return s!=null&&s.length()<=128&&s.matches("[a-z0-9_.-]+:[a-z0-9_./-]+");}
    private static boolean technical(String id){return id.endsWith("_body")||id.endsWith("_clone")||id.endsWith("_spawn_egg")||id.endsWith("_not_despawn");}
    private static void require(boolean value,String message)throws IOException{if(!value)throw new IOException(message);}
    public Map<Integer,Family> families(){return families;}
    public int routeCount(){return routes.size();}
    public Lookup lookup(String id,Predicate<String> liveRegistry){
        Objects.requireNonNull(liveRegistry);
        if(!validId(id))return new Lookup(Status.UNMAPPED,Optional.empty());
        if(excluded.contains(id)||technical(id))return new Lookup(Status.EXCLUDED,Optional.empty());
        Route route=routes.get(id);
        if(route==null)return new Lookup(Status.UNMAPPED,Optional.empty());
        if(!liveRegistry.test(id))return new Lookup(Status.DORMANT_MOD_ABSENT,Optional.empty());
        return new Lookup(Status.CANDIDATE,Optional.of(route));
    }
    /** Candidate list is filtered by real event facts, cooldowns, world budget. */
    public List<Family> candidates(String entityId,Predicate<String> liveRegistry,Evidence facts){
        if(!facts.capacity())return List.of();
        return lookup(entityId,liveRegistry).route().stream().flatMap(r->r.families().stream())
            .filter(n->facts.confirmedFamilies().contains(n)&&facts.cooledFamilies().contains(n))
            .sorted().map(families::get).toList();
    }
    /** For social/non-mob arcs, the native-event director supplies confirmed evidence. */
    public Optional<Family> eligibleFamily(int family,Evidence facts){
        if(!facts.capacity()||!facts.confirmedFamilies().contains(family)||!facts.cooledFamilies().contains(family))return Optional.empty();
        return Optional.ofNullable(families.get(family));
    }
    /** No generic MCA UI for wild bosses. At most this authorizes an adapter's restricted parley. */
    public boolean permitsRestrictedParley(String id,Predicate<String> registry,ParleyFacts f){
        if(!f.adult()||!f.alive()||f.inCombat()||!f.safeArea()||!f.withinRange()||!f.nativeAdapterVerified()
            ||f.hostility().isEmpty()||f.hostility().getAsInt()>=f.threshold())return false;
        return lookup(id,registry).route().filter(r->r.tier()!=Parley.N&&(!r.requiresBond()||f.bonded())).isPresent();
    }
    /** Even a candidate title requires later UUID-based promotion evidence. */
    public boolean titleCandidate(String id,Predicate<String> registry){
        return lookup(id,registry).route().filter(r->r.role()==Role.TITLE_CANDIDATE).isPresent();
    }
}
