package cooking.engine;

import static cooking.engine.TestCraft59.make;

public final class TestPleats529 {
    public static void main(String[] args)throws Exception {
        String filled="layer flour 40;size p0 10 10 1;layer mince 25;stuff p0 p1;";
        var open=make(filled+"crimp p0 open");
        var twist=make(filled+"crimp p0 twist");
        var pleat=make(filled+"crimp p0 pleat");
        for(var m:new cooking.engine.CurryModel.Meal[]{open,twist,pleat}) {
            assert m.snapshot().activeMg()==65000;
            assert TestCraft59.volume(m,"p0")>0;
            assert TestCraft59.volume(m,"p1")>0;
        }
        assert !open.blocks().equals(twist.blocks());
        assert !twist.blocks().equals(pleat.blocks());
        var filling=open.blocks().stream().filter(b->"p1".equals(b.token())).toList();
        assert filling.equals(twist.blocks().stream().filter(b->"p1".equals(b.token())).toList());
        assert filling.equals(pleat.blocks().stream().filter(b->"p1".equals(b.token())).toList());
        assert !filling.isEmpty();
        assert make(filled+"crimp p0 pleat").blocks().equals(pleat.blocks());
        var plain=make("layer flour 40;size p0 10 10 1");
        TestCraft59.reject(plain,"crimp p0 pleat");
        var unrelated=make(filled+"layer potato 20");
        var unrelatedPleat=make(filled+"layer potato 20;crimp p0 pleat");
        assert TestCraft59.volume(unrelated,"p2")==TestCraft59.volume(unrelatedPleat,"p2");
        System.out.println("TestPleats529 OK");
    }
}
