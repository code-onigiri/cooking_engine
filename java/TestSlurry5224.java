package cooking.engine;

import java.util.BitSet;
import static java.lang.Math.*;

/** Integration edges for powder, grain and viscous-paste wetting in pour and stir routes. */
public final class TestSlurry5224 {
    private static CookingEngine.Part part(CurryModel.Meal meal,String token){
        return meal.snapshot().parts().stream().filter(p->p.token().equals(token)).findFirst().orElseThrow();
    }
    private static int volume(CurryModel.Meal meal,String token){
        return meal.blocks().stream().filter(b->token.equals(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    private static boolean clumped(CurryModel.Meal meal,String token){
        return meal.blocks().stream().anyMatch(b->token.equals(b.token())&&"powder_clump".equals(b.name())&&!b.loose());
    }
    private static void overlap(CurryModel.Meal meal){
        var filled=new BitSet();
        for(var b:meal.blocks())for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
            int i=Craft59.at(x,y,z);assert !filled.get(i):"overlapping geometry";filled.set(i);
        }
    }
    private static CurryModel.Meal make(String steps)throws Exception{
        var meal=CurryModel.Meal.empty();
        for(String step:steps.split(";")){
            meal.apply(step);
            var replay=CurryModel.Meal.load(meal.save());
            assert replay.snapshot().equals(meal.snapshot())&&replay.blocks().equals(meal.blocks()):"replay: "+step;
            meal=replay;
            overlap(meal);
        }
        return meal;
    }

    public static void main(String[] args)throws Exception{
        String flourWater="scoop flour 100 12 16;pour water 30 22 16";
        var poured=make(flourWater);
        var stirred=make(flourWater+";stir p0,p1 4");
        long stirGain=part(stirred,"p0").massMg()-part(poured,"p0").massMg();
        assert stirGain>1000:"stirring feeds water into flour: "+stirGain;
        assert part(stirred,"p1").massMg()<part(poured,"p1").massMg():"water is depleted";
        assert stirred.snapshot().activeMg()==130000:"wetting conserves mass";
        assert stirred.snapshot().parts().size()==2:"pour and stir preserve both original tokens";
        assert volume(stirred,"p1")<volume(poured,"p1"):"water film drains after stirring";
        assert stirred.effect().contains("吸水"):"stir reports wetting";
        assert clumped(stirred,"p0"):"wet flour forms coherent clumps";
        assert stirred.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.loose()):"dry flour remains loose";
        var repeat=make(flourWater+";stir p0,p1 4");
        assert repeat.snapshot().equals(stirred.snapshot())&&repeat.blocks().equals(stirred.blocks()):"slurry stirring is deterministic";

        String riceWater="scoop rice 80 12 16;pour water 30 22 16";
        var ricePoured=make(riceWater);
        var riceStirred=make(riceWater+";stir p0,p1 4");
        assert part(riceStirred,"p0").massMg()>part(ricePoured,"p0").massMg():"rice takes up stirred water";
        assert volume(riceStirred,"p0")>volume(ricePoured,"p0"):"hydrated rice swells";
        assert riceStirred.snapshot().parts().size()==2:"rice and water tokens remain independent";

        String grainWater="layer grain 60 16 16;pour water 30 16 16";
        var grainPoured=make(grainWater);
        var grainStirred=make(grainWater+";stir p0,p1 4");
        assert part(grainStirred,"p0").massMg()>part(grainPoured,"p0").massMg():"raw grain keeps drinking while stirred";
        assert volume(grainStirred,"p0")>volume(grainPoured,"p0"):"raw grain swells in bounds";
        assert grainStirred.snapshot().parts().size()==2:"grain and water tokens remain independent";

        String honeyFlour="scoop flour 100 12 16;pour jp03022 30 22 16";
        var pastePoured=make(honeyFlour);
        var pasteStirred=make(honeyFlour+";stir p0,p1 4");
        long waterTotal=part(stirred,"p0").massMg()-100000;
        long pasteTotal=part(pasteStirred,"p0").massMg()-100000;
        assert pasteTotal>0:"viscous paste still wets flour";
        assert waterTotal>pasteTotal*2:"paste wets more slowly than water";
        assert part(pasteStirred,"p1").massMg()<part(pastePoured,"p1").massMg():"paste is consumed by contact";
        assert clumped(pasteStirred,"p0"):"sticky paste makes clumps";
        assert part(pasteStirred,"p1").inputs().getFirst().equals("jp03022"):"paste keeps its original ingredient";

        var dry=make("scoop flour 60 12 16;layer onion 30 22 16;stir p0,p1 4");
        assert part(dry,"p0").massMg()==60000&&part(dry,"p1").massMg()==30000:"dry stirring does not invent water";
        assert !dry.effect().contains("吸水")&&!clumped(dry,"p0"):"dry stirring makes no wet clumps";

        String friedRice="scoop rice 80;layer egg 40;layer mince 40;stir p0,p1,p2 ";
        var oneTurn=make(friedRice+"1");var threeTurns=make(friedRice+"3");
        assert part(oneTurn,"p0").massMg()==80000&&part(threeTurns,"p0").massMg()==80000:"fried rice does not absorb egg";
        assert part(threeTurns,"p0").inputs().size()==1:"plain rice keeps its original inputs";
        for(String token:new String[]{"p0","p1","p2"})
            assert volume(oneTurn,token)==volume(threeTurns,token):"legacy stir volumes stay stable";
        assert !threeTurns.effect().contains("吸水"):"egg fried rice is not treated as slurry";

        String dough="layer flour 70;layer wheat 30;pour water 45;layer salt 5";
        var mixed=make(dough+";stir p0,p1,p2,p3 4");
        assert mixed.snapshot().parts().size()==4:"stirring leaves every dough ingredient token usable";
        for(String token:new String[]{"p0","p1","p2","p3"})assert part(mixed,token).massMg()>0:token;
        var kneaded=make(dough+";stir p0,p1,p2,p3 4;knead p0,p1,p2,p3 1");
        assert kneaded.snapshot().parts().size()==1&&kneaded.snapshot().activeMg()==150000;
        var blend=kneaded.snapshot().parts().getFirst().craft().blend();
        assert abs(blend.hydration()-.45)<1e-9:"stir pre-wetting preserves hydration ratio";
        assert abs(blend.protein()-.0971)<.0001:"stir pre-wetting preserves protein ratio";

        System.out.println("TestSlurry5224 OK: scoop/pour/stir wetting, clumps, paste and ratios");
    }
}
