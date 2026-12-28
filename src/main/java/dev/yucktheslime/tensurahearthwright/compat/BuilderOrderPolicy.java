package dev.yucktheslime.tensurahearthwright.compat;
/** Pure admission/bounded-scan helpers, with the unchanged real native order validation in NativeMcaBuilderJobs. */
public final class BuilderOrderPolicy {
    private BuilderOrderPolicy(){}
    public static boolean permitsHut(boolean built,int builderLevel,int currentLevel,int targetLevel,boolean ownHut,boolean buildOrder){
        return built || (builderLevel==0 && currentLevel==0 && targetLevel==1 && ownHut && buildOrder);
    }
    public static boolean crossesEnd(int cursor,int count,int size){
        return size>0&&cursor>=0&&cursor<size&&count>0&&(long)cursor+count>=size;
    }
}
