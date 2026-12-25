package dev.yucktheslime.tensurahearthwright.client.body.physics;
/** Render-thread-only counters for real emitted vertices (not solver samples).
 * Counters reset when the world unloads. No data leaves the client.
 */
public final class PhysicsDrawDiagnostics {
    private static final long[] changed = new long[3];
    private static final float[] peak = new float[3];
    private PhysicsDrawDiagnostics() {}
    private static int index(String mode) {
        String m=mode;
        if(m==null)return -1;
        return switch(m){case "og_mca"->0;case "toi"->1;case "hearthwright"->2;default->-1;};
    }
    public static void observe(String mode,float delta) {
        int i=index(mode);
        if(i>=0&&Float.isFinite(delta)&&delta>1e-5f){changed[i]++;peak[i]=Math.max(peak[i],delta);}
    }
    public static long changedVertices(String mode){int i=index(mode);return i<0?0:changed[i];}
    public static float peakPixels(String mode){int i=index(mode);return i<0?0:peak[i];}
    public static void clear(){java.util.Arrays.fill(changed,0);java.util.Arrays.fill(peak,0);}
}
