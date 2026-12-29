package dev.yucktheslime.tensurahearthwright.client.crossreverie;
import dev.yucktheslime.tensurahearthwright.client.story.TalkCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.Files;
import java.nio.file.Path;

/** CI only: dismiss onboarding and optionally record a side-angle observer shot.
 * The hook is injected into the disposable fixture AFTER the clean candidate is built.
 * It is not part of any distributed game camera and never changes aim or player position. */
@EventBusSubscriber(modid="tensura_hearthwright",value=Dist.CLIENT)
public final class DiabloGraphicsClientFixture {
    private static boolean ready,observer,aftermath,combo,bow,well;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(mc.player!=null && mc.level!=null) {
            if(mc.screen!=null) mc.setScreen(null);
            if(!ready){ mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); ready=true; }
            observer=Files.exists(Path.of("cinematic-observer.flag"));aftermath=Files.exists(Path.of("novacrater.flag"));combo=Files.exists(Path.of("cinematic-combo.flag"));bow=Files.exists(Path.of("cinematic-bow.flag"));well=Files.exists(Path.of("cinematic-well.flag"));
        }else {ready=false;observer=false;aftermath=false;}
    }
    public static TalkCamera.View view(float partial){
        var mc=Minecraft.getInstance();if((!observer&&!aftermath)||mc.player==null||mc.level==null)return null;
        if(aftermath){
            Vec3 focus=new Vec3(160.5,98.0,7.5),camera=focus.add(-42,68,-34),aim=focus.subtract(camera);
            return new TalkCamera.View(camera,(float)(Math.toDegrees(Math.atan2(aim.z,aim.x))-90),(float)(-Math.toDegrees(Math.atan2(aim.y,Math.hypot(aim.x,aim.z)))));
        }
        Vec3 a=mc.player.getPosition(partial),d=mc.player.getLookAngle().multiply(1,0,1);
        if(d.lengthSqr()<1e-6)return null;d=d.normalize();
        Vec3 side=new Vec3(-d.z,0,d.x),focus=a.add(d.scale(3.5)).add(0,1.5,0);
        Vec3 camera=focus.add(side.scale(6.4)).add(d.scale(-1.8)).add(0,2.4,0);
        if(combo){focus=a.add(d.scale(4.6)).add(0,1.8,0);camera=focus.add(side.scale(6.6)).add(d.scale(-5.7)).add(0,2.8,0);}
        if(well){focus=a.add(d.scale(7.8)).add(0,3.1,0);camera=focus.add(side.scale(7.2)).add(d.scale(-6.2)).add(0,2.6,0);}
        if(bow){focus=a.add(d.scale(3.0)).add(0,3.4,0);camera=focus.add(side.scale(8.3)).add(d.scale(-4.2)).add(0,1.4,0);}
        Vec3 aim=focus.subtract(camera);
        return new TalkCamera.View(camera,(float)(Math.toDegrees(Math.atan2(aim.z,aim.x))-90),
            (float)(-Math.toDegrees(Math.atan2(aim.y,Math.hypot(aim.x,aim.z)))));
    }
}
