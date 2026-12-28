package dev.yucktheslime.tensurahearthwright.command;
/** Pure conservative non-operator trust gate. Real actor, range, combat and native colony checks
 * run in the caller and its backend; there is no permission substitution. */
public final class ColonyPlayerAdmissionPolicy {
    private ColonyPlayerAdmissionPolicy(){}
    public static boolean permits(boolean namedByPlayer,boolean nativeOwnershipProtected,boolean spouseOrAdultChild,int hearts){
        if(!namedByPlayer&&nativeOwnershipProtected)return false;
        return namedByPlayer||spouseOrAdultChild||hearts>=40;
    }
}
