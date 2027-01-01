package dev.yucktheslime.tensurahearthwright.client.crossreverie;
public final class DiabloPoseRestorationTest {
    static int checks;
    static void check(boolean flag,String msg){checks++;if(!flag)throw new AssertionError(msg);}
    public static void main(String[] args){
        for(int i=-100;i<=100;i++){
            float base=i/13f, value=base+.37f;
            check(CrossReveriePoseTimeline.restoreAxis(base,value,value)==base,"restore exact authored field");
            float external=value+.28f;
            check(CrossReveriePoseTimeline.restoreAxis(base,value,external)==external,"preserve external write");
            check(CrossReveriePoseTimeline.restoreAxis(base,value,base)==base,"native already restored");
            float repeated=base;
            for(int j=0;j<100;j++){
                float next=repeated+.37f;
                repeated=CrossReveriePoseTimeline.restoreAxis(repeated,next,next);
            }
            check(repeated==base,"no cumulative additive rotation");
        }
        check(Float.isNaN(CrossReveriePoseTimeline.restoreAxis(1f,Float.NaN,Float.NaN)),"nonfinite data untouched");
        check(Float.floatToRawIntBits(CrossReveriePoseTimeline.restoreAxis(1f,0f,-0f))==Float.floatToRawIntBits(-0f),"preserve externally written signed zero");
        System.out.println("Diablo v32 model rotation restore primitive checks: "+checks);
    }
}
