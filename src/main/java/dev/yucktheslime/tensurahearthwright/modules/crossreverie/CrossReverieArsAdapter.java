package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

public final class CrossReverieArsAdapter {
    private static boolean registered;
    private static Field casterField, eventHitField, resolverField, resolverHitField, worldField, resolverContextField, contextTag;
    private static Method resolverClone, resume, livingCasterFrom, withWrappedCaster;
    private static final Map<ServerPlayer,Long> CUES=new WeakHashMap<>();
    private static final ThreadLocal<LivingEntity> RETURN_TARGET=new ThreadLocal<>();
    private static final String RETURN_MARK="hearthwright_ars_return";
    private static boolean warned;
    private CrossReverieArsAdapter(){}
    static boolean returningTo(LivingEntity target){return RETURN_TARGET.get()==target;}

    public static void registerOptional(){
        if(registered)return;
        registered=true;
        if(!ModList.get().isLoaded("ars_nouveau"))return;
        try {
            ClassLoader loader=CrossReverieArsAdapter.class.getClassLoader();
            Class<?> raw=Class.forName("com.hollingsworth.arsnouveau.api.event.SpellResolveEvent$Pre",false,loader);
            Class<?> context=Class.forName("com.hollingsworth.arsnouveau.api.spell.SpellContext",false,loader);
            Class<?> wrapped=Class.forName("com.hollingsworth.arsnouveau.api.spell.wrapped_caster.IWrappedCaster",false,loader);
            Class<?> living=Class.forName("com.hollingsworth.arsnouveau.api.spell.wrapped_caster.LivingCaster",false,loader);
            if(!Event.class.isAssignableFrom(raw)||!ICancellableEvent.class.isAssignableFrom(raw))return;
            casterField=raw.getField("shooter");
            eventHitField=raw.getField("rayTraceResult");
            worldField=raw.getField("world");
            resolverField=raw.getField("resolver");
            Class<?> resolverType=resolverField.getType();
            resolverHitField=resolverType.getField("hitResult");
            resolverContextField=resolverType.getField("spellContext");
            contextTag=context.getField("tag");
            resolverClone=resolverType.getMethod("clone");
            resume=resolverType.getMethod("resume",Level.class);
            livingCasterFrom=living.getMethod("from",LivingEntity.class);
            withWrappedCaster=context.getMethod("withWrappedCaster",wrapped);
            @SuppressWarnings("unchecked") Class<Event> type=(Class<Event>)raw;
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,type,CrossReverieArsAdapter::onResolve);
            TensuraHearthwrightMod.LOGGER.info("[Cross Reverie] Ars spell resolver reflection adapter registered");
        }catch(ReflectiveOperationException|LinkageError ex){
            TensuraHearthwrightMod.LOGGER.warn("[Cross Reverie] Ars entity spell targeting adapter unavailable: {}",ex.toString());
        }
    }
    private static void onResolve(Event event){
        try {
            if(!(event instanceof ICancellableEvent cancellable)
                ||!(worldField.get(event) instanceof Level level)||level.isClientSide
                ||!(eventHitField.get(event) instanceof EntityHitResult hit)
                ||!(hit.getEntity() instanceof ServerPlayer holder)
                ||!CrossReverieReflection.equipped(holder))return;
            Object resolver=resolverField.get(event);
            if(resolver==null||!(resolverHitField.get(resolver) instanceof EntityHitResult actual)
                ||actual.getEntity()!=holder)return;
            Object originalContext=resolverContextField.get(resolver);
            if(contextTag.get(originalContext) instanceof CompoundTag tag&&tag.getBoolean(RETURN_MARK))return;
            if(RETURN_TARGET.get()!=null)return;

            // Own, intentional spells are not hostile incoming magic.
            Object source=casterField.get(event);
            if(source==holder)return;
            cancellable.setCanceled(true);
            if(!(source instanceof LivingEntity caster)||caster instanceof FakePlayer||holder.level()!=level
                ||caster.level()!=level||!caster.isAlive()||caster.isRemoved())return;

            // Native resume stores the shooter in a local before Pre is posted.
            // Retargeting the original resolver creates a self-hit that IDamageEffect can reject.
            Object reflected=resolverClone.invoke(resolver);
            Object reflectedContext=resolverContextField.get(reflected);
            withWrappedCaster.invoke(reflectedContext,livingCasterFrom.invoke(null,holder));
            if(contextTag.get(reflectedContext) instanceof CompoundTag reflectedTag)reflectedTag.putBoolean(RETURN_MARK,true);
            resolverHitField.set(reflected,new EntityHitResult(caster));

            // Resume the already-paid remaining glyphs exactly once; no onCast/expendMana.
            RETURN_TARGET.set(caster);
            try{resume.invoke(reflected,level);}
            finally{RETURN_TARGET.remove();}

            if(Boolean.getBoolean("hearthwright.diablo.attack.fixture"))
                System.out.println("DIABLO_REFLECTION Ars native resolver target="+caster.getUUID()+" holder="+holder.getUUID());
            long now=holder.level().getGameTime(),last=CUES.getOrDefault(holder,Long.MIN_VALUE/2);
            if(now-last>=4){CUES.put(holder,now);CrossReverieReflectionCue.send(holder,caster);}
        }catch(ReflectiveOperationException|IllegalArgumentException|LinkageError ex){
            if(!warned){warned=true;TensuraHearthwrightMod.LOGGER.warn("[Cross Reverie] Ars native reflection failed: {}",ex.toString());}
        }
    }
}
