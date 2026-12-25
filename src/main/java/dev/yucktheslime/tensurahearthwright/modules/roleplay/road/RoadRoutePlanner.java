package dev.yucktheslime.tensurahearthwright.modules.roleplay.road;

import java.util.Optional;

/** Pure bounded waypoint decisions over the actual road API's ordered sample arrays. */
public final class RoadRoutePlanner {
    private RoadRoutePlanner() {}
    public static final int MAX_SAMPLES = 8192;
    public record End(int x, int z, boolean dungeon) {}
    public record Sample(int x, int y, int z) {}
    public record Route(int[] xs, int[] ys, int[] zs, End from, End to) {
        public Route {
            if (xs == null || ys == null || zs == null || xs.length < 2
                || xs.length > MAX_SAMPLES || ys.length != xs.length || zs.length != xs.length
                || from == null || to == null || from.equals(to)) throw new IllegalArgumentException("Invalid road profile");
            xs = xs.clone(); ys = ys.clone(); zs = zs.clone();
        }
        @Override public int[] xs(){ return xs.clone(); }
        @Override public int[] ys(){ return ys.clone(); }
        @Override public int[] zs(){ return zs.clone(); }
        public int size(){ return xs.length; }
        public Sample sample(int i){ return new Sample(xs[i], ys[i], zs[i]); }
        public int direction(End destination){
            return to.equals(destination) ? 1 : from.equals(destination) ? -1 : 0;
        }
        public Sample destination(End end) {
            int dir=direction(end); if(dir==0)throw new IllegalArgumentException("Unknown destination");
            return sample(dir==1? size()-1:0);
        }
    }
    public record Decision(boolean arrived, int index, Sample target) {}
    private static double distanceSquared(Sample a, double x, double z) {
        double dx=a.x()+0.5-x,dz=a.z()+0.5-z;
        return dx*dx+dz*dz;
    }
    /** A nearest sample must be physically near the NPC. Never infer a route jump or teleport. */
    public static Optional<Decision> next(Route route, int nearest, End destination, double x, double z) {
        int dir=route.direction(destination);
        if (dir==0 || nearest<0 || nearest>=route.size() || !Double.isFinite(x) || !Double.isFinite(z))
            return Optional.empty();
        Sample current=route.sample(nearest);
        double distance=distanceSquared(current,x,z);
        if(distance>144) return Optional.empty();
        // Approach the actual nearest road cell before following it.
        if(distance>6.25) return Optional.of(new Decision(false,nearest,current));
        int end=dir==1?route.size()-1:0;
        if(nearest==end) return Optional.of(new Decision(true,end,current));
        // A navigation target stays within eight horizontal blocks and four samples.
        int chosen=nearest;
        for(int step=1;step<=4;step++){
            int i=nearest+dir*step;
            if(i<0||i>=route.size())break;
            Sample previous=route.sample(i-dir), candidate=route.sample(i);
            long dx=(long)candidate.x()-previous.x(), dz=(long)candidate.z()-previous.z();
            if(Math.abs(dx)>8 || Math.abs(dz)>8 || dx*dx+dz*dz>64
                || Math.abs((long)candidate.y()-previous.y())>4
                || distanceSquared(candidate,x,z)>64) break;
            chosen=i;
        }
        return chosen==nearest?Optional.empty():Optional.of(new Decision(false,chosen,route.sample(chosen)));
    }
    /** A resident may only start near the end that IS their recorded native home. */
    public static boolean residentMayDepart(Route route, End destination, int nearest, int fromVillage, int toVillage, int homeId) {
        if(homeId<0||nearest<0||nearest>=route.size())return false;
        int dir=route.direction(destination),end=route.size()-1;
        return dir==1?fromVillage==homeId&&nearest<=end/4:
            dir==-1&&toVillage==homeId&&nearest>=end-end/4;
    }
    /** Ordinary journeys use both actual known towns; a dungeon route is deliberately rare. */
    public static Optional<End> choose(Route route, int fromVillage, int toVillage, int nearest,
                                       boolean rareDungeon, boolean forward) {
        if(nearest<0||nearest>=route.size())return Optional.empty();
        int end=route.size()-1;
        End from=route.from(),to=route.to();
        if(!from.dungeon()&&!to.dungeon()&&fromVillage>=0&&toVillage>=0&&fromVillage!=toVillage) {
            if(nearest<=end/4) return Optional.of(to);
            if(nearest>=end-end/4) return Optional.of(from);
            return Optional.of(forward?to:from);
        }
        if(from.dungeon()==to.dungeon()) return Optional.empty();
        // A recognized town on one end is essential, not just a road planner guess.
        End town=from.dungeon()?to:from, dungeon=from.dungeon()?from:to;
        int village=from.dungeon()?toVillage:fromVillage;
        if(village<0) return Optional.empty();
        boolean nearDungeon=from.dungeon()?nearest<=end/4:nearest>=end-end/4;
        if(nearDungeon) return Optional.of(town);
        return rareDungeon?Optional.of(dungeon):Optional.empty();
    }
}
