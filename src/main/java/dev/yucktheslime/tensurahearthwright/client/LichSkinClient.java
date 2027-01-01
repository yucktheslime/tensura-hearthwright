package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import java.util.Map;
import java.util.LinkedHashMap;

/** Native MCA skin-only desaturation. No body, clothing, hair, eye, saved-dye or geometry changes. */
public final class LichSkinClient {
    private LichSkinClient(){}
    private static final Map<ResourceLocation,ResourceLocation> CACHE=new LinkedHashMap<>(16,.75f,true);
    public static boolean active(LivingEntity e){
        return dev.yucktheslime.tensurahearthwright.data.UndeadAppearance.lich(UndeadVisuals.raceId(e));
    }
    public static int tint(LivingEntity entity,int original){
        if(!active(entity))return original;
        // Preserve the native user's chosen luminance, strip warm/blood saturation.
        int r=original>>16&255,g=original>>8&255,b=original&255;
        int y=(r*54+g*183+b*19+128)>>8;
        int nr,ng,nb;
        if(y>=165){nr=clamp(y-8);ng=clamp(y);nb=clamp(y+4);}
        else{nr=clamp(y+3);ng=clamp(y+1);nb=clamp(y-6);}
        return (original&0xff000000)|(nr<<16)|(ng<<8)|nb;
    }
    private static int clamp(int n){return Math.max(0,Math.min(255,n));}
    public static ResourceLocation skin(LivingEntity e,ResourceLocation original){
        if(original==null||!active(e))return original;
        ResourceLocation cached=CACHE.get(original);if(cached!=null)return cached;
        var mc=Minecraft.getInstance();
        NativeImage pixels=null;boolean owned=false;
        try{
            var resource=mc.getResourceManager().getResource(original);
            if(resource.isPresent()){try(var in=resource.get().open()){pixels=NativeImage.read(in);owned=true;}}
            else if(mc.getTextureManager().getTexture(original) instanceof DynamicTexture tex)pixels=tex.getPixels();
            if(pixels==null)return original;
            int w=pixels.getWidth(),h=pixels.getHeight();if(w<1||h<1||w>256||h>256)return original;
            NativeImage output=new NativeImage(w,h,true);
            try {
                for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                    int c=pixels.getPixelRGBA(x,y),a=c&0xff000000;if(a==0)continue;
                    int r=c&255,g=c>>8&255,b=c>>16&255;
                    // Exact selected texture alpha and its native shading, without pink cheek/limb pixels.
                    int v=(r*54+g*183+b*19+128)>>8;
                    output.setPixelRGBA(x,y,a|(v<<16)|(v<<8)|v);
                }
                var id=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","dynamic/lich/skin/"+original.getNamespace()+"/"+original.getPath());
                mc.getTextureManager().register(id,new DynamicTexture(output));CACHE.put(original,id);
                if(CACHE.size()>64){var it=CACHE.entrySet().iterator();var old=it.next();it.remove();mc.getTextureManager().release(old.getValue());}
                return id;
            }catch(RuntimeException failed){output.close();return original;}
        }catch(java.io.IOException|RuntimeException ignored){return original;}
        finally{if(owned&&pixels!=null)pixels.close();}
    }
    public static boolean registered(ResourceLocation id){return id!=null&&id.getNamespace().equals("tensura_hearthwright")&&id.getPath().startsWith("dynamic/lich/skin/")&&CACHE.containsValue(id);}
    public static void clear(){
        var manager=Minecraft.getInstance().getTextureManager();
        for(var path:CACHE.values())manager.release(path);CACHE.clear();
    }
}
