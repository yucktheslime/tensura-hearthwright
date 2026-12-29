package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.shadow.ShadowStage;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import dev.yucktheslime.tensurahearthwright.client.story.TalkCamera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematicTimeline.*;

/** Actual client-side combat cinematics, driven exclusively by CrossReverieCue phases.
 * Grand-only, temporarily detached camera framing never swaps the camera entity, changes input, or renders a player recursively,
 * suppresses HUD layers, or alters player/world state. Safe eased grand-only camera motion and edge impact frames.
 * A STOP before DESCENT is the normal release handshake; a later STOP cancels the pending visual.
 * The player may still move/fly, and remote observers receive world-space effects but no camera/UI.
 */
public final class CrossReverieCinematics {
    private CrossReverieCinematics() {}
    private static final int MAX_ACTIVE=8, MAX_SEEN=192;
    private static final Vec3 X=new Vec3(1,0,0), Y=new Vec3(0,1,0), Z=new Vec3(0,0,1);
    private static final ResourceLocation GLOW=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/glow.png");
    private static final RenderType LIGHT=RenderType.entityTranslucentEmissive(GLOW);
    private static final ResourceLocation ABYSS_RUNE=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/cross_reverie/apocalypse_abyss.png");
    private static final RenderType ABYSS_MARKER=RenderType.entityTranslucentEmissive(ABYSS_RUNE);
    // Existing Hearthwright glow atlas: opaque white center of its first tile. Colors and alpha
    // below supply all glow gradients, without sampling opaque black edges of the atlas.
    private static final float WHITE_UV=64f/512f;
    private static final Vec3[] CARDINAL={X,Z,X.scale(-1),Z.scale(-1)};
    private record Token(int caster,int nonce,Page page) {}
    private record Visual(CrossReverieCue cue, long start) {
        Token token() { return new Token(cue.caster(),cue.nonce(),cue.page()); }
        double age(long now,float partial) { return now-start+partial; }
        Vec3 target() { return new Vec3(cue.x(),cue.y(),cue.z()); }
    }
    private record Seen(Token token,int phase) {}
    private static final Map<Integer,Visual> ACTIVE=new LinkedHashMap<>();
    private static final LinkedHashMap<Seen,Long> SEEN=new LinkedHashMap<>();
    private static final LinkedHashMap<Token,Long> SKIPPED=new LinkedHashMap<>();
    private static ClientLevel context;
    private static boolean enabled=true, registered=false, previousSneak=false, preferenceLoaded=false;
    private static Path preference;
    private static CameraType priorCamera;
    private static boolean forcedThird;
    private record AbyssShot(Token token,long start,ClientLevel level,Vec3 actor,Vec3 heading,Vec3 target,double eyeHeight,CameraType initialCamera) {
        double age(long time,float partial){return time-start+partial;}
    }
    private static AbyssShot abyssShot;
    private static GravityAbyssCameraTimeline.Stage abyssStage,abyssRenderedStage;
    private static final boolean ABYSS_DEBUG=Boolean.getBoolean("hearthwright.diablo.cinema.debug");

