package cooking.engine;

import static cooking.engine.TestCraft59.*;
import java.util.*;

public class TestFlow530 {
    static int area(CurryModel.Meal m,String token){
        BitSet footprint=new BitSet();
        for(var b:m.blocks())if(token.equals(b.token()))for(int z=b.z();z<b.z()+b.d();z++)footprint.set(z*32+b.x(),z*32+b.x()+b.w());
        return footprint.cardinality();
    }
    public static void main(String[] args)throws Exception{
        var flat=make("pour water 120");var deep=make("ware bowl;pour water 120");var thick=make("pour jam 120");
        assert area(flat,"p0")>area(thick,"p0");
        var bowl=Ware526.BOWL;
        assert area(deep,"p0")==Math.round(bowl.basin().cardinality()*bowl.depth*120./bowl.capacityMl);
        for(var m:List.of(flat,deep,thick))assert m.snapshot().activeMg()==120000;
        var bread=make("layer loaf 80;size p0 14 12 4;pour ketchup 42");
        assert bread.snapshot().activeMg()==122000&&bread.snapshot().parts().getFirst().massMg()>80000;
        assert bread.blocks().stream().anyMatch(b->b.tile()==59&&b.y()<6);
        var rice=make("scoop rice 120;pour ketchup 42");
        assert rice.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.tile()==59);
        long retained=TestCoat549.mass(rice,"p0")-120000;
        assert retained>0&&retained<42000&&TestCoat549.mass(rice,"p1")==42000-retained;
        var drained=make("scoop rice 120;pour ketchup 42;eat p1 42");
        assert drained.snapshot().activeMg()==120000+retained&&volume(drained,"p1")==0;
        assert drained.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.tile()==59);
        assert make("scoop rice 120;pour ketchup 42;eat ketchup 42").blocks().equals(drained.blocks());
        var meat=make("layer beef 110;size p0 10 8 4;pour ketchup 42 19 16");
        assert meat.snapshot().parts().getFirst().massMg()==110000;
        assert meat.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()==3);
        assert meat.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()>=7);
        var film=make("ware bowl;pour stock409 240;pour oil 12");
        assert film.blocks().stream().filter(b->"p1".equals(b.token())).allMatch(b->b.name().equals("film_layer")&&b.y()>3&&b.h()==1);
        var dryOil=make("pour water 10 8 16;pour oil 10 24 16");
        assert dryOil.blocks().stream().noneMatch(b->b.name().equals("film_layer"));
        var apart=make("layer loaf 30 9 16;pour water 10 24 16");
        assert apart.snapshot().parts().getFirst().massMg()==30000;
        System.out.println("TestFlow530 OK: flat/deep/thick footprint "+area(flat,"p0")+"/"+area(deep,"p0")+"/"+area(thick,"p0"));
    }
}
