package cooking.engine;

import java.util.*;
import static cooking.engine.TestCraft59.*;

public class TestFlavor513 {
    public static void main(String[] args)throws Exception{
        for(var entry:Map.of("salt","塩味","sugar","甘味","citric","酸味").entrySet()){
            var m=make("layer rice 100;size p0 20 12 3;pour "+entry.getKey()+" 3 10 16");
            double all=m.palate().taste().get(entry.getValue());
            m.bite(10,16,3);var left=m.lastBite();m.bite(22,16,3);
            assert left.taste().get(entry.getValue())>all&&all>m.lastBite().taste().get(entry.getValue()):entry+" "+left.taste()+" "+all+" "+m.lastBite().taste();
            assert CurryModel.Meal.load(m.save()).lastBite().equals(m.lastBite());
        }
        var t=new SharedTable(make("layer sugar 80;size p0 20 12 2"));
        var a=t.tasteBite("A",0,10,16,2,Map.of("甘味",1.));var b=t.tasteBite("B",1,22,16,2,Map.of("甘味",0.));
        assert a.taste().tasteMatch()>b.taste().tasteMatch()&&a.taste().deliciousness()>b.taste().deliciousness();
        assert t.palate().tasteMatch()==-1;
        var shortOil=make("pour oil 30;layer jp17063 3;bloom p0,p1 5 150");
        var oil=make("pour oil 30;layer jp17063 3;bloom p0,p1 90 150");
        assert oil.palate().aroma().get("油の香り")>shortOil.palate().aroma().get("油の香り"):oil.palate().aroma();
        reject(oil,"bloom p1,p0 10 160");
        String recipe="pour soy 60;layer tofu 80;simmer p0,p1 ";
        var quick=make(recipe+"5 95;eat p1 10");var deep=make(recipe+"90 95;eat p1 10");
        assert deep.lastBite().taste().get("塩味")>quick.lastBite().taste().get("塩味"):deep.lastBite();
        assert deep.snapshot().grossMg()==140000;
        var warm=make("layer sugar 10;layer milk 100;pan p0,p1 sear 60 90");
        assert warm.palate().taste().get("甘味")>make("layer sugar 10;layer milk 100").palate().taste().get("甘味");
        assert make("layer sugar 8;layer citric 1").palate().reasons().stream().anyMatch(s->s.contains("甘味が酸味"));
        var fried=make("pour oil 50;layer fish 50;fry p0,p1 120 180");
        assert fried.snapshot().parts().stream().anyMatch(p->p.frySeconds()>0);
        var bath=fried.snapshot().parts().stream().filter(p->p.token().equals("p0")).findFirst().orElseThrow();
        assert bath.centerC()==bath.surfaceC()&&bath.tempC()>75:bath;
        assert oil.snapshot().parts().stream().noneMatch(p->p.frySeconds()>0);
        reject(fried,"fry p0,p1 60 110");
        var cool=make("layer beef 90;pan p0 sear 120 185;store chill 1800");
        assert cool.palate().tempC()<12;
        String stage=World514.finish(cool.snapshot(),cool.palate()).stage();
        assert stage.contains("冷製")&&!stage.contains("加熱途中"):stage;
        var raw=make("layer beef 90;store chill 1800");
        assert World514.finish(raw.snapshot(),raw.palate()).stage().contains("加熱途中");
        long mass=cool.snapshot().activeMg();
        cool.apply("store freeze 3600");double frozen=cool.palate().tempC();
        cool.apply("store thaw 900");assert cool.palate().tempC()>frozen;
        cool.apply("store warm 1800");assert cool.palate().tempC()>45&&cool.snapshot().activeMg()==mass;
        assert CurryModel.Meal.load(cool.save()).snapshot().equals(cool.snapshot());
        System.out.println("5.13: local seasoning, profiles, infusion, heat and pairing OK");
    }
}
