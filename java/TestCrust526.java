package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;

/** Bite debris remains visual-only and texture pages retain 32px tiles. */
public final class TestCrust526 {
    public static void main(String[] args) {
        var model=new CurryModel();
        var bread=new Block("bread",47,4,3,4,6,2,6,"b");
        model.blocks.add(bread);
        var part=new CookingEngine.Part("b","bread",true,80000,120,150,90,24,"bread",List.of("flour"),null,0,0,0,.2,"sliced",0,0,0,.4,5000,0,0);
        var grid=new ServingGrid(model,CurryModel.Kind.PLATE);
        var before=List.copyOf(model.blocks);
        var removed=grid.scoop(6,6,2);
        grid.crumbs(before,List.of(part));
        var rendered=grid.model();
        assert removed.get("b")>0;
        assert rendered.blocks.stream().anyMatch(b->b.name().equals("crumb")&&b.token()==null);
        assert rendered.blocks.stream().filter(b->"b".equals(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum()
            + removed.get("b")*bread.w()*bread.h()*bread.d()==bread.w()*bread.h()*bread.d();

        var beef=new Block("beef",4,0,0,0,2,2,2,"m");
        var meat=new CookingEngine.Part("m","fried beef",true,80000,120,150,90,24,"beef",List.of("beef"),null,0,0,0,.2,"none",0,0,0,.4,5000,0,0);
        var texture=new Texture521(List.of(beef),Map.of("m",new Plate512.Face(.5,.2,true)),List.of(meat),Map.of(),List.of("fry m"),99);
        assert texture.indices(beef).length==6;
        System.out.println("TestCrust526 OK");
    }
}
