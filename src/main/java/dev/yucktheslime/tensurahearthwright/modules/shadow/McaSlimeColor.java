package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.data.RaceColorLock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import javax.imageio.ImageIO;

/** Native, committed MCA Villager hair maps once to one of the existing 18 cosmetic slime swatches.
 * No client-selected ownership value or second shadow roll. Natural hair uses the pinned MCA
 * colormap, not a heuristic; rainbow has no stable color and uses the ordinary picker. */
public final class McaSlimeColor {
    private McaSlimeColor(){}
    public static final int PICKER=-1;
    private static final int NATURAL=0xff000000;
    public static int nearest(int rgb){
        int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;
        if(Math.max(r,Math.max(g,b))<=46 && Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))<=18)return ShadowRules.BLACK;
        int[] palette=new int[RaceColorLock.tensuraSlimes()];
        for(int i=0;i<palette.length;i++)palette[i]=RaceColorLock.tensuraSlime(i);
        int match=RaceColorLock.nearest(palette,rgb);
        for(int i=0;i<palette.length;i++)if(palette[i]==match)return i;
        return PICKER;
    }
    /** PlayerModel ids are native MCA enum ordinals: VILLAGER=0, PLAYER=1, VANILLA=2. */
    public static int committed(CompoundTag data){
        if(data==null||!data.contains("PlayerModel",Tag.TAG_ANY_NUMERIC)||data.getInt("PlayerModel")!=0)return PICKER;
        if(data.getCompound("Traits").contains("mca:rainbow"))return PICKER;
        if(data.contains("HairColor",Tag.TAG_ANY_NUMERIC)){
            int dye=data.getInt("HairColor");
            if(dye!=NATURAL)return nearest(dye);
        }
        if(!data.contains("GeneEumelanin",Tag.TAG_ANY_NUMERIC)||!data.contains("GenePheomelanin",Tag.TAG_ANY_NUMERIC))return PICKER;
        float e=data.getFloat("GeneEumelanin"),p=data.getFloat("GenePheomelanin");
        if(!Float.isFinite(e)||!Float.isFinite(p))return PICKER;
        boolean albino=data.getCompound("Traits").contains("mca:albinism");
        float k=albino?.1f:1f;
        return natural(e*k,p*k);
    }
    private static int natural(float e,float p){
        BufferedImage palette=NativeHair.PALETTE;
        if(palette==null)return PICKER;
        // Exact square native ColorPalette.HAIR sampling: x=pheomelanin, y=eumelanin.
        int x=(int)Math.floor(Math.max(0,Math.min(1,p))*(palette.getWidth()-1));
        int y=(int)Math.floor(Math.max(0,Math.min(1,e))*(palette.getHeight()-1));
        return nearest(palette.getRGB(x,y));
    }
    private static final class NativeHair {
        private static final BufferedImage PALETTE=load();
        private static BufferedImage load(){
            try(InputStream in=net.conczin.mca.MCA.class.getClassLoader().getResourceAsStream("assets/mca/textures/colormap/villager_hair.png")){
                return in==null?null:ImageIO.read(in);
            }catch(Exception|LinkageError ignored){return null;}
        }
    }
}
