package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.conczin.mca.client.resources.EyeTextureLayers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import java.util.Map;
import java.util.LinkedHashMap;

/** Exactly the native selected eye layer mask, never another eye shape or altered saved dye.
 * Ordinary lich has black sclera and iris; elder blue iris; king emissive green iris. */
public final class LichEyeClient {
    private LichEyeClient(){}
    private enum Style { BLACK, BLUE, GREEN }
    private record Key(ResourceLocation nativeLayer,Style style){}
    private static final Map<Key,ResourceLocation> CACHE=new LinkedHashMap<>(32,.75f,true);
    private static final Map<ResourceLocation,Boolean> IRIS_EMPTY=new LinkedHashMap<>(32,.75f,true);
    private static final String PREFIX="dynamic/lich/eye/";
    private static Style style(LivingEntity e){
        String race=UndeadVisuals.raceId(e);
        if(race==null)return null;
        return switch(race){
            case "ascension:lich" -> Style.BLACK;
            case "ascension:elder_lich" -> Style.BLUE;
            case "ascension:lich_king" -> Style.GREEN;
            default -> null;
        };
    }
    public static boolean colored(LivingEntity entity){
        Style style=style(entity);return style==Style.BLUE||style==Style.GREEN;
    }
    /** Native dot-only faces can put every eye pixel in DETAILS, with no separate iris.
     * Color those existing occupied dots, rather than inventing or resizing an iris. */
    public static boolean emptyNativeIris(ResourceLocation nativeIris){
        if(nativeIris==null||!nativeIris.getNamespace().equals("mca")||!nativeIris.getPath().startsWith("dynamic/eye/"))return false;
        Boolean known=IRIS_EMPTY.get(nativeIris);if(known!=null)return known;
        var manager=Minecraft.getInstance().getTextureManager();
        if(!(manager.getTexture(nativeIris) instanceof DynamicTexture tex)||tex.getPixels()==null)return false;
        NativeImage pixels=tex.getPixels();boolean empty=true;
        for(int y=0;y<pixels.getHeight()&&empty;y++)for(int x=0;x<pixels.getWidth();x++)
            if((pixels.getPixelRGBA(x,y)>>>24)!=0){empty=false;break;}
        IRIS_EMPTY.put(nativeIris,empty);
        if(IRIS_EMPTY.size()>192){var it=IRIS_EMPTY.keySet().iterator();it.next();it.remove();}
        return empty;
    }
    public static ResourceLocation layer(ResourceLocation nativeLayer,LivingEntity entity,EyeTextureLayers.Layer layer,boolean dotFallback){
        Style style=style(entity);
        if(nativeLayer==null||style==null||style!=Style.BLACK&&layer!=EyeTextureLayers.Layer.IRIS&&!(layer==EyeTextureLayers.Layer.DETAILS&&dotFallback))return nativeLayer;
        if(!nativeLayer.getNamespace().equals("mca")||!nativeLayer.getPath().startsWith("dynamic/eye/"))return nativeLayer;
        var key=new Key(nativeLayer,style);var cached=CACHE.get(key);if(cached!=null)return cached;
        var manager=Minecraft.getInstance().getTextureManager();
        if(!(manager.getTexture(nativeLayer) instanceof DynamicTexture tex)||tex.getPixels()==null)return nativeLayer;
        NativeImage source=tex.getPixels();int w=source.getWidth(),h=source.getHeight();
        NativeImage result=new NativeImage(w,h,true);
        try{
            int xMin=w,xMax=-1;
            for(int y=0;y<h;y++)for(int x=0;x<w;x++)if((source.getPixelRGBA(x,y)>>>24)!=0){xMin=Math.min(xMin,x);xMax=Math.max(xMax,x);}
            if(xMax>=0){
                boolean full=nativeLayer.getPath().contains("/full/");
                int split=full?xMin+(xMax-xMin+1)/2:w;
                paintEye(source,result,style,0,split);
                if(full)paintEye(source,result,style,split,w);
            }
            var id=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright",PREFIX+style.name().toLowerCase(java.util.Locale.ROOT)+"/"+
                nativeLayer.getPath().substring("dynamic/eye/".length()));
            manager.register(id,new DynamicTexture(result));CACHE.put(key,id);
            if(CACHE.size()>192){var it=CACHE.entrySet().iterator();var old=it.next();it.remove();manager.release(old.getValue());}
            return id;
        }catch(RuntimeException failure){result.close();return nativeLayer;}
    }
    private static void paintEye(NativeImage source,NativeImage out,Style style,int begin,int end){
        int h=source.getHeight(),top=h,bottom=-1,count=0;
        for(int y=0;y<h;y++)for(int x=begin;x<end;x++)if((source.getPixelRGBA(x,y)>>>24)!=0){top=Math.min(top,y);bottom=Math.max(bottom,y);count++;}
        if(count==0)return;
        int core=style==Style.BLUE?0xd7fcff:0xe1ffe8;
        int edge=style==Style.BLUE?0x20b5ec:0x13d34b;
        int single=style==Style.BLUE?0x78e5ff:0x69ff89;
        for(int y=top;y<=bottom;y++)for(int x=begin;x<end;x++){
            int a=source.getPixelRGBA(x,y)&0xff000000;if(a==0)continue;
            int rgb=style==Style.BLACK?0:(top==bottom?single:blend(core,edge,(y-top)/(float)(bottom-top)));
            int abgr=((rgb&255)<<16)|(rgb&0xff00)|((rgb>>16)&255);
            out.setPixelRGBA(x,y,a|abgr);
        }
    }
    private static int blend(int a,int b,float t){
        int r=Math.round((a>>16&255)*(1-t)+(b>>16&255)*t);
        int g=Math.round((a>>8&255)*(1-t)+(b>>8&255)*t);
        int bl=Math.round((a&255)*(1-t)+(b&255)*t);
        return r<<16|g<<8|bl;
    }
    private static boolean ours(ResourceLocation path){return path!=null&&path.getNamespace().equals("tensura_hearthwright")&&path.getPath().startsWith(PREFIX);}
    public static int tint(ResourceLocation path,int original){return ours(path)?0xffffffff:original;}
    public static int light(ResourceLocation path,int original){return ours(path)&&(path.getPath().startsWith(PREFIX+"green/")||path.getPath().startsWith(PREFIX+"blue/"))?LightTexture.FULL_BRIGHT:original;}
    public static void clear(){
        var manager=Minecraft.getInstance().getTextureManager();
        for(var path:CACHE.values())manager.release(path);
        CACHE.clear();IRIS_EMPTY.clear();
    }
}
