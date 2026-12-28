package dev.yucktheslime.tensurahearthwright.modules.crossreverie;
import java.util.Arrays;

/** Pure bounded sorted disc offsets. Center first and outward by distance; the world
 * writer still uses its existing per-tick budget and per-column protection checks. */
final class CrossReverieTerrainOrder {
    private CrossReverieTerrainOrder(){}
    static int[] disc(int radius){
        if(radius<1||radius>64)throw new IllegalArgumentException("radius");
        int side=radius*2+1,count=0;
        int[] keys=new int[side*side];
        for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            int d=x*x+z*z;if(d>radius*radius)continue;
            int index=(x+radius)*side+z+radius;
            keys[count++]=(d<<15)|index; // maximum index=16640, distance <=4096
        }
        keys=Arrays.copyOf(keys,count);Arrays.sort(keys);return keys;
    }
    static int x(int key,int radius){return (key&0x7fff)/(radius*2+1)-radius;}
    static int z(int key,int radius){return (key&0x7fff)%(radius*2+1)-radius;}
}
