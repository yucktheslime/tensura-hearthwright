package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.client.shadow.ShadowStage;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieCue;
import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import net.minecraft.client.Minecraft;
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
 * Never swaps a camera entity, teleports a camera, changes input, renders a player recursively,
 * suppresses HUD layers, or alters player/world state. No screen flash or additional audio.
 * A STOP before DESCENT is the normal release handshake; a later STOP cancels the pending visual.
 * The player may still move/fly, and remote observers receive world-space effects but no camera/UI.
 */
public final class CrossReverieCinematics {
    private CrossReverieCinematics() {}
    private static final int MAX_ACTIVE=12, MAX_SEEN=192;
    private static final Vec3 X=new Vec3(1,0,0), Y=new Vec3(0,1,0), Z=new Vec3(0,0,1);
    private static final ResourceLocation GLOW=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/glow.png");
    private static final RenderType LIGHT=RenderType.entityTranslucentEmissive(GLOW);
    private static final ResourceLocation ABYSS_RUNE=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/vfx/cross_reverie/apocalypse_abyss.png");
    private static final RenderType ABYSS_MARKER=RenderType.entityTranslucentEmissive(ABYSS_RUNE);
    // Existing Hearthwright glow atlas: opaque white center of its first tile. Colors and alpha
    // below supply all glow gradients, without sampling opaque black edges of the atlas.
    private static final float WHITE_UV=64f/512f;
    private static final int NOVA_COLOR=0xB2DFFF, NOVA_CORE=0xE9F5FF, SPHERE_COLOR=0xB75BDA, SPHERE_CORE=0xF2A0FF, ABYSS_COLOR=0xFF831F, ABYSS_CORE=0xFFDB8A;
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

