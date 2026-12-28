package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;

/** Optional Ars Nouveau 1.21.x target-resolution adapter.
 * Source verified against official 8f0faf35e95dcad4578f33181779e5387b29dd3d.
 * This is a source draft, not yet native-compiled or integration-tested with Ars installed.
 */
public final class CrossReverieArsAdapter {
    private static boolean registered;
    private static Field casterField, eventHitField, resolverField, resolverHitField, worldField;
    private static final Map<ServerPlayer,Long> CUES=new WeakHashMap<>();
    private CrossReverieArsAdapter(){}
    public static void registerOptional(){
        if(registered)return;
        registered=true;
        if(!ModList.get().isLoaded("ars_nouveau"))return;
        try {
            ClassLoader loader=CrossReverieArsAdapter.class.getClassLoader();
            Class<?> raw=Class.forName("com.hollingsworth.arsnouveau.api.event.SpellResolveEvent$Pre",false,loader);
            if(!Event.class.isAssignableFrom(raw))return;
            casterField=raw.getField("shooter");
            eventHitField=raw.getField("rayTraceResult");
            worldField=raw.getField("world");
            resolverField=raw.getField("resolver");
            resolverHitField=resolverField.getType().getField("hitResult");
            @SuppressWarnings("unchecked") Class<Event> type=(Class<Event>)raw;
            // Ignore canceled effects; keep native protection listeners ahead of us.
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,type,CrossReverieArsAdapter::onResolve);
        }catch(ReflectiveOperationException|LinkageError ex){
            TensuraHearthwrightMod.LOGGER.warn("[Cross Reverie] Ars entity spell targeting adapter unavailable: {}",ex.toString());
        }
    }
    private static void onResolve(Event event){
        try {
            // A spell's entity target is retargeted in its original resolver. Do not
            // call onCast, expendMana, restart the spell, or create another projectile.
            if(!(worldField.get(event) instanceof Level level)||level.isClientSide
                ||!(eventHitField.get(event) instanceof EntityHitResult hit)
                ||!(hit.getEntity() instanceof ServerPlayer holder)
                ||!(casterField.get(event) instanceof LivingEntity caster)
                ||holder==caster||holder.level()!=level||caster.level()!=level
                ||!caster.isAlive()||caster.isRemoved()||!CrossReverieReflection.equipped(holder))return;
            Object resolver=resolverField.get(event);
            if(resolver==null||!(resolverHitField.get(resolver) instanceof EntityHitResult actual)
                ||actual.getEntity()!=holder)return;
            var returned=new EntityHitResult(caster);
            // BOTH fields: the native resolver reads this.hitResult, not event.rayTraceResult.
            // Descendant glyph/AOE code stays in the same already-paid native context.
            resolverHitField.set(resolver,returned);
            eventHitField.set(event,returned);
            long now=holder.level().getGameTime(),last=CUES.getOrDefault(holder,Long.MIN_VALUE/2);
            if(now-last>=4){CUES.put(holder,now);CrossReverieReflectionCue.send(holder,caster);}
        }catch(ReflectiveOperationException|IllegalArgumentException|LinkageError ignored){}
    }
}
