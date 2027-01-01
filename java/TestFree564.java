package cooking.engine;

import java.util.BitSet;
import static cooking.engine.TestCraft59.*;

public final class TestFree564 {
    private static int footprint(CurryModel.Meal m,String id,Ware526 ware){
        var area=new BitSet();
        for(var b:m.blocks())if(id.equals(b.token())){
            assert b.y()>=3&&b.y()+b.h()<=32;
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                assert ware.contains(x,z);
                area.set(32*z+x);
            }
        }
        return area.cardinality();
    }
    public static void main(String[] args)throws Exception{
        String column=" 60;size p0 4 4 6";
        var before=make("layer water"+column);
        var water=make("layer water"+column+";pool p0 30");
        var jam=make("layer jam"+column+";pool p0 1");
        assert volume(before,"p0")==volume(water,"p0");
        assert footprint(water,"p0",Ware526.PLATE)>footprint(jam,"p0",Ware526.PLATE);
        assert footprint(water,"p0",Ware526.PLATE)>footprint(before,"p0",Ware526.PLATE);
        assert water.snapshot().activeMg()==60000&&water.snapshot().parkedMg()==0;
        String stack="layer beef 100;size p0 4 8 5;pour water 30 16 16";
        var start=make(stack);var pooled=make(stack+";pool p1 30");
        assert volume(start,"p1")==volume(pooled,"p1");
        assert pooled.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()==3);
        assert start.blocks().stream().filter(b->"p0".equals(b.token())).toList()
            .equals(pooled.blocks().stream().filter(b->"p0".equals(b.token())).toList());
        var cup=make("ware saucer;pour water 120;pool p0 600");
        assert footprint(cup,"p0",Ware526.SAUCER)>0&&cup.snapshot().activeMg()==120000;
        reject(pooled,"pool p0 10");reject(water,"pool p0 0");reject(water,"pool p0 601");
        System.out.println("TestFree564 OK");
    }
}
