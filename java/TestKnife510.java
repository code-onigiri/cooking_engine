package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Meal;

/** Executable geometry, mass-conservation, and syntax checks for Knife510. */
public final class TestKnife510 {
    private static Meal make(String recipe)throws Exception{return TestCraft59.make(recipe);}
    private static int volume(Meal m,String token){return m.blocks().stream().filter(b->token.equals(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum();}
    public static void main(String[] args)throws Exception{
        for(String kind:List.of("cut","chop","shave","pound","carve")){
            Meal m=make("layer loaf 80;size p0 12 8 3;knife p0 "+kind+" 4");
            assert m.snapshot().parts().size()==(kind.equals("pound")?1:4):kind;
            assert m.snapshot().activeMg()==80000:kind;
            for(var p:m.snapshot().parts())assert volume(m,p.token())>0:kind+" lost geometry "+p.token();
            assert !m.effect().isEmpty():kind;
        }
        Meal grated=make("layer cheese 60;size p0 8 8 2;grate p0 6");
        assert grated.snapshot().parts().size()==6&&grated.snapshot().activeMg()==60000;
        for(var p:grated.snapshot().parts())assert volume(grated,p.token())>0;

        Meal rolled=make("layer loaf 80;size p0 8 8 3;rollingpin p0 1");
        assert rolled.snapshot().parts().size()==1&&rolled.snapshot().activeMg()==80000;
        assert rolled.snapshot().parts().getFirst().mm()<.4&&rolled.blocks().stream().filter(b->"p0".equals(b.token())).allMatch(b->b.h()==1);

        Meal piped=make("layer cream 30;size p0 8 8 2;piping p0 3 7,8 12,8 12,16 22,16");
        assert piped.snapshot().parts().size()==1&&piped.snapshot().activeMg()==30000;
        assert volume(piped,"p0")>0&&piped.effect().contains("絞り出し");
        TestCraft59.reject(make("layer loaf 20"),"knife p0 chop 1");
        TestCraft59.reject(make("layer loaf 20"),"piping p0 2 4,5");
        System.out.println("TestKnife510 OK");
    }
}
