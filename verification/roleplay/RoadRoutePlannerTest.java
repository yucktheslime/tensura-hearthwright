import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadRoutePlanner;
import java.util.Optional;

public final class RoadRoutePlannerTest {
    private static int count;
    private static void check(boolean condition,String label){
        count++;if(!condition)throw new AssertionError(label);
    }
    private static RoadRoutePlanner.Route line(boolean fromDungeon,boolean toDungeon){
        int[] x=new int[21],y=new int[21],z=new int[21];
        for(int i=0;i<x.length;i++){x[i]=i;y[i]=64;}
        return new RoadRoutePlanner.Route(x,y,z,new RoadRoutePlanner.End(0,0,fromDungeon),
            new RoadRoutePlanner.End(20,0,toDungeon));
    }
    public static void main(String[] args){
        var r=line(false,false);var a=r.from();var b=r.to();
        check(RoadRoutePlanner.choose(r,1,2,0,false,false).orElseThrow().equals(b),"from town toward other town");
        check(RoadRoutePlanner.choose(r,1,2,20,false,true).orElseThrow().equals(a),"return from end");
        check(RoadRoutePlanner.choose(r,1,2,10,false,true).orElseThrow().equals(b),"midroad forward");
        check(RoadRoutePlanner.choose(r,1,2,10,false,false).orElseThrow().equals(a),"midroad reverse");
        check(RoadRoutePlanner.choose(r,1,1,10,false,true).isEmpty(),"same village rejected");
        check(RoadRoutePlanner.choose(r,1,-1,10,false,true).isEmpty(),"missing true town rejected");
        check(RoadRoutePlanner.choose(r,-1,2,10,true,true).isEmpty(),"missing real origin rejected");
        check(RoadRoutePlanner.choose(r,1,2,21,false,true).isEmpty(),"invalid index");
        check(RoadRoutePlanner.residentMayDepart(r,b,1,1,2,1),"resident starts at its exact home end");
        check(RoadRoutePlanner.residentMayDepart(r,a,19,1,2,2),"reverse home trip starts at home");
        check(!RoadRoutePlanner.residentMayDepart(r,b,1,1,2,2),"cannot leave another village as your home");
        check(!RoadRoutePlanner.residentMayDepart(r,b,10,1,2,1),"no new resident trip from mid-road");
        check(!RoadRoutePlanner.residentMayDepart(r,b,1,1,2,-1),"home-free path is not resident round trip");
        var cave=line(false,true);
        check(RoadRoutePlanner.choose(cave,1,-1,0,false,true).isEmpty(),"ordinary person does not choose dungeon");
        check(RoadRoutePlanner.choose(cave,1,-1,0,true,true).orElseThrow().equals(cave.to()),"rare dungeon departure");
        check(RoadRoutePlanner.choose(cave,1,-1,20,false,true).orElseThrow().equals(cave.from()),"return from dungeon to town");
        check(RoadRoutePlanner.choose(cave,-1,-1,0,true,true).isEmpty(),"dungeon without a real other town");
        var reverse=line(true,false);
        check(RoadRoutePlanner.choose(reverse,-1,1,20,true,true).orElseThrow().equals(reverse.from()),"reverse rare dungeon");
        check(RoadRoutePlanner.choose(reverse,-1,1,0,false,true).orElseThrow().equals(reverse.to()),"reverse dungeon return");
        check(RoadRoutePlanner.choose(line(true,true),1,2,10,true,true).isEmpty(),"dungeon-to-dungeon excluded");
        var step=RoadRoutePlanner.next(r,0,b,.5,.5).orElseThrow();
        check(!step.arrived()&&step.index()==4&&step.target().x()==4,"bounded forward waypoint");
        step=RoadRoutePlanner.next(r,20,a,20.5,.5).orElseThrow();
        check(!step.arrived()&&step.index()==16,"bounded reverse waypoint");
        check(RoadRoutePlanner.next(r,20,b,20.5,.5).orElseThrow().arrived(),"actual destination arrival");
        check(!RoadRoutePlanner.next(r,20,b,20.5,10.5).orElseThrow().arrived(),"remote coordinate not arrival");
        check(RoadRoutePlanner.next(r,0,b,-20,.5).isEmpty(),"outside local road corridor");
        check(RoadRoutePlanner.next(r,0,b,Double.NaN,.5).isEmpty(),"invalid position");
        check(RoadRoutePlanner.next(r,-1,b,.5,.5).isEmpty(),"invalid nearest");
        check(RoadRoutePlanner.next(r,0,new RoadRoutePlanner.End(2000,0,false),.5,.5).isEmpty(),"different road endpoint rejected");
        var crooked=new RoadRoutePlanner.Route(new int[]{0,20},new int[]{64,64},new int[]{0,0},a,b);
        check(RoadRoutePlanner.next(crooked,0,b,.5,.5).isEmpty(),"no teleport across missing route samples");
        var cliff=new RoadRoutePlanner.Route(new int[]{0,1},new int[]{64,90},new int[]{0,0},a,b);
        check(RoadRoutePlanner.next(cliff,0,b,.5,.5).isEmpty(),"no vertical jump");
        int[] copied={0,1};
        var snapshot=new RoadRoutePlanner.Route(copied,new int[]{64,64},new int[]{0,0},a,b);
        copied[0]=500; snapshot.xs()[0]=600;
        check(snapshot.sample(0).x()==0,"road API buffers not mutated");
        boolean rejected=false;
        try {new RoadRoutePlanner.Route(new int[2],new int[1],new int[2],a,b);}catch(IllegalArgumentException e){rejected=true;}
        check(rejected,"mismatched road profile rejected");
        rejected=false;
        try {new RoadRoutePlanner.Route(new int[8193],new int[8193],new int[8193],a,b);}catch(IllegalArgumentException e){rejected=true;}
        check(rejected,"unbounded array rejected");
        check(new RoadRoutePlanner.End(20,0,true).equals(b)==false,"dungeon identity cannot equal town");
        System.out.println("RoadRoutePlanner: "+count+" checks passed");
    }
}
