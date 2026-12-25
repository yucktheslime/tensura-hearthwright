package dev.yucktheslime.tensurahearthwright.modules.roleplay.road;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;

/**
 * Optional AtariKafa Roads 1.0.1 adapter, bound against CurseForge file 9712095.
 * RoadNetwork.ready()/nearestAround() can schedule missing region planning.
 * Read only the already-populated 128-block region cache before invoking the PUBLIC nearest API;
 * never call planning, warmups, map locate, structure generation or chunk tickets.
 * The checked internal cache guard is deliberately version-pinned and fail-closed.
 */
final class AtariRoads {
    private static boolean tried;
    private static Binding binding;
    record Spot(RoadRoutePlanner.Route route,int index) {}
    private record Binding(Method active, Method nearest, Field regions, Field running, Method pack,
                           Method route, Method index, Method xs, Method ys, Method zs,
                           Method from, Method to, Method endX, Method endZ, Method dungeon) {}
    private AtariRoads(){}
    private static Binding binding() {
        if(tried) return binding;
        tried=true;
        if(!ModList.get().isLoaded("atarikafa_roads")) return null;
        try {
            String version=ModList.get().getModContainerById("atarikafa_roads")
                    .orElseThrow().getModInfo().getVersion().toString();
            if(!version.equals("1.0.1")) return null;
            String prefix="com.sinanisler.atarikafaroads.";
            ClassLoader loader=AtariRoads.class.getClassLoader();
            Class<?> network=Class.forName(prefix+"api.RoadNetwork",false,loader);
            Class<?> roads=Class.forName(prefix+"world.Roads",false,loader);
            Method nearest=network.getMethod("nearest",ServerLevel.class,int.class,int.class,int.class);
            // Exact 1.21.1 bytecode: nearest -> Roads.near -> REGIONS.get(pack(chunkX>>3,chunkZ>>3)).
            // When REGIONS has a non-null list, Roads.near returns immediately, no planOnce().
            Field regions=roads.getDeclaredField("REGIONS"), running=roads.getDeclaredField("running");
            Method pack=roads.getDeclaredMethod("pack",int.class,int.class);
            if(!regions.trySetAccessible()||!running.trySetAccessible()||!pack.trySetAccessible())return null;
            Class<?> spot=nearest.getReturnType();
            Method route=spot.getMethod("route"), index=spot.getMethod("index");
            Class<?> profile=route.getReturnType();
            Method from=profile.getMethod("from"), to=profile.getMethod("to");
            Class<?> end=from.getReturnType();
            binding=new Binding(network.getMethod("active"),nearest,regions,running,pack,
                route,index,profile.getMethod("xs"),profile.getMethod("ys"),profile.getMethod("zs"),
                from,to,end.getMethod("x"),end.getMethod("z"),end.getMethod("dungeon"));
            TensuraHearthwrightMod.LOGGER.info("[Road adventurers] Bound AtariKafa Roads 1.0.1 existing-road API");
            return binding;
        } catch(ReflectiveOperationException|RuntimeException|LinkageError ex) {
            TensuraHearthwrightMod.LOGGER.warn("[Road adventurers] Disabled: no verified road API/cache guard ({})",ex.toString());
            return null;
        }
    }
    static boolean available(){ return binding()!=null; }
    static Optional<Spot> nearest(ServerLevel level,int x,int z) {
        Binding b=binding();
        if(b==null||level!=level.getServer().overworld()) return Optional.empty();
        try {
            if(!Boolean.TRUE.equals(b.active.invoke(null))||b.running.get(null)!=level.getServer())
                return Optional.empty();
            Object key=b.pack.invoke(null,Math.floorDiv(x,128),Math.floorDiv(z,128));
            // No call to nearest when the cache is absent/cold. Server-thread only.
            if(!(b.regions.get(null) instanceof Map<?,?> regions)||!(regions.get(key) instanceof java.util.List<?>))
                return Optional.empty();
            Object spot=b.nearest.invoke(null,level,x,z,12);
            if(spot==null)return Optional.empty();
            Object profile=b.route.invoke(spot);
            if(profile==null)return Optional.empty();
            RoadRoutePlanner.Route route=new RoadRoutePlanner.Route((int[])b.xs.invoke(profile),
                (int[])b.ys.invoke(profile),(int[])b.zs.invoke(profile),
                end(b,b.from.invoke(profile)),end(b,b.to.invoke(profile)));
            int i=(int)b.index.invoke(spot);
            return i<0||i>=route.size()?Optional.empty():Optional.of(new Spot(route,i));
        } catch(ReflectiveOperationException|RuntimeException|LinkageError ex) {
            return Optional.empty(); // no fallback guesses, no synchronous planning
        }
    }
    private static RoadRoutePlanner.End end(Binding b,Object o)throws ReflectiveOperationException {
        return new RoadRoutePlanner.End((int)b.endX.invoke(o),(int)b.endZ.invoke(o),(boolean)b.dungeon.invoke(o));
    }
}
