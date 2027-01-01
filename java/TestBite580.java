package cooking.engine;

import java.util.*;
import static cooking.engine.TestCraft59.*;

public final class TestBite580 {
    public static void main(String[] args)throws Exception{
        String loaf="layer loaf 80;size p0 14 12 4";
        var m=make(loaf+";gnaw 16 10 5");
        var blocks=m.blocks();
        var textures=new Texture521(blocks,Map.of(),m.snapshot().parts(),Map.of(),List.of(),1);
        assert blocks.stream().anyMatch(b->b.token()==null&&b.name().equals("crumb")&&b.tile()==47);
        assert blocks.stream().anyMatch(b->"p0".equals(b.token())&&textures.interior(b)!=null
            &&textures.indices(b)[2]==textures.interior(b)[2]&&textures.indices(b)[0]!=textures.interior(b)[0]);
        // A tooth reaches deeper than the gap on either side.
        assert TestPlateOps.at(m,16,3,14)==null;
        assert TestPlateOps.at(m,18,3,14)!=null;
        assert Math.abs(m.snapshot().activeMg()-80000.*volume(m,"p0")/volume(make(loaf),"p0"))<=1;
        String stack="layer loaf 60;size p0 10 10 3;layer ham 20;size p1 10 10 1;layer loaf 60;size p2 10 10 3";
        var cut=make(stack+";bite 16 12 4");
        for(String id:List.of("p0","p1","p2"))
            assert cut.blocks().stream().anyMatch(b->id.equals(b.token())&&ServingGrid.biteMask(b.name())!=0):id;
        for(int y=3;y<10;y++)assert TestPlateOps.at(cut,16,y,12)==null;
        int top=volume(cut,"p2");
        cut.apply("eat p1 20");
        assert volume(cut,"p2")==top&&cut.blocks().stream().anyMatch(b->"p2".equals(b.token())&&b.y()==6);
        assert CurryModel.Meal.load(cut.save()).blocks().equals(cut.blocks());
        var shaved=make(loaf+";eat p0 20");
        assert shaved.blocks().stream().anyMatch(b->"p0".equals(b.token())&&(ServingGrid.biteMask(b.name())&1)!=0);
        var rice=make("scoop rice 100;bite 16 16 5");
        assert rice.blocks().stream().anyMatch(b->b.token()==null&&b.name().equals("crumb")&&b.tile()==2);
        var sauce=make("pour ketchup 25;bite 16 16 2");
        assert sauce.blocks().stream().anyMatch(b->b.token()==null&&b.name().equals("stain"));
        long left=rice.snapshot().activeMg();
        assert rice.eat("all",1000)==left&&rice.snapshot().activeMg()==0;
        assert rice.blocks().equals(Ware526.PLATE.empty().blocks);
        assert rice.dirtyWare().contains(Ware526.PLATE);
        sauce.bite(16,16,25);
        assert sauce.snapshot().activeMg()==0&&sauce.blocks().equals(rice.blocks());
        var bowl=make("ware donburi;scoop rice 100;pour ketchup 25;bite 16 16 3;eat all 125");
        assert bowl.blocks().equals(Ware526.DONBURI.empty().blocks);
        bowl.apply("ware plate");bowl.apply("ware donburi");
        assert bowl.blocks().equals(Ware526.DONBURI.empty().blocks);
        assert bowl.dirtyWare().contains(Ware526.DONBURI);
        assert make(loaf+";gnaw 16 10 5;eat all 80").blocks().equals(rice.blocks());
        System.out.println("TestBite580 OK");
    }
}