    /** Call once from HearthwrightClientInit.register after the existing VFX cue wiring. */
    public static void register() {
        if(registered)return;
        registered=true;
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::tick);
        NeoForge.EVENT_BUS.addListener(CrossReverieCinematics::onFov);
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
        ACTIVE.clear(); SEEN.clear(); SKIPPED.clear(); previousSneak=false; context=level;
    }
    private static void ensureContext(Minecraft mc) { if(context!=mc.level)clear(mc.level); }
    private static boolean nova(Visual v) { return v.cue().page()==Page.WHITE_NOVA; }
    private static boolean abyss(Visual v) { return v.cue().page()==Page.APOCALYPSE_ABYSS; }
    private static boolean ultimate(Page page) { return page==Page.WHITE_NOVA || page==Page.ANNIHILATION_SPHERE || page==Page.APOCALYPSE_ABYSS; }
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
    }
    private static void skipLocal() {
        var mc=Minecraft.getInstance();ensureContext(mc);
        if(mc.player==null || mc.level==null)return;
        Visual v=ACTIVE.get(mc.player.getId());
        if(v!=null)remember(SKIPPED,v.token(),mc.level.getGameTime()+400,32);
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
        boolean held=mc.options.keyShift.isDown();
        if(held && !previousSneak) {
            Visual v=ACTIVE.get(mc.player.getId());
            // Sneaking remains gameplay. Only use the fresh edge as a UI skip after release.
            if(v!=null && v.cue().phase()!=CrossReverieCue.CHARGE)skipLocal();
        }
        previousSneak=held;
    }
    private static void onFov(ViewportEvent.ComputeFov event) {
        Minecraft mc=Minecraft.getInstance();
        float partial=(float)event.getPartialTick(); Visual v=local(mc,partial);
        if(v==null || !event.usedConfiguredFov() || v.cue().phase()==CrossReverieCue.CHARGE || mc.options.hideLightningFlash().get())return;
        double fov=event.getFOV();
        if(!Double.isFinite(fov)||fov<20||fov>160)return;
        double allowed=mc.options.screenEffectScale().get();
        boolean impact=v.cue().phase()==CrossReverieCue.IMPACT;
        double age=v.age(mc.level.getGameTime(),partial);
        double delta=abyss(v)?abyssFovDelta(impact,age,v.cue().ticks(),allowed):fovDelta(nova(v),impact,age,v.cue().ticks(),allowed);
        event.setFOV(Math.max(20,Math.min(160,fov+delta)));
    }
    /** Add subtle top framing and titles; deliberately do not cancel the HUD or hide the hotbar. */
    private static void onHud(RenderGuiEvent.Post event) {
        Minecraft mc=Minecraft.getInstance();float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Visual v=local(mc,partial); if(v==null||mc.options.hideGui)return;
        int phase=v.cue().phase();double age=v.age(mc.level.getGameTime(),partial);
        double e=envelope(age,v.cue().ticks(),5,8);if(e<.02)return;
        var g=event.getGuiGraphics();int w=g.guiWidth(),h=g.guiHeight();
        if(w<220||h<120)return;
        int height=Math.max(12,Math.min(30,(int)(h*.075)));
        int alpha=(int)(150*e);int white=((int)(235*e)<<24)|0xF6EFF8;
        // One translucent strip only, not a flash and not over player health/hotbar.
        g.fill(w/5,0,w*4/5,height+11,(alpha<<24)|0x100D1B);
        g.drawCenteredString(mc.font,Component.literal(nova(v)?"WHITE NOVA  /  BIOME-BUSTER":abyss(v)?"APOCALYPSE ABYSS  /  BOSS-BUSTER":"ANNIHILATION SPHERE  /  BOSS-BUSTER"),w/2,3,white);
        String subtitle=switch(phase){
            case CrossReverieCue.CHARGE->nova(v)?"Gathering the falling star":abyss(v)?"Inscribing four runes":"Condensing the abyss";
            case CrossReverieCue.DESCENT->nova(v)?"Starfall":abyss(v)?"Fourfold rune convergence":"Singularity collapse";
            case CrossReverieCue.IMPACT->nova(v)?"Expanding nova":abyss(v)?"Apocalypse seal":"Focused annihilation";
            default->"";
        };
        int tint=((int)(225*e)<<24)|(nova(v)?NOVA_COLOR:abyss(v)?ABYSS_COLOR:SPHERE_COLOR);
        g.drawCenteredString(mc.font,Component.literal(subtitle+(phase==CrossReverieCue.CHARGE?"":"  ·  Sneak to skip")),w/2,15,tint);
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
        int segments=mc.options.particles().get().getId()==2?16:32;
        var buffers=mc.renderBuffers().bufferSource();VertexConsumer out=null;
        Matrix4f matrix=event.getPoseStack().last().pose();
        try {
            for(Visual v:ACTIVE.values()) {
                if(expired(v,time,partial))continue;
                double age=v.age(time,partial),p=progress(age,v.cue().ticks()),e=envelope(age,v.cue().ticks(),4,6)*strength;
                if(e<.01)continue;
                int phase=v.cue().phase(); boolean white=nova(v),apocalypse=abyss(v);int color=white?NOVA_COLOR:apocalypse?ABYSS_COLOR:SPHERE_COLOR,core=white?NOVA_CORE:apocalypse?ABYSS_CORE:SPHERE_CORE;
                Vec3 target=v.target();
                if(phase==CrossReverieCue.CHARGE) {
                    var caster=mc.level.getEntity(v.cue().caster());if(caster==null||!caster.isAlive())continue;
                    Vec3 ahead=caster.getLookAngle().multiply(1,0,1).normalize();
                    target=caster.getPosition(partial).add(ahead.scale(1.55)).add(0,Math.max(.35,caster.getBbHeight()*.88),0);
                }
                double far=cam.distanceTo(target);
                if(far>112+(white?Math.min(64,Math.max(0,v.cue().radius())):0))continue;
                if(out==null)out=buffers.getBuffer(LIGHT);
                if(phase==CrossReverieCue.CHARGE) {
                    // Local first-person near clipping is never allowed to fill the screen.
                    if(far<.9)continue;
                    double charged=smooth(Math.min(1,age/Math.max(1,v.cue().page().chargeTicks)));
                    if(apocalypse){
                        // Four small geometrical inscriptions gather around the already-approved charge seal.
                        // Keep this away from the local camera, without a large central orb or screen flash.
                        double r=.42+.47*charged;
                        for(int i=0;i<4;i++){
                            double a=i*Math.PI*.5;
                            Vec3 point=target.add(right.scale(r*Math.cos(a))).add(vertical.scale(r*Math.sin(a)));
                            ring(out,matrix,cam,point,right,vertical,.10+.06*charged,.025,color,e*.7,a,4);
                        }
                    }else{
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
                } else if(phase==CrossReverieCue.DESCENT) {
                    Vec3 center=target.add(0,1.35,0);double r=sphereRadius(age,v.cue().ticks());
                    if(cam.distanceToSqr(center)>1){
                        orb(out,matrix,cam,center,right,vertical,r*.43,color,core,e*.8,segments);
                        cage(out,matrix,cam,center,r,color,e,age,segments);
                    }
                    ring(out,matrix,cam,target.add(0,.15,0),X,Z,r*1.22,.08,color,e*.72,-age*.035,segments);
                } else if(phase==CrossReverieCue.IMPACT && white) {
                    // No full-field whiteout: widening rings and a small fading central core convey scale.
                    double r=novaWave(age,v.cue().ticks(),v.cue().radius());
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
                } else if(phase==CrossReverieCue.IMPACT) {
                    // Focused collapse: limited to a few blocks even when the cue radius is zero.
                    Vec3 center=target.add(0,1.1,0);double r=.95+3.15*smooth(p);
                    cage(out,matrix,cam,center,Math.max(.45,r*(1-.68*p)),color,e,age*1.6,segments);
                    ring(out,matrix,cam,target.add(0,.18,0),X,Z,r,.10,color,.83*e,age*.08,segments);
                    ring(out,matrix,cam,target.add(0,.34,0),X,Z,r*.7,.08,core,.52*e,-age*.08,segments);
                    if(cam.distanceToSqr(center)>1)orb(out,matrix,cam,center,right,vertical,.22+.8*(1-p),color,core,e*.72,segments);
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
    private static void link(VertexConsumer out,Matrix4f m,Vec3 cam,Vec3 from,Vec3 to,double width,int color,double a) {
        Vec3 d=to.subtract(from);if(d.lengthSqr()<.0001)return;
        Vec3 side=new Vec3(-d.z,0,d.x).normalize().scale(width);
        quad(out,m,cam,color,a,from.subtract(side),from.add(side),to.add(side),to.subtract(side));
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
