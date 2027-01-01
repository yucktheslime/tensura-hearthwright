package dev.yucktheslime.tensurahearthwright.modules.crossreverie;
import java.util.HashSet;
public final class DiabloTerrainOrderTest {
    public static void main(String[] args){
        for(int r=1;r<=64;r++){
            var a=CrossReverieTerrainOrder.disc(r);int last=-1;var seen=new HashSet<Integer>();
            for(int k:a){
                int x=CrossReverieTerrainOrder.x(k,r),z=CrossReverieTerrainOrder.z(k,r),d=x*x+z*z;
                if(d<last||d>r*r||!seen.add((x+r)*(r*2+1)+z+r))throw new AssertionError("radial ordering");
                last=d;
            }
            if(CrossReverieTerrainOrder.x(a[0],r)!=0||CrossReverieTerrainOrder.z(a[0],r)!=0||last!=r*r)throw new AssertionError("center/radius");
        }
        var hand=CrossReverieAttackProfiles.whiteNovaPath(0,64,1,1.52,2,10,0,7);
        var hover=CrossReverieAttackProfiles.whiteNovaPath(35.2*.85,64,1,1.52,2,10,0,7);
        var impact=CrossReverieAttackProfiles.whiteNovaPath(64,64,1,1.52,2,10,0,7);
        if(hand[0]!=1||hand[1]!=1.52||hand[2]!=2||Math.abs(hover[0]-10)>1e-5||hover[1]>3||impact[0]!=10||Math.abs(impact[1]-.12)>1e-6)throw new AssertionError("hand release, bounded hover, gentle contact");
        int dark=0,lit=0;
        for(int x=-64;x<=64;x++)for(int z=-64;z<=64;z++){int c=CrossReverieTerrainPattern.crack(x,z,64,160,7);if(c==0)continue;if(Math.hypot(x,z)>64*.90)throw new AssertionError("crack outside bounded radius");if(c==2)lit++;else dark++;}
        if(dark+lit<700||dark+lit>4200||lit<150)throw new AssertionError("cracks dark="+dark+" lit="+lit);
        // No star: near the middle there are no more cracks than farther out.
        double in=0,out=0,ni=0,no=0;for(int x=-64;x<=64;x++)for(int z=-64;z<=64;z++){double d=Math.hypot(x,z);boolean c=CrossReverieTerrainPattern.crack(x,z,64,160,7)>0;if(d<12){ni++;if(c)in++;}else if(d>20&&d<48){no++;if(c)out++;}}
        if(in/ni>2.2*out/no)throw new AssertionError("cracks gather in the middle "+in/ni+" "+out/no);
        System.out.println("White Nova radial terrain ordering, graceful path, crack net pass dark="+dark+" lit="+lit);
    }
}
