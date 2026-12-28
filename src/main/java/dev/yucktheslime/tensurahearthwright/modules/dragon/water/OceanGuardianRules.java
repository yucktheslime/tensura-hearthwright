package dev.yucktheslime.tensurahearthwright.modules.dragon.water;
import java.util.Collection;
import java.util.UUID;
/** Pure encounter rules; native world eligibility and protected-target checks are separate. */
public final class OceanGuardianRules {
    public static final int HORDE=12, MEMBERS=32;
    public static final double CHANCE=.36;
    private OceanGuardianRules(){}
    public static boolean qualifies(int actualOceanHostiles){return actualOceanHostiles>=HORDE;}
    public static boolean success(double roll){return roll>=0&&roll<CHANCE;}
    public static boolean sameCohort(Collection<UUID> old,Collection<UUID> current){
        int shared=0;for(UUID id:current)if(old.contains(id)&&++shared>=3)return true;
        return false;
    }
    public static boolean canRearm(boolean present,long now,long until){return !present&&now>=until;}
}
