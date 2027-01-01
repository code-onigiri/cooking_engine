package cooking.engine;

/** Checks the public plate reduction path against the session's evaporation ledger. */
public final class TestBoil537 {
    static int volume(CurryModel.Meal meal){
        return meal.qualityBlocks().stream().filter(b->"p0".equals(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    public static void main(String[] args) throws Exception {
        var meal = TestCraft59.make("layer water 500;reduce p0 600 200");
        var state = meal.snapshot();
        assert state.vaporMg() > 0 : state;
        assert state.activeMg() + state.parkedMg() + state.discardedMg() + state.vaporMg() == state.grossMg() : state;
        assert state.parts().stream().anyMatch(p -> p.token().equals("p0") && p.massMg() < 500_000);
        TestCraft59.reject(TestCraft59.make("layer water 30"), "reduce p0 0 100");
        TestCraft59.reject(TestCraft59.make("layer water 30"), "reduce p0 601 100");
        TestCraft59.reject(TestCraft59.make("layer water 30"), "reduce p0 60 201");
        TestCraft59.reject(TestCraft59.make("layer water 30"),"reduce p0 60 89");
        var hot=TestCraft59.make("pour stock409 260;layer potato 65;boil p0,p1 540 100");
        assert hot.blocks().stream().anyMatch(b->b.name().equals("bubble"));
        var drained=TestCraft59.make("layer jp01039 90;pour water 160;boil p1,p0 90 100;sieve p0,p1 drain;equip sieve");
        assert drained.snapshot().parts().size()==1&&drained.snapshot().parts().getFirst().token().equals("p0");
        assert drained.snapshot().parkedMg()>0&&drained.snapshot().grossMg()==250000;
        var sauce=TestCraft59.make("pour ketchup 145;reduce p0 240 165");
        assert sauce.snapshot().vaporMg()>0&&sauce.blocks().stream().anyMatch(b->b.name().equals("fond")):sauce.effect();
        TestCraft59.reject(sauce,"peel p0 5");sauce.apply("peel p0 90");
        assert sauce.blocks().stream().anyMatch(b->b.name().equals("scraped"));
        var pulses=TestCraft59.make("ware pot;pour ketchup 145");
        int initial=volume(pulses);
        for(int i=0;i<24;i++)pulses.apply("reduce p0 10 165");
        var reduced=pulses.snapshot();
        assert reduced.vaporMg()>0&&reduced.grossMg()==145000;
        assert volume(pulses)==Math.max(1,Math.round(initial*reduced.activeMg()/145000.)) : "fractional evaporation drift";
        assert pulses.blocks().stream().anyMatch(b->b.name().equals("fond")):"short heating pulses never browned";
        assert CurryModel.Meal.load(pulses.save()).blocks().equals(pulses.blocks());
        System.out.println("TestBoil537 OK: vapor "+state.vaporMg()+" mg");
    }
}
