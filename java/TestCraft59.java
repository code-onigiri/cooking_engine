package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Meal;

public class TestCraft59 {
    static Meal make(String steps)throws Exception{
        var m=Meal.empty();for(String step:steps.split(";"))m.apply(step);
        var loaded=Meal.load(m.save());
        assert loaded.snapshot().equals(m.snapshot())&&loaded.blocks().equals(m.blocks())&&loaded.effect().equals(m.effect()):steps;
        BitSet cells=new BitSet();
        for(var b:m.blocks())for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
            int i=Craft59.at(x,y,z);assert !cells.get(i):steps+" overlap "+b;cells.set(i);
        }
        return m;
    }
    static void reject(Meal m,String line)throws Exception{
        var bytes=m.save();var frame=m.snapshot();var blocks=m.blocks();
        try{m.apply(line);throw new AssertionError(line);}catch(IllegalArgumentException ok){}
        assert Arrays.equals(bytes,m.save())&&frame.equals(m.snapshot())&&blocks.equals(m.blocks());
    }
    static int volume(Meal m,String token){return m.blocks().stream().filter(b->token.equals(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum();}
    static void recognize(String name,String recipe)throws Exception{
        var m=make(recipe);assert m.dish().name().equals(name):m.dish();
        var actual=Dish53.identify("plate\n"+recipe.replace(';','\n'));assert actual.name().equals(name):actual;
        var table=SharedTable.load(new SharedTable(m).save());assert table.dish().name().equals(name);
        assert table.eat("guest",table.revision(),"all",1000).removedMg()==110000;
        assert table.dish().kind().equals("empty");
    }
    public static void main(String[] args)throws Exception{
        String rice="scoop rice 80",fish="layer jp10134 25",sheet="layer jp09004 5";
        recognize("握り寿司",rice+";grip p0 oval;"+fish+";"+sheet);
        recognize("海鮮丼",rice+";"+fish+";"+sheet);
        recognize("おにぎり",rice+";"+fish+";grip p0,p1 triangle;"+sheet);
        recognize("おにぎり",sheet+";size p0 6 7 1;"+rice+";"+fish+";grip p1,p2 triangle");
        for(String steps:List.of(rice+";"+fish+";grip p0,p1 triangle;"+sheet,
                sheet+";size p0 6 7 1;"+rice+";"+fish+";grip p1,p2 triangle")){
            var m=make(steps);
            for(int z:new int[]{13,19})assert m.blocks().stream().anyMatch(b->b.tile()==25&&b.z()<=z&&b.z()+b.d()>z&&b.y()+b.h()>=8);
            assert m.snapshot().activeMg()==110000;
            long bite=m.eat("all",20);
            assert Math.abs(bite-20000)<10&&bite+m.snapshot().activeMg()==110000;
        }
        recognize("巻き寿司",sheet+";size p0 20 15 1;"+rice+";"+fish+";roll p0 p1 p2");
        assert !make("scoop rice 80 9 16;grip p0 oval;layer fish 25 23 16").dish().name().equals("握り寿司");
        var pizza=make("layer loaf 160;layer cheese 40;divide p0,p1 8 radial");
        assert pizza.snapshot().parts().size()==16;
        long eaten=pizza.eat("p0",100)+pizza.eat("p1",100);assert Math.abs(eaten-25000)<20&&pizza.snapshot().activeMg()+eaten==200000;
        var sandwich=make("layer loaf 40;layer ham 30;layer loaf 40;divide p0,p1,p2 2 x");
        assert sandwich.snapshot().parts().size()==6;
        reject(sandwich,"divide p0 64 z");
        var hollow=make("layer tofu 100;size p0 9 9 5;hollow p0");
        assert hollow.snapshot().parts().size()==2&&hollow.snapshot().activeMg()==100000;
        assert TestPlateOps.at(hollow,16,6,16)==null;
        assert make("scoop beef 60;ball p0").dish().name().equals("肉団子");
        assert make(rice+";grip p0 barrel").dish().name().equals("おにぎり");
        var donut=make("layer loaf 45;hole p0 3");assert TestPlateOps.at(donut,16,3,16)==null&&volume(donut,"p0")>0;
        var toast=make("layer loaf 45;layer jam 10;spread p1,p0");
        var dust=make("layer loaf 45;layer flour 10;dust p1,p0");assert volume(toast,"p1")>volume(dust,"p1")&&volume(dust,"p1")>0;
        reject(toast,"peel p1 1");toast.apply("peel p1 100");assert toast.effect().equals("剥離");
        assert make("scoop cream 15;pipe p0 2").snapshot().activeMg()==15000;
        var stick=make("layer chicken 30;layer tomato 15;layer beef 30;skewer p0,p1,p2");
        assert stick.blocks().stream().anyMatch(b->b.name().equals("skewer"));assert stick.eat("all",100)==75000;
        assert stick.blocks().stream().noneMatch(b->b.name().equals("skewer"));
        var grilled=make("layer chicken 35;layer leek 10;layer chicken 35;skewer p0,p1,p2;pan p0,p1,p2 sear 60 175");
        int axis=grilled.blocks().stream().filter(b->b.name().equals("skewer")).findFirst().orElseThrow().y();
        for(String token:List.of("p0","p1","p2")){
            var pierced=grilled.blocks().stream().filter(b->token.equals(b.token())&&b.z()<=16&&b.z()+b.d()>16).toList();
            int bottom=pierced.stream().mapToInt(CurryModel.Block::y).min().orElseThrow();
            int top=pierced.stream().mapToInt(b->b.y()+b.h()-1).max().orElseThrow();
            assert Math.abs(2*axis-bottom-top)<=1:token+" skewered off-center";
        }
        for(String seal:List.of("pinch","close")){
            var m=make("layer loaf 40;size p0 10 10 1;layer beef 25;stuff p0 p1;"+seal+" p0");
            assert m.snapshot().activeMg()==65000&&m.blocks().stream().anyMatch(b->b.token()!=null&&b.y()>3);
        }
        assert make("layer flour 50;press p0 75").effect().contains("崩れ");
        assert make("layer rice 50;press p0 75").effect().equals("圧着");
        assert make("layer flour 50;size p0 8 8 2;stretch p0 12 12").effect().contains("破れ");
        assert make("layer rice 50;size p0 8 8 2;stretch p0 12 12").effect().isEmpty();
        assert make("layer tomato 20;size p0 4 4 2;layer beef 180;press p0,p1 85").effect().contains("崩落");
        var leaking=make("layer jp06061 20;size p0 10 10 1;layer beef 280;wrap p0 p1");
        assert leaking.effect().contains("漏れ")&&leaking.snapshot().activeMg()==300000;
        for(String pair:List.of("loaf 膨張","beef 収縮","cheese 溶融")){
            String food=pair.split(" ")[0];var m=make("layer "+food+" 60;bake p0 120 180");
            assert m.effect().contains(pair.split(" ")[1]):pair+" "+m.effect()+" "+m.snapshot().parts();
            assert m.snapshot().grossMg()==60000&&m.snapshot().parts().getFirst().tempC()>45;
            long mass=m.snapshot().activeMg();assert m.eat("all",1000)==mass;
        }
        var baked=make("layer loaf 55;hole p0 3;bake p0 120 180;bake p0 5 120");
        assert TestPlateOps.at(baked,16,3,16)==null;
        assert baked.snapshot().station().vessels().stream().filter(v->v.device().equals("oven")).count()==1;
        var shared=Menu54.open("plate");
        shared.put("a",0,"layer","loaf",80,16,16);
        shared.shape("a",1,"divide p0 8 radial");
        try{shared.shape("b",1,"ball p1");throw new AssertionError();}catch(SharedTable.StaleRevisionException expected){}
        long one=shared.eat("b",2,"p1",80).removedMg();
        var restored=SharedTable.load(shared.save());
        assert Math.abs(one-10000)<10&&restored.intake("b").massMg()==one&&restored.snapshot().activeMg()+one==80000;
        System.out.println("TestCraft59 OK: operations, physics, geometry, replay, four rice dishes");
    }
}
