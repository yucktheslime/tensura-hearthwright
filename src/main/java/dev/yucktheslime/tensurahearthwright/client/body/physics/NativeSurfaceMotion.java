package dev.yucktheslime.tensurahearthwright.client.body.physics;
import dev.yucktheslime.tensurahearthwright.client.body.physics.UnifiedPhysicsSolver.Output;
/** Model-pixel displacement. Original UV, light, color, and part pose never change. */
public final class NativeSurfaceMotion {
    public enum Region { CHEST_PART, TORSO, LOWER_LEG_TOP, NONE }
    private NativeSurfaceMotion() {}
    private static float sat(float f){return Math.max(0,Math.min(1,f));}
    private static float smooth(float x){x=sat(x);return x*x*(3-2*x);}
    private static float bounded(float x,float max){return Float.isFinite(x)?Math.max(-max, Math.min(max,x)):0f;}
    public static float[] deform(float x,float y,float z,Output o,Region region,float max){
        float[] p={x,y,z};
        if(o==null||o.isZero()||!Float.isFinite(x)||!Float.isFinite(y)||!Float.isFinite(z))return p;
        // No movement of whole bones; the outer shell follows the existing sculpted shape.
        switch(region){
            case CHEST_PART -> {
                p[0]+=bounded(o.lateral()*1.05f,1.4f);
                p[1]+=bounded(-o.vertical()*1.7f,1.8f);
                p[2]+=bounded(o.vertical()*.5f,.85f);
            }
            case TORSO -> {
                // Native MCA uses cuboids. Rear-bottom face and upper leg rear face move in depth together.
                float w=smooth((y-6)/6)*smooth(z/2f);
                p[0]+=bounded(o.lowerLateral()*.40f,.55f)*w;
                p[2]+=bounded(-o.lowerVertical()*1.3f,1.5f)*w;
            }
            case LOWER_LEG_TOP -> {
                float w=(1-smooth(y/6))*smooth(z/2f);
                p[0]+=bounded(o.lowerLateral()*.40f,.55f)*w;
                p[2]+=bounded(-o.lowerVertical()*1.3f,1.5f)*w;
            }
            case NONE -> {}
        }
        float cap=Float.isFinite(max)?Math.max(0,Math.min(2f,max)):0;
        p[0]=x+bounded(p[0]-x,cap); p[1]=y+bounded(p[1]-y,cap); p[2]=z+bounded(p[2]-z,cap);
        return p;
    }
}
