package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public final class TestLand573 {
    private static int edge(Meal m,int dx,int dz){
        return m.blocks().stream().filter(b->"p1".equals(b.token())).mapToInt(b->
            dx*b.x()+dz*b.z()+(dx>0?b.w():0)+(dz>0?b.d():0)).max().orElseThrow();
    }

    public static void main(String[] args)throws Exception{
        String egg="layer egg 60;pan p0 sear 60 140;drop p0 16 16 ";
        var low=make(egg+1);
        var high=make(egg+24);
        assert high.snapshot().parts().size()==low.snapshot().parts().size()+1;
        assert high.effect().contains("黄身")&&high.snapshot().activeMg()==low.snapshot().activeMg();
        assert high.blocks().stream().anyMatch(b->!"p0".equals(b.token())&&b.tile()==24);
        assert make("layer egg 60;pan p0 sear 120 140;drop p0 16 16 24").blocks().stream().noneMatch(b->!"p0".equals(b.token())&&b.tile()==24);
        reject(low,"drop p0 16 16 0");reject(low,"drop p0 16 16 25");reject(low,"drop p0 1 1 5");

        String stack="layer loaf 60;size p0 6 6 4;layer tofu 40;size p1 6 6 4";
        var placed=make(stack+";drop p1 16 16 1");
        assert placed.blocks().stream().filter(b->"p1".equals(b.token())).mapToInt(b->b.y()).min().orElseThrow()==7;
        var side=make(stack+";drop p1 24 16 1");
        assert side.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()==3);
        assert edge(make(stack+";drop p1 24 16 24"),1,0)>edge(side,1,0);

        stack+=";layer loaf 60;size p2 6 6 4";
        var before=make(stack);
        var right=make(stack+";lean p2 100 0");
        var left=make(stack+";lean p2 100 180");
        assert right.snapshot().parts().equals(before.snapshot().parts());
        assert edge(right,1,0)>edge(before,1,0)&&edge(right,-1,0)==edge(before,-1,0);
        assert edge(left,-1,0)>edge(before,-1,0)&&edge(left,1,0)==edge(before,1,0);
        assert edge(make(stack+";lean p2 100 90"),0,1)>edge(before,0,1);
        assert edge(make(stack+";lean p2 1 0"),1,0)==edge(before,1,0);
        reject(before,"lean p1 100 90");reject(before,"lean p2 100 360");reject(before,"lean p2 0 0");
        System.out.println("TestLand573 OK");
    }
}
