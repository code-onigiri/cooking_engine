package cooking.engine;

import static cooking.engine.TestCraft59.make;
import static cooking.engine.TestCraft59.volume;

public final class TestStrand5228 {
    private static CookingEngine.Part part(CurryModel.Meal m,String id){
        return m.snapshot().parts().stream().filter(p->p.token().equals(id)).findFirst().orElseThrow();
    }
    private static int span(CurryModel.Meal m,String id){
        var blocks=m.blocks().stream().filter(b->id.equals(b.token())).toList();
        int width=blocks.stream().mapToInt(b->b.x()+b.w()).max().orElseThrow()-blocks.stream().mapToInt(CurryModel.Block::x).min().orElseThrow();
        int depth=blocks.stream().mapToInt(b->b.z()+b.d()).max().orElseThrow()-blocks.stream().mapToInt(CurryModel.Block::z).min().orElseThrow();
        return width+depth;
    }
    public static void main(String[] args)throws Exception{
        var thin=make("layer jp01043 80;pour water 160;boil p1,p0 90 100");
        var thick=make("layer jp01041 80;pour water 160;boil p1,p0 90 100");
        long thinGain=part(thin,"p0").massMg()-80000,thickGain=part(thick,"p0").massMg()-80000;
        assert thinGain>thickGain*1.2:"thin strands hydrate faster: "+thinGain+" vs "+thickGain;
        for(var m:new CurryModel.Meal[]{thin,thick}){
            assert part(m,"p1").waterMg()>10;
            assert m.snapshot().activeMg()+m.snapshot().vaporMg()==m.snapshot().grossMg();
            assert part(m,"p0").inputs().getFirst().startsWith("jp010");
        }

        var dry=make("layer jp01063 60");
        assert dry.blocks().stream().noneMatch(b->"p0".equals(b.token())&&b.tile()==59);
        var boiled=make("layer jp01063 60;pour water 180;boil p1,p0 120 100");
        assert boiled.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.tile()==59):"boiled surface should be wet";
        assert Noodles529.wetness(part(boiled,"p0"))>Noodles529.wetness(part(dry,"p0"));

        var loose=make("layer jp01039 45;noodle p0 tangle 1");
        var tight=make("layer jp01039 45;noodle p0 tangle 8");
        assert span(tight,"p0")<span(loose,"p0"):span(tight,"p0")+" vs "+span(loose,"p0");
        assert tight.snapshot().activeMg()==loose.snapshot().activeMg();
        assert tight.effect().contains("緊結");

        String bowl="ware auto;layer jp01048 115;pour stock409 355;simmer p1,p0 90 95";
        var resting=make(bowl);
        var lifted=make(bowl+";lift p0 12");
        assert volume(lifted,"p1")==volume(resting,"p1"):"lifting displaces but does not lose broth geometry";
        assert Audit553.inspect(lifted).isEmpty():Audit553.inspect(lifted);
        assert lifted.blocks().stream().filter(b->b.name().equals("chopsticks")).anyMatch(tool->
                lifted.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.y()<=tool.y()+1&&b.y()+b.h()>tool.y()+1
                        &&b.z()<=tool.z()&&b.z()+b.d()>tool.z()&&b.x()<tool.x()+tool.w()&&b.x()+b.w()>tool.x()));
        long beforeBite=lifted.snapshot().activeMg();
        lifted.apply("slurp p0 30");
        assert beforeBite-lifted.snapshot().activeMg()>=29990&&volume(lifted,"p1")==volume(resting,"p1");
        assert CurryModel.Meal.load(lifted.save()).blocks().equals(lifted.blocks());

        String dough="ware bowl;layer flour 70;layer wheat 30;pour water 45;layer salt 5;knead p0,p1,p2,p3 1;dough p0 work 60;dough p0 rest 1800 20;rollingpin p0 1;dough p0 fold 1;noodle p0 width 3";
        var hand=make(dough);
        assert hand.snapshot().parts().stream().filter(Noodles529::noodle).allMatch(p->p.craft().blend()!=null&&p.cut().equals("julienne")&&p.mm()==3);
        hand.apply("pour water 350");
        String bath=hand.snapshot().parts().stream().filter(Craft59::plainWater).findFirst().orElseThrow().token();
        long raw=hand.snapshot().parts().stream().filter(Noodles529::noodle).mapToLong(CookingEngine.Part::massMg).sum();
        hand.apply("boil "+bath+",all 180 100");
        var strands=hand.snapshot().parts().stream().filter(Noodles529::noodle).toList();
        assert strands.stream().mapToLong(CookingEngine.Part::massMg).sum()>raw;
        assert strands.stream().allMatch(p->p.craft().blend()!=null&&p.cut().equals("julienne"));
        assert hand.blocks().stream().anyMatch(b->"noodle".equals(b.name())&&b.tile()==59);

        var board=make("layer flour 70;layer wheat 30;pour water 45;layer salt 5;knead p0,p1,p2,p3 60;rollingpin p0 1;noodle p0 width 3");
        var pot=make("ware bowl;pour water 250");
        var pour=new CurryModel.Meal.Pour();
        var strips=board.snapshot().parts();
        for(var p:strips)pour.move(board,pot,"layer",p.token(),p.massMg(),16,16);
        assert board.snapshot().activeMg()==0&&pot.snapshot().activeMg()==400000;
        assert pot.snapshot().parts().stream().filter(Noodles529::handCut).count()==strips.size();
        assert CurryModel.Meal.load(pot.save()).blocks().equals(pot.blocks());
        System.out.println("TestStrand5228 OK");
    }
}
