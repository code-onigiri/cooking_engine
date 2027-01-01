package cooking.engine;

import java.util.*;
import static cooking.engine.TestCraft59.*;
import static cooking.engine.TestCascade541.centerX;

/** Deterministic edge checks for pour doses, stream breakup, splash and tilted surfaces. */
public final class TestFlow5223 {
    private static int[] box(CurryModel.Meal meal,String token){
        int lx=99,hx=-1,lz=99,hz=-1,ly=99,hy=-1;
        for(var b:meal.blocks())if(token.equals(b.token())){
            lx=Math.min(lx,b.x());hx=Math.max(hx,b.x()+b.w()-1);
            lz=Math.min(lz,b.z());hz=Math.max(hz,b.z()+b.d()-1);
            ly=Math.min(ly,b.y());hy=Math.max(hy,b.y()+b.h()-1);
        }
        assert hx>=0:token;
        return new int[]{hx-lx+1,hz-lz+1,hy-ly+1};
    }
    private static CookingEngine.Part part(CurryModel.Meal meal,String token){
        return meal.snapshot().parts().stream().filter(p->p.token().equals(token)).findFirst().orElseThrow();
    }
    public static void main(String[] args)throws Exception{
        // Emulsion doses are exact to the milligram, deterministic, and respect wall film capacity.
        String dressing="layer water 120;layer oil 25;phase p0,p1 emulsify 90";
        var mixed=make(dressing);
        for(long limit:new long[]{17,100,9999,10000,10001,25000}){
            var dose=Flow517.dose(mixed,90,limit);
            long sum=dose.values().stream().mapToLong(Long::longValue).sum();
            assert sum==limit:limit+" -> "+dose;
            assert dose.equals(Flow517.dose(mixed,90,limit)):"nondeterministic dose";
            for(var e:dose.entrySet()){
                var p=part(mixed,e.getKey());
                assert e.getValue()>=10&&e.getValue()<=Flow517.pourableMg(p):e;
            }
        }
        assert Flow517.dose(mixed,90,10000).equals(Map.of("p0",8276L,"p1",1724L)):
            Flow517.dose(mixed,90,10000);
        var capped=Flow517.dose(mixed,90,130000);
        assert capped.values().stream().mapToLong(Long::longValue).sum()==130000
            &&capped.get("p1").equals(Flow517.pourableMg(part(mixed,"p1"))):capped;
        var split=make(dressing+";phase p0,p1 separate 3600");
        assert Flow517.dose(split,90,10000).equals(Map.of("p1",10000L));
        long oilFilm=Flow517.dose(split,90,25000).values().stream().mapToLong(Long::longValue).sum();
        assert oilFilm==Flow517.pourableMg(part(split,"p1"))&&oilFilm<25000:oilFilm;

        // Temperature dependence is material physics, not a named-dish special case.
        var cold=CurryModel.script(List.of("use pot pot","add oil 100 4"),false).snapshot().parts().getFirst();
        var warm=CurryModel.script(List.of("use pot pot","add oil 100 60"),false).snapshot().parts().getFirst();
        assert Flow517.viscosity(cold)>Flow517.viscosity(warm);

        // A fast watery stream breaks into isolated droplets and splashes sideways;
        // a yield-like jam stays coherent. Mass, volume, replay and bounds are unchanged.
        String pour="pour water 45 16 16";
        var start=make(pour);
        var water=make(pour+";trickle p0 16 35");
        var jam=make("pour jam 45 16 16;trickle p0 16 35");
        assert centerX(water,"p0")>centerX(jam,"p0");
        assert water.effect().contains("飛沫")&&!jam.effect().contains("飛沫"):water.effect()+" / "+jam.effect();
        assert volume(start,"p0")==volume(water,"p0")&&water.snapshot().activeMg()==45000;
        assert volume(jam,"p0")==volume(water,"p0")&&jam.snapshot().activeMg()==45000;
        var rim=make("pour water 25 28 16;trickle p0 12 0");
        assert rim.blocks().stream().filter(b->"p0".equals(b.token())).allMatch(b->b.x()+b.w()<=30)
            &&volume(rim,"p0")==volume(make("pour water 25 28 16"),"p0");

        // Drips use the ledger-rounded child mass. Water splashes wide and flat;
        // jam remains a narrower, taller bead.
        var flat=make("layer water 80;drip p0 12 16 16");
        var bead=make("layer jam 80;drip p0 12 16 16");
        for(var meal:new CurryModel.Meal[]{flat,bead}){
            assert meal.snapshot().activeMg()==80000;
            assert part(meal,"p0").massMg()==68000&&part(meal,"p1").massMg()==12000:meal.snapshot().parts();
        }
        int[] waterDrop=box(flat,"p1"),jamDrop=box(bead,"p1");
        assert waterDrop[0]>jamDrop[0]&&waterDrop[2]<jamDrop[2]:
            Arrays.toString(waterDrop)+" / "+Arrays.toString(jamDrop);
        assert volume(flat,"p0")+volume(flat,"p1")==volume(make("layer water 80"),"p0");

        // Extreme tilt in a deep vessel can spill, but the parked overflow plus active
        // portion reproduces the original milligram mass exactly after replay.
        var spill=make("ware saucer;pour water 180;cascade p0 60 75");
        var frame=spill.snapshot();
        assert frame.activeMg()>0&&frame.parkedMg()>0&&frame.activeMg()+frame.parkedMg()==180000:frame;
        assert spill.effect().contains("溢れ")&&volume(spill,"p0")>0;
        var level=make("ware saucer;pour water 180;cascade p0 60 75;cascade p0 60 0");
        assert Math.abs(centerX(level,"p0")-15.5)<.1:centerX(level,"p0");

        System.out.println("TestFlow5223 OK");
    }
}
