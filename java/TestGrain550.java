package cooking.engine;

import java.util.*;
import static cooking.engine.TestCraft59.*;

public class TestGrain550 {
    private static int footprint(CurryModel.Meal meal){
        var seen=new BitSet(1024);
        for(var b:meal.blocks())if("p0".equals(b.token()))
            for(int z=b.z();z<b.z()+b.d();z++)seen.set(z*32+b.x(),z*32+b.x()+b.w());
        return seen.cardinality();
    }
    public static void main(String[] args)throws Exception{
        for(String food:List.of("scoop rice 80","layer mince 40","layer onion 30","layer jp01048 90")){
            var before=make(food);var loose=make(food+";loosen p0 90");
            assert before.snapshot().equals(loose.snapshot()):food;
            assert volume(before,"p0")==volume(loose,"p0"):food;
            assert !before.blocks().equals(loose.blocks()):food;
        }
        var rice=make("scoop rice 80;loosen p0 1");
        assert footprint(rice)<footprint(make("scoop rice 80;loosen p0 100"));
        reject(rice,"loosen p0 0");reject(rice,"loosen p0 101");
        reject(make("pour water 50"),"loosen p0 50");
        String layers="scoop rice 80;layer egg 40;layer mince 40;stir p0,p1,p2 ";
        var one=make(layers+"1");var two=make(layers+"2");var three=make(layers+"3");
        assert !one.blocks().equals(two.blocks())&&!two.blocks().equals(three.blocks());
        for(String id:List.of("p0","p1","p2"))
            assert volume(one,id)==volume(two,id)&&volume(two,id)==volume(three,id);
        String mixed="layer mince 40;layer jp01048 90;layer onion 30;loosen p2 80";
        var before=make(mixed);var after=make(mixed+";stir p0,p1,p2 6");
        for(String id:List.of("p0","p1","p2"))assert volume(before,id)==volume(after,id):id;
    }
}
