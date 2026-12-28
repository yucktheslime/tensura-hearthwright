package dev.yucktheslime.tensurahearthwright.client.social;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.network.SubordinateUiPayload;
import dev.yucktheslime.tensurahearthwright.network.SubordinateViewPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.lang.reflect.Proxy;

/** A single non-OP subordinate tab from the real MCA screen or the optional Conversations header. */
public final class SubordinateUi {
    private static final String NATIVE="net.conczin.mca.client.gui.InteractScreen";
    private static final String API="dev.otectus.mcaconversations.api.v1.";
    private static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"subordinate_tab");
    private static final ResourceLocation ICON=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"textures/gui/subordinate_tab.png");
    private static final Map<UUID,SubordinateViewPayload> VIEW=new HashMap<>();
    private static final Map<UUID,Long> QUERIED=new HashMap<>();
    private static Button nativeButton;private static UUID nativeActor;private static Screen nativeHost;private static boolean cinematicRegistered;private static UUID cinematicActor;private static long cinematicFrame;private static Object lastLevel;
    private SubordinateUi(){}
    @EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Setup{
        @SubscribeEvent public static void init(FMLClientSetupEvent e){e.enqueueWork(()->{SubordinateViewPayload.setReceiver(SubordinateUi::receive);installCinematic();});}
    }
    private static void receive(SubordinateViewPayload view){
        VIEW.put(view.actor(),view);
        if(nativeButton!=null&&nativeHost==Minecraft.getInstance().screen&&view.actor().equals(nativeActor))
            nativeButton.visible=view.authorized()&&!cinematicShowing(view.actor());
        if(Minecraft.getInstance().screen instanceof Page page&&page.actor.equals(view.actor()))page.update(view);
    }
    private static void query(UUID actor,boolean force){
        Object level=Minecraft.getInstance().level;
        if(lastLevel!=level){VIEW.clear();QUERIED.clear();lastLevel=level;}
        if(actor==null||level==null)return;
        long now=System.currentTimeMillis();
        if(!force&&now-QUERIED.getOrDefault(actor,0L)<1500)return;
        if(VIEW.size()>32){VIEW.clear();QUERIED.clear();}
        QUERIED.put(actor,now);send(actor,"view",BlockPos.ZERO,BlockPos.ZERO,0);
    }
    private static void send(UUID actor,String action,BlockPos hut,BlockPos ore,int id){
        PacketDistributor.sendToServer(new SubordinateUiPayload(actor,action,hut,ore,id));
    }
    private static boolean cinematicShowing(UUID id){return cinematicRegistered&&id.equals(cinematicActor)&&System.nanoTime()-cinematicFrame<500_000_000L;}
    private static boolean allowed(UUID id){return VIEW.containsKey(id)&&VIEW.get(id).authorized();}
    private static void open(Screen host,UUID actor){
        if(!allowed(actor))return;
        Page page=new Page(host,actor,VIEW.get(actor));
        if(cinematicRegistered){
            try{
                Class<?> messages=Class.forName("dev.otectus.mcaconversations.client.dialogue.ClientChoiceMessages");
                messages.getMethod("registerChildScreen",Object.class,UUID.class).invoke(null,page,actor);
                page.cinematicChild=true;
            }catch(ReflectiveOperationException|LinkageError|RuntimeException e){
                if(cinematicShowing(actor))return; // do not break an active native conversation claim
            }
        }
        Minecraft.getInstance().setScreen(page);
    }
    /** Exact MCA 7.7.36-beta.3 private villager field verified. No mixin applied to unrelated screens. */
    private static UUID nativeTarget(Screen screen){
        try{
            if(!NATIVE.equals(screen.getClass().getName()))return null;
            var f=screen.getClass().getDeclaredField("villager");f.setAccessible(true);
            Object o=f.get(screen);return o instanceof Entity e?e.getUUID():null;
        }catch(ReflectiveOperationException|RuntimeException ex){return null;}
    }
    @EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID,value=Dist.CLIENT)
    public static final class NativeScreen{
        @SubscribeEvent public static void init(ScreenEvent.Init.Post e){
            Screen screen=e.getScreen();UUID actor=nativeTarget(screen);
            nativeHost=null;nativeActor=null;nativeButton=null;
            // When Conversations supplies the native header, avoid a duplicate MCA button.
            if(actor==null)return;
            nativeHost=screen;nativeActor=actor;
            nativeButton=Button.builder(Component.literal("Subordinate"),b->open(screen,actor))
                .bounds(Math.max(4,screen.width-106),8,102,20).build();
            nativeButton.visible=false;e.addListener(nativeButton);query(actor,true);
        }
        @SubscribeEvent public static void render(ScreenEvent.Render.Pre e){
            if(nativeButton!=null&&nativeHost==e.getScreen()&&nativeActor!=null){
                query(nativeActor,false);
                nativeButton.visible=allowed(nativeActor)&&!cinematicShowing(nativeActor);
            }
        }
    }
    private static UUID contextActor(Object ctx){
        try{
            if(Boolean.TRUE.equals(ctx.getClass().getMethod("inGroupConversation").invoke(ctx)))return null;
            Object id=ctx.getClass().getMethod("villagerId").invoke(ctx);
            return id instanceof UUID u?u:null;
        }catch(ReflectiveOperationException|RuntimeException e){return null;}
    }
    private static void installCinematic(){
        if(!ModList.get().isLoaded("mcaconversations"))return;
        try{
            Class<?> api=Class.forName(API+"McaConversationsApi");
            if(!Integer.valueOf(1).equals(api.getMethod("apiVersion").invoke(null)))return;
            Class<?> spi=Class.forName(API+"spi.CinematicGuiExtensionSpi");
            Class<?> spec=Class.forName(API+"model.CinematicHeaderActionSpec");
            Object action=spec.getMethod("simple",ResourceLocation.class,Component.class,ResourceLocation.class,boolean.class,int.class)
                .invoke(null,ID,Component.literal("Subordinate"),ICON,false,85);
            Object ext=Proxy.newProxyInstance(spi.getClassLoader(),new Class<?>[]{spi},(proxy,m,args)->switch(m.getName()){
                case "id"->ID;
                case "headerActions"->{UUID id=contextActor(args[0]);cinematicActor=id;cinematicFrame=System.nanoTime();query(id,false);yield id!=null&&allowed(id)?List.of(action):List.of();}
                case "invokeHeaderAction"->{UUID id=contextActor(args[1]);boolean ok=ID.equals(args[0])&&id!=null&&allowed(id);if(ok)open(Minecraft.getInstance().screen,id);yield ok;}
                case "hashCode"->System.identityHashCode(proxy);
                case "equals"->proxy==args[0];
                case "toString"->"Hearthwright subordinate tab";
                default->m.isDefault()?java.lang.reflect.InvocationHandler.invokeDefault(proxy,m,args):null;
            });
            Object registry=api.getMethod("extensions").invoke(null);
            registry.getClass().getMethod("registerCinematicGuiExtension",spi).invoke(registry,ext);
            cinematicRegistered=true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            TensuraHearthwrightMod.LOGGER.warn("Could not register Conversations subordinate tab; retaining native MCA fallback.",ex);
        }
    }
    private static final class Page extends Screen{
        final Screen parent;final UUID actor;SubordinateViewPayload view;
        EditBox hut,ore,order;String hutText="",oreText="",orderText="";int orderPage;boolean workTab,cinematicChild;
        Page(Screen parent,UUID actor,SubordinateViewPayload view){super(Component.literal("Subordinate"));this.parent=parent;this.actor=actor;this.view=view;}
        void update(SubordinateViewPayload newView){
            if(!newView.authorized()){onClose();return;}
            remember();view=newView;rebuildWidgets();
        }
        private void remember(){if(hut!=null)hutText=hut.getValue();if(ore!=null)oreText=ore.getValue();if(order!=null)orderText=order.getValue();}
        private BlockPos coords(EditBox box){
            try{String[] a=box.getValue().trim().split("[ ,]+");if(a.length!=3)return null;int x=Integer.parseInt(a[0]),y=Integer.parseInt(a[1]),z=Integer.parseInt(a[2]);if(Math.abs((long)x)>30000000L||Math.abs((long)z)>30000000L||y< -2048||y>2047)return null;return new BlockPos(x,y,z);}
            catch(NumberFormatException e){return null;}
        }
        private int orderId(){try{return Integer.parseInt(order.getValue());}catch(NumberFormatException e){return 0;}}
        private void act(String action){
            remember();BlockPos h=hut==null?null:coords(hut),o=ore==null?null:coords(ore);
            if(Set.of("builder","builder_auto","miner","guard","farmer","forester","fisher").contains(action)&&(h==null||("miner".equals(action)&&o==null))){
                view=new SubordinateViewPayload(actor,true,view.colony(),"Enter loaded workplace X Y Z and ore X Y Z for mining.",view.orders());return;
            }
            // Inventory native menu replaces the tab. Don't race it by reopening the parent.
            send(actor,action,h==null?BlockPos.ZERO:h,o==null?BlockPos.ZERO:o,order==null?0:orderId());
        }
        private Button add(String name,int x,int y,int w,Runnable action){return addRenderableWidget(Button.builder(Component.literal(name),b->action.run()).bounds(x,y,w,20).build());}
        @Override protected void init(){
            int w=Math.min(340,width-16),x=(width-w)/2,y=height<255?5:15,b=(w-8)/3;
            if(!workTab||!view.colony()){
                add("Follow",x,y+28,b,()->act("follow"));add("Wait",x+b+4,y+28,b,()->act("stay"));add("Protect",x+2*(b+4),y+28,b,()->act("protect"));
                add("Inventory",x,y+52,b,()->act("inventory"));add("Free",x+b+4,y+52,b,()->act("free"));add("Back",x+2*(b+4),y+52,b,this::onClose);
                if(view.colony())add("MineColonies work",x,y+76,w,()->{remember();workTab=true;rebuildWidgets();send(actor,"work_view",BlockPos.ZERO,BlockPos.ZERO,0);});
                return;
            }
            // Compact separate section under the same tab, preserving room for native GUI scale.
            add("Orders",x,y+24,b,()->{remember();workTab=false;rebuildWidgets();});
            add("Release job",x+b+4,y+24,b,()->act("release_work"));
            add("Refresh",x+2*(b+4),y+24,b,()->send(actor,"work_view",BlockPos.ZERO,BlockPos.ZERO,0));
            // Native work-order controls. Coordinates are explicit because a worker may have multiple valid huts.
            hut=new EditBox(font,x,y+49,w-76,18,Component.literal("Workplace X Y Z"));hut.setHint(Component.literal("Workplace X Y Z"));hut.setValue(hutText);addRenderableWidget(hut);
            order=new EditBox(font,x+w-72,y+49,72,18,Component.literal("Order #"));order.setHint(Component.literal("Order #"));order.setValue(orderText);addRenderableWidget(order);
            ore=new EditBox(font,x,y+70,w,18,Component.literal("Ore X Y Z (miner)"));ore.setHint(Component.literal("Ore X Y Z (miner)"));ore.setValue(oreText);addRenderableWidget(ore);
            add("Build",x,y+91,b,()->act("builder"));add("Auto-build",x+b+4,y+91,b,()->act("builder_auto"));add("Mine",x+2*(b+4),y+91,b,()->act("miner"));
            add("Farm",x,y+113,b,()->act("farmer"));add("Forester",x+b+4,y+113,b,()->act("forester"));add("Fish",x+2*(b+4),y+113,b,()->act("fisher"));
            add("Guard",x,y+135,b,()->act("guard"));add("Back",x+b+4,y+135,b,()->{remember();workTab=false;rebuildWidgets();});
            if(height>=200&&!view.orders().isEmpty()){
                int index=Math.min(orderPage,view.orders().size()-1);var o=view.orders().get(index);
                Button choice=add("#"+o.id()+" "+o.kind()+" "+o.position().toShortString()+(o.claimed()?" (claimed)":""),x,y+157,w-48,()->{order.setValue(Integer.toString(o.id()));orderText=order.getValue();});
                choice.active=!o.claimed();add("<",x+w-44,y+157,20,()->{remember();orderPage=Math.max(0,orderPage-1);rebuildWidgets();});add(">",x+w-22,y+157,20,()->{remember();orderPage=Math.min(view.orders().size()-1,orderPage+1);rebuildWidgets();});
            }
        }
        @Override public void render(GuiGraphics g,int mx,int my,float delta){
            renderBackground(g,mx,my,delta);int w=Math.min(340,width-16),x=(width-w)/2,y=height<255?5:15;
            g.fill(x-4,y-4,x+w+4,Math.min(height-2,y+(workTab&&view.colony()?192:119)),0xee19131f);
            g.drawCenteredString(font,workTab&&view.colony()?Component.literal("Subordinate · MineColonies"):title,width/2,y+5,0xffe8dcf5);
            g.drawString(font,font.plainSubstrByWidth(view.status(),w),x,Math.min(height-10,y+(workTab&&view.colony()?182:101)),0xffebd6ac);
            super.render(g,mx,my,delta);
        }
        @Override public void onClose(){
            Minecraft.getInstance().setScreen(parent);
            if(cinematicChild)try{
                Class.forName("dev.otectus.mcaconversations.client.dialogue.ClientChoiceMessages").getMethod("unregisterChildScreen",Object.class).invoke(null,this);
            }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){}
        }
        @Override public boolean isPauseScreen(){return false;}
    }
}
