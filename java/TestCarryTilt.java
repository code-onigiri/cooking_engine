package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Meal;

public final class TestCarryTilt {
    private static Map<String,Integer> volumes(Meal meal){
        var result=new HashMap<String,Integer>();
        for(var b:meal.blocks())if(b.token()!=null)result.merge(b.token(),b.w()*b.h()*b.d(),Integer::sum);
        return result;
    }
    private static int left(Meal meal,String id){
        return meal.blocks().stream().filter(b->id.equals(b.token())).mapToInt(CurryModel.Block::x).min().orElseThrow();
    }
    public static void main(String[] args)throws Exception{
        var sandwich=Meal.empty();
        for(String line:List.of("layer loaf 40","layer ham 30","layer loaf 40"))sandwich.apply(line);
        int base=left(sandwich,"p0"),inside=left(sandwich,"p1");
        sandwich.apply("carrytilt 1 0");
        assert left(sandwich,"p0")==base;
        sandwich.apply("carrytilt 8 0");
        int slide=left(sandwich,"p0")-base;
        assert slide>0&&left(sandwich,"p1")==inside+slide&&left(sandwich,"p2")==base+slide;
        var water=Meal.empty();
        water.apply("pour water 20");
        int start=left(water,"p0");
        water.apply("carrytilt -2 0");
        assert left(water,"p0")<start;
        var pile=Meal.empty();
        for(String line:List.of("variant 123","layer potato 80","layer jp06214 70","knife p0,p1 chop","heap all 8 -70"))pile.apply(line);
        for(var meal:List.of(pile,water,sandwich)){
            var before=volumes(meal);
            long mass=meal.snapshot().activeMg();
            for(String line:List.of("carrytilt 8 -8","carrytilt 8 -8","carrytilt 0 0"))meal.apply(line);
            assert volumes(meal).equals(before)&&meal.snapshot().activeMg()==mass;
            assert Meal.load(meal.save()).blocks().equals(meal.blocks());
            long rev=meal.revision();
            try{meal.apply("carrytilt -9 0");throw new AssertionError();}catch(IllegalArgumentException expected){}
            assert rev==meal.revision();
        }
    }
}
