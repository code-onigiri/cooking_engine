package cooking.engine;

import java.util.HashSet;
import java.util.Set;
import static cooking.engine.TestCraft59.make;

public class TestOrganic568 {
    static Set<Integer> footprint(String food,int grams,int cx)throws Exception{
        var meal=make("layer "+food+" "+grams+" "+cx+" 16");
        assert meal.snapshot().activeMg()==grams*1000L;
        Set<Integer> base=new HashSet<>();
        for(var b:meal.blocks())if("p0".equals(b.token())&&b.y()==3)
            for(int x=b.x();x<b.x()+b.w();x++)for(int z=b.z();z<b.z()+b.d();z++)
                base.add(64*(z-16)+x-cx);
        assert base.contains(0);
        return base;
    }
    public static void main(String[] args)throws Exception{
        for(String food:new String[]{"egg","beef","pork"}){
            var base=footprint(food,60,16);
            assert base.stream().anyMatch(i->!base.contains(-i)):food;
            assert !base.equals(footprint(food,60,14)):food;
            assert footprint(food,160,16).size()>base.size():food;
        }
        var egg=make("layer egg 60 16 16");
        int[] rings=new int[32];
        for(var b:egg.blocks())if("p0".equals(b.token())&&b.tile()==24)
            for(int y=b.y();y<b.y()+b.h();y++)rings[y]+=b.w()*b.d();
        assert rings[4]>rings[5]&&rings[5]>rings[6]&&rings[6]>0;
        var stack=make("layer beef 140 16 16;layer egg 60 16 16");
        int top=stack.blocks().stream().filter(b->"p0".equals(b.token())).mapToInt(b->b.y()+b.h()).max().orElseThrow();
        assert stack.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()==top);
        System.out.println("TestOrganic568 OK");
    }
}
