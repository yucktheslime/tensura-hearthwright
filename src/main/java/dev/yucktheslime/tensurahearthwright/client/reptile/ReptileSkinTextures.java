package dev.yucktheslime.tensurahearthwright.client.reptile;

import com.mojang.blaze3d.platform.NativeImage;
import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import java.util.LinkedHashMap;
import java.util.Map;

/** Applies actual reptilian skin texture, not an accessory floating above clothing. */
public final class ReptileSkinTextures{
    private ReptileSkinTextures(){}
    private static final String NS="tensura_hearthwright",PREFIX="dynamic/reptile_limbs/";
    private record Key(ResourceLocation original,int scale,int dye,String pattern){}
    private static final Map<Key,ResourceLocation> CACHE=new LinkedHashMap<>(32,.75f,true);
    private static int serial;
    public static ResourceLocation fullTexture(String pattern){return ResourceLocation.fromNamespaceAndPath(NS,"textures/entity/races/reptile/"+pattern+".png");}
    public static boolean registered(ResourceLocation id){return id!=null&&NS.equals(id.getNamespace())&&id.getPath().startsWith(PREFIX)&&CACHE.containsValue(id);}
    public static ResourceLocation skin(LivingEntity e,ResourceLocation original){
        var look=ReptileVisuals.look(e);
        if(look.kind()==ReptileVisuals.Kind.FULL_REPTILE)return fullTexture(look.pattern());
        if(look.kind()!=ReptileVisuals.Kind.HUMAN_DRAGONEWT||original==null)return original;
        int dye=McaModularAppearanceBridge.skinDye(e)&0xffffff;if(dye==0)dye=0xffffff;
        Minecraft mc=Minecraft.getInstance();Key key=new Key(original,look.rgb(),dye,look.pattern());
        ResourceLocation found=CACHE.get(key);if(found!=null&&mc.getTextureManager().getTexture(found) instanceof DynamicTexture tex&&tex.getPixels()!=null)return found;
        try{
            var res=mc.getResourceManager().getResource(original);if(res.isEmpty())return original;
            NativeImage src;try(var in=res.get().open()){src=NativeImage.read(in);}
            if(src.getWidth()!=64||src.getHeight()!=64){src.close();return original;}
            // Four standard humanoid limb UV shells; only distal 8 pixels are scaled.
            int[][] uv={{40,16},{32,48},{0,16},{16,48}};
            for(int[] origin:uv){
                for(int y=origin[1]+8;y<origin[1]+16;y++)for(int x=origin[0];x<origin[0]+16;x++){
                    int old=src.getPixelRGBA(x,y);if((old>>>24)==0)continue;
                    // Jagged organic transition at elbow/knee, not a square cuff.
                    if(y==origin[1]+8&&((x+origin[1])%4==1||(x+origin[1])%4==2))continue;
                    int light=shade(look.pattern(),x,y);int rgb=compensate(look.rgb(),dye,light);
                    // NativeImage expects ABGR, preserve original alpha.
                    src.setPixelRGBA(x,y,(old&0xff000000)|((rgb&255)<<16)|(rgb&0xff00)|((rgb>>16)&255));
                }
            }
            ResourceLocation id=ResourceLocation.fromNamespaceAndPath(NS,PREFIX+(serial++));
            mc.getTextureManager().register(id,new DynamicTexture(src));CACHE.put(key,id);
            if(CACHE.size()>96){var first=CACHE.entrySet().iterator();var entry=first.next();first.remove();mc.getTextureManager().release(entry.getValue());}
            return id;
        }catch(Exception ignored){return original;}
    }
    // Same authored neutral tile used by the full-scaled head/body texture. Female
    // Dragonewt limbs follow the exact pattern family without changing human face or torso.
    static int shade(String pattern,int x,int y){
        int u=Math.floorMod(x+((y/3)&1)*2,4),v=Math.floorMod(y,3);
        return switch(pattern){
            case "scales_diamond" -> {
                int a=Math.floorMod(x+y,4), b=Math.floorMod(x-y,4);
                yield a==0&&b==0?185:a==0||b==0?199:a==1||b==1?230:218;
            }
            case "scales_ridged" -> v==0?190:v==1?(u==0?207:232):(u==0?201:220);
            default -> v==2&&(u==0||u==3)?194:v==0&&u==1?234:u==0?210:224;
        };
    }
    private static int compensate(int target,int dye,int shade){
        int out=0;for(int shift:new int[]{16,8,0}){
            int t=(target>>shift)&255,d=Math.max(1,(dye>>shift)&255);
            out|=Math.min(255,Math.round(t*shade/(float)d))<<shift;
        }return out;
    }
}