    /** Call once from HearthwrightClientInit.register after the existing VFX cue wiring. */
    public static void register() {
        if(registered)return;
        registered=true;
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::tick);
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::onFov);
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::onAngles);
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::onHud);
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::render);
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::commands);
    }
    private static void loadPreference(Minecraft mc) {
        // Mod listeners register during loading, before a usable Minecraft instance is guaranteed.
        if(preferenceLoaded||mc==null||mc.gameDirectory==null)return;
        preferenceLoaded=true;
        preference=mc.gameDirectory.toPath().resolve("config").resolve("hearthwright-diablo-cinema.txt");
        try { if(Files.isRegularFile(preference))enabled=!Files.readString(preference).strip().equalsIgnoreCase("off"); }
        catch(IOException ignored) { /* default on; never prevent client start */ }
    }
    private static void commands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("diablocinema")
            .executes(c->{feedback("Diablo cutscenes: "+(enabled?"on":"off")+". /diablocinema on, off, or skip");return 1;})
            .then(Commands.literal("on").executes(c->{setEnabled(true);return 1;}))
            .then(Commands.literal("off").executes(c->{setEnabled(false);return 1;}))
            .then(Commands.literal("skip").executes(c->{skipLocal();feedback("Diablo cinematic skipped; your spell continues.");return 1;})));
    }
    private static void feedback(String text) {
        var p=Minecraft.getInstance().player;
        if(p!=null)p.displayClientMessage(Component.literal(text),false);
    }
    private static void setEnabled(boolean value) {
        loadPreference(Minecraft.getInstance());
        if(!value)skipLocal();
        enabled=value;
        try {
            if(preference!=null){ Files.createDirectories(preference.getParent()); Files.writeString(preference,value?"on\n":"off\n"); }
            feedback("Diablo cutscenes "+(value?"enabled.":"disabled; world spell effects remain visible."));
        } catch(IOException failure) { feedback("Diablo cutscenes "+(value?"enabled":"disabled")+" for this session; setting could not be saved."); }
    }
    private static void clear(ClientLevel level) {
        if(abyssShot!=null&&ABYSS_DEBUG)com.mojang.logging.LogUtils.getLogger().info("diablo-abyss-camera RETURN reason=world_or_player_reset nonce={}",abyssShot.token().nonce());
        abyssShot=null;abyssStage=null;abyssRenderedStage=null;restoreCamera(Minecraft.getInstance()); ACTIVE.clear(); SEEN.clear(); SKIPPED.clear(); previousSneak=false; context=level;
    }
    private static void ensureContext(Minecraft mc) { if(context!=mc.level)clear(mc.level); }
    private static boolean nova(Visual v) { return v.cue().page()==Page.WHITE_NOVA; }
    private static boolean abyss(Visual v) { return v.cue().page()==Page.APOCALYPSE_ABYSS; }
    private static boolean ultimate(Page page) { return CrossReverieCinematicStyle.of(page)!=null; }
    private static boolean expired(Visual v, long time, float partial) {
        double age=v.age(time,partial); return age<0 || age>=v.cue().ticks();
    }
    private static void purge(long now) {
        ACTIVE.values().removeIf(v->expired(v,now,0));
        SEEN.entrySet().removeIf(e->e.getValue()<=now);
        SKIPPED.entrySet().removeIf(e->e.getValue()<=now);
    }
    private static <K> void remember(LinkedHashMap<K,Long> records,K key,long expiry,int bound) {
        records.put(key,expiry);
        while(records.size()>bound)records.remove(records.keySet().iterator().next());
    }
    /** Called on the client game thread through the existing payload's enqueueWork receiver. */
    public static void receive(CrossReverieCue cue) {
        Minecraft mc=Minecraft.getInstance(); loadPreference(mc);ensureContext(mc);
        if(mc.level==null || cue.page()==null)return;
        long time=mc.level.getGameTime(); purge(time);
        Visual current=ACTIVE.get(cue.caster());
        Token token=new Token(cue.caster(),cue.nonce(),cue.page());
        if(cue.phase()==CrossReverieCue.STOP) {
            if(current!=null && current.token().equals(token))ACTIVE.remove(cue.caster());
            if(abyssShot!=null&&abyssShot.token().equals(token))endAbyss(mc,"server_stop",true);
            return;
        }
        if(!ultimate(cue.page()) || cue.ticks()<=0 || cue.ticks()>200 || cue.phase()<CrossReverieCue.CHARGE || cue.phase()>CrossReverieCue.IMPACT
            || !Double.isFinite(cue.x()) || !Double.isFinite(cue.y()) || !Double.isFinite(cue.z()) || !Float.isFinite(cue.radius()))return;
        Seen key=new Seen(token,cue.phase());
        if(SEEN.containsKey(key))return;
        // All release cues use the same nonce. A repeated or delayed lower phase cannot reset a live phase.
        if(current!=null && current.token().equals(token) && cue.phase()<current.cue().phase())return;
        remember(SEEN,key,time+400,MAX_SEEN);
        int local=mc.player==null?-1:mc.player.getId();
        // A remote emitter cannot evict the local player's cinematic.
        if(current==null && ACTIVE.size()>=MAX_ACTIVE){
            Integer evict=null;
            for(Integer id:ACTIVE.keySet())if(id!=local){evict=id;break;}
            if(evict==null)return;
            ACTIVE.remove(evict);
        }
        ACTIVE.put(cue.caster(),new Visual(cue,time));
        if(cue.caster()==local){
            boolean sameCombo=abyssShot!=null&&abyssShot.token().equals(token)&&cue.page()==Page.MULTIPLEX_MAGIC
                &&(cue.phase()==CrossReverieCue.DESCENT||cue.phase()==CrossReverieCue.IMPACT);
            if(abyssShot!=null&&!sameCombo)endAbyss(mc,"new_phase",true);
            if(!SKIPPED.containsKey(token)&&GravityAbyssCameraTimeline.starts(true,cue.page()==Page.MULTIPLEX_MAGIC,cue.phase()==CrossReverieCue.DESCENT,abyssPermitted(mc)))startAbyss(mc,token,time,new Vec3(cue.x(),cue.y(),cue.z()));
        }
    }
    private static void skipLocal() {
        var mc=Minecraft.getInstance();ensureContext(mc);
        if(mc.player==null || mc.level==null)return;
        Visual v=ACTIVE.get(mc.player.getId());
        if(v!=null)remember(SKIPPED,v.token(),mc.level.getGameTime()+400,32);
        if(abyssShot!=null)endAbyss(mc,"skip",true);
    }
    private static Visual local(Minecraft mc, float partial) {
        if(!enabled||mc.level==null||mc.player==null||!mc.player.isAlive()||context!=mc.level
            ||mc.screen!=null||mc.isPaused()||mc.getCameraEntity()!=mc.player||ShadowStage.filming())return null;
        Visual v=ACTIVE.get(mc.player.getId());
        if(v==null||SKIPPED.containsKey(v.token())||expired(v,mc.level.getGameTime(),partial))return null;
        // Don't impose motion or framing for old server effects far from the actual caster.
        if(v.cue().phase()!=CrossReverieCue.CHARGE && v.target().distanceToSqr(mc.player.position())>112*112)return null;
        return v;
    }
    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc=Minecraft.getInstance(); loadPreference(mc);ensureContext(mc);
        if(mc.level==null||mc.player==null||!mc.player.isAlive()){ clear(mc.level);return; }
        purge(mc.level.getGameTime());
        if(abyssShot!=null){
            String reason=abyssExit(mc,0);
            if(reason!=null)endAbyss(mc,reason,true);
            else {
                var stage=GravityAbyssCameraTimeline.stage(abyssShot.age(mc.level.getGameTime(),0));
                if(stage!=abyssStage){abyssStage=stage;if(ABYSS_DEBUG)com.mojang.logging.LogUtils.getLogger().info("diablo-abyss-camera STAGE {} nonce={} age={}",stage,abyssShot.token().nonce(),abyssShot.age(mc.level.getGameTime(),0));}
            }
        }
        boolean held=mc.options.keyShift.isDown();
        if(held && !previousSneak) {
            Visual v=ACTIVE.get(mc.player.getId());
            // Sneaking remains gameplay. Only use the fresh edge as a UI skip after release.
            if(v!=null && v.cue().phase()!=CrossReverieCue.CHARGE)skipLocal();
        }
        previousSneak=held;
        Visual v=local(mc,0);
        if(forcedThird && mc.options.getCameraType()!=CameraType.THIRD_PERSON_BACK) {
            forcedThird=false;priorCamera=null;skipLocal();return; // user manually changed view
        }
        boolean combo=v!=null&&abyssShot!=null&&abyssShot.token().equals(v.token())&&(v.cue().phase()==CrossReverieCue.DESCENT||v.cue().phase()==CrossReverieCue.IMPACT);
        if(v==null||(!v.cue().page().grand&&!combo)||mc.options.hideLightningFlash().get()||mc.options.screenEffectScale().get()<.08)restoreCamera(mc);
        else if(!forcedThird&&mc.options.getCameraType()==CameraType.FIRST_PERSON) {
            priorCamera=mc.options.getCameraType();forcedThird=true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }
    private static void restoreCamera(Minecraft mc) {
        if(mc!=null&&mc.options!=null&&GravityAbyssCameraTimeline.restoreOriginal(forcedThird,mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK,priorCamera!=null))
            mc.options.setCameraType(priorCamera);
        forcedThird=false;priorCamera=null;
    }
    // Gravity Abyss uses the same established Camera.setup TAIL hook and persisted
    // /diablocinema preference as other cinematics, but never enters other spells'
    // charge/impact camera logic. Snapshot on the authoritative release packet only.
    private static boolean abyssPermitted(Minecraft mc){
        return enabled&&mc.level!=null&&mc.player!=null&&mc.player.isAlive()&&mc.getCameraEntity()==mc.player
            &&mc.screen==null&&!mc.isPaused()&&!ShadowStage.filming()&&!mc.options.hideLightningFlash().get()
            &&mc.options.screenEffectScale().get()>=.08&&!abyssMovement(mc);
    }
    private static boolean abyssMovement(Minecraft mc){
        return mc.options.keyUp.isDown()||mc.options.keyDown.isDown()||mc.options.keyLeft.isDown()||mc.options.keyRight.isDown()
            ||mc.options.keyJump.isDown()||mc.options.keyShift.isDown()||mc.options.keySprint.isDown();
    }
    private static void startAbyss(Minecraft mc,Token token,long time,Vec3 target){
        if(abyssShot!=null)endAbyss(mc,"replaced",true);
        restoreCamera(mc);
        Vec3 actor=mc.player.position(),heading=mc.player.getLookAngle().multiply(1,0,1);
        if(heading.lengthSqr()<1e-6)heading=Z;else heading=heading.normalize();
        abyssShot=new AbyssShot(token,time,mc.level,actor,heading,target,mc.player.getEyeHeight(),mc.options.getCameraType());
        abyssStage=null;abyssRenderedStage=null;
        if(ABYSS_DEBUG)com.mojang.logging.LogUtils.getLogger().info("diablo-abyss-camera START nonce={} original={}",token.nonce(),abyssShot.initialCamera());
    }
    private static void endAbyss(Minecraft mc,String reason,boolean rememberSkip){
        AbyssShot shot=abyssShot;if(shot==null)return;
        abyssShot=null;abyssStage=null;abyssRenderedStage=null;
        if(rememberSkip&&mc.level!=null)remember(SKIPPED,shot.token(),mc.level.getGameTime()+400,32);
        restoreCamera(mc); // preserves player's own new perspective if F5 changed it
        if(ABYSS_DEBUG)com.mojang.logging.LogUtils.getLogger().info("diablo-abyss-camera RETURN reason={} nonce={} restored={}",reason,shot.token().nonce(),mc.options.getCameraType());
    }
    private static String abyssExit(Minecraft mc,float partial){
        AbyssShot shot=abyssShot;if(shot==null)return "returned";
        boolean world=mc.level!=null&&mc.level==shot.level()&&context==mc.level;
        boolean alive=mc.player!=null&&mc.player.isAlive()&&mc.player.getId()==shot.token().caster();
        boolean owned=alive&&mc.getCameraEntity()==mc.player&&!ShadowStage.filming();
        boolean permitted=enabled&&!mc.options.hideLightningFlash().get()&&mc.options.screenEffectScale().get()>=.08;
        CameraType expected=forcedThird?CameraType.THIRD_PERSON_BACK:shot.initialCamera();
        boolean changed=mc.options.getCameraType()!=expected;
        boolean displaced=alive&&mc.player.position().distanceToSqr(shot.actor())>2.25*2.25;
        double age=world?shot.age(mc.level.getGameTime(),partial):GravityAbyssCameraTimeline.END;
        if(SKIPPED.containsKey(shot.token()))return "skip";
        Visual v=ACTIVE.get(shot.token().caster());
        if(v==null||!shot.token().equals(v.token())||(v.cue().phase()!=CrossReverieCue.DESCENT&&v.cue().phase()!=CrossReverieCue.IMPACT))return "cue_lost";
        return GravityAbyssCameraTimeline.exitReason(age,world,alive,owned,permitted,mc.screen!=null||mc.isPaused(),abyssMovement(mc),changed,displaced);
    }
    private static GravityAbyssCameraTimeline.Point point(Vec3 p){return new GravityAbyssCameraTimeline.Point(p.x,p.y,p.z);}
    private static Vec3 vec(GravityAbyssCameraTimeline.Point p){return new Vec3(p.x(),p.y(),p.z());}
    private static GravityAbyssCameraTimeline.Frame abyssFrame(AbyssShot shot,long now,float partial){
        return GravityAbyssCameraTimeline.frame(shot.age(now,partial),point(shot.actor()),shot.eyeHeight(),point(shot.heading()),point(shot.target()));
    }
    /** Clamp camera position to accessible, loaded, collision-free sightline
     * from the actual player eye. Padding rays stop near-plane wall clipping.
     * No spectator entity, teleport, block/world mutation or packet is involved. */
    private static Vec3 clipAbyssCamera(Minecraft mc,Vec3 origin,Vec3 proposed){
        Vec3 delta=proposed.subtract(origin);double distance=delta.length();
        if(distance<.025)return origin;
        Vec3 dir=delta.scale(1/distance);double fraction=1;
        int steps=Math.max(1,(int)Math.ceil(distance*2));
        for(int i=0;i<=steps;i++){
            Vec3 at=origin.add(delta.scale(i/(double)steps));
            if(!mc.level.hasChunkAt(net.minecraft.core.BlockPos.containing(at))){fraction=Math.max(0,(i-1)/(double)steps);break;}
        }
        Vec3[] pads={Vec3.ZERO,new Vec3(.22,0,0),new Vec3(-.22,0,0),new Vec3(0,.22,0),new Vec3(0,-.22,0),new Vec3(0,0,.22),new Vec3(0,0,-.22)};
        for(Vec3 pad:pads){
            Vec3 from=origin.add(pad),end=origin.add(delta.scale(fraction)).add(pad);
            HitResult hit=mc.level.clip(new ClipContext(from,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
            if(hit.getType()!=HitResult.Type.MISS){
                double along=hit.getLocation().subtract(from).dot(dir);
                fraction=Math.min(fraction,Math.max(0,(along-.30)/distance));
            }
        }
        return origin.add(delta.scale(fraction));
    }
    private static TalkCamera.View abyssView(Minecraft mc,Vec3 vanilla,float yaw,float pitch,float partial){
        if(abyssShot==null)return null;
        String exit=abyssExit(mc,partial);
        if(exit!=null){
            // A render frame may reach the end a fraction before the tick event.
            // Finish at the original first-person eye, not one frame behind the body.
            boolean eyeReturn="returned".equals(exit)&&forcedThird&&priorCamera==CameraType.FIRST_PERSON&&mc.player!=null;
            Vec3 original=eyeReturn?mc.player.getEyePosition(partial):null;
            endAbyss(mc,exit,true);return eyeReturn?new TalkCamera.View(original,yaw,pitch):null;
        }
        // A first-person original needs the normal third-person render path to show
        // the caster's body, never a second camera entity. Tick installs it first.
        if(abyssShot.initialCamera()==CameraType.FIRST_PERSON&&!forcedThird)return null;
        var frame=abyssFrame(abyssShot,mc.level.getGameTime(),partial);
        double e=frame.share()*clamp(mc.options.screenEffectScale().get());
        Vec3 eye=mc.player.getEyePosition(partial);
        Vec3 baseline=forcedThird&&priorCamera==CameraType.FIRST_PERSON?eye:vanilla;
        if(e<.001)return forcedThird&&priorCamera==CameraType.FIRST_PERSON?new TalkCamera.View(eye,yaw,pitch):null;
        Vec3 proposed=baseline.lerp(vec(frame.camera()),e),at=clipAbyssCamera(mc,eye,proposed);
        if(e>.3&&at.distanceToSqr(eye)<.30){endAbyss(mc,"obstructed",true);return null;}
        Vec3 look=vec(frame.focus()).subtract(at);if(look.lengthSqr()<1e-6)return null;
        if(ABYSS_DEBUG&&abyssRenderedStage!=frame.stage()){
            abyssRenderedStage=frame.stage();com.mojang.logging.LogUtils.getLogger().info("diablo-abyss-camera VIEW {} nonce={} age={} at={} share={}",frame.stage(),abyssShot.token().nonce(),abyssShot.age(mc.level.getGameTime(),partial),at,e);
        }
        double cy=Math.toDegrees(Math.atan2(look.z,look.x))-90,cp=-Math.toDegrees(Math.atan2(look.y,Math.hypot(look.x,look.z)));
        double delta=((cy-yaw+540)%360)-180;
        return new TalkCamera.View(at,(float)(yaw+delta*e),(float)(pitch+(cp-pitch)*e));
    }
    /** Shares the established camera mixin: Shadow Slime and dialogue retain priority.
     * Only a local grand cast can frame the actor, then travel around the true target.
     * Blend back to normal view at every cue boundary and clip against blocking walls. */
    public static TalkCamera.View view(Vec3 vanilla,float yaw,float pitch,float partial) {
        Minecraft mc=Minecraft.getInstance();
        if(abyssShot!=null)return abyssView(mc,vanilla,yaw,pitch,partial);
        Visual v=local(mc,partial);
        if(v==null||!v.cue().page().grand||mc.options.hideLightningFlash().get())return null;
        double allowed=clamp(mc.options.screenEffectScale().get());
        if(allowed<.08)return null;
        double age=v.age(mc.level.getGameTime(),partial),t=progress(age,v.cue().ticks());
        double e=envelope(age,v.cue().ticks(),7,9)*allowed;
        if(e<.01)return null;
        Vec3 actor=mc.player.getPosition(partial), eyes=actor.add(0,1.25,0);
        Vec3 aim=v.target();Vec3 facing=mc.player.getLookAngle().multiply(1,0,1);
        if(facing.lengthSqr()<1e-6)facing=Z;else facing=facing.normalize();
        Vec3 to=aim.subtract(actor).multiply(1,0,1);if(to.lengthSqr()>.5)facing=to.normalize();
        Vec3 side=new Vec3(-facing.z,0,facing.x);
        double sign=switch(v.cue().page()){case WHITE_NOVA,INFINITY_DETONATION->1;default->-1;};
        int phase=v.cue().phase();Vec3 target,desired;
        if(phase==CrossReverieCue.CHARGE){
            target=eyes.add(facing.scale(.6));
            desired=target.add(facing.scale(2.6-3.5*smooth(t))).add(side.scale(sign*(3.6+1.0*t))).add(0,1.1,0);
        }else{
            double focusHeight=phase==CrossReverieCue.IMPACT?1.5:2.2;
            boolean novaDrop=v.cue().page()==Page.WHITE_NOVA&&phase==CrossReverieCue.DESCENT;
            if(novaDrop)focusHeight=2;
            Vec3 focus=aim.add(0,focusHeight,0);
            double distance=Math.min(16,Math.max(7,actor.distanceTo(aim)*.7+4));
            if(v.cue().page()==Page.WHITE_NOVA){
                // Wide aerial view keeps the biome-sized blast readable; still collision-clipped.
                distance=phase==CrossReverieCue.IMPACT?Math.min(82,26+v.cue().radius()*.86*smooth(t)):Math.min(15,Math.max(5,actor.distanceTo(aim)*.5+4));
            }else if(phase==CrossReverieCue.IMPACT)distance=Math.max(distance,13);
            target=eyes.lerp(focus,phase==CrossReverieCue.IMPACT?.80:.65);
            if(novaDrop){
                double[] star=dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.whiteNovaPath(age,v.cue().ticks(),actor.x+facing.x*.82-facing.z*.40,actor.y+1.52,actor.z+facing.z*.82+facing.x*.40,aim.x,aim.y,aim.z);
                target=new Vec3(star[0],star[1],star[2]);
            }
            desired=target.subtract(facing.scale(distance*.55)).add(side.scale(sign*(distance*.70+2*e))).add(0,phase==CrossReverieCue.IMPACT?(v.cue().page()==Page.WHITE_NOVA?14+28*smooth(t):6.8):(novaDrop?2.2:4.6),0);
        }
        Vec3 at=vanilla.lerp(desired,e);
        HitResult hit=mc.level.clip(new ClipContext(target,at,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,mc.player));
        if(hit.getType()!=HitResult.Type.MISS){
            Vec3 away=target.subtract(at);if(away.lengthSqr()<.001)return null;
            at=hit.getLocation().add(away.normalize().scale(.25));
        }
        if(at.distanceToSqr(target)<.36)return null;
        Vec3 d=target.subtract(at);
        float cy=(float)(Math.toDegrees(Math.atan2(d.z,d.x))-90), cp=(float)(-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
        // Use shortest-path yaw interpolation to avoid a full turn at the 180-degree seam.
        double offset=((cy-yaw+540)%360)-180;
        return new TalkCamera.View(at,(float)(yaw+offset*e),(float)(pitch+(cp-pitch)*e));
    }
    private static void onFov(ViewportEvent.ComputeFov event) {
        Minecraft mc=Minecraft.getInstance();
        float partial=(float)event.getPartialTick();
        if(abyssShot!=null&&event.usedConfiguredFov()&&abyssExit(mc,partial)==null){
            var f=abyssFrame(abyssShot,mc.level.getGameTime(),partial);
            double current=event.getFOV();if(Double.isFinite(current)&&current>=20&&current<=160)event.setFOV(Math.max(20,Math.min(160,current+f.fovDelta()*f.share()*clamp(mc.options.screenEffectScale().get()))));return;
        }
        Visual v=local(mc,partial);
        if(v==null || !v.cue().page().grand || !event.usedConfiguredFov() || mc.options.hideLightningFlash().get())return;
        double fov=event.getFOV();
        if(!Double.isFinite(fov)||fov<20||fov>160)return;
        double allowed=mc.options.screenEffectScale().get();
        boolean impact=v.cue().phase()==CrossReverieCue.IMPACT;
        double age=v.age(mc.level.getGameTime(),partial);
        double delta=CrossReverieCinematicStyle.of(v.cue().page()).fov(v.cue().page(),v.cue().phase()==CrossReverieCue.CHARGE,impact,age,v.cue().ticks(),allowed);
        double t=progress(age,v.cue().ticks()), amount=clamp(allowed);
        double ease=smooth(Math.min(age/4.0,(v.cue().ticks()-age)/9.0));
        double extra=v.cue().phase()==CrossReverieCue.CHARGE?-8*ease:
            impact?16*smooth(age/2.0)*smooth((11-age)/8.0):5*ease*Math.sin(Math.PI*t);
        event.setFOV(Math.max(20,Math.min(160,fov+delta+extra*amount)));
    }
    /** Camera-only choreography: no teleport, no view-entity swap, no input changes.
     * Local grand casts get an eased roll/pitch and recoil, while ordinary attacks and
     * observers keep normal cameras. Respect configured screen-effect scale and skip. */
    private static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc=Minecraft.getInstance();
        float partial=(float)event.getPartialTick();Visual v=local(mc,partial);
        if(v==null||!v.cue().page().grand||mc.options.hideLightningFlash().get())return;
        double a=clamp(mc.options.screenEffectScale().get());
        if(a<.02)return;
        double age=v.age(mc.level.getGameTime(),partial),t=progress(age,v.cue().ticks());
        double e=envelope(age,v.cue().ticks(),4,9);
        int phase=v.cue().phase();
        double direction=switch(v.cue().page()) {
            case WHITE_NOVA,INFINITY_DETONATION -> 1;
            default -> -1;
        };
        double recoil=phase==CrossReverieCue.IMPACT?smooth(age/1.5)*smooth((9-age)/6):0;
        double lean=phase==CrossReverieCue.CHARGE?2.7*e:phase==CrossReverieCue.DESCENT?4.2*e:0;
        event.setRoll((float)(event.getRoll()+a*direction*(lean+recoil*4)));
        event.setPitch((float)(event.getPitch()+a*(-lean*.65+recoil*4.5)));
        event.setYaw((float)(event.getYaw()+a*direction*(lean*Math.sin(t*Math.PI)+recoil*2.8)));
    }
    /** Add subtle top framing and titles; deliberately do not cancel the HUD or hide the hotbar. */
    private static void onHud(RenderGuiEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if(abyssShot!=null&&abyssExit(mc,partial)==null&&!mc.options.hideGui){
            drawAbyssHud(event,mc,partial);return;
        }
        Visual v=local(mc,partial); if(v==null||!v.cue().page().grand||mc.options.hideGui)return;
        int phase=v.cue().phase();double age=v.age(mc.level.getGameTime(),partial);
        double e=envelope(age,v.cue().ticks(),5,8);if(e<.02)return;
        var g=event.getGuiGraphics();int w=g.guiWidth(),h=g.guiHeight();
        if(w<220||h<120)return;
        var style=CrossReverieCinematicStyle.of(v.cue().page());
        boolean grand=v.cue().page().grand;
        int height=grand?Math.max(18,Math.min(37,(int)(h*.11))):17;
        int alpha=(int)((grand?205:120)*e);int white=((int)(235*e)<<24)|0xF6EFF8;
        int tint=((int)(225*e)<<24)|style.color();
        int edge=((int)(115*e)<<24)|style.core();
        // Local cinematic matte stays above the gameplay HUD. No flashing, input lock or huge white quad.
        int left=grand?w/8:w/4,right=w-left;
        g.fill(left,0,right,height+11,(alpha<<24)|0x100D1B);
        g.fill(left,height+10,right,height+11,edge);
        int accent=(int)((right-left)*.5*progress(age,v.cue().ticks()));
        g.fill(w/2-accent,height+9,w/2+accent,height+10,tint);
        g.drawCenteredString(mc.font,Component.literal(style.title()),w/2,grand?5:2,white);
        String subtitle=switch(phase){
            case CrossReverieCue.CHARGE->style.charge();
            case CrossReverieCue.DESCENT->style.release();
            case CrossReverieCue.IMPACT->style.aftermath();
            default->"";
        };
        g.drawCenteredString(mc.font,Component.literal(subtitle),w/2,grand?18:13,tint);
        if(grand&&phase!=CrossReverieCue.CHARGE)g.drawCenteredString(mc.font,Component.literal("Sneak to skip"),w/2,height,white);
        // Single high-resolution ink overlay unique to each grand cast. Its
        // transparent center preserves the real attack and a substantial clear field;
        // envelope is a single eased burst, never alternating black/white strobing.
        double safety=mc.options.hideLightningFlash().get()?0:clamp(mc.options.screenEffectScale().get());
        if(phase==CrossReverieCue.IMPACT&&safety>.02){
            double punch=smooth(age/1.8)*smooth((14-age)/9.0)*safety;
            if(punch>.025){
                ResourceLocation frame=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,
                    "textures/vfx/cross_reverie/hd_impact_"+v.cue().page().id()+".png");
                com.mojang.blaze3d.systems.RenderSystem.enableBlend();
                try{
                    g.setColor(1,1,1,(float)(punch*.9));
                    g.blit(frame,0,0,w,h,0,0,1280,720,1280,720);
                }finally{
                    g.setColor(1,1,1,1);
                    com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
                    com.mojang.blaze3d.systems.RenderSystem.disableBlend();
                }
            }
        }
    }
    /** Local Gravity Abyss letterbox and beat titles. Does not hide the hotbar or lock input. */
    private static void drawAbyssHud(RenderGuiEvent.Post event,Minecraft mc,float partial){
        var g=event.getGuiGraphics();int w=g.guiWidth(),h=g.guiHeight();
        if(w<220||h<120)return;
        double age=abyssShot.age(mc.level.getGameTime(),partial);
        double e=GravityAbyssCameraTimeline.share(age);if(e<.02)return;
        var stage=GravityAbyssCameraTimeline.stage(age);
        int bar=Math.max(22,Math.min(46,(int)(h*.12)));
        int alpha=(int)(220*e);
        g.fill(0,0,w,bar,(alpha<<24)|0x07060C);
        g.fill(0,h-bar,w,h,(alpha<<24)|0x07060C);
        g.fill(0,bar,w,bar+1,((int)(160*e)<<24)|0xC9A0FF);
        g.fill(0,h-bar-1,w,h-bar,((int)(160*e)<<24)|0xC9A0FF);
        int white=((int)(235*e)<<24)|0xF6EFF8;
        int tint=((int)(225*e)<<24)|0xA62B75;
        g.drawCenteredString(mc.font,Component.literal("GRAVITY ABYSS  /  BOSS-BUSTER"),w/2,6,white);
        String subtitle=switch(stage){
            case MIRROR->"Open the seeker mirror";
            case ARROW_SEAL->"Load the black arrow";
            case GRAVITY_WELL->"Tear the well in front of the target";
            case ARROW_FLIGHT->"Arrow enters the well";
            case PAUSE->"Hold";
            case BEAM->"Abyssal beam";
            case SILENCE->"...";
            case WOUND->"Delayed abyssal wound";
            case RETURN->"Return";
        };
        g.drawCenteredString(mc.font,Component.literal(subtitle),w/2,18,tint);
        g.drawCenteredString(mc.font,Component.literal("Sneak to skip"),w/2,h-bar+8,white);
    }
    /** Shared actual 3-D spell staging, visible to other players independently of local cutscene settings. */
    private static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||ACTIVE.isEmpty())return;
        Minecraft mc=Minecraft.getInstance(); if(mc.level==null||mc.player==null||!mc.player.isAlive()||context!=mc.level)return;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);long time=mc.level.getGameTime();
        Vec3 cam=event.getCamera().getPosition();
        var left=event.getCamera().getLeftVector();var up=event.getCamera().getUpVector();
        Vec3 right=new Vec3(-left.x(),-left.y(),-left.z()),vertical=new Vec3(up.x(),up.y(),up.z());
        double strength=mc.options.hideLightningFlash().get()?.55:1;
        int segments=mc.options.particles().get().getId()==2?12:24;
        var buffers=mc.renderBuffers().bufferSource();VertexConsumer out=null;
        Matrix4f matrix=event.getPoseStack().last().pose();
        try {
            for(Visual v:ACTIVE.values()) {
                if(expired(v,time,partial))continue;
                double age=v.age(time,partial),p=progress(age,v.cue().ticks()),e=envelope(age,v.cue().ticks(),4,6)*strength;
                if(e<.01)continue;
                int phase=v.cue().phase(); Page page=v.cue().page(); var style=CrossReverieCinematicStyle.of(page); boolean white=nova(v),apocalypse=abyss(v);int color=style.color(),core=style.core();
                Vec3 target=v.target();
                if(phase==CrossReverieCue.CHARGE) {
                    var caster=mc.level.getEntity(v.cue().caster());if(caster==null||!caster.isAlive())continue;
                    Vec3 ahead=caster.getLookAngle().multiply(1,0,1).normalize();
                    // Keep the caster silhouette and casting pose readable: stage geometry in a floating crown ahead/above the body.
                    target=caster.getPosition(partial).add(ahead.scale(1.85)).add(0,Math.max(2.0,caster.getBbHeight()+1.2),0);
                }
                // Grand spell energy is now drawn by DiabloFluidRenderer; this pass preserves
                // ordinary geometry and the separately drawn approved Apocalypse marker runes.
                if(page!=Page.FLIGHT)continue;
                double far=cam.distanceTo(target);
                if(far>112+(white?Math.min(64,Math.max(0,v.cue().radius())):0))continue;
                if(out==null)out=buffers.getBuffer(LIGHT);
                if(phase==CrossReverieCue.CHARGE) {
                    // Local first-person near clipping is never allowed to fill the screen.
                    if(far<.9)continue;
                    double charged=smooth(Math.min(1,age/Math.max(1,v.cue().page().chargeTicks)));
                    chargeSpectacle(out,matrix,cam,target,right,vertical,style,page,age,charged,e,segments);
                    if(apocalypse){
                        // Four small geometrical inscriptions gather around the already-approved charge seal.
                        // Keep this away from the local camera, without a large central orb or screen flash.
                        double r=.42+.47*charged;
                        for(int i=0;i<4;i++){
                            double a=i*Math.PI*.5;
                            Vec3 point=target.add(right.scale(r*Math.cos(a))).add(vertical.scale(r*Math.sin(a)));
                            ring(out,matrix,cam,point,right,vertical,.10+.06*charged,.025,color,e*.7,a,4);
                        }
                    }else if(white||page==Page.ANNIHILATION_SPHERE){
                        double r=(white?.22:.34)+(white?.16:.48)*charged;
                        orb(out,matrix,cam,target,right,vertical,r,color,core,e,segments);
                        cage(out,matrix,cam,target,r*1.65,color,.65*e,age,segments);
                    }
                } else if(phase==CrossReverieCue.DESCENT && white) {
                    Vec3 star=target.add(0,novaAltitude(age,v.cue().ticks()),0);
                    if(cam.distanceToSqr(star)>1){
                        orb(out,matrix,cam,star,right,vertical,.34,color,core,e,segments);
                        // A sparse fading comet trail follows actual server descent timing.
                        for(int i=1;i<=5;i++){
                            Vec3 point=star.add(0,i*.52,0);double a=e*(1-i/6.0)*.62;
                            disk(out,matrix,cam,point,right,vertical,.22*(1-i/8.0),color,a,segments);
                        }
                    }
                    ring(out,matrix,cam,target.add(0,.14,0),X,Z,1.8+5*smooth(p),.07,color,.35*e,age*.016,segments);
                } else if(phase==CrossReverieCue.DESCENT && apocalypse) {
                    // Actual server cue: four cardinal markers appear every eight ticks at radius 7,
                    // then contract toward the locked target over the final twelve ticks. Geometry is
                    // purely cosmetic; no new target, AoE, chunk access, or damage is inferred here.
                    Vec3 center=target.add(0,.38,0);
                    double r=abyssMarkerRadius(age,v.cue().ticks());
                    for(int i=0;i<4;i++){
                        double active=abyssMarkerVisibility(age,v.cue().ticks(),i);if(active<=0)continue;
                        Vec3 point=center.add(CARDINAL[i].scale(r));
                        // Smooth, low-amplitude energizing pulse. Never a strobe.
                        double pulse=.82+.18*Math.sin(age*.13-i*.6);
                        ring(out,matrix,cam,point,X,Z,.96,.045,core,e*active*pulse,0,segments);
                        link(out,matrix,cam,center,point,.035,color,e*active*.68);
                        int next=(i+1)%4;
                        double linked=Math.min(active,abyssMarkerVisibility(age,v.cue().ticks(),next));
                        if(linked>0)link(out,matrix,cam,point,center.add(CARDINAL[next].scale(r)),.032,color,e*linked*.46);
                    }
                } else if(phase==CrossReverieCue.DESCENT && page==Page.ANNIHILATION_SPHERE) {
                    Vec3 center=target.add(0,.65+12*(1-p),0);double r=sphereRadius(age,v.cue().ticks());
                    if(cam.distanceToSqr(center)>1){
                        orb(out,matrix,cam,center,right,vertical,r*.43,color,core,e*.8,segments);
                        cage(out,matrix,cam,center,r,color,e,age,segments);
                    }
                    ring(out,matrix,cam,target.add(0,.15,0),X,Z,r*1.22,.08,color,e*.72,-age*.035,segments);
                } else if(phase==CrossReverieCue.IMPACT && white) {
                    // No full-field whiteout: widening rings and a small fading central core convey scale.
                    double r=.6+(Math.min(64,Math.max(.6,v.cue().radius()))-.6)*progress(age,24);
                    Vec3 center=target.add(0,.24,0);
                    ring(out,matrix,cam,center,X,Z,r,.12+Math.min(.28,r*.008),color,e*.85,0,segments*2);
                    ring(out,matrix,cam,center.add(0,.22,0),X,Z,Math.max(.5,r*.82),.1,core,e*.56,0,segments*2);
                    ring(out,matrix,cam,center.add(0,.42,0),X,Z,Math.max(.5,r*.61),.1,color,e*.40,0,segments*2);
                    if(cam.distanceToSqr(center)>4)orb(out,matrix,cam,center.add(0,.7,0),right,vertical,.38+1.25*(1-p),color,core,e*.52,segments);
                } else if(phase==CrossReverieCue.IMPACT && apocalypse) {
                    // Final collapse is visibly directional and compact, not a White Nova wave.
                    Vec3 center=target.add(0,.42,0);
                    double r=abyssImpactRadius(age,v.cue().ticks());
                    for(Vec3 direction:CARDINAL){
                        Vec3 end=center.add(direction.scale(r));
                        link(out,matrix,cam,center,end,.07,color,e*.8);
                        ring(out,matrix,cam,end,X,Z,.48*(1-p)+.16,.035,core,e*.84,Math.PI*.25,4);
                    }
                    ring(out,matrix,cam,center,X,Z,r*.72,.055,color,e*.55,Math.PI*.25,4);
                    if(cam.distanceToSqr(center)>1)disk(out,matrix,cam,center.add(0,.38,0),right,vertical,.38+.34*(1-p),core,e*.45,segments);
                } else if(phase==CrossReverieCue.IMPACT && page==Page.ANNIHILATION_SPHERE) {
                    // Focused collapse: limited to a few blocks even when the cue radius is zero.
                    Vec3 center=target.add(0,1.1,0);double r=.95+3.15*smooth(p);
                    cage(out,matrix,cam,center,Math.max(.45,r*(1-.68*p)),color,e,age*1.6,segments);
                    ring(out,matrix,cam,target.add(0,.18,0),X,Z,r,.10,color,.83*e,age*.08,segments);
                    ring(out,matrix,cam,target.add(0,.34,0),X,Z,r*.7,.08,core,.52*e,-age*.08,segments);
                    if(cam.distanceToSqr(center)>1)orb(out,matrix,cam,center,right,vertical,.22+.8*(1-p),color,core,e*.72,segments);
                } else if(phase!=CrossReverieCue.CHARGE){
                    otherSpell(out,matrix,cam,target,right,vertical,style,page,phase,age,p,v.cue().radius(),e,segments);
                }
                if(phase==CrossReverieCue.IMPACT && (white||apocalypse||page==Page.ANNIHILATION_SPHERE)){
                    grandAftermath(out,matrix,cam,target,style,page,age,p,v.cue().radius(),e,segments);
                }
            }
        } finally { if(out!=null)buffers.endBatch(LIGHT); }
        // Separate draw pass so switching to the approved rune texture never invalidates a live
        // glow VertexConsumer. The existing central seal stays under CrossReverieCombatVfx.
        VertexConsumer markers=null;
        try {
            for(Visual v:ACTIVE.values()) {
                if(!abyss(v)||v.cue().phase()!=CrossReverieCue.DESCENT||expired(v,time,partial))continue;
                double age=v.age(time,partial),e=envelope(age,v.cue().ticks(),4,6)*strength;
                if(e<=.01||cam.distanceToSqr(v.target())>112*112)continue;
                double r=abyssMarkerRadius(age,v.cue().ticks());Vec3 center=v.target().add(0,.35,0);
                for(int i=0;i<4;i++){
                    double a=abyssMarkerVisibility(age,v.cue().ticks(),i)*e;if(a<=.01)continue;
                    if(markers==null)markers=buffers.getBuffer(ABYSS_MARKER);
                    rune(markers,matrix,cam,center.add(CARDINAL[i].scale(r)),Math.min(.92,Math.max(.20,r*.6)),a*.78);
                }
            }
        } finally { if(markers!=null)buffers.endBatch(ABYSS_MARKER); }
    }
    /** Orbital shards and nested geometric halos communicate charge without replacing approved flat sigils. */
    private static void chargeSpectacle(VertexConsumer out,Matrix4f m,Vec3 cam,Vec3 c,Vec3 right,Vec3 up,CrossReverieCinematicStyle style,Page page,double age,double charged,double e,int n){
        double r=style.size()*(.30+.42*charged), spin=age*.045;
        int col=style.color(),core=style.core(), count=style.glyphPoints();
        ring(out,m,cam,c,right,up,r,.035,col,e*.56,spin,count);
        for(int i=0;i<count;i++){
            double a=spin+i*Math.PI*2/count;
            Vec3 outer=point(c,right,up,r*1.23,a),inner=point(c,right,up,r*.65,a+.14);
            link(out,m,cam,outer,inner,.04,core,e*.68);
            disk(out,m,cam,outer,right,up,.105+.06*charged,col,e*.7,6);
        }
        if(page.grand){
            ring(out,m,cam,c,right,up,r*1.45,.06,col,e*.65,-spin,Math.max(16,n));
            cage(out,m,cam,c,r*.82,col,e*.52,age,n);
            // Three soft trailing layers float upward, never projecting the full-screen matte.
            for(int i=1;i<=3;i++)ring(out,m,cam,c.add(0,i*.37,0),X,Z,r*(1-i*.13),.027,core,e*(.42-i*.08),spin,n);
        }
    }
    /** Shape families are intentionally different, never a new projectile trajectory or hit. */
    private static void otherSpell(VertexConsumer out,Matrix4f m,Vec3 cam,Vec3 target,Vec3 right,Vec3 up,CrossReverieCinematicStyle style,Page page,int phase,double age,double p,double cueRadius,double e,int n){
        Vec3 c=target.add(0,.25,0);double r=Math.max(1,Math.min(16,cueRadius));int col=style.color(),core=style.core();
        boolean impact=phase==CrossReverieCue.IMPACT;
        if(cam.distanceToSqr(c)<1)return;
        switch(page){
            case ABSOLUTE_ZERO -> {
                double radius=.5+r*smooth(p);
                ring(out,m,cam,c,X,Z,radius,.06,core,e*.74,0,n);
                for(int i=0;i<12;i++){
                    double a=i*Math.PI/6;Vec3 tip=point(c,X,Z,radius,a);
                    link(out,m,cam,tip,tip.add(0,.2+.85*(1-p),0),.04,col,e*.67);
                    link(out,m,cam,tip,point(c,X,Z,radius*.7,a+.16),.03,core,e*.45);
                }
            }
            case FLARE_BURST -> {
                double radius=.7+r*smooth(Math.min(1,p*1.8));
                for(int i=0;i<3;i++)ring(out,m,cam,c.add(0,i*.5*(1-p),0),X,Z,radius*(1-i*.18),.11,col,e*(.8-i*.18),age*.09,n);
                for(int i=0;i<10;i++){Vec3 foot=point(c,X,Z,radius*.78,i*Math.PI*.2+age*.05);
                    link(out,m,cam,foot,foot.add(0,1.3*(1-p),0),.06,core,e*.65);}
            }
            case GRAVITY_ABYSS, BLACK_HOLE_ARROW -> {
                double rr=page==Page.BLACK_HOLE_ARROW?Math.max(2,r):r;
                double radius=impact?rr*(1-.78*smooth(p)):rr*(1-.84*smooth(p));
                for(int j=0;j<3;j++)ring(out,m,cam,c.add(0,j*.55,0),X,Z,Math.max(.3,radius*(1-j*.20)),.07,col,e*(.8-j*.16),age*(j%2==0?.08:-.09),n);
                // Purple core at actual aim or confirmed impact; no invented flight path.
                orb(out,m,cam,c.add(0,.65,0),right,up,.28+.45*(1-p),col,core,e*.76,n);
            }
            case DARK_PRESS -> {
                double height=impact?.16:4.2*(1-smooth(p))+.18;
                for(int i=0;i<3;i++)ring(out,m,cam,c.add(0,height+i*.25,0),X,Z,Math.max(.4,r*(1-.75*p)),.085,col,e*.7,i*Math.PI*.25,4);
                for(Vec3 d:CARDINAL)link(out,m,cam,c.add(d.scale(r*.72)),c.add(d.scale(r*.72)).add(0,height,0),.04,core,e*.55);
            }
            case NARAKU -> {
                double rr=r*(impact?(1-.82*smooth(p)):(.75+.25*smooth(p)));
                for(int i=0;i<8;i++){
                    Vec3 foot=point(c,X,Z,rr,i*Math.PI*.25);
                    Vec3 head=point(c.add(0,2.7*(impact?1-p:1),0),X,Z,rr*.72,i*Math.PI*.25);
                    link(out,m,cam,foot,head,.09,col,e*.8);
                    ring(out,m,cam,head,right,up,.25,.03,core,e*.55,age*.03,4);
                }
                ring(out,m,cam,c,X,Z,rr,.08,core,e*.75,Math.PI*.125,8);
            }
            case INFINITY_DETONATION -> {
                if(!impact){
                    double rr=Math.max(.7,r*(1-.83*smooth(p)));
                    for(int i=0;i<3;i++)ring(out,m,cam,c.add(0,i*.65,0),X,Z,rr*(1-i*.2),.085,col,e*.8,age*.10*(i%2==0?1:-1),n);
                    cage(out,m,cam,c.add(0,1.0,0),Math.min(3,rr*.35),core,e*.8,age,n);
                }else{
                    // Three visible shock fronts keyed to real wave stages (1, 9, 17).
                    for(int i=0;i<3;i++){
                        double local=(age-(1+8*i))/12;
                        if(local<0||local>=1)continue;
                        double wave=.7+r*(i+1)/3.0*smooth(local);
                        ring(out,m,cam,c.add(0,i*.18,0),X,Z,wave,.12,col,e*.78*(1-local),0,n*2);
                        ring(out,m,cam,c.add(0,.30+i*.18,0),X,Z,wave*.85,.065,core,e*.6*(1-local),0,n);
                    }
                }
            }
            case DARK_ARC_SEEK, SHINING_LANCE, DARKNESS_LANCE -> {
                // Direction is server-owned. Here only a stationary target glyph and actual impact shards.
                double rr=impact?.35+1.65*smooth(p):.55;
                int points=page==Page.DARK_ARC_SEEK?3:4;
                ring(out,m,cam,c,right,up,rr,.045,col,e*.7,age*.03,points);
                if(impact)for(int i=0;i<points*2;i++){
                    double a=i*Math.PI/points;
                    Vec3 from=point(c,right,up,rr*.40,a),to=point(c,right,up,rr,a+(page==Page.DARK_ARC_SEEK?.3:0));
                    link(out,m,cam,from,to,.055,core,e*.66*(1-p));
                }
            }
            default -> {}
        }
    }
    private static void grandAftermath(VertexConsumer out,Matrix4f m,Vec3 cam,Vec3 target,CrossReverieCinematicStyle style,Page page,double age,double p,double cueRadius,double e,int n){
        Vec3 c=target.add(0,.5,0);if(cam.distanceToSqr(c)<4)return;
        double radius=page==Page.WHITE_NOVA?Math.min(64,Math.max(.6,cueRadius)):page==Page.APOCALYPSE_ABYSS?4:3.2;
        int col=style.color(),core=style.core();
        for(int i=0;i<3;i++){
            double q=CrossReverieCinematicStyle.delayedProgress(age,2+i*3,16);
            if(q<=0||q>=1)continue;
            double rr=page==Page.APOCALYPSE_ABYSS?radius*(1-.88*q):radius*(.05+.88*q);
            ring(out,m,cam,c.add(0,.38*i,0),X,Z,rr,.065,col,e*(1-q)*.62,0,n*2);
        }
        // Sparse elevated glints, fading afterimages in the actual impact wake.
        for(int i=0;i<8;i++){
            double a=i*Math.PI*.25+age*.025;
            double rr=page==Page.WHITE_NOVA?Math.min(10,radius):radius*.72;
            Vec3 pos=point(c.add(0,.4+2.2*p,0),X,Z,rr*(.35+.65*p),a);
            if(cam.distanceToSqr(pos)>4){
                disk(out,m,cam,pos,X,Y,.20+.16*(1-p),core,e*(1-p)*.64,6);
                if(page==Page.WHITE_NOVA&&p<.75){
                    double length=Math.min(11,rr)*(.25+.7*p);
                    Vec3 end=pos.add(Math.cos(a)*length,.4,Math.sin(a)*length);
                    link(out,m,cam,pos,end,.085,core,e*(1-p)*.58);
                }
            }
        }
    }
    private static void link(VertexConsumer out,Matrix4f m,Vec3 cam,Vec3 from,Vec3 to,double width,int color,double a) {
        Vec3 d=to.subtract(from);if(d.lengthSqr()<.0001)return;
        Vec3 side=new Vec3(-d.z,0,d.x).normalize();
        if(side.lengthSqr()<.0001)side=X;
        side=side.scale(width);
        quad(out,m,cam,color,a,from.subtract(side),from.add(side),to.add(side),to.subtract(side));
        Vec3 cross=d.normalize().cross(side).normalize().scale(width);
        quad(out,m,cam,color,a*.65,from.subtract(cross),from.add(cross),to.add(cross),to.subtract(cross));
    }
    private static void rune(VertexConsumer out,Matrix4f m,Vec3 cam,Vec3 center,double size,double alpha) {
        float[][] pts={{-1,-1,0,0},{-1,1,0,1},{1,1,1,1},{1,-1,1,0}};
        int a=(int)(190*clamp(alpha));
        for(int side=0;side<2;side++)for(int i=0;i<4;i++){
            float[] q=pts[side==0?i:3-i];
            out.addVertex(m,(float)(center.x-cam.x+q[0]*size),(float)(center.y-cam.y),(float)(center.z-cam.z+q[1]*size))
                .setColor(255,255,255,a).setUv(q[2],q[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,side==0?1:-1,0);
        }
    }
    private static void cage(VertexConsumer out, Matrix4f m, Vec3 cam, Vec3 center, double r,int color,double a,double age,int n) {
        double spin=age*.055; Vec3 u=new Vec3(Math.cos(spin),0,Math.sin(spin)),v=new Vec3(-Math.sin(spin),0,Math.cos(spin));
        ring(out,m,cam,center,u,Y,r,.045,color,a,spin,n);
        ring(out,m,cam,center,v,Y,r*.95,.04,color,a*.85,-spin,n);
        ring(out,m,cam,center,X,Z,r*1.05,.045,color,a*.8,spin,n);
    }
    private static void orb(VertexConsumer out, Matrix4f m, Vec3 cam, Vec3 center, Vec3 u, Vec3 v, double r,int color,int core,double a,int n) {
        disk(out,m,cam,center,u,v,r*1.75,color,a*.43,n);
        disk(out,m,cam,center,u,v,r,color,a*.76,n);
        disk(out,m,cam,center,u,v,r*.43,core,a*.86,n);
    }
    private static Vec3 point(Vec3 c, Vec3 u, Vec3 v,double r,double angle) {
        return c.add(u.scale(r*Math.cos(angle))).add(v.scale(r*Math.sin(angle)));
    }
    private static void ring(VertexConsumer out,Matrix4f m,Vec3 cam,Vec3 c,Vec3 u,Vec3 v,double r,double width,int color,double a,double spin,int n) {
        double inner=Math.max(0,r-width),outer=r+width;
        for(int i=0;i<n;i++){
            double a0=spin+Math.PI*2*i/n,a1=spin+Math.PI*2*(i+1)/n;
            Vec3 p0=point(c,u,v,inner,a0),p1=point(c,u,v,outer,a0),p2=point(c,u,v,outer,a1),p3=point(c,u,v,inner,a1);
            quad(out,m,cam,color,a,p0,p1,p2,p3);
        }
    }
    private static void disk(VertexConsumer out,Matrix4f m,Vec3 cam,Vec3 c,Vec3 u,Vec3 v,double radius,int color,double alpha,int n) {
        // Two-sided radial gradient; no hard opaque quad at its edge.
        for(int i=0;i<n;i++){
            double a0=Math.PI*2*i/n,a1=Math.PI*2*(i+1)/n;
            Vec3 p0=point(c,u,v,radius*.015,a0),p1=point(c,u,v,radius,a0),p2=point(c,u,v,radius,a1),p3=point(c,u,v,radius*.015,a1);
            vertex(out,m,cam,p0,color,alpha);vertex(out,m,cam,p1,color,0);vertex(out,m,cam,p2,color,0);vertex(out,m,cam,p3,color,alpha);
            vertex(out,m,cam,p3,color,alpha);vertex(out,m,cam,p2,color,0);vertex(out,m,cam,p1,color,0);vertex(out,m,cam,p0,color,alpha);
        }
    }
    private static void quad(VertexConsumer out,Matrix4f m,Vec3 cam,int color,double alpha,Vec3 p0,Vec3 p1,Vec3 p2,Vec3 p3) {
        vertex(out,m,cam,p0,color,alpha);vertex(out,m,cam,p1,color,alpha);vertex(out,m,cam,p2,color,alpha);vertex(out,m,cam,p3,color,alpha);
        vertex(out,m,cam,p3,color,alpha);vertex(out,m,cam,p2,color,alpha);vertex(out,m,cam,p1,color,alpha);vertex(out,m,cam,p0,color,alpha);
    }
    private static void vertex(VertexConsumer out,Matrix4f m,Vec3 cam,Vec3 p,int color,double a) {
        out.addVertex(m,(float)(p.x-cam.x),(float)(p.y-cam.y),(float)(p.z-cam.z))
            .setColor((color>>16)&255,(color>>8)&255,color&255,(int)(190*clamp(a)))
            .setUv(WHITE_UV,WHITE_UV).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
    }
}

