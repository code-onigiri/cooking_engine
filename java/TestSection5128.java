package cooking.engine;

import static cooking.engine.TestCraft59.*;

public final class TestSection5128 {
    public static void main(String[] args)throws Exception{
        String base="layer tofu 80;size p0 8 8 3;move p0 16 16;layer ham 24;size p1 8 8 1;move p1 16 16";
        var whole=make(base);
        for(String axis:new String[]{"x","z"}){
            var meal=make(base+";section all "+axis+" 14 4");
            assert meal.snapshot().activeMg()==104000&&meal.snapshot().parts().size()==4;
            for(var p:meal.snapshot().parts()){
                long total=p.inputs().contains("tofu")?80000:24000;
                assert Math.abs(p.massMg()-total*volume(meal,p.token())/(double)volume(whole,p.inputs().contains("tofu")?"p0":"p1"))<=2;
            }
            for(int pos=12;pos<16;pos++)for(int y=3;y<=6;y++)
                assert TestPlateOps.at(meal,axis.equals("x")?pos:16,y,axis.equals("x")?16:pos)==null;
            for(int i:new int[]{11,16}){
                int x=axis.equals("x")?i:16,z=axis.equals("z")?i:16;
                assert (i==11?"p0":"p2").equals(TestPlateOps.at(meal,x,3,z));
                assert (i==11?"p1":"p3").equals(TestPlateOps.at(meal,x,6,z));
            }
        }
        var bread=make("layer loaf 80;size p0 10 10 4;section all x 16 4");
        var palette=bread.palette(bread.blocks());
        assert bread.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.x()+b.w()==14&&palette.interior(b)!=null&&palette.indices(b)[4]==palette.interior(b)[4]);
        var offset=make(base+";layer cheese 10;size p2 2 2 1;move p2 18 16;section all x 16 2");
        assert offset.snapshot().parts().size()==5&&offset.snapshot().activeMg()==114000;
        var wrap=make("layer jp09004 5;size p0 18 14 1;layer rice 80;layer egg 18;wrap p0 p1 p2;section all z 16 3");
        assert Audit553.inspect(wrap).isEmpty()&&wrap.snapshot().activeMg()==103000;
        reject(whole,"section all x 2 4");reject(whole,"section all y 16 4");reject(whole,"section all z 16 0");
        reject(make("layer loaf 90;size p0 26 6 4"),"section all x 16 8");
        System.out.println("TestSection5128 OK");
    }
}
