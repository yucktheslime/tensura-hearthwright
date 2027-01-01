package dev.yucktheslime.tensurahearthwright.modules.dragon;

import java.lang.reflect.Method;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;

/** Exact 1.21.1 CE method names from IAFEnvoy source branch; null/mismatch fails closed. */
public final class IafSoftAccess {
    private IafSoftAccess(){}
    private static final String BASE="com.iafenvoy.iceandfire.entity.DragonBaseEntity";
    private record Api(Method stage, Method modelDead, Method size, Method parts, Method breathing){}
    private static final ClassValue<Api> API=new ClassValue<>(){
        @Override protected Api computeValue(Class<?> type){
            try{
                Class<?> c=type;
                while(c!=null && !BASE.equals(c.getName())) c=c.getSuperclass();
                if(c==null)return new Api(null,null,null,null,null);
                return new Api(c.getMethod("getDragonStage"),c.getMethod("isModelDead"),c.getMethod("getRenderSize"),
                    c.getMethod("updateScale",float.class),c.getMethod("isBreathingFire"));
            }catch(ReflectiveOperationException|LinkageError e){return new Api(null,null,null,null,null);}
        }
    };
    public static boolean installed(){return ModList.get().isLoaded("iceandfire");}
    private static Object invoke(LivingEntity e,Method m,Object...args){
        if(m==null)return null;
        try{return m.invoke(e,args);}catch(ReflectiveOperationException|RuntimeException|LinkageError ex){return null;}
    }
    public static int stage(LivingEntity e){Object v=invoke(e,API.get(e.getClass()).stage);return v instanceof Number n?n.intValue():-1;}
    public static boolean aliveDragon(LivingEntity e){Object v=invoke(e,API.get(e.getClass()).modelDead);return Boolean.FALSE.equals(v)&&e.isAlive();}
    public static float renderSize(LivingEntity e){Object v=invoke(e,API.get(e.getClass()).size);return v instanceof Number n?n.floatValue():Float.NaN;}
    public static boolean breathingOrUnknown(LivingEntity e){return !Boolean.FALSE.equals(invoke(e,API.get(e.getClass()).breathing));}
    private record Flight(Method flying, Method hovering, Method setFlying, Method setHovering, Method setPitch, java.lang.reflect.Field manager, Method aim){}
    private static final ClassValue<Flight> FLIGHT=new ClassValue<>(){
        @Override protected Flight computeValue(Class<?> type){
            try{
                Class<?> c=type;
                while(c!=null && !BASE.equals(c.getName())) c=c.getSuperclass();
                if(c==null)return new Flight(null,null,null,null,null,null,null);
                var manager=c.getField("flightManager");
                return new Flight(c.getMethod("isFlying"),c.getMethod("isHovering"),c.getMethod("setFlying",boolean.class),c.getMethod("setHovering",boolean.class),
                    c.getMethod("setDragonPitch",float.class),manager,manager.getType().getMethod("setFlightTarget",net.minecraft.world.phys.Vec3.class));
            }catch(ReflectiveOperationException|LinkageError e){return new Flight(null,null,null,null,null,null,null);}
        }
    };
    public static boolean flying(LivingEntity e){var f=FLIGHT.get(e.getClass());return Boolean.TRUE.equals(invoke(e,f.flying))||Boolean.TRUE.equals(invoke(e,f.hovering));}
    public static void takeOff(LivingEntity e){var f=FLIGHT.get(e.getClass());invoke(e,f.setHovering,false);invoke(e,f.setFlying,true);}
    /** Where its own flight control should look while somebody else moves it, and how far its nose points down. */
    public static void steer(LivingEntity e,net.minecraft.world.phys.Vec3 to,float pitch){
        var f=FLIGHT.get(e.getClass());
        if(f.manager==null)return;
        if(!Boolean.TRUE.equals(invoke(e,f.flying)))invoke(e,f.setFlying,true);
        if(Boolean.TRUE.equals(invoke(e,f.hovering)))invoke(e,f.setHovering,false);
        invoke(e,f.setPitch,pitch);
        try{f.aim.invoke(f.manager.get(e),to);}catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    public static void updateMultipart(LivingEntity e,float scale){invoke(e,API.get(e.getClass()).parts,scale);}
}
