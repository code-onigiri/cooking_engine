package cooking.engine;

import static cooking.engine.TestCraft59.make;
import static cooking.engine.TestCraft59.reject;

public class TestDeform516 {
    public static void main(String[] args)throws Exception {
        var soft=make("layer loaf 80;size p0 8 6 3;mash p0 10");
        var hard=make("layer loaf 80;size p0 8 6 3;mash p0 90");
        assert TestCraft59.volume(soft,"p0")!=TestCraft59.volume(hard,"p0");
        assert soft.snapshot().parts().getFirst().mm()!=hard.snapshot().parts().getFirst().mm();

        var torn=make("layer loaf 80;size p0 12 5 2;tear p0 3");
        assert torn.snapshot().parts().size()==3&&torn.snapshot().grossMg()==80000;
        assert torn.blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.w()*b.h()*b.d()).sum()==TestCraft59.volume(make("layer loaf 80;size p0 12 5 2"),"p0");

        var coarse=make("layer flour 100;size p0 8 8 3;grind p0 20");
        var fine=make("layer flour 100;size p0 8 8 3;grind p0 90");
        assert coarse.snapshot().activeMg()==100000&&fine.snapshot().activeMg()==100000;
        assert coarse.snapshot().parts().getFirst().mm()!=fine.snapshot().parts().getFirst().mm();
        var stack=make("scoop jp06214 90;scoop onion 45");
        var ground=make("scoop jp06214 90;scoop onion 45;grind p0 65");
        for(String id:java.util.List.of("p0","p1"))assert TestCraft59.volume(ground,id)==TestCraft59.volume(stack,id);
        assert ground.snapshot().activeMg()==135000;

        var dough=make("layer flour 100;layer water 40;knead p0,p1 60;stretch p0 10 8;proof p0 1800 32;bake p0 600 180");
        assert dough.snapshot().grossMg()==140000;
        assert dough.snapshot().parts().stream().anyMatch(p->p.token().equals("p0")&&p.product().equals("dough")&&p.waterMg()>0);
        assert dough.snapshot().clockSeconds()>=2400;

        var melted=make("layer cheese 40;melt p0 300 180");
        assert melted.snapshot().grossMg()==40000;
        assert melted.snapshot().parts().getFirst().tempC()>=45;

        var steamed=make("layer loaf 80;steam p0 300 90");
        assert steamed.snapshot().grossMg()==80000;
        assert steamed.snapshot().parts().getFirst().tempC()>20;
        assert steamed.snapshot().parts().getFirst().brown()==0;

        String base="layer flour 100;layer water 55;knead p0,p1 40;";
        var warm=make(base+"proof p0 1800 32");
        var cold=make(base+"proof p0 1800 5");
        assert warm.snapshot().parts().size()==1&&warm.snapshot().activeMg()==155000;
        assert TestCraft59.volume(warm,"p0")>TestCraft59.volume(cold,"p0"):warm.effect();
        assert make(base+"rollingpin p0 1;noodle p0 cut 4").candidates().stream().noneMatch(c->c.name().equals("ラーメン"));
        assert make("layer butter 50;melt p0 90 95").dish().name().equals("溶かしバター");
        assert make(base+"stretch p0 16 12;layer mince 25;stuff p0 p1;pinch p0;steam p0,p1 180 100").dish().name().equals("餃子");
        for(int n:new int[]{32,70})assert make("layer flour 100;layer water "+n+";knead p0,p1 50").snapshot().parts().size()==1;
        var wet=make("layer flour 100;layer water 71;knead p0,p1 50");
        var tooDry=make("layer flour 100;layer water 20;knead p0,p1 50");
        assert Material58.adhesion(wet.snapshot().parts().getFirst())>Material58.adhesion(tooDry.snapshot().parts().getFirst());
        reject(wet,"noodle p0 width 2");reject(tooDry,"noodle p0 width 2");
        tooDry.apply("layer water 25");tooDry.apply("knead p0,p1 60");
        assert tooDry.snapshot().activeMg()==145000&&tooDry.snapshot().parts().getFirst().craft().blend().hydration()==.45;
        reject(make("layer loaf 80;size p0 8 6 2"),"stretch p0 8 6");
        System.out.println("TestDeform516 OK");
    }
}
