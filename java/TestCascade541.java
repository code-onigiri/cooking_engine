package cooking.engine;

import static cooking.engine.TestCraft59.*;

/** Replayable cascade checks: tilt direction, rivulets, coating, viscosity and overflow accounting. */
public final class TestCascade541 {
    static double centerX(CurryModel.Meal meal,String token){
        long cells=0,sum=0;
        for(var b:meal.blocks())if(token.equals(b.token())){
            int volume=b.w()*b.h()*b.d();
            for(int x=b.x();x<b.x()+b.w();x++)sum+=(long)x*b.h()*b.d();
            cells+=volume;
        }
        if(cells==0)throw new AssertionError("missing "+token);
        return sum/(double)cells;
    }
    static int verticalRun(CurryModel.Meal meal,String token,int minX){
        boolean[][][] filled=new boolean[32][32][32];
        for(var b:meal.blocks())if(token.equals(b.token()))
            for(int x=b.x();x<b.x()+b.w();x++)for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)filled[x][y][z]=true;
        int best=0;
        for(int x=minX;x<32;x++)for(int z=0;z<32;z++){
            int run=0;
            for(int y=3;y<32;y++){
                run=filled[x][y][z]?run+1:0;
                best=Math.max(best,run);
            }
        }
        return best;
    }
    static boolean floorDownstream(CurryModel.Meal meal,String token,int minX){
        for(var b:meal.blocks())if(token.equals(b.token())&&b.y()==3&&b.x()+b.w()-1>=minX)return true;
        return false;
    }
    public static void main(String[] args)throws Exception{
        String overSolid="layer beef 100;size p0 4 8 5;pour water 30 16 16";
        var before=make(overSolid);
        var plus=make(overSolid+";cascade p1 8 45");
        var minus=make(overSolid+";cascade p1 8 -45");
        assert plus.snapshot().grossMg()==130000&&minus.snapshot().grossMg()==130000;
        assert centerX(plus,"p1")>centerX(before,"p1"):centerX(plus,"p1")+" vs "+centerX(before,"p1");
        assert centerX(plus,"p1")>centerX(minus,"p1"):centerX(plus,"p1")+" vs "+centerX(minus,"p1");
        assert plus.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.tile()==59):"solid was not coated";
        assert verticalRun(plus,"p1",18)>=2:"missing downstream side rivulet";
        assert floorDownstream(plus,"p1",18):"missing downstream pool";

        var overflow=make("layer beef 100;size p0 4 8 5;pour water 60 16 16;cascade p1 30 55");
        assert overflow.snapshot().grossMg()==160000&&overflow.snapshot().parkedMg()>0:overflow.snapshot();
        assert overflow.snapshot().activeMg()+overflow.snapshot().parkedMg()==160000:overflow.snapshot();
        var vessel=overflow.snapshot().station().vessels().stream()
            .filter(v->v.name().startsWith("serving_cascade")&&v.massMg()>0).findFirst().orElseThrow();
        assert vessel.massMg()==overflow.snapshot().parkedMg();
        assert overflow.effect().contains("溢れ")&&overflow.effect().contains(vessel.name()):overflow.effect();

        var water=make("pour water 90;cascade p0 30 55");
        var jam=make("pour jam 90;cascade p0 30 55");
        assert water.snapshot().grossMg()==90000&&jam.snapshot().grossMg()==90000;
        assert water.snapshot().parkedMg()>jam.snapshot().parkedMg():"viscosity did not limit cascade overflow";

        String dripInput="pour water 50 16 16;drip p0 12 16 16";
        var dripBefore=make(dripInput);
        var dripped=make(dripInput+";cascade p1 5 25");
        assert dripped.snapshot().grossMg()==50000&&centerX(dripped,"p1")>centerX(dripBefore,"p1");

        String flowInput="pour water 50 16 16;flow p0 6";
        var flowBefore=make(flowInput);
        var flowed=make(flowInput+";cascade p0 5 25");
        assert flowed.snapshot().grossMg()==50000&&centerX(flowed,"p0")>centerX(flowBefore,"p0");

        var liquid=make("pour water 30");
        reject(liquid,"cascade p0 0 30");
        reject(liquid,"cascade p0 10 76");
        reject(liquid,"cascade p0 10 -76");
        reject(make("layer beef 40"),"cascade p0 10 30");
        System.out.println("TestCascade541 OK: direction, coating, rivulet, pooling, viscosity, overflow portion, drip/flow inputs, replay");
    }
}
