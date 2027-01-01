package cooking.engine;

public final class TestCheese529 {
    private static boolean has(CurryModel.Meal meal,String token,int x,int y,int z) {
        return meal.blocks().stream().filter(b->token.equals(b.token())).anyMatch(b->x>=b.x()&&x<b.x()+b.w()&&y>=b.y()&&y<b.y()+b.h()&&z>=b.z()&&z<b.z()+b.d());
    }

    public static void main(String[] args)throws Exception {
        var cheese=TestCraft59.make("layer cheese 50;melt p0 90 95;pull p0 16");
        assert cheese.snapshot().activeMg()==50000;
        assert cheese.effect().contains("チーズ糸"):cheese.effect()+" "+cheese.snapshot().parts();
        int first=16-(16-1)/2, end=first+15;
        assert has(cheese,"p0",16,4,first)&&has(cheese,"p0",16,4,end);
        assert java.util.stream.IntStream.range(13,20).anyMatch(x->has(cheese,"p0",x,3,first+7)):"bridge should sag";
        assert cheese.blocks().stream().filter(b->"p0".equals(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum()>12;

        String slice=";size p0 8 8 1;bake p0 180 ";
        var little=TestCraft59.make("layer cheese 20"+slice+"95");
        var warm=TestCraft59.make("layer cheese 30"+slice+"55");
        var hot=TestCraft59.make("layer cheese 30"+slice+"95");
        int area=TestCraft59.volume(hot,"p0");
        assert TestCraft59.volume(little,"p0")<=80&&area>TestCraft59.volume(little,"p0");
        assert area>TestCraft59.volume(warm,"p0")&&area<=120;
        var film=hot.blocks().stream().filter(b->"p0".equals(b.token())).toList();
        hot.apply("bake p0 90 120");
        assert hot.blocks().stream().filter(b->"p0".equals(b.token())).toList().equals(film):"a second bake must not extend the film";
        var soft=Body525.of(hot.snapshot().parts().getFirst());
        hot.apply("store chill 3600");
        var firm=Body525.of(hot.snapshot().parts().getFirst());
        assert firm.hardness()>soft.hardness()&&firm.stretch()<soft.stretch();
        TestCraft59.reject(hot,"pull p0 12");

        String toast="layer loaf 80;size p0 8 8 5;layer cheese 40;size p1 8 8 2;melt p1 ";
        var softEdge=TestCraft59.make(toast+"90 95");
        var edge=TestCraft59.make(toast+"180 120");
        int warmY=softEdge.blocks().stream().filter(b->"p1".equals(b.token())).mapToInt(b->b.y()).min().orElseThrow();
        assert warmY<8&&edge.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()<warmY&&b.y()<=6);
        assert TestCraft59.volume(edge,"p1")<=160&&edge.snapshot().grossMg()==120000;

        var cold=TestCraft59.make("layer cheese 60");
        TestCraft59.reject(cold,"pull p0 12");
        var dough=TestCraft59.make("layer flour 60;layer water 30;knead p0,p1 100;pull p0 12");
        assert dough.snapshot().activeMg()==90000&&dough.effect().contains("伸ばした"):dough.effect();

        var torn=TestCraft59.make("layer cheese 60;melt p0 90 95;size p0 8 3 2");
        int before=torn.snapshot().parts().size();
        torn.apply("pull p0 24");
        assert torn.snapshot().activeMg()==60000&&torn.snapshot().parts().size()==before+1;
        System.out.println("TestCheese529 OK; example: layer cheese 50;melt p0 90 95;pull p0 16");
    }
}
