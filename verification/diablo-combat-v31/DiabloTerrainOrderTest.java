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
        double early=CrossReverieAttackProfiles.whiteNovaAltitude(0,36)-CrossReverieAttackProfiles.whiteNovaAltitude(12,36);
        double late=CrossReverieAttackProfiles.whiteNovaAltitude(24,36)-CrossReverieAttackProfiles.whiteNovaAltitude(36,36);
        if(!(late>early*3)||Math.abs(CrossReverieAttackProfiles.whiteNovaAltitude(36,36)-.55)>1e-6)throw new AssertionError("accelerating descent/bounded endpoint");
        int magma=0;for(int x=-64;x<=64;x++)for(int z=-64;z<=64;z++)if(CrossReverieTerrainPattern.magmaCrack(x,z,64,160,7)){if(Math.hypot(x,z)>64*.84)throw new AssertionError("fissure outside bounded radius");magma++;}
        if(magma<250||magma>3000)throw new AssertionError("magma fissures count="+magma);
        if(!CrossReverieTerrainPattern.magmaCrack(0,0,64,160,7))throw new AssertionError("crater center");
        System.out.println("White Nova radial terrain ordering, acceleration, fissure pattern pass magma="+magma);
    }
}
