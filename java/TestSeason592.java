package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestSeason592 {
    private static CookingEngine.Part part(CurryModel.Meal meal,String id){
        return meal.snapshot().parts().stream().filter(p->p.token().equals(id)).findFirst().orElseThrow();
    }
    public static void main(String[] args)throws Exception{
        String chili="layer oil 40;layer jp17073 3;season p0,p1 bloom ";
        var brief=make(chili+"5");
        var oil=make(chili+"120");
        var bloom=oil.season("p0");
        assert bloom.aroma()>brief.season("p0").aroma()&&bloom.pungency()>0;
        assert part(oil,"p0").massMg()>40000&&part(oil,"p1").massMg()<3000;
        assert part(oil,"p0").inputs().contains("jp17073")&&oil.snapshot().activeMg()==43000;
        var hot=Season592.heated(bloom,150,180);
        var cold=Season592.heated(bloom,20,180);
        assert hot.volatility()>cold.volatility()&&hot.aroma()<cold.aroma();
        assert hot.pungency()/bloom.pungency()>hot.aroma()/bloom.aroma();
        var cooked=make(chili+"120;pan p0 sear 90 150");
        assert cooked.season("p0").aroma()<bloom.aroma();
        assert cooked.season("p0").volatility()>bloom.volatility();
        var herb=make("pour water 120;layer jp17077 3;season p0,p1 steep 300");
        assert herb.season("p0").aroma()>0&&herb.season("p0").pungency()==0;
        String rub="layer chicken 100;layer salt 2;season p0,p1 rub ";
        var salted=make(rub+"1800");
        assert salted.season("p0").penetration()>make(rub+"10").season("p0").penetration();
        assert salted.season("p0").aroma()==0&&salted.snapshot().activeMg()==102000;
        String sauce="layer soy 15;layer sugar 5;layer sour 3;season p0,p1,p2 blend 60";
        var mixed=make(sauce);
        assert mixed.season("p0").compound()>0;
        var soaked=make(sauce+";layer chicken 100;season p3,p0 marinate 1800");
        var state=soaked.season("p3");
        assert state.compound()>0&&state.marinade()>0&&state.penetration()>0;
        assert part(soaked,"p3").massMg()>100000&&soaked.snapshot().activeMg()==123000;
        assert CurryModel.Meal.load(soaked.save()).season("p3").equals(state);
        reject(oil,"season p0,p1 blend 30");reject(oil,"season p0,p1 steep 30");
        reject(salted,"season p0,p1 marinate 30");reject(salted,"season p0,p1 bloom 30");
        reject(salted,"season p0,p1 rub 0");reject(salted,"season p0,p1 rub 86401");
        reject(salted,"season p0,p1 dry 60");reject(salted,"season p1,p0 rub 60");
        System.out.println("TestSeason592 OK");
    }
}
