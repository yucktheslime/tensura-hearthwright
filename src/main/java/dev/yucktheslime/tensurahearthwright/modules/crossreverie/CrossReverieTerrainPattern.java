package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

/** Deterministic branching fissures in the converted natural crater floor.
 * No block access, no lava fluids, no wider damage radius. */
final class CrossReverieTerrainPattern {
    private CrossReverieTerrainPattern(){}
    private static double delta(double a,double b){return Math.atan2(Math.sin(a-b),Math.cos(a-b));}
    static boolean magmaCrack(int dx,int dz,int radius,int worldX,int worldZ){
        if(radius<1||radius>64)return false;
        double dist=Math.hypot(dx,dz),part=dist/radius;
        if(part>.84)return false;
        if(dist<=1.5)return true;
        double angle=Math.atan2(dz,dx);
        double seed=((worldX*0.173+worldZ*0.291)%6.283185307+6.283185307)%6.283185307;
        // Seven asymmetric warped fissures taper toward the perimeter, with smaller branches.
        for(int i=0;i<7;i++){
            double phase=seed+i*2.3999632297;
            double direction=seed+i*6.283185307/7+.14*Math.sin(part*7+phase)+.07*Math.sin(part*17+phase*.6);
            double width=.60+1.25*(1-part);
            if(Math.abs(delta(angle,direction))*dist<=width)return true;
            double branchStart=.27+.10*(.5+.5*Math.sin(phase*2));
            double branchEnd=.68+.12*(.5+.5*Math.cos(phase*3));
            if(part>=branchStart&&part<=branchEnd){
                double w=(part-branchStart)/(branchEnd-branchStart);
                double branch=direction+(i%2==0?1:-1)*(.34*w+.05*Math.sin(w*8));
                double branchWidth=.55+.48*(1-w);
                if(Math.abs(delta(angle,branch))*dist<=branchWidth)return true;
            }
        }
        return false;
    }
}
