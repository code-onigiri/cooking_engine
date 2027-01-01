package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public class TestCut596 {
    static int tissue(Meal meal,String name){
        return meal.blocks().stream().filter(b->b.token()!=null&&b.name().equals(name)).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    public static void main(String[] args)throws Exception{
        String base="layer jp07006 100;size p0 10 8 5;anatomy p0";
        var whole=make(base);
        var round=make(base+";carve p0 round 0 3");
        assert round.snapshot().parts().size()==4;
        assert round.snapshot().parts().getFirst().mm()<whole.snapshot().parts().getFirst().mm();
        for(String mode:new String[]{"round 0 3","round 22.5 3","roll 0 3","julienne 0 2","flower 15 3"}){
            var cut=make(base+";carve p0 "+mode);
            assert cut.snapshot().activeMg()==100000;
            for(String name:new String[]{"skin","seed","pulp"})assert tissue(cut,name)==tissue(whole,name):mode;
            for(var p:cut.snapshot().parts()){
                int count=volume(cut,p.token());
                assert count>0&&Math.abs(p.massMg()-100000.*count/volume(whole,"p0"))<100:mode;
            }
            if(mode.startsWith("julienne"))assert cut.snapshot().parts().size()>4;
            if(mode.startsWith("flower"))assert volume(cut,"p0")<10*8*3;
            if(!mode.equals("round 0 3"))assert !cut.blocks().equals(round.blocks()):mode;
        }
        for(String bad:new String[]{"round NaN 2","roll 0 0","round 0 32","cube 0 2","flower 0"})reject(whole,"carve p0 "+bad);
        reject(make("pour water 50"),"carve main round 0 2");
        System.out.println("TestCut596 OK");
    }
}
