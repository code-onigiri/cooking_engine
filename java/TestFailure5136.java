package cooking.engine;

import static cooking.engine.TestCraft59.*;

public final class TestFailure5136 {
    static boolean fault(CurryModel.Meal m,String fault){
        return Quality560.evaluate(m,Audit553.inspect(m)).faults().contains(fault);
    }
    public static void main(String[] args)throws Exception{
        String milk="ware small;pour milk 480;reduce p0 ";
        var full=make(milk+"240 150");var s=full.snapshot();
        assert full.boiloverMg()>0&&full.boiloverMg()==s.discardedMg():full.effect();
        assert s.vaporMg()>0&&s.vaporMg()+s.activeMg()+full.boiloverMg()==480000;
        assert fault(full,"吹きこぼれ")&&full.effect().contains("吹きこぼれ");
        assert make(milk+"90 90").boiloverMg()==0;
        assert make(milk.replace("480","220")+"240 150").boiloverMg()==0;
        String fry=TestCoat549.FRIED.replace("60 170","360 195");
        var loose=make(fry.replace("p0 85","p0 5"));var firm=make(fry);
        assert fault(loose,"衣の脱落")&&!fault(firm,"衣の脱落"):loose.effect()+" / "+firm.effect();
        assert loose.blocks().stream().anyMatch(b->"p2".equals(b.token())&&b.tile()==63);
        assert loose.snapshot().grossMg()==120000;
        var steak=make("layer beef 180;size p0 12 10 7;pan p0 sear 140 230");
        assert fault(steak,"加熱不足")&&fault(steak,"焦げ");
        System.out.println("TestFailure5136 OK: "+full.effect()+" / "+loose.effect());
    }
}
