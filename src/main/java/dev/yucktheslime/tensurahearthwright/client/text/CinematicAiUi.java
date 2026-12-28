package dev.yucktheslime.tensurahearthwright.client.text;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.network.CinematicTalkPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import java.lang.reflect.Proxy;
import java.util.*;

@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class CinematicAiUi {
    private static final String API="dev.otectus.mcaconversations.api.v1.";
    private static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"cinematic_toi");
    private static final ResourceLocation ICON=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/gui/cinematic_toi.png");
    private static final String FAIL="This person is not receiving messages right now. Try again.";
    private static Screen host;
    private static UUID actor, pending;
    private static String name="",lastLine="",response="";
    private static boolean registered,offered,open,failed;
    private static long frame,deadline;
    private static EditBox box;
    private static int x,y,w,h=112,responseScroll,responseMaxScroll;

    @SubscribeEvent public static void setup(FMLClientSetupEvent e){e.enqueueWork(CinematicAiUi::install);}
    private static void install(){
        if(!ModList.get().isLoaded("mcaconversations") || !ModList.get().isLoaded("tradeofimmersion")) return;
        try {
            Class<?> api=Class.forName(API+"McaConversationsApi");
            if(!Integer.valueOf(1).equals(api.getMethod("apiVersion").invoke(null)))return;
            Class<?> spi=Class.forName(API+"spi.CinematicGuiExtensionSpi");
            Class<?> spec=Class.forName(API+"model.CinematicHeaderActionSpec");
            Object action=spec.getMethod("simple",ResourceLocation.class,Component.class,ResourceLocation.class,boolean.class,int.class)
                .invoke(null,ID,Component.literal("Talk (AI)"),ICON,false,90);
            Object extension=Proxy.newProxyInstance(spi.getClassLoader(),new Class<?>[]{spi},(proxy,m,args)->switch(m.getName()){
                case "id"->ID;
                case "headerActions"->{
                    offered=eligible(args[0]);yield offered?List.of(action):List.of();
                }
                case "invokeHeaderAction"->{
                    boolean ok=ID.equals(args[0]) && eligible(args[1]);
                    if(ok){open=true;ensureBox();} yield ok;
                }
                case "hashCode"->System.identityHashCode(proxy);
                case "equals"->proxy==args[0];
                case "toString"->"Hearthwright cinematic TOI";
                default->m.isDefault()?java.lang.reflect.InvocationHandler.invokeDefault(proxy,m,args):null;
            });
            Object registry=api.getMethod("extensions").invoke(null);
            registry.getClass().getMethod("registerCinematicGuiExtension",spi).invoke(registry,extension);
            registered=true;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException e){
            TensuraHearthwrightMod.LOGGER.warn("[TOI] Native cinematic header unavailable; preserving original TOI controls: {}",e.getClass().getSimpleName());
        }
    }

    private static boolean eligible(Object ctx){
        try{return actor!=null && actor.equals(ctx.getClass().getMethod("villagerId").invoke(ctx))
            && !Boolean.TRUE.equals(ctx.getClass().getMethod("inGroupConversation").invoke(ctx));}
        catch(ReflectiveOperationException|RuntimeException e){return false;}
    }
    public static void before(Object input){
        if(!registered)return;
        try{
            Class<?> type=input.getClass();
            Screen s=(Screen)type.getMethod("hostScreen").invoke(input);
            UUID id=(UUID)type.getMethod("villagerId").invoke(input);
            Object speaker=type.getMethod("speaker").invoke(input);
            if(!(speaker instanceof LivingEntity living) || !Class.forName("net.conczin.mca.entity.VillagerEntityMCA").isInstance(speaker) || !living.getUUID().equals(id)){
                reset();return;
            }
            if(host!=s || !Objects.equals(actor,id))reset();
            host=s;actor=id;
            name=((Component)type.getMethod("speakerName").invoke(input)).getString();
            frame=System.nanoTime();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){reset();}
    }
    public static boolean owns(Screen s){return registered && offered && host==s && host==Minecraft.getInstance().screen && System.nanoTime()-frame<500_000_000L;}
    private static boolean active(){return open && owns(host);}
    private static void ensureBox(){
        if(host==null)return;
        int width=Math.min(350,host.width-20);x=(host.width-width)/2;y=(host.height-h)/2;w=width;
        if(box==null || box.getWidth()!=w-24){
            String keep=box==null?"":box.getValue();
            box=new EditBox(Minecraft.getInstance().font,x+12,y+h-48,w-24,20,Component.literal("Talk to "+name));
            box.setMaxLength(256);box.setValue(keep);box.setFocused(true);
        }
    }
    public static void render(GuiGraphics g,int mx,int my,float delta){
        if(!active())return;ensureBox();
        if(pending!=null && System.currentTimeMillis()>deadline){cancel();failed=true;response=FAIL;responseScroll=0;}
        g.fill(x,y,x+w,y+h,0xef18121f);g.renderOutline(x,y,w,h,0xff906da9);
        var f=Minecraft.getInstance().font;
        g.drawString(f,Component.literal("Talk (AI) • "+name),x+12,y+8,0xffe8dcf5);
        g.drawString(f,Component.literal("Esc: return to conversation"),x+12,y+20,0xffaf95c8);
        String status=pending!=null?"Waiting for reply…":response.isBlank()?"Type a message below.":response;
        var lines=f.split(Component.literal(status),w-24);
        if(!lastLine.isBlank())g.drawString(f,Component.literal("You: "+f.plainSubstrByWidth(lastLine,w-52)),x+12,y+34,failed?0xffff7777:0xffcccccc);
        // Keep the full provider reply reachable, even at narrow native GUI scales.
        responseMaxScroll=Math.max(0,lines.size()-2);
        responseScroll=Math.clamp(responseScroll,0,responseMaxScroll);
        for(int row=0;row<2 && responseScroll+row<lines.size();row++)
            g.drawString(f,lines.get(responseScroll+row),x+12,y+45+row*10,failed?0xffff7777:0xffe8e8e8);
        if(responseMaxScroll>0){
            String hint=(responseScroll+1)+"–"+Math.min(lines.size(),responseScroll+2)+"/"+lines.size()+"  ↕";
            g.drawString(f,hint,x+w-12-f.width(hint),y+20,0xffaf95c8);
        }
        box.setEditable(pending==null);box.render(g,mx,my,delta);
        g.drawString(f,Component.literal(pending==null?"Enter / Send":"Waiting…"),x+w-83,y+h-17,0xffcbb2df);
    }
    public static boolean click(double mx,double my,int button){
        if(!active())return false;ensureBox();
        if(mx>=x+w-90 && mx<=x+w && my>=y+h-24 && my<=y+h){send();return true;}
        box.mouseClicked(mx,my,button);return true;
    }
    public static boolean key(int k,int scan,int mods){
        if(!active())return false;
        if(k==GLFW.GLFW_KEY_ESCAPE){close();return true;}
        if(k==GLFW.GLFW_KEY_ENTER || k==GLFW.GLFW_KEY_KP_ENTER){send();return true;}
        if(box!=null)box.keyPressed(k,scan,mods);return true;
    }
    public static boolean typed(char c,int mods){if(!active())return false;if(box!=null)box.charTyped(c,mods);return true;}
    private static void send(){
        if(box==null || pending!=null || actor==null || box.getValue().isBlank())return;
        lastLine=box.getValue().strip();response="";responseScroll=responseMaxScroll=0;failed=false;pending=UUID.randomUUID();deadline=System.currentTimeMillis()+125_000;
        PacketDistributor.sendToServer(new CinematicTalkPayload.Ask(actor,pending,false,lastLine));box.setValue("");
    }
    public static void receive(CinematicTalkPayload p){
        // A render may be delayed by a slow frame. Accept the correlated reply
        // for this still-open native screen; the 500ms render lease is only for input/HUD ownership.
        if(!open || host==null || host!=Minecraft.getInstance().screen || !Objects.equals(actor,p.actor()) || !Objects.equals(pending,p.request()))return;
        pending=null;response=p.text();responseScroll=responseMaxScroll=0;failed=!p.success();
    }
    public static boolean scroll(double distance){
        if(!active())return false;
        if(distance!=0)responseScroll=Math.clamp(responseScroll+(distance>0?-1:1),0,responseMaxScroll);
        return true;
    }
    public static boolean intercept(){return active();}
    private static void cancel(){
        if(pending!=null && actor!=null && Minecraft.getInstance().getConnection()!=null)
            PacketDistributor.sendToServer(new CinematicTalkPayload.Ask(actor,pending,true,""));
        pending=null;
    }
    private static void close(){cancel();open=false;box=null;}
    public static void reset(){close();host=null;actor=null;offered=false;lastLine="";response="";responseScroll=responseMaxScroll=0;failed=false;}
}
