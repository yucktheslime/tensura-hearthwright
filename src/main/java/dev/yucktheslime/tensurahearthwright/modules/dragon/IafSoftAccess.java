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
    public static void updateMultipart(LivingEntity e,float scale){invoke(e,API.get(e.getClass()).parts,scale);}
}
