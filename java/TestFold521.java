package cooking.engine;

import java.util.*;

public final class TestFold521 {
    static CurryModel.Meal meal(String script)throws Exception{
        return CurryModel.script(Arrays.asList(("plate;"+script).split(";")),false);
    }
    public static void main(String[] args)throws Exception{
        var base="layer flour 40;size p0 10 10 1;layer mince 25;stuff p0 p1;pinch p0";
        var a=meal(base);var b=meal("variant 1;"+base);
        assert !a.blocks().equals(b.blocks())&&a.snapshot().activeMg()==65000;
        assert CurryModel.Meal.load(b.save()).blocks().equals(b.blocks());
        a.apply("pan p0,p1 sear 60 160");
        var steamed=meal("layer flour 100;layer water 55;knead p0,p1 40;stretch p0 16 12;layer mince 25;stuff p0 p1;pinch p0;steam p0,p1 180 100");
        for(var m:List.of(a,steamed)){
            assert m.dish().name().equals("餃子"):m.dish();
            int[] top=new int[32];var occupied=new BitSet();
            for(var c:m.blocks())if(c.token()!=null)for(int x=c.x();x<c.x()+c.w();x++)for(int z=c.z();z<c.z()+c.d();z++)for(int y=c.y();y<c.y()+c.h();y++){
                int key=y*1024+z*32+x;assert !occupied.get(key);occupied.set(key);top[x]=Math.max(top[x],y);
            }
            assert Arrays.stream(top).filter(n->n>0).distinct().count()>=3;
            assert m.blocks().stream().anyMatch(c->"p1".equals(c.token()));
        }
        System.out.println("TestFold521 OK");
    }
}
