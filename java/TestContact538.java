package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestContact538 {
    static CookingEngine.Part get(CurryModel.Meal meal,String id){
        return meal.snapshot().parts().stream().filter(p->p.token().equals(id)).findFirst().orElseThrow();
    }
    public static void main(String[] args)throws Exception{
        String layers="layer loaf 50;size p0 10 10 3;layer soy 30;size p1 10 10 1";
        var shortRest=make(layers+";contact all 5");var steeped=make(layers+";contact p0,p1 180");
        var bread=get(steeped,"p0");
        assert bread.waterMg()>get(shortRest,"p0").waterMg()&&bread.flavorMg()>0:bread;
        assert Body525.of(bread).hardness()<Body525.of(get(shortRest,"p0")).hardness();
        assert steeped.snapshot().grossMg()==80000&&steeped.snapshot().clockSeconds()==180;
        reject(make("layer loaf 20 8 16;layer soy 10 24 16"),"contact all 120");
        reject(steeped,"contact all 1801");
        var hot=make("layer beef 130;size p0 12 10 4;pan p0 sear 100 180;layer cheese 18;contact all 60");
        assert get(hot,"p0").contactJ()>0;
        assert hot.blocks().stream().anyMatch(b->b.tile()==58):hot.snapshot().parts();
        assert volume(hot,"p1")<=72:"contact must share the melt budget";
        var burger=make("layer loaf 65;layer ham 40;layer loaf 60;press p0,p1,p2 75");
        assert burger.effect().contains("はみ出")&&burger.snapshot().activeMg()==165000:burger.effect();
        var crumb=make("layer chicken 80;layer crumb 15;dust p1,p0");
        reject(crumb,"shed p1 1");crumb.apply("shed p1 100");
        assert crumb.blocks().stream().anyMatch(b->b.tile()==63&&b.y()==3);
        String glaze="layer fish 60;size p0 8 8 2;layer ketchup 20;spread p1,p0;contact all ";
        var brief=make(glaze+"5");var settled=make(glaze+"120");
        assert get(settled,"p0").massMg()>get(brief,"p0").massMg();
        assert volume(settled,"p1")<volume(brief,"p1")&&settled.snapshot().activeMg()==80000;
        String steak="layer beef 130;size p0 12 10 4;pan p0 sear 100 180";
        var fresh=make(steak+";divide p0 2 x");
        var rested=make(steak+";residual p0 180;divide p0 2 x");
        var direct=fresh.snapshot().parts().getLast();
        var delayed=rested.snapshot().parts().getLast();
        assert fresh.blocks().stream().anyMatch(b->direct.token().equals(b.token())&&b.name().equals("juices"));
        assert direct.waterMg()==direct.massMg()&&direct.waterMg()>delayed.waterMg()&&delayed.waterMg()>0:fresh.effect()+" / "+rested.effect();
        assert fresh.snapshot().activeMg()+fresh.snapshot().vaporMg()==130000;
        assert rested.snapshot().activeMg()+rested.snapshot().vaporMg()==130000;
        reject(make(steak),"divide p0 1 x");
        System.out.println("TestContact538 OK");
    }
}
