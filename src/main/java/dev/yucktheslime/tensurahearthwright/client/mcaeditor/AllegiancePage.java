package dev.yucktheslime.tensurahearthwright.client.mcaeditor;

import dev.yucktheslime.tensurahearthwright.mcaeditor.*;
import dev.yucktheslime.tensurahearthwright.modules.nemesis.NemesisRank;
import dev.yucktheslime.tensurahearthwright.network.AllegianceEditorPayload;
import net.conczin.mca.client.gui.VillagerEditorScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.Consumer;

/** One page within the native editor; private response belongs only to this currently open page. */
public final class AllegiancePage {
    public static final String PAGE_ID="tensura_allegiance";
    private static final int ROW=22, HEIGHT=20, MAX_WIDTH=175;
    private static WeakReference<AllegiancePage> current=new WeakReference<>(null);
    private final VillagerEditorScreen screen;private final UUID target;private final boolean self;
    private UUID request=AllegianceEditorPayload.NONE;
    private AllegianceEditorPayload data;
    private Runnable rebuild;
    private boolean active,waiting;
    private String selection="";
    private NemesisRank rank=NemesisRank.FOLLOWER;
    private int scroll;
    private RowWindow window=RowWindow.of(0,1,0);
    public AllegiancePage(VillagerEditorScreen screen,UUID target,UUID player){this.screen=screen;this.target=target;self=target.equals(player);}
    private boolean available(){var p=Minecraft.getInstance().player;return !self&&p!=null&&VillagerEditAccess.holdsEditor(p);}
    public String[] withTab(String[] pages){
        if(!available()||Arrays.asList(pages).contains(PAGE_ID))return pages;
        String[] more=Arrays.copyOf(pages,pages.length+1);more[pages.length]=PAGE_ID;return more;
    }
    private void send(String action,String faction,String rank,UUID token){
        PacketDistributor.sendToServer(new AllegianceEditorPayload.Ask(target,request,token,action,faction,rank));
    }
    public void afterPageBuilt(String page,Consumer<AbstractWidget> add,Runnable refresh){
        if(!PAGE_ID.equals(page)){
            if(active){send("close","","",AllegianceEditorPayload.NONE);active=false;data=null;waiting=false;}
            return;
        }
        rebuild=refresh;
        if(!available()){data=null;active=false;note(add,top(),"hold");return;}
        if(!active){active=true;request=UUID.randomUUID();data=null;selection="";scroll=0;waiting=true;current=new WeakReference<>(this);send("open","","",AllegianceEditorPayload.NONE);}
        build(add);
    }
    public static void receive(AllegianceEditorPayload payload){
        AllegiancePage page=current.get();
        if(page==null||!page.active||Minecraft.getInstance().screen!=page.screen||!page.available()
            ||!page.target.equals(payload.target())||!page.request.equals(payload.request()))return;
        page.waiting=false;page.data=payload;
        if(!payload.allowed()){page.selection="";}
        else {
            if(page.selection.isEmpty()||payload.rows().stream().noneMatch(r->r.id().equals(page.selection)))page.selection=payload.current();
            NemesisRank r=NemesisRank.fromString(payload.rank());if(r!=NemesisRank.NONE)page.rank=r;
        }
        if(page.rebuild!=null)page.rebuild.run();
    }
    private void build(Consumer<AbstractWidget> add){
        window=RowWindow.of(0,1,0);
        if(data==null){note(add,top(),"loading");return;}
        if(!data.allowed()){note(add,top(),"denied");button(add,left(),top()+ROW,width(),text("refresh"),true,b->refresh());return;}
        Component currentLabel=data.current().isEmpty()?text("none"):Component.literal(data.rows().stream().filter(r->r.id().equals(data.current())).map(AllegianceEditorPayload.Row::name).findFirst().orElse(data.current()));
        add.accept(new MultiLineTextWidget(left(),top(),text("current",currentLabel,text("rank."+data.rank())),Minecraft.getInstance().font).setMaxWidth(width()));
        int y=top()+2*ROW,rankY=bottom()-2*ROW;
        window=RowWindow.of(data.rows().size(),Math.max(1,(rankY-y)/ROW),scroll);scroll=window.first();
        for(var row:data.rows().subList(window.first(),window.first()+window.count())){
            boolean selected=row.id().equals(selection);
            Component label=Component.literal((selected?"> ":"")+row.name());
            Button b=Button.builder(label,v->{selection=row.id();rebuild.run();}).bounds(left(),y,width(),HEIGHT)
                .tooltip(Tooltip.create(text("row_hint",row.id(),text("state."+row.state())))).build();
            b.active=!waiting;add.accept(b);y+=ROW;
        }
        if(window.scrolls()){
            int half=width()/2;button(add,left(),y,half,text("up"),!waiting&&window.canScroll(-1),b->step(-1));
            button(add,left()+half,y,width()-half,text("down"),!waiting&&window.canScroll(1),b->step(1));
        }
        button(add,left(),rankY,width(),text("rank",text("rank."+rank.getSerializedName())),!waiting&&!data.owner(),b->{
            NemesisRank[] ranks=NemesisRank.values();rank=ranks[(rank.ordinal()% (ranks.length-1))+1];rebuild.run();
        });
        var chosen=data.rows().stream().filter(r->r.id().equals(selection)).findFirst();
        int third=width()/3;
        button(add,left(),bottom()-HEIGHT,third,text("join"),!waiting&&!data.owner()&&chosen.isPresent(),b->act("join"));
        button(add,left()+third,bottom()-HEIGHT,third,text("leave"),!waiting&&!data.owner()&&!data.current().isEmpty(),b->act("leave"));
        boolean claim=chosen.isPresent()&&chosen.get().state()!=1&&!data.owner()&&(data.current().isEmpty()||data.current().equals(selection));
        button(add,left()+2*third,bottom()-HEIGHT,width()-2*third,text("leader"),!waiting&&claim,b->act("claim"));
    }
    private void refresh(){request=UUID.randomUUID();data=null;waiting=true;send("open","","",AllegianceEditorPayload.NONE);rebuild.run();}
    private void act(String action){if(waiting||data==null||!data.allowed()||!available())return;waiting=true;send(action,selection,rank.getSerializedName(),data.token());rebuild.run();}
    private void step(int step){if(window.canScroll(step)){scroll=window.first()+step;rebuild.run();}}
    public boolean wheel(double x,double y,double amount){if(!active||waiting||amount==0||x<left()||x>left()+width()||y<top()||y>bottom())return false;int step=amount>0?-1:1;if(!window.canScroll(step))return false;step(step);return true;}
    private static Component text(String key,Object...args){return Component.translatable("gui.tensura_hearthwright.allegiance_editor."+key,args);}
    private void note(Consumer<AbstractWidget> add,int y,String key){add.accept(new MultiLineTextWidget(left(),y,text(key),Minecraft.getInstance().font).setMaxWidth(width()));}
    private static void button(Consumer<AbstractWidget> add,int x,int y,int w,Component label,boolean enabled,Button.OnPress press){Button b=Button.builder(label,press).bounds(x,y,w,HEIGHT).build();b.active=enabled;add.accept(b);}
    private int left(){return screen.width/2;}private int width(){return Math.min(MAX_WIDTH,screen.width/2-4);}
    private int top(){return screen.height/2-80;}private int bottom(){return Math.min(screen.height/2+118,screen.height-2);}
}
