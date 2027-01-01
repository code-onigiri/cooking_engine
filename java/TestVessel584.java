package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public final class TestVessel584 {
    static double food(Meal m){
        return m.snapshot().parts().stream().filter(p->p.token().equals("p0")).findFirst().orElseThrow().tempC();
    }
    static double wall(Meal m){
        return m.snapshot().station().vessels().stream().filter(v->v.device().equals("pan")).findFirst().orElseThrow().tempC();
    }
    public static void main(String[] args)throws Exception{
        String base="layer beef 180;size p0 12 10 7;vessel p0 ";
        var fast=make(base+"copper 2 open 20 220");
        var slow=make(base+"clay 2 open 20 220");
        var thick=make(base+"copper 8 open 20 220");
        assert wall(fast)>wall(slow)&&wall(fast)>wall(thick);
        assert food(fast)>food(slow)&&food(fast)>food(thick);

        String sear=base+"iron 5 open 90 220";
        var hot=make(sear);
        assert !hot.effect().contains("焦げ付き 0%"):hot.effect();
        var covered=make(sear+";vessel p0 iron 5 lid 30 20");
        var open=make(sear+";vessel p0 iron 5 open 30 20");
        var cold=make(sear+";vessel p0 steel 5 lid 30 20");
        assert wall(hot)>wall(covered)&&wall(covered)>wall(open);
        double heating=hot.qualitySurface().vessel.contactC(),cooling=covered.qualitySurface().vessel.contactC();
        assert heating>20&&heating<wall(hot)&&cooling>wall(covered)&&cooling<wall(hot);
        assert food(covered)>food(cold);
        assert covered.snapshot().grossMg()==180000&&covered.snapshot().parkedMg()==0;
        assert covered.snapshot().clockSeconds()==hot.snapshot().clockSeconds()+30;
        reject(covered,"vessel p0 bronze 5 lid 30 180");
        reject(covered,"vessel p0 iron 0 lid 30 180");
        reject(covered,"vessel p0 iron 5 closed 30 180");
        reject(covered,"vessel p0 iron 5 lid 0 180");
        reject(covered,"vessel p0 iron 5 lid 30 251");
        var source=new CurryModel();
        source.token="p0";
        source.box("food",4,10,3,11,12,7,10);
        for(String tool:new String[]{"pan","pot"}){
            var thinView=Tools539.show(source,tool,false,fast.qualitySurface().vessel);
            var thickView=Tools539.show(source,tool,false,thick.qualitySurface().vessel);
            var clayView=Tools539.show(source,tool,false,slow.qualitySurface().vessel);
            var closedView=Tools539.show(source,tool,false,covered.qualitySurface().vessel);
            for(var view:new CurryModel[]{thinView,thickView,clayView,closedView}){
                TestTools539.validate(view);
                assert view.blocks.contains(source.blocks.getFirst());
            }
            assert thinView.blocks.stream().noneMatch(b->b.name().startsWith("tool_lid"));
            assert closedView.blocks.stream().anyMatch(b->b.name().equals("tool_lid")&&b.y()>=10);
            assert closedView.blocks.stream().anyMatch(b->b.name().equals("tool_lid_knob"));
            assert clayView.blocks.stream().anyMatch(b->b.name().equals("tool_wall")&&b.tile()==Tools539.CLAY);
            var thinBase=thinView.blocks.stream().filter(b->b.name().equals("tool_base")).findFirst().orElseThrow();
            var thickBase=thickView.blocks.stream().filter(b->b.name().equals("tool_base")).findFirst().orElseThrow();
            assert thinBase.tile()==Tools539.COPPER&&thinBase.h()<thickBase.h();
            int depth=tool.equals("pan")?Ware526.PAN.depth:Ware526.STOCKPOT.depth;
            assert thinView.blocks.stream().anyMatch(b->b.name().equals("tool_lip")&&b.y()+b.h()==3+depth);
        }
        System.out.println("TestVessel584 OK");
    }
}
