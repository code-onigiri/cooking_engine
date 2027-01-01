package cooking.engine;

import static cooking.engine.TestCraft59.*;

public final class TestPhase586 {
    private static double height(CurryModel.Meal meal,String id){
        double moment=0;
        for(var b:meal.blocks())if(id.equals(b.token()))moment+=b.w()*b.h()*b.d()*(b.y()+b.h()*.5);
        return moment/volume(meal,id);
    }
    public static void main(String[] args)throws Exception{
        String base="layer water 120;layer oil 25",mix=base+";phase p0,p1 emulsify 90";
        var raw=make(base);var stirred=make(mix);var split=make(mix+";phase p1,p0 separate 3600");
        assert height(stirred,"p1")<height(raw,"p1");
        assert height(split,"p1")>height(stirred,"p1");
        for(String id:new String[]{"p0","p1"})assert volume(raw,id)==volume(stirred,id)&&volume(raw,id)==volume(split,id);
        assert split.snapshot().activeMg()==145000;
        var oil=Flow517.dose(split,90,10000);
        assert oil.equals(java.util.Map.of("p1",10000L)):oil;
        var dressing=Flow517.dose(stirred,90,10000);
        assert dressing.size()==2&&dressing.get("p0")+dressing.get("p1")==10000:dressing;
        String hold=";layer oil 25;whisk p0,p1 emulsify 180;rest p0,p1 60";
        var cool=make("layer water 180"+hold);
        var hot=make("layer water 180;reduce p0 240 110"+hold);
        var phase=cool.qualitySurface().phase;
        assert phase.emulsion("p1")>hot.qualitySurface().phase.emulsion("p1");
        assert phase.emulsion("p1")>0&&phase.emulsion("p1")<1;
        var later=make("layer water 180"+hold+";phase p0,p1 separate 120");
        assert later.qualitySurface().phase.floatingOil("p1")>phase.floatingOil("p1");
        reject(raw,"phase p0 emulsify 60");reject(raw,"phase p0,p1 thicken 120");
        reject(raw,"phase p0,p1 settle 0");reject(raw,"phase p0,p1 settle 30");
        String slurry="layer water 180;layer flour 12";
        var dust=make(slurry);var sediment=make(slurry+";phase p0,p1 settle 600");
        assert height(sediment,"p1")<height(dust,"p1");
        assert sediment.snapshot().activeMg()==192000&&volume(sediment,"p1")==volume(dust,"p1");
        var gel=make(slurry+";phase p0,p1 thicken 240");
        assert gel.snapshot().parts().stream().anyMatch(p->p.token().equals("p0")&&p.tempC()>60);
        assert gel.blocks().stream().anyMatch(b->b.tile()==59);
        var water=gel.snapshot().parts().stream().filter(p->p.token().equals("p0")).findFirst().orElseThrow();
        assert gel.qualitySurface().phase.viscosity(water)>Flow517.viscosity(water);
        assert gel.qualitySurface().phase.gel("p0")>0;
        var brief=make(slurry+";phase p0,p1 settle 20");
        var thick=make(slurry+";phase p0,p1 thicken 240;phase p0,p1 settle 20");
        assert sediment.qualitySurface().phase.sediment("p1")>brief.qualitySurface().phase.sediment("p1");
        assert brief.qualitySurface().phase.sediment("p1")>thick.qualitySurface().phase.sediment("p1");
        var reduced=make("layer water 500;phase p0 reduce 600");
        var s=reduced.snapshot();assert s.vaporMg()>0&&s.activeMg()+s.vaporMg()==500000;
        assert volume(reduced,"p0")<volume(make("layer water 500"),"p0");
        reject(reduced,"phase p0 reduce 601");
        System.out.println("TestPhase586 OK");
    }
}
