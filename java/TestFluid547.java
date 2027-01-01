package cooking.engine;

import static cooking.engine.TestCraft59.*;
import static cooking.engine.TestCascade541.centerX;

public final class TestFluid547 {
    public static void main(String[] args)throws Exception{
        for(var ware:Ware526.values())if(ware.deep()){
            String base="ware "+ware.name().toLowerCase(java.util.Locale.ROOT)+";pour water 180";
            var before=make(base);
            var right=make(base+";cascade p0 30 8");
            var left=make(base+";cascade p0 30 -8");
            assert centerX(right,"p0")>15.5&&centerX(left,"p0")<15.5:ware;
            if(ware.capacityMl==180){
                assert right.snapshot().parkedMg()>0&&right.snapshot().parkedMg()==left.snapshot().parkedMg();
                assert right.snapshot().activeMg()+right.snapshot().parkedMg()==180000;
                var half=make("ware saucer;pour water 60;cascade p0 30 8");
                assert half.snapshot().activeMg()==60000&&half.snapshot().parkedMg()==0;
            }else assert volume(right,"p0")==volume(before,"p0")&&volume(left,"p0")==volume(before,"p0"):ware;
            var flat=make(base+";cascade p0 30 8;cascade p0 60 0");
            assert Math.abs(centerX(flat,"p0")-15.5)<.1:ware;
            for(var b:right.blocks())if("p0".equals(b.token())){
                assert b.y()>=3&&b.y()+b.h()<=3+ware.depth;
                for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)assert ware.contains(x,z);
            }
            // A shallow puddle can stay below the lip of a deep stockpot even at 75°.
            var tilted=make(base+";cascade p0 60 75");
            assert tilted.snapshot().activeMg()+tilted.snapshot().parkedMg()==180000:ware;
            if(ware==Ware526.LARGE_POT)assert tilted.snapshot().parkedMg()==0;
            else assert tilted.snapshot().parkedMg()>0:ware;
            int grams=ware==Ware526.LARGE_POT?320:180;
            String filled="ware "+ware+";pour water "+grams;
            var spill=grams==180?tilted:make(filled+";cascade p0 60 75");
            var s=spill.snapshot();
            assert s.activeMg()>0&&s.parkedMg()>0&&s.activeMg()+s.parkedMg()==grams*1000L:s;
            assert Math.abs(s.activeMg()-grams*1000.*volume(spill,"p0")/volume(grams==180?before:make(filled),"p0"))<10:s;
            assert spill.effect().contains("溢れ")&&spill.effect().contains("serving_cascade");
        }
        String dressing="layer water 80;layer oil 40;phase p0,p1 emulsify 180";
        var mixed=make(dressing);var separated=make(dressing+";phase p0,p1 separate 3600");
        var emulsion=mixed.qualitySurface().phase;
        var clear=separated.qualitySurface().phase;
        var water=mixed.snapshot().parts().stream().filter(p->p.token().equals("p0")).findFirst().orElseThrow();
        var cell=mixed.blocks().stream().filter(b->"p0".equals(b.token())).findFirst().orElseThrow();
        assert emulsion.flow(water,cell).viscosity()>clear.flow(water,cell).viscosity();
        assert emulsion.flow(water,cell).tension()<clear.flow(water,cell).tension();
        var broth=make("layer stock409 60;size p0 4 4 6;pool p0 4");
        var sauce=make("layer jam 60;size p0 4 4 6;pool p0 4");
        assert TestFlow530.area(broth,"p0")>TestFlow530.area(sauce,"p0");
        assert volume(broth,"p0")==volume(sauce,"p0")&&broth.snapshot().activeMg()==60000;
        String jam="ware bowl;pour jam 90;cascade p0 ";
        assert centerX(make(jam+"60 15"),"p0")>centerX(make(jam+"1 15"),"p0");
        String solid="ware bowl;layer tofu 50;size p0 8 8 4;pour water 260";
        var before=make(solid);var after=make(solid+";cascade p1 30 -9");
        assert volume(before,"p1")==volume(after,"p1");
        assert before.blocks().stream().filter(b->"p0".equals(b.token())).toList()
            .equals(after.blocks().stream().filter(b->"p0".equals(b.token())).toList());
        reject(after,"cascade p0 30 0");
        System.out.println("TestFluid547 OK");
    }
}
