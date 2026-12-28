package dev.yucktheslime.tensurahearthwright.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.data.CultivationEyeEffects;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Only transforms MCA's already-split native iris layer. The renderer still uses its own native face,
 * sclera, details, eye dyes, heterochromia, blink, model, clothing and position. */
public final class CultivationEyeClient {
    private CultivationEyeClient(){}
    private static final Map<Entity,String> PREVIEW=new WeakHashMap<>();
    private record Key(ResourceLocation source,String effect){}
    private static final Map<Key,ResourceLocation> CACHE=new LinkedHashMap<>(32,.75f,true);
    private static final String PREFIX="dynamic/cultivation/iris/";
    public static boolean eligibleRace(LivingEntity entity){
        if(entity instanceof Player p){
            var state=RaceVisualState.resolveForPlayer(p);
            return CultivationEyeEffects.supports(state.raceId(),state.humanoidForm());
        }
        if(entity==null||!McaModularAppearanceBridge.isVillagerLike(entity)||!entity.hasData(ModAttachments.DESCENDANT_TENSURA.get()))return false;
        var state=RaceVisualState.resolveForDescendant(entity,entity.getData(ModAttachments.DESCENDANT_TENSURA.get()));
        return CultivationEyeEffects.supports(state.raceId(),state.humanoidForm());
    }
    public static String saved(LivingEntity entity){
        if(entity==null||!entity.hasData(ModAttachments.CULTIVATION_EYE_EFFECT.get()))return "none";
        return CultivationEyeEffects.style(entity.getData(ModAttachments.CULTIVATION_EYE_EFFECT.get())).id();
    }
    public static void preview(Entity entity,String effect){if(entity!=null)PREVIEW.put(entity,effect);}
    public static String effect(Entity entity){
        if(entity==null||!RaceVisualHooks.isVisualsEnabled())return "none";
        String preview=PREVIEW.get(entity);
        if(preview!=null)return preview;
        if(entity instanceof Player p)return McaPlayerAppearanceGate.villagerMode(p)&&eligibleRace(p)?saved(p):"none";
        return entity instanceof LivingEntity living&&eligibleRace(living)?saved(living):"none";
    }
    public static ResourceLocation iris(ResourceLocation nativeIris,String effect){
        if(nativeIris==null||"none".equals(effect)||!CultivationEyeEffects.valid(effect))return nativeIris;
        var key=new Key(nativeIris,effect);
        ResourceLocation cached=CACHE.get(key);if(cached!=null)return cached;
        var manager=Minecraft.getInstance().getTextureManager();
        // Native source must be the actual separated iris DynamicTexture, never a whole face fallback.
        if(!nativeIris.getNamespace().equals("mca")||!nativeIris.getPath().startsWith("dynamic/eye/"))return nativeIris;
        if(!(manager.getTexture(nativeIris) instanceof DynamicTexture tex)||tex.getPixels()==null)return nativeIris;
        var image=tex.getPixels();int w=image.getWidth(),h=image.getHeight();
        int[] source=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)source[y*w+x]=image.getPixelRGBA(x,y);
        int[] result=CultivationEyeEffects.transformMask(effect,source,w,h,nativeIris.getPath().contains("/full/"));
        var transformed=new NativeImage(w,h,true);
        try{
            for(int y=0;y<h;y++)for(int x=0;x<w;x++)
                if((result[y*w+x]>>>24)!=0)transformed.setPixelRGBA(x,y,result[y*w+x]);
            var path=ResourceLocation.fromNamespaceAndPath("tensura_hearthwright",PREFIX+effect+"/"+nativeIris.getPath().substring("dynamic/eye/".length()));
            manager.register(path,new DynamicTexture(transformed));CACHE.put(key,path);
            if(CACHE.size()>256){var it=CACHE.entrySet().iterator();var old=it.next();it.remove();manager.release(old.getValue());}
            return path;
        }catch(RuntimeException failure){transformed.close();return nativeIris;}
    }
    public static int light(ResourceLocation path,int original){
        if(path==null||!path.getNamespace().equals("tensura_hearthwright")||!path.getPath().startsWith(PREFIX))return original;
        String effect=path.getPath().substring(PREFIX.length()).split("/",2)[0];
        return CultivationEyeEffects.style(effect).bright()?LightTexture.FULL_BRIGHT:original;
    }
    public static void clear(){
        var manager=Minecraft.getInstance().getTextureManager();
        for(var texture:CACHE.values())manager.release(texture);
        CACHE.clear();
    }
}
