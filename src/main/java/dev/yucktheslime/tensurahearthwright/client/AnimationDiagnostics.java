package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayDeque;

/** Opt-in, read-only render tracing. Never changes a pose or suppresses a render failure. */
public final class AnimationDiagnostics {
    private AnimationDiagnostics() {}
    public static final boolean ENABLED=Boolean.getBoolean("hearthwright.debug.animation");
    private static final int LIMIT=96;
    private static final long COOLDOWN_NANOS=5_000_000_000L;
    private static final ArrayDeque<String> RECENT=ENABLED?new ArrayDeque<>(LIMIT):null;
    private static long sequence, frameBoundary, lastWarning;
    private static boolean warned;
    private static final Scope NOOP=new Scope();

    /** AFTER_PARTICLES boundary, not a claim of exact display frame timing. */
    public static void frameBoundary() { if(ENABLED)frameBoundary++; }
    private static void record(String line) {
        if(RECENT.size()==LIMIT)RECENT.removeFirst();
        RECENT.addLast((++sequence)+" frameBoundary="+frameBoundary+" "+line);
    }
    private static String identify(LivingEntity e) {
        return e==null?"world":BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())+" uuid="+e.getUUID()+" tick="+e.tickCount;
    }
    private static void warn(String detail) {
        record("ANOMALY "+detail);
        long now=System.nanoTime();
        if(warned && now-lastWarning<COOLDOWN_NANOS)return;
        warned=true;
        lastWarning=now;
        TensuraHearthwrightMod.LOGGER.warn("[Hearthwright animation diagnostic] {}. Recent stages ({} entries): {}",detail,RECENT.size(),String.join(" | ",RECENT));
    }
    public static void visibilityMismatch() {
        if(ENABLED)warn("body visibility/scope restoration mismatch");
    }
    public static Scope begin(String stage, LivingEntity e, PoseStack stack, Object model) {
        if(!ENABLED)return NOOP;
        // A stack may have been emptied by another path. Report only the observable top;
        // never pop/clear a shared stack or infer its complete depth.
        PoseStack.Pose top=top(stack);
        return new Scope(stage+" "+identify(e)+" model="+(model==null?"none":model.getClass().getName()),stack,top);
    }
    private static PoseStack.Pose top(PoseStack stack) {
        if(stack==null)return null;
        try{return stack.last();}
        catch(java.util.NoSuchElementException invalid){return null;}
    }
    public static final class Scope implements AutoCloseable {
        private final String detail;
        private final PoseStack stack;
        private final PoseStack.Pose start;
        private final Matrix4f pose;
        private final Matrix3f normal;
        private String outcome;
        private Scope(){detail=null;stack=null;start=null;pose=null;normal=null;}
        private Scope(String detail,PoseStack stack,PoseStack.Pose start) {
            this.detail=detail;this.stack=stack;this.start=start;
            pose=start==null?null:new Matrix4f().set(start.pose());
            normal=start==null?null:new Matrix3f().set(start.normal());
            record("START "+detail+" top="+System.identityHashCode(start)+" matrixHash="+(pose==null?0:pose.hashCode())+"/"+(normal==null?0:normal.hashCode()));
        }
        public void complete(){ if(ENABLED)outcome="END"; }
        public void canceled(){ if(ENABLED)outcome="CANCEL"; }
        @Override public void close() {
            if(!ENABLED || detail==null)return;
            PoseStack.Pose after=top(stack);
            boolean topChanged=after!=start;
            boolean matrixChanged=start!=null&&after!=null&&(!pose.equals(after.pose())||!normal.equals(after.normal()));
            String end=outcome==null?"THROW/INCOMPLETE":outcome;
            String result=end+" "+detail+" top="+System.identityHashCode(after)+" topChanged="+topChanged+" matricesChanged="+matrixChanged+" matrixHash="+(after==null?0:after.pose().hashCode())+"/"+(after==null?0:after.normal().hashCode());
            if(outcome==null||topChanged||matrixChanged||stack!=null&&after==null)warn(result);
            else record(result);
        }
    }
}
