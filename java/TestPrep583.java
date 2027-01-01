package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestPrep583 {
    private static CookingEngine.Part part(CurryModel.Meal m,String id){
        return m.snapshot().parts().stream().filter(p->id.equals(p.token())).findFirst().orElseThrow();
    }
    public static void main(String[] args)throws Exception{
        String fish="layer jp10134 80",cut=fish+";prep p0 fillet";
        var fillets=make(cut);
        assert fillets.snapshot().activeMg()==80000&&fillets.snapshot().parts().size()==3;
        assert volume(fillets,"p0")+volume(fillets,"p1")+volume(fillets,"p2")==volume(make(fish),"p0");
        assert part(fillets,"p1").product().equals("bone")&&part(fillets,"p1").inputs().contains("jp10134");
        assert !part(fillets,"p0").product().equals("bone")&&!part(fillets,"p2").product().equals("bone");
        reject(fillets,"prep p1 score");reject(fillets,"prep p0 debone");
        reject(CurryModel.Meal.load(fillets.save()),"prep p2 fillet");
        var soup=make(cut+";pour water 240;simmer p3,p1 480 95;layer potato 50;simmer p3,p4 120 95");
        assert soup.snapshot().grossMg()==370000;
        assert part(soup,"p3").massMg()>part(soup,"p3").waterMg();
        assert part(soup,"p3").inputs().contains("jp10134");
        soup.apply("prep p1 aside");
        assert soup.snapshot().parts().stream().noneMatch(p->p.product().equals("bone"));
        assert soup.snapshot().grossMg()==370000&&soup.snapshot().parkedMg()>0;
        assert part(soup,"p0").massMg()==part(fillets,"p0").massMg();
        assert part(soup,"p4").tempC()>part(soup,"p0").tempC();
        String chicken="layer chicken 100;size p0 12 8 4;prep p0 debone";
        var meat=make(chicken);var scored=make(chicken+";prep p0 score");
        assert part(meat,"p1").product().equals("bone")&&scored.snapshot().activeMg()==100000;
        assert volume(meat,"p0")==volume(scored,"p0")&&!meat.blocks().equals(scored.blocks());
        reject(scored,"prep p0 score");reject(meat,"prep p0 fillet");
        var washed=make("layer potato 80;prep p0 wash;prep p0 peel");
        assert washed.snapshot().parkedMg()>0&&washed.snapshot().grossMg()==80000;
        assert washed.snapshot().parts().stream().anyMatch(p->p.product().equals("skin"));
        reject(washed,"prep p0 peel");reject(washed,"prep p0 wash");reject(washed,"prep p0 score");
        var egg=make("layer egg 60;prep p0 crack");
        assert egg.snapshot().activeMg()==60000&&part(egg,"p1").product().equals("shell");
        assert egg.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.tile()==24);
        reject(egg,"prep p0 crack");reject(egg,"prep p1 crack");reject(make("layer white 40"),"prep p0 crack");
        reject(make("pour water 60"),"prep p0 wash");
        System.out.println("TestPrep583 OK");
    }
}
