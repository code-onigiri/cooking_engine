package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestMembrane561 {
    static int top(CurryModel.Meal m,int tile){
        return m.blocks().stream().filter(b->b.token()!=null&&b.tile()==tile).mapToInt(b->b.y()+b.h()).max().orElse(0);
    }
    public static void main(String[] args)throws Exception{
        String raw="layer egg 60",soft=raw+";pan p0 sear 60 140",hard=raw+";pan p0 sear 120 140";
        var egg=make(soft);
        assert top(egg,24)>=top(egg,56)+2&&top(egg,56)>0;
        assert top(make("layer white 45"),24)==0&&top(make("layer yolk 20"),23)==0;
        var open=make(soft+";breach p0 15");
        assert top(open,24)<top(egg,24)&&open.snapshot().activeMg()==egg.snapshot().activeMg();
        assert open.blocks().stream().anyMatch(b->b.name().equals("yolk")&&!"p0".equals(b.token()));
        assert open.snapshot().clockSeconds()==75;
        reject(open,"breach p0 30");reject(egg,"breach p0 0");reject(egg,"breach p0 601");reject(make(hard),"breach p0 20");
        reject(egg,"pool p0 30");reject(make(raw),"residual p0 20");
        var sliced=make(soft+";knife p0 cut 2 x");
        assert sliced.effect().contains("黄身")&&sliced.snapshot().activeMg()==egg.snapshot().activeMg();
        assert !make(hard+";knife p0 cut 2 x").effect().contains("黄身");
        var center=make(soft+";section p0 stroke 16 16 90");
        assert center.effect().contains("黄身")&&center.snapshot().grossMg()==60000;
        int left=egg.blocks().stream().filter(b->b.tile()==24).mapToInt(CurryModel.Block::x).min().orElseThrow();
        var edge=make(soft+";section p0 stroke "+(left-1)+" 16 90");
        assert !edge.effect().contains("黄身")&&edge.snapshot().parts().size()==egg.snapshot().parts().size()+1;
        assert !make(hard+";section p0 stroke 16 16 90").effect().contains("黄身");
        String bread="layer loaf 80;size p0 12 10 4;layer cream 45";
        reject(make(bread),"breach p0,p1 30");
        var filling=make(bread+";wrap p0,p1;breach p0,p1 30");
        assert filling.snapshot().activeMg()==125000;
        assert filling.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()==3);
        String tomato="layer tomato 90;layer loaf 15 25 16";
        var juice=make(tomato+";press p0 95");
        assert juice.snapshot().activeMg()==105000;
        assert juice.snapshot().parts().stream().anyMatch(p->p.product().equals("juice")&&p.massMg()>0);
        assert juice.snapshot().parts().stream().anyMatch(p->p.token().equals("p1")&&p.massMg()==15000);
        assert make(tomato+";press p0 10").snapshot().parts().size()==2;
        var pooled=make("layer tomato 90;press p0 95;pool p1 30");
        assert pooled.snapshot().grossMg()==90000&&pooled.snapshot().clockSeconds()==30;
        System.out.println("TestMembrane561 OK");
    }
}
