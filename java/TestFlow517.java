package cooking.engine;

import java.util.*;
import static cooking.engine.TestCraft59.*;

/** Focused conservation, geometry, validation and replay checks for Flow517. */
public final class TestFlow517 {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void noOverlap(CurryModel.Meal meal){
        BitSet cells=new BitSet(32768);
        for(var b:meal.blocks())if(b.token()!=null)for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
            int i=Craft59.at(x,y,z);check(!cells.get(i),"overlap at "+x+","+y+","+z);cells.set(i);
        }
    }
    public static void main(String[] args)throws Exception{
        var flow=make("layer water 80;size p0 4 4 4;flow p0 40");
        var thick=make("layer jp03022 80;size p0 4 4 4;flow p0 40");
        var initial=make("layer water 80;size p0 4 4 4");
        assert flow.snapshot().grossMg()==80000:flow.snapshot();
        assert volume(flow,"p0")==volume(initial,"p0"):flow.blocks();
        noOverlap(flow);
        assert flow.snapshot().clockSeconds()==40;
        assert flow.blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.y()+b.h()).max().getAsInt()
            <thick.blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.y()+b.h()).max().getAsInt();
        var liquid=flow.snapshot().parts().getFirst();
        var maple=make("layer jp03023 40;flow p0 25").snapshot().parts().getFirst();
        check(Flow517.viscosity(liquid)<Flow517.viscosity(maple)&&Flow517.viscosity(maple)<Flow517.viscosity(thick.snapshot().parts().getFirst()),
                "maple pours more slowly than water but faster than honey");
        check(Flow517.viscosity(liquid)>=0&&Flow517.viscosity(liquid)<=1,"viscosity range");

        var drip=make("layer water 80;drip p0 12 16 16");
        check(drip.snapshot().activeMg()==80000&&drip.snapshot().parts().size()==2,"drip did not conserve a real portion");
        check(volume(drip,"p0")>0&&drip.blocks().stream().anyMatch(b->b.token()!=null&&!b.token().equals("p0")),"droplet geometry missing");
        noOverlap(drip);

        var batter=make("layer flour 30 8 12;layer loaf 60 16 12;batter p0,p1 60");
        assert batter.snapshot().parts().stream().anyMatch(p->p.token().equals("p1")&&p.inputs().contains("flour")&&p.massMg()>60000);
        check(batter.snapshot().activeMg()==90000&&volume(batter,"p0")>0&&volume(batter,"p1")>0,"batter lost mass");noOverlap(batter);
        var fried=make("layer fish 60;size p0 14 5 3;layer flour 20;batter p1,p0 85;pour oil 40;fry p2,p0,p1 60 170;sieve p0,p2 drain");
        var shell=new BitSet();var filling=new BitSet();
        for(var b:fried.blocks())if(b.token()!=null)
            for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)
                for(int x=b.x();x<b.x()+b.w();x++)(b.tile()==63?shell:filling).set(Craft59.at(x,y,z));
        assert !filling.isEmpty()&&!shell.isEmpty()&&fried.snapshot().parkedMg()>0;
        for(int i=filling.nextSetBit(0);i>=0;i=filling.nextSetBit(i+1))
            for(int step:new int[]{1,-1,32,-32,1024,-1024})assert filling.get(i+step)||shell.get(i+step):"exposed filling";

        reject(make("layer water 80"),"flow p0 0");
        reject(make("layer water 80"),"drip p0 80 16 16");

        // A tilt pour respects the freeboard, viscosity and the same wall film as transfer pours.
        var pot=CurryModel.script(java.util.List.of("use pot pot;add water 180".split(";")),false);
        var main=pot.snapshot().parts().stream().filter(CookingEngine.Part::main).findFirst().orElseThrow();
        try{Flow517.tipped(main,20,2000,180000);throw new AssertionError("shallow tilt must not reach the rim");}
        catch(IllegalArgumentException expected){}
        long steep=Flow517.tipped(main,90,2000,180000);
        check(steep==main.massMg(),"water drains clean: no film");
        var fullPot=CurryModel.script(java.util.List.of("use pot pot;add water 1500".split(";")),false);
        var full=fullPot.snapshot().parts().stream().filter(CookingEngine.Part::main).findFirst().orElseThrow();
        long tip30=Flow517.tipped(full,30,2000,1500000),tip60=Flow517.tipped(full,60,2000,1500000),tip90=Flow517.tipped(full,90,2000,1500000);
        check(tip30<tip60&&tip60<tip90&&tip90<full.massMg(),"pour grows with angle, one impulse never drains a full vessel");
        check(Flow517.tipped(full,120,2000,1500000)==tip90,"steeper than vertical adds nothing");
        var syrupPot=CurryModel.script(java.util.List.of("use pot pot;add ketchup 100".split(";")),false);
        var syrup=syrupPot.snapshot().parts().stream().filter(CookingEngine.Part::main).findFirst().orElseThrow();
        long tippedSyrup=Flow517.tipped(syrup,90,2000,100000);
        check(tippedSyrup==Flow517.pourableMg(syrup)&&tippedSyrup<syrup.massMg(),
            "tilt stops at the film floor, residue stays for scraping");
        System.out.println("TestFlow517 OK");
    }
}
