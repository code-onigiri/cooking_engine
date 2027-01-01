package cooking.engine;

import static cooking.engine.TestCraft59.*;

public final class TestFiber569 {
    public static void main(String[] args)throws Exception{
        String beef="layer beef 120;size p0 12 8 2;grain p0 ";
        var along=make(beef+"along;shred p0 90");
        var across=make(beef+"across;shred p0 90");
        assert along.snapshot().parts().size()>across.snapshot().parts().size();
        int length=along.blocks().stream().mapToInt(b->b.token()==null?0:b.w()).max().orElseThrow();
        assert length>6&&across.blocks().stream().filter(b->b.token()!=null).allMatch(b->b.w()<=3);
        int original=volume(make(beef+"along"),"p0");
        assert make(beef+"along;shred p0 1").snapshot().parts().size()<along.snapshot().parts().size();
        for(var meal:java.util.List.of(along,across)){
            assert meal.snapshot().activeMg()==120000;
            assert meal.snapshot().parts().stream().mapToInt(p->volume(meal,p.token())).sum()==original;
            // Each constituent is rounded independently to milligrams during portioning.
            for(var p:meal.snapshot().parts())assert Math.abs(p.massMg()-120000.*volume(meal,p.token())/original)<20;
        }
        String flakes="layer fish 80;size p0 10 8 2;shred p0 80";
        var fish=make(flakes);
        var moved=make(flakes+";move p1 7 16");
        assert fish.snapshot().parts().size()>=4&&moved.snapshot().activeMg()==80000;
        assert volume(moved,"p1")>0&&volume(moved,"p1")==volume(fish,"p1");
        assert !moved.blocks().equals(fish.blocks());
        reject(fish,"shred p0 0");reject(fish,"shred p0 101");
        reject(make("layer tofu 60"),"shred p0 70");
    }
}
