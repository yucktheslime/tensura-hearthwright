package dev.yucktheslime.tensurahearthwright.modules.weapons;

import java.util.Random;
import java.util.UUID;

/** Actual compiled deterministic nonbow critical policy, independent of any actor RNG. */
public final class ProjectileCriticalPolicyTest {
    public static void main(String[] ignored){
        int critical=0;long checked=0;Random rng=new Random(4426211L);
        for(int i=0;i<100_000;i++){
            UUID projectile=new UUID(rng.nextLong(),rng.nextLong());
            boolean first=WeaponTraitHandler.quarterCritical(projectile);
            if(first)critical++;
            for(int j=0;j<4;j++){if(WeaponTraitHandler.quarterCritical(projectile)!=first)throw new AssertionError("same projectile rerolled");checked++;}
        }
        if(critical<24000||critical>26000)throw new AssertionError("quarter distribution "+critical);
        System.out.println("PASS: "+checked+" deterministic projectile critical checks; "+critical+"/100000 critical UUIDs");
    }
}
