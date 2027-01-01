package cooking.engine;

import static cooking.engine.TestCraft59.make;

public class TestProof536 {
    public static void main(String[] args)throws Exception {
        var dough=make("layer loaf 60;proof p0 1800 32");
        assert dough.blocks().stream().anyMatch(b->b.tile()==60);
        assert dough.snapshot().activeMg()==60000;
        var baked=make("layer loaf 60;proof p0 1800 32;bake p0 180 200");
        assert baked.blocks().stream().anyMatch(b->b.name().equals("split_crust"));
        assert baked.snapshot().grossMg()==60000;
        assert TestCraft59.volume(baked,"p0")>TestCraft59.volume(dough,"p0");
        var hot=make("layer loaf 60;proof p0 1800 55;bake p0 180 200");
        assert hot.blocks().stream().noneMatch(b->b.name().equals("split_crust"));
        assert TestCraft59.volume(hot,"p0")<TestCraft59.volume(baked,"p0");
        var steamed=make("layer loaf 60;proof p0 1800 32;steam p0 180 100");
        assert steamed.blocks().stream().noneMatch(b->b.name().equals("split_crust"));
        TestCraft59.reject(dough,"proof p0 1800 61");

        var pizza=make("layer loaf 60;size p0 8 8 1;pizza p0 12");
        assert pizza.effect().contains("縁");
        assert pizza.blocks().stream().anyMatch(b->b.y()>3);

        var noodles=make("layer flour 60;layer water 24;knead p0,p1 50;noodle p0 strand 3");
        assert noodles.blocks().stream().filter(b->"p0".equals(b.token())).allMatch(b->b.tile()==22);
        assert noodles.snapshot().activeMg()==84000;
        TestCraft59.reject(make("layer beef 50"),"pizza p0 10");
        TestCraft59.reject(make("layer flour 50"),"noodle p0 strand 3");
        System.out.println("TestProof536 OK");
    }
}
