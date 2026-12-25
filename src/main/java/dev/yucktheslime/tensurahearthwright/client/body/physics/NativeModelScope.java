package dev.yucktheslime.tensurahearthwright.client.body.physics;

import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedPhysicsSolver.Output;
import static dev.yucktheslime.tensurahearthwright.client.body.physics.NativeSurfaceMotion.Region;

/**
 * Nest-safe, exception-safe render context. No ModelPart pose mutation.
 * Map only parts in the model that is currently drawing; armor/clothing reuse
 * the same sampled displacement instead of advancing a separate spring.
 */
public final class NativeModelScope {
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private record Frame(LivingEntity entity,float partial,Output motion,boolean og,String mode,float max,Map<ModelPart,Region> parts){}
    private static final Map<String,Region> OPTIONAL=Map.ofEntries(
        Map.entry("breasts",Region.CHEST_PART),Map.entry("breastsWear",Region.CHEST_PART),
        Map.entry("breastplate",Region.CHEST_PART),Map.entry("breast",Region.CHEST_PART),
        Map.entry("bodyWear",Region.TORSO),Map.entry("jacket",Region.TORSO),
        Map.entry("leftLegwear",Region.LOWER_LEG_TOP),Map.entry("rightLegwear",Region.LOWER_LEG_TOP),
        Map.entry("leftPants",Region.LOWER_LEG_TOP),Map.entry("rightPants",Region.LOWER_LEG_TOP));
    private static final ClassValue<List<Field>> FIELDS=new ClassValue<>(){
        protected List<Field> computeValue(Class<?> c){
            List<Field> fields=new ArrayList<>();
            for(Class<?> p=c;p!=null;p=p.getSuperclass()){
                for(Field f:p.getDeclaredFields()){
                    if(OPTIONAL.containsKey(f.getName())&&ModelPart.class.isAssignableFrom(f.getType())
                        &&!java.lang.reflect.Modifier.isStatic(f.getModifiers())){
                        try {if(f.trySetAccessible())fields.add(f);}catch(RuntimeException ignored){}
                    }
                }
            }
            return List.copyOf(fields);
        }
    };
    public interface Guard extends AutoCloseable { @Override void close(); }
    private NativeModelScope(){}
    private static Guard set(Frame f){
        Frame before=ACTIVE.get();ACTIVE.set(f);
        return ()->{if(before==null)ACTIVE.remove();else ACTIVE.set(before);};
    }
    public static Guard begin(LivingEntity e,float partial,Object model){
        String mode=model instanceof HumanoidModel<?>?UnifiedBodyPhysicsClient.modeOf(e):null;
        boolean og=mode!=null&&!UnifiedPhysicsRules.MODE_HEARTHWRIGHT.equals(mode);
        Output motion=og?UnifiedBodyPhysicsClient.sample(e,1f,partial):Output.ZERO;
        return set(new Frame(e,partial,motion,og,mode,UnifiedBodyPhysicsClient.settings().maxDisplacement(),og&&!motion.isZero()?bind(model):Map.of()));
    }
    public static Guard withModel(Object model){
        Frame f=ACTIVE.get();
        if(f==null)return ()->{};
        return set(new Frame(f.entity,f.partial,f.motion,f.og,f.mode,f.max,f.og&&!f.motion.isZero()?bind(model):Map.of()));
    }
    public static float partialFor(LivingEntity entity){
        Frame f=ACTIVE.get();return f!=null&&f.entity==entity?f.partial:0;
    }
    public static Region region(ModelPart part){
        Frame f=ACTIVE.get();return f==null||!f.og?Region.NONE:f.parts.getOrDefault(part,Region.NONE);
    }
    public static String mode(){Frame f=ACTIVE.get();return f==null?null:f.mode;}
    public static float maxDisplacement(){Frame f=ACTIVE.get();return f==null?0:f.max;}
    public static Output motion(){Frame f=ACTIVE.get();return f==null?Output.ZERO:f.motion;}
    private static Map<ModelPart,Region> bind(Object model){
        if(!(model instanceof HumanoidModel<?> h))return Map.of();
        Map<ModelPart,Region> parts=new IdentityHashMap<>();
        parts.put(h.body,Region.TORSO);
        parts.put(h.leftLeg,Region.LOWER_LEG_TOP);parts.put(h.rightLeg,Region.LOWER_LEG_TOP);
        for(Field fld:FIELDS.get(model.getClass())){
            try{if(fld.get(model) instanceof ModelPart p)parts.put(p,OPTIONAL.get(fld.getName()));}
            catch(IllegalAccessException|RuntimeException ignored){}
        }
        // Skip parts not present in legacy/vanilla rig. Do not construct substitutes.
        return parts;
    }
}
