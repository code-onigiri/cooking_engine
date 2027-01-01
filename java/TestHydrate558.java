package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestHydrate558 {
    private static CookingEngine.Part food(CurryModel.Meal meal,String id){
        return meal.snapshot().parts().stream().filter(p->p.token().equals(id)).findFirst().orElseThrow();
    }
    public static void main(String[] args)throws Exception{
        for(String key:new String[]{"jp01039","rice","loaf"}){
            String base="layer water 120;layer "+key+" 60";
            var raw=make(base);var wet=make(base+";hydrate p0,p1 120");
            long gain=food(wet,"p1").waterMg()-food(raw,"p1").waterMg();
            assert gain>0&&gain==food(raw,"p0").waterMg()-food(wet,"p0").waterMg():key;
            assert wet.snapshot().activeMg()==180000&&volume(wet,"p1")>volume(raw,"p1"):key;
            reject(raw,"hydrate p1,p0 60");reject(raw,"hydrate p0,p1 0");reject(raw,"dry p0 120 150");
        }
        reject(make("layer water 10 7 16;layer loaf 15 24 16"),"hydrate p0,p1 60");
        String bed="layer loaf 80;size p0 10 10 4;layer water 60;size p1 ";
        var patch=make(bed+"4 4 1;hydrate p1,p0 5");
        var full=make(bed+"10 10 1;hydrate p1,p0 5");
        assert food(patch,"p0").waterMg()<food(full,"p0").waterMg();
        var deep=make(bed+"4 4 1;hydrate p1,p0 180");
        assert TestCoat549.wetFloor(deep)<TestCoat549.wetFloor(patch);
        assert deep.snapshot().activeMg()==140000;
        String base="layer water 60;layer loaf 35;hydrate p0,p1 60";
        var wet=make(base);var dry=make(base+";dry p1 600 180");
        long loss=wet.snapshot().activeMg()-dry.snapshot().activeMg();
        assert loss>0&&loss==dry.snapshot().vaporMg()-wet.snapshot().vaporMg();
        assert food(dry,"p0").massMg()==food(wet,"p0").massMg();
        assert volume(dry,"p1")<volume(wet,"p1");
        var again=make(base+";dry p1 600 180;hydrate p0,p1 60");
        assert food(again,"p1").waterMg()>food(dry,"p1").waterMg();
        String pot="layer water 150;layer rice 60";
        assert volume(make(pot+";simmer p0,p1 180 95"),"p1")>volume(make(pot),"p1");
        TestCoat549.localDip(make(TestCoat549.PATCH),make(TestCoat549.PATCH+";hydrate p3,p0 180"));
        System.out.println("TestHydrate558 OK");
    }
}
