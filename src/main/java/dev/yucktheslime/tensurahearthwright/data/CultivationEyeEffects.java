package dev.yucktheslime.tensurahearthwright.data;

import java.util.List;

/** Independent iris effect, never a face shape replacement. The natural face and eye dye stay native. */
public final class CultivationEyeEffects {
    private CultivationEyeEffects(){}
    public record Style(String id,String label,boolean bright){}
    public static final List<Style> STYLES=List.of(
        new Style("none","Natural",false), new Style("luminous","Luminous",true),
        new Style("meridian","Meridian",false), new Style("sigil","Sigil",false),
        new Style("celestial","Celestial",true), new Style("void","Void",false),
        new Style("shadow","Shadow",false));
    public static boolean supports(String race,boolean humanoid) {
        return humanoid&&race!=null&&CultivationAppearance.ids().contains(race);
    }
    public static boolean valid(String id){return STYLES.stream().anyMatch(s->s.id.equals(id));}
    public static Style style(String id){return STYLES.stream().filter(s->s.id.equals(id)).findFirst().orElse(STYLES.get(0));}
    public static String cycle(String id,int direction){return STYLES.get(Math.floorMod(STYLES.indexOf(style(id))+direction,STYLES.size())).id;}
    /** Exact same occupied-pixel alpha. Grayscale brightness is multiplied by the native iris dye later.
     * Single-pixel iris styles reduce to different luminance; larger styles get subtle, bounded patterns.
     * Coordinates are relative to the chosen native iris bounds and use mirrored eye-local x. */
    public static int effectPixel(String id,int argb,int x,int y,int width,int height){
        if((argb>>>24)==0||"none".equals(id))return argb;
        int delta=switch(id){
            case "luminous" -> 72;
            case "meridian" -> x==width/2?70:-22;
            case "sigil" -> ((x+y)&1)==0?42:-28;
            case "celestial" -> y==0?92:20;
            case "void" -> -70;
            case "shadow" -> y==height-1?-58:-30;
            default -> 0;
        };
        // Retain alpha and hue proportions instead of painting solid new pupil colors.
        int r=clamp(((argb>>>16)&255)+delta),g=clamp(((argb>>>8)&255)+delta),b=clamp((argb&255)+delta);
        return (argb&0xff000000)|(r<<16)|(g<<8)|b;
    }
    /** Transform a pre-separated native iris mask. Never writes to an unoccupied pixel.
     * FULL is split into eye-local bounds; LEFT/RIGHT remain exact single-eye bounds. */
    public static int[] transformMask(String id,int[] source,int width,int height,boolean full){
        if(width<1||height<1||source.length!=(long)width*height)throw new IllegalArgumentException("iris dimensions");
        int[] out=source.clone();
        if("none".equals(id)||!valid(id))return out;
        int min=width,max=-1;
        for(int y=0;y<height;y++)for(int x=0;x<width;x++)
            if((source[y*width+x]>>>24)!=0){min=Math.min(min,x);max=Math.max(max,x);}
        if(max<0)return out;
        int split=full?min+(max-min+1)/2:width;
        transformEye(id,source,out,width,height,0,split,false);
        if(full)transformEye(id,source,out,width,height,split,width,true);
        return out;
    }
    private static void transformEye(String id,int[] src,int[] dst,int w,int h,int start,int end,boolean mirror){
        int x0=end,x1=-1,y0=h,y1=-1;
        for(int y=0;y<h;y++)for(int x=start;x<end;x++)if((src[y*w+x]>>>24)!=0){
            x0=Math.min(x0,x);x1=Math.max(x1,x);y0=Math.min(y0,y);y1=Math.max(y1,y);
        }
        if(x1<0)return;
        for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){
            int i=y*w+x,p=src[i];if((p>>>24)==0)continue;
            dst[i]=effectPixel(id,p,mirror?x1-x:x-x0,y-y0,x1-x0+1,y1-y0+1);
        }
    }
    private static int clamp(int value){return Math.max(0,Math.min(255,value));}
}
