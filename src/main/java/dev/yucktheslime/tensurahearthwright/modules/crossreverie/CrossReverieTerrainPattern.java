package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

/** The broken ground White Nova leaves: a rough net of cracks between plates of different sizes, with no middle and no arms.
 * Deterministic, no block access, no fluids, no wider damage radius. */
final class CrossReverieTerrainPattern {
    private CrossReverieTerrainPattern(){}
    private static final double PLATE=15;
    private static double rnd(long a,long b,long k){long h=a*0x9E3779B97F4A7C15L^b*0xC2B2AE3D27D4EB4FL^k*0x165667B19E3779F9L;h^=h>>>29;h*=0xBF58476D1CE4E5B9L;h^=h>>>32;return (h&0xFFFFFFL)/(double)0x1000000L;}
    private static double bump(double x,double z,long k){
        long i=(long)Math.floor(x),j=(long)Math.floor(z);double u=x-i,v=z-j;u=u*u*(3-2*u);v=v*v*(3-2*v);
        return (rnd(i,j,k)*(1-u)+rnd(i+1,j,k)*u)*(1-v)+(rnd(i,j+1,k)*(1-u)+rnd(i+1,j+1,k)*u)*v-.5;
    }
    /** 0 no crack, 1 a dark crack, 2 a crack with light left in it. */
    static int crack(int dx,int dz,int radius,int worldX,int worldZ){
        if(radius<1||radius>64)return 0;
        double part=Math.hypot(dx,dz)/radius;if(part>.90)return 0;
        double plate=Math.max(4,PLATE*Math.min(1,radius/40.0)),wx=worldX+dx,wz=worldZ+dz;
        double x=(wx+bump(wx/8,wz/8,1)*7+bump(wx/3.2,wz/3.2,2)*2.4)/plate,z=(wz+bump(wx/8,wz/8,3)*7+bump(wx/3.2,wz/3.2,4)*2.4)/plate;
        long ci=(long)Math.floor(x),cj=(long)Math.floor(z);double one=99,two=99;long a=0,b=0;double ax=0,az=0,bx=0,bz=0;
        for(long i=ci-2;i<=ci+2;i++)for(long j=cj-2;j<=cj+2;j++){
            double sx=i+rnd(i,j,5),sz=j+rnd(i,j,6),d=Math.hypot(sx-x,sz-z);long id=i*73856093L^j*19349663L;
            if(d<one){two=one;b=a;bx=ax;bz=az;one=d;a=id;ax=sx;az=sz;}else if(d<two){two=d;b=id;bx=sx;bz=sz;}
        }
        double between=Math.max(.05,Math.hypot(ax-bx,az-bz)),off=(two*two-one*one)/(2*between)*plate; // how far the edge between the two plates is, in blocks
        long edge=a^b;double wide=(.55+.50*rnd(edge,7,7))*(1-.45*part);
        if(rnd(edge,7,9)<.14||off>wide)return 0; // some plates have stayed in one piece
        return rnd(edge,7,8)<.55&&off<=.62&&part<.80?2:1;
    }
}
