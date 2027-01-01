package cooking.engine;

public final class TestBody525 {
    public static void main(String[] args) throws Exception {
        var session=CookingEngine.open();
        session.use("serving","plate");
        session.add("loaf",80);
        Body525 body=Body525.of(session.snapshot().parts().getFirst());
        assert body.hardness()>=0&&body.hardness()<=1;
        assert body.elasticity()>=0&&body.elasticity()<=1;
        assert body.adhesion()>=0&&body.adhesion()<=1;
        assert body.brittleness()>=0&&body.brittleness()<=1;
        assert body.stretch()>=0&&body.stretch()<=1;
        var cut=TestCraft59.make("layer loaf 80;knife p0 cut 2 chef 100");
        assert cut.snapshot().parts().size()==2&&cut.snapshot().activeMg()==80000;
        TestCraft59.reject(TestCraft59.make("layer loaf 80"),"knife p0 cut 2 chef 1");
        TestCraft59.reject(TestCraft59.make("layer loaf 80"),"knife p0 cut 2 chef");
        var load=TestCraft59.make("layer tofu 300;size p0 2 2 5;layer loaf 100;load p0");
        assert load.snapshot().activeMg()==400000&&TestCraft59.volume(load,"p0")==4:load.effect();
        var broken=TestCraft59.make("layer cheese 60;melt p0 90 95;size p0 8 3 2");
        var before=broken.snapshot();
        broken.apply("pull p0 24");
        assert broken.snapshot().parts().size()==before.parts().size()+1&&broken.snapshot().activeMg()==before.activeMg():broken.snapshot();
        System.out.println("TestBody525 OK");
    }
}
