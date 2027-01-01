package cooking.engine;

import cooking.engine.CurryModel.Meal;
import java.util.BitSet;
import static java.lang.Math.*;

/** Focused checks for granular heaps, wet clumps and recipe-preserving dough mixing. */
public final class TestPowder5214 {
    private static int volume(Meal meal,String token){
        return meal.blocks().stream().filter(b->token.equals(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    private static int peak(Meal meal,String token){
        return meal.blocks().stream().filter(b->token.equals(b.token())).mapToInt(b->b.y()+b.h()).max().orElse(0);
    }
    private static int footprint(Meal meal,String token){
        var cells=new BitSet(1024);
        for(var b:meal.blocks())if(token.equals(b.token()))
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)cells.set(x+32*z);
        return cells.cardinality();
    }
    private static int footprint(Meal meal){
        var cells=new BitSet(1024);
        for(var b:meal.blocks())if(b.token()!=null)
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)cells.set(x+32*z);
        return cells.cardinality();
    }
    private static CookingEngine.Part part(Meal meal,String token){
        return meal.snapshot().parts().stream().filter(p->p.token().equals(token)).findFirst().orElseThrow();
    }

    public static void main(String[] args)throws Exception{
        var heap=TestCraft59.make("pour flour 100 16 16");
        assert volume(heap,"p0")>=100:"heap keeps its deposited cells";
        assert peak(heap,"p0")>=5:"powder forms a heap";
        assert heap.blocks().stream().filter(b->"p0".equals(b.token())).allMatch(CurryModel.Block::loose):"dry heap is granular";
        assert heap.snapshot().activeMg()==100000;

        int beforeFoot=footprint(heap,"p0"),beforePeak=peak(heap,"p0");
        heap.apply("pour flour 40 16 16");
        assert footprint(heap,"p0")+footprint(heap,"p1")>beforeFoot:"addition spreads the slope";
        assert max(peak(heap,"p0"),peak(heap,"p1"))<beforePeak+8:"addition does not telescope upward";

        var handled=TestCraft59.make("pour flour 100 16 16");
        int originalPeak=peak(handled,"p0"),originalFoot=footprint(handled,"p0");
        handled.apply("carrytilt 5 0");
        assert footprint(handled,"p0")>originalFoot||peak(handled,"p0")<originalPeak:"handling collapses the heap";
        assert volume(handled,"p0")>=100;

        var wet=TestCraft59.make("pour flour 100 16 16;pour water 45 16 16");
        var flour=part(wet,"p0");var water=part(wet,"p1");
        assert flour.massMg()>100000:"flour absorbed water";
        assert water.massMg()<45000:"water portion was depleted";
        assert flour.inputs().contains("water"):"absorbed water joins the dough recipe";
        assert wet.effect().contains("粉に吸水"):"Japanese absorption feedback";
        assert wet.blocks().stream().anyMatch(b->"p0".equals(b.token())&&"powder_clump".equals(b.name())&&!b.loose()):"wet flour forms coherent clumps";
        assert wet.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.loose()):"unwetted flour remains loose";
        var replay=Meal.load(wet.save());
        assert replay.snapshot().equals(wet.snapshot())&&replay.blocks().equals(wet.blocks()):"save replay preserves wet powder";

        var split=TestCraft59.make("layer loaf 60 10 16;pour flour 80 18 16;pour water 40 14 16");
        assert split.snapshot().activeMg()==180000:"split absorption conserves mass";
        assert split.snapshot().parts().stream().allMatch(p->p.massMg()>0):"no absorbing part is overdrawn";
        assert part(split,"p2").massMg()<40000:"bread and flour share the poured water";

        String udon="ware bowl;layer flour 70;layer wheat 30;pour water 45;layer salt 5";
        var beforeKnead=TestCraft59.make(udon);
        assert beforeKnead.snapshot().parts().size()==4:"wetting leaves every original token usable";
        assert part(beforeKnead,"p2").massMg()>0:"some free water remains for kneading";
        beforeKnead.apply("knead p0,p1,p2,p3 1");
        assert beforeKnead.snapshot().parts().size()==1&&beforeKnead.snapshot().activeMg()==150000;
        var blend=beforeKnead.snapshot().parts().getFirst().craft().blend();
        assert abs(blend.protein()-.0971)<.0001:"udon protein ratio "+blend.protein();
        assert abs(blend.hydration()-.45)<1e-9:"udon hydration "+blend.hydration();
        assert beforeKnead.snapshot().parts().getFirst().product().equals("dough");
        assert volume(beforeKnead,"p0")>0:"shaggy dough has geometry";
        assert beforeKnead.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.loose()):"first mixing leaves loose dry bits";

        var worked=TestCraft59.make(udon+";knead p0,p1,p2,p3 80");
        assert worked.snapshot().parts().getFirst().craft().blend().equals(blend):"more work preserves the recipe";
        assert worked.blocks().stream().noneMatch(b->"p0".equals(b.token())&&b.loose()):"developed dough coheres";
        assert volume(worked,"p0")>0:"developed dough remains visible";

        System.out.println("TestPowder5214 OK: heaps, collapse, absorption clumps and dough ratios");
    }
}
