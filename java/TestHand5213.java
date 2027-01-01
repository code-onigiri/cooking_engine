package cooking.engine;

import static cooking.engine.TestCraft59.*;
import static cooking.engine.TestPlateOps.at;

public class TestHand5213 {
    public static void main(String[] args)throws Exception{
        String base="layer flour 100;pour water 50;knead p0,p1 60;dough p0 work 100;size p0 10 8 3;move p0 16 16";
        var raw=make(base);
        var palm=make(base+";dough p0 press 16 16");
        assert volume(palm,"p0")==volume(raw,"p0")&&at(palm,16,5,16)==null;
        assert palm.snapshot().activeMg()==150000&&palm.snapshot().parts().getFirst().mm()<raw.snapshot().parts().getFirst().mm();
        var west=make(base+";dough p0 foldedge 11 16");
        assert at(west,11,3,16)==null&&"p0".equals(at(west,20,8,16));
        var south=make(base+";dough p0 foldedge 15 19");
        assert at(south,15,3,19)==null&&"p0".equals(at(south,15,8,12));
        assert volume(west,"p0")==volume(raw,"p0")&&west.qualitySurface().doughs.get("p0").layers()==2;
        var pulled=make(base+";dough p0 pull 17 16");
        assert "p0".equals(at(pulled,11,3,16))&&"p0".equals(at(pulled,21,3,16));
        assert pulled.snapshot().parts().size()==1;
        var weak=make("layer flour 100;pour water 28;knead p0,p1 1;size p0 8 8 3;move p0 16 16;dough p0 pull 15 12");
        assert weak.snapshot().parts().size()==2&&weak.snapshot().activeMg()==128000;
        assert weak.blocks().stream().filter(b->b.token()!=null).anyMatch(b->b.z()<12);
        var strong=make("layer wheat 100;pour water 50;knead p0,p1 80;dough p0 work 100;size p0 8 8 3;move p0 16 16;dough p0 pull 16 12");
        assert strong.snapshot().parts().size()==1&&strong.snapshot().activeMg()==150000;
        reject(raw,"dough p0 press 1 1");
        reject(make(base+";move p0 25 16"),"dough p0 pull 29 16");
        reject(make("layer beef 100"),"dough p0 press 16 16");
    }
}
