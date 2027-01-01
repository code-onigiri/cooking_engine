package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestProcess590 {
    private static CookingEngine.Part part(CurryModel.Meal m,String id){
        return m.snapshot().parts().stream().filter(p->p.token().equals(id)).findFirst().orElseThrow();
    }
    private static void food(CurryModel.Meal m,String id,String key){
        var p=part(m,id);
        assert p.inputs().equals(java.util.List.of(key))&&p.product().equals(CookingEngine.role(key)):p;
        assert p.massMg()>0&&volume(m,id)>0;
    }
    public static void main(String[] args)throws Exception{
        for(String pair:java.util.List.of("rye_grain jp01143","barley_grain jp01006","oat_grain jp01004","jp01013 flour",
                "peppercorn jp17063","sage_leaf jp17070","thyme_sprig jp17071","sansho_berry jp17066","cumin_seed cumin_powder","turmeric_root turmeric_powder")){
            String[] io=pair.split(" ");
            var milled=make("layer "+io[0]+" 80;process p0 mill");
            food(milled,"p0",io[1]);
            assert milled.snapshot().activeMg()==80000:pair;
        }
        var flour=make("layer jp01014 100;process p0 mill");
        food(flour,"p0","wheat");
        assert part(flour,"p1").product().equals("bran")&&flour.snapshot().activeMg()==100000;
        reject(flour,"process p1 mill");
        var sifted=make("layer jp01014 100;process p0 mill;process p0 sift");
        food(sifted,"p0","wheat");
        assert part(sifted,"p2").product().equals("bran")&&part(sifted,"p0").massMg()<part(flour,"p0").massMg();
        var rice=make("layer jp01080 100;process p0 polish;process p0 mill");
        food(rice,"p0","jp01158");food(rice,"p1","jp01161");
        var juice=make("layer jp07176 80;process p0 juice");
        food(juice,"p0","jp07149");
        assert part(juice,"p1").product().equals("pulp");
        assert Material58.moisture(part(juice,"p0"))>Material58.moisture(part(juice,"p1"));
        assert part(juice,"p0").waterMg()<part(juice,"p0").massMg();
        var salt=make("pour water 100;layer salt 4;process p0,p1 salt");
        food(salt,"p0","salt");
        assert part(salt,"p0").massMg()<=4000&&part(salt,"p1").product().equals("brine");
        assert Material58.moisture(part(salt,"p0"))<.1&&salt.snapshot().activeMg()==104000;
        var butter=make("pour milk 200;process p0 cream;process p0 butter");
        food(butter,"p0","jp14018");food(butter,"p1","skim");
        assert part(butter,"p2").product().equals("buttermilk")&&butter.snapshot().activeMg()==200000;
        var salted=make("pour milk 200;process p0 cream;layer salt 1;process p0,p2 butter");
        food(salted,"p0","butter");
        var cheese=make("pour milk 160;process p0 cheese");
        food(cheese,"p0","cheese");assert part(cheese,"p1").product().equals("whey");
        reject(cheese,"process p1 cheese");
        String curdled="pour milk 160;layer jp07156 8;process p0,p1 curd";
        var milkCurd=make(curdled);
        food(milkCurd,"p0","jp13033");assert part(milkCurd,"p1").product().equals("whey");
        food(make(curdled+";process p0 cheese"),"p0","cheese");
        var mayo=make("layer egg 55;pour oil 100;layer jp17016 5;process p0,p1,p2 mayo");
        food(mayo,"p0","jp17042");
        var yolkMayo=make("layer yolk 20;pour oil 80;layer jp17016 5;process p0,p1,p2 mayo");
        food(yolkMayo,"p0","jp17043");
        food(make("layer pork 150;layer salt 8;process p0,p1 ham"),"p0","jp11176");
        food(make("layer belly 150;layer salt 8;process p0,p1 ham"),"p0","jp11183");
        reject(mayo,"process p0,p1,p2 mayo");

        String beans="layer jp04023 40",wet=beans+";pour water 60",boiled=wet+";process p0,p1 boil";
        var oil=make(beans+";process p0 oil");
        food(oil,"p0","jp14005");assert part(oil,"p1").product().equals("meal");
        reject(oil,"process p1 oil");
        var shortPress=make(beans+";process p0 oil 30");
        assert part(shortPress,"p0").massMg()<part(oil,"p0").massMg();
        assert oil.snapshot().clockSeconds()-shortPress.snapshot().clockSeconds()==30;
        var raw=make(wet);reject(raw,"process p0,p1 grind");reject(raw,"process p0 natto");
        reject(raw,"process p0,p0 soak");reject(raw,"process p0 oil 29");reject(raw,"process p0,p1 salt");
        food(make(boiled),"p0","jp04024");food(make(boiled+";process p0 natto"),"p0","jp04046");
        String milk=wet+";process p0,p1 soak;pour water 180;process p0,p1 grind";
        var ground=make(milk);
        food(ground,"p0","jp04052");food(ground,"p1","jp04051");
        assert ground.snapshot().grossMg()==280000;
        var skin=make(milk+";process p0 yuba");
        food(skin,"p0","jp04059");food(skin,"p2","jp04052");
        String curd=milk+";process p0 tofu";
        var tofu=make(curd);food(tofu,"p0","tofu");
        assert part(tofu,"p2").product().equals("whey");reject(tofu,"process p0 atsuage");
        String pan=curd+";pour oil 25;process p0,p3 ";
        var thin=make(pan+"aburaage");
        var thick=make(pan+"atsuage");
        food(thin,"p0","jp04040");food(thick,"p0","jp04039");
        assert thick.snapshot().grossMg()==305000&&thin.snapshot().grossMg()==305000;
        assert !thin.blocks().equals(thick.blocks());
        var base=make(boiled+";layer jp01116 35;layer salt 15");
        reject(base,"process p0,p1,p2 shoyu");reject(base,"process p0,p2,p1 miso");
        food(make(boiled+";layer grain 35;process p1 koji;layer salt 15;process p0,p1,p3 miso"),"p0","jp17045");
        var sauce=make(boiled+";layer jp01012 30;layer jp01116 20;layer salt 20;process p0,p1,p2,p3 shoyu");
        food(sauce,"p0","soy");assert part(sauce,"p1").product().equals("lees")&&sauce.snapshot().grossMg()==170000;
        System.out.println("TestProcess590 OK");
    }
}
