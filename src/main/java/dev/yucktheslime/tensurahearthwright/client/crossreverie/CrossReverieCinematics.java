package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.shadow.BusterCamera;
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
    /** The film this player is watching. Only Annihilation Sphere, White Nova, Abyssal Throne and Gravity Abyss have one. */
    private record Film(Token token,long start,ClientLevel level,Vec3 actor,Vec3 target,Vec3 ahead,double body,int ticks,int end) {
        double age(float partial){return level.getGameTime()-start+partial;}
    }
    private static Film film;
    /** A film that only starts later in its spell, at BusterCamera.begin. */
    private static Film waiting;
    private static Vec3 arcTarget;
    private static CameraType before;
    private static boolean forcedThirdPerson,sneaked;

    /** Call once from HearthwrightClientInit.register after the existing VFX cue wiring. */
    public static void register() {
        if(registered)return;
        registered=true;
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::tick);
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::onFov);
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::onAngles);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,true,RenderGuiEvent.Pre.class,CrossReverieCinematics::onFilmHud);
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::onFog);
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
        cutFilm();restoreCamera(Minecraft.getInstance()); ACTIVE.clear(); SEEN.clear(); SKIPPED.clear(); previousSneak=false; context=level;
    }
    private static void ensureContext(Minecraft mc) { if(context!=mc.level)clear(mc.level); }
    private static boolean nova(Visual v) { return v.cue().page()==Page.WHITE_NOVA; }
    private static boolean abyss(Visual v) { return v.cue().page()==Page.APOCALYPSE_ABYSS; }
    private static boolean ultimate(Page page) { return CrossReverieCinematicStyle.of(page)!=null; }
    private static boolean expired(Visual v, long time, float partial) {
        double age=v.age(time,partial); return age<0 || age>=(v.cue().page()==Page.ABSOLUTE_ZERO&&v.cue().phase()==CrossReverieCue.IMPACT?Math.max(70,v.cue().ticks()):v.cue().ticks());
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
            if(film!=null&&film.token().equals(token)||waiting!=null&&waiting.token().equals(token))cutFilm();
            return;
        }
        if(cue.page()==Page.DARK_ARC_SEEK&&cue.phase()==CrossReverieCue.IMPACT&&cue.radius()>0&&cue.radius()<2){arcTarget=new Vec3(cue.x(),cue.y(),cue.z());return;}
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
        if(cue.page()==Page.DARK_ARC_SEEK&&cue.phase()==CrossReverieCue.DESCENT)arcTarget=null;
        ACTIVE.put(cue.caster(),new Visual(cue,time));
        if(cue.caster()==local){
            if(film!=null&&!film.token().equals(token)||waiting!=null&&!waiting.token().equals(token))cutFilm();
            if(filmEnd(cue)>0&&cue.phase()==CrossReverieCue.DESCENT&&enabled&&!SKIPPED.containsKey(token)
                &&mc.getCameraEntity()==mc.player&&!ShadowStage.filming()&&!mc.options.hideLightningFlash().get()&&mc.options.screenEffectScale().get()>=.08){
                cutFilm();restoreCamera(mc);
                Vec3 hit=new Vec3(cue.x(),cue.y(),cue.z());
                // For a spell on the caster's own spot, the second point only says which way he looks.
                Vec3 from=cue.page()==Page.ABYSSAL_THRONE?hit:mc.player.position();
                Vec3 fw=mc.player.getLookAngle().multiply(1,0,1);fw=fw.lengthSqr()<1e-5?Z:fw.normalize();
                Film next=new Film(token,time,mc.level,from,hit,fw,cue.radius(),cue.ticks(),filmEnd(cue));
                if(BusterCamera.begin(cue.page())>0)waiting=next;else roll(mc,next);
            }
        }
    }
    private static void roll(Minecraft mc,Film next){
        film=next;waiting=null;
        before=mc.options.getCameraType();
        forcedThirdPerson=before==CameraType.FIRST_PERSON;
        if(forcedThirdPerson)mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        sneaked=true;
    }
    private static void skipLocal() {
        var mc=Minecraft.getInstance();ensureContext(mc);
        if(mc.player==null || mc.level==null)return;
        Visual v=ACTIVE.get(mc.player.getId());
        if(v!=null)remember(SKIPPED,v.token(),mc.level.getGameTime()+400,32);
        if(film!=null){remember(SKIPPED,film.token(),mc.level.getGameTime()+400,32);cutFilm();}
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
        if(waiting!=null){
            // He stays where he was when he let go, so the film still looks at the right place; whoever walks far off or dies keeps his own eyes.
            double age=waiting.age(0);
            if(waiting.level()!=mc.level||age<0||!enabled||SKIPPED.containsKey(waiting.token())||mc.getCameraEntity()!=mc.player||mc.player.position().distanceToSqr(waiting.actor())>20*20)waiting=null;
            else if(age>=BusterCamera.begin(waiting.token().page())){if(ShadowStage.filming())waiting=null;else roll(mc,waiting);}
        }
        if(film!=null){
            boolean sneaks=mc.options.keyShift.isDown();
            double age=film.age(0);
            if(film.level()!=mc.level||age<0||age>=film.end()||mc.getCameraEntity()!=mc.player||ShadowStage.filming()||!enabled||sneaks&&!sneaked){
                remember(SKIPPED,film.token(),mc.level.getGameTime()+400,32);cutFilm();
            }
            sneaked=sneaks;previousSneak=sneaks;
            if(film!=null)return;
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
        restoreCamera(mc);
    }
    private static void restoreCamera(Minecraft mc) {
        if(mc!=null&&mc.options!=null&&GravityAbyssCameraTimeline.restoreOriginal(forcedThird,mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK,priorCamera!=null))
            mc.options.setCameraType(priorCamera);
        forcedThird=false;priorCamera=null;
    }
    private static void cutFilm(){
        waiting=null;
        if(film==null)return;
        film=null;
        Minecraft mc=Minecraft.getInstance();
        if(forcedThirdPerson&&mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK&&before!=null)mc.options.setCameraType(before);
        forcedThirdPerson=false;before=null;
        mc.levelRenderer.needsUpdate();
    }
    private static BusterCamera.Shot shot(Film r,float partial){
        return BusterCamera.shot(r.token().page(),r.age(partial),r.ticks(),new double[]{r.actor().x,r.actor().y,r.actor().z},new double[]{r.target().x,r.target().y,r.target().z},r.ahead().x,r.ahead().z,r.body());
    }
    private static TalkCamera.View filmView(Minecraft mc,float partial){
        Film r=film;BusterCamera.Shot s=shot(r,partial);
        Vec3 at=new Vec3(s.x(),s.y(),s.z()),look=new Vec3(s.lx(),s.ly(),s.lz());
        double reach=Math.max(48,mc.options.getEffectiveRenderDistance()*16-20);
        Vec3 off=at.subtract(r.actor());double out=Math.hypot(off.x,off.z);
        if(out>reach)at=r.actor().add(off.x*reach/out,off.y,off.z*reach/out);
        if(at.distanceToSqr(look)<24*24){
            // Close: a wall pushes the camera in.
            Vec3 from=look.y<r.actor().y+.5&&look.distanceToSqr(r.actor())<64?new Vec3(look.x,r.actor().y+.5,look.z):look.add(0,.3,0);
            HitResult wall=r.level().clip(new ClipContext(from,at,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,mc.player));
            if(wall.getType()!=HitResult.Type.MISS&&from.distanceToSqr(at)>1e-4)at=wall.getLocation().add(from.subtract(at).normalize().scale(.25));
        }else{
            // Far: trees and hills must not make it jump, so it only stays above the ground it is over.
            int ground=r.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,(int)Math.floor(at.x),(int)Math.floor(at.z));
            if(at.y<ground+2&&ground-at.y<40)at=new Vec3(at.x,ground+2,at.z);
        }
        Vec3 d=look.subtract(at);
        return new TalkCamera.View(at,(float)(Math.toDegrees(Math.atan2(d.z,d.x))-90),(float)(-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z)))));
    }
    private static int filmEnd(CrossReverieCue c){
        if(!BusterCamera.films(c.page())||c.page()==Page.ABYSSAL_THRONE&&!throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_CUTSCENE))return 0;
        return c.ticks()+BusterCamera.after(c.page());
    }
    private static boolean throne(net.neoforged.neoforge.common.ModConfigSpec.BooleanValue v){return dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.throne(v);}
    /** Every other spell leaves the camera to the player. */
    public static TalkCamera.View view(Vec3 vanilla,float yaw,float pitch,float partial) {
        Minecraft mc=Minecraft.getInstance();
        return film!=null&&mc.level==film.level()&&mc.player!=null?filmView(mc,partial):null;
    }
    private static void onFov(ViewportEvent.ComputeFov event) {
        if(film!=null)event.setFOV(shot(film,(float)event.getPartialTick()).fov());
    }
    private static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        if(film==null)return;
        float partial=(float)event.getPartialTick();double age=film.age(partial),hit=age-film.ticks();
        double a=clamp(Minecraft.getInstance().options.screenEffectScale().get());
        // The ground shakes when it goes off; the throne itself needs no shaking.
        double shake=film.token().page()==Page.GRAVITY_ABYSS?(age>100?1.9*Math.exp(-(age-100)/9):age>64&&age<92?.10:0):film.token().page()==Page.ABYSSAL_THRONE?.5*Math.exp(-Math.abs(age*200/film.ticks()-5)/3):hit>2?(film.token().page()==Page.WHITE_NOVA?2.6:1.6)*Math.exp(-(hit-2)/12):0;
        event.setRoll((float)(event.getRoll()+shot(film,partial).roll()+a*shake*Math.sin(age*3.1)));
        event.setPitch((float)(event.getPitch()+a*shake*.7*Math.sin(age*3.9+1)));
    }
    /** True while a cutscene owns the local screen. */
    public static boolean abyssLetterbox(){return film!=null;}
    public static boolean filming(int caster,int nonce){return film!=null&&film.token().caster()==caster&&film.token().nonce()==nonce;}
    public static boolean throneFilm(int caster,int nonce){return film!=null&&film.token().page()==Page.ABYSSAL_THRONE&&film.token().caster()==caster&&film.token().nonce()==nonce;}
    /** With the film on, nothing else is on the screen. */
    private static void onFilmHud(RenderGuiEvent.Pre event){
        if(film==null)return;
        if(!event.isCanceled())event.setCanceled(true);
        Minecraft mc=Minecraft.getInstance();
        var g=event.getGuiGraphics();int w=g.guiWidth(),h=g.guiHeight();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double age=film.age(partial);BusterCamera.Shot s=shot(film,partial);
        boolean flash=film.token().page()!=Page.ABYSSAL_THRONE||throne(dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.THRONE_FLASH);
        if(s.black()>.01)g.fill(0,0,w,h,(int)(s.black()*255)<<24);
        if(flash&&s.white()>.01)g.fill(0,0,w,h,(int)(s.white()*255)<<24|0xFFFFFF);
        float bar=(float)(h*s.bars());
        if(bar>.1f){
            g.pose().pushPose();
            try{
                g.pose().translate(0,bar-h,0);
                g.fill(0,0,w,h,0xFF000000);
                g.pose().translate(0,2*h-2*bar,0);
                g.fill(0,0,w,h,0xFF000000);
            }finally{g.pose().popPose();}
        }
        if(bar<=12)return;
        int line=h-Math.round(bar/2)-4;
        double since=age-BusterCamera.begin(film.token().page()),named=smooth((since-10)/8)*smooth((film.ticks()*.72-age)/10);
        if(named>.05)g.drawCenteredString(mc.font,Component.literal(CrossReverieCinematicStyle.of(film.token().page()).title()),w/2,line,(int)(named*255)<<24|0xE8DEF2);
        if(since<60)g.drawString(mc.font,Component.literal("Sneak to skip"),w-mc.font.width("Sneak to skip")-8,line,0xFF5E566C,false);
    }
    private static void onFog(ViewportEvent.RenderFog event){
        if(film==null||Minecraft.getInstance().player==null||event.getMode()!=net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN)return;
        float far=(float)event.getCamera().getPosition().distanceTo(Minecraft.getInstance().player.position());
        event.setNearPlaneDistance(event.getNearPlaneDistance()+far);
        event.setFarPlaneDistance(event.getFarPlaneDistance()+far);
        event.setCanceled(true);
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
            case GRAVITY_ABYSS, BLACK_WELL, BLACK_HOLE_ARROW -> {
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

