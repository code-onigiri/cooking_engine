package cooking.engine;

import static cooking.engine.TestCraft59.*;
import java.util.*;

public class TestNoodles529 {
    private static Noodles529.Profile profile(CurryModel.Meal m){return Noodles529.profile(m.snapshot().parts().getFirst());}
    public static void main(String[] args)throws Exception{
        var udon=make("layer jp01039 90");var fine=make("layer jp01044 90");var ramen=make("layer jp01048 90");
        assert profile(udon).thickness()>profile(ramen).thickness()&&profile(ramen).thickness()>profile(fine).thickness();
        assert profile(ramen).curl()>profile(fine).curl()&&!fine.blocks().equals(ramen.blocks());
        assert profile(make("layer jp01128 80")).type().equals("そば");
        var dry=make("layer jp01047 85;pour water 220");var raw=profile(dry);
        long rawMass=dry.snapshot().parts().getFirst().massMg(),rawWater=dry.snapshot().parts().getFirst().waterMg();
        dry.apply("boil p1,p0 180 100");
        var boiled=dry.snapshot().parts().getFirst();var done=profile(dry);
        assert done.firmness()<raw.firmness():raw+" → "+done;
        assert boiled.massMg()>rawMass&&boiled.waterMg()>rawWater&&done.swell()>raw.swell()&&done.relax()>raw.relax();
        String boil="layer jp01047 90;pour water 260";
        var firm=make(boil+";boil p1,p0 60 100;lift p0 24 chopsticks");
        var soft=make(boil+";boil p1,p0 180 100;lift p0 24 chopsticks");
        java.util.function.ToIntFunction<CurryModel.Meal> hanging=m->m.blocks().stream()
            .filter(b->"p0".equals(b.token())&&b.y()>=10).mapToInt(b->b.w()*b.h()*b.d()).sum();
        java.util.function.ToIntFunction<CurryModel.Meal> width=m->{
            var hangingBlocks=m.blocks().stream().filter(b->"p0".equals(b.token())&&b.y()>=10).toList();
            return hangingBlocks.stream().mapToInt(b->b.x()+b.w()).max().orElseThrow()
                -hangingBlocks.stream().mapToInt(b->b.x()).min().orElseThrow();
        };
        assert hanging.applyAsInt(soft)>hanging.applyAsInt(firm)&&width.applyAsInt(soft)<width.applyAsInt(firm)
            :"soft strands should straighten and dangle in suspension";
        String soup="ware bowl;layer jp01039 105;pour stock409 260";
        var bowl=make(soup);assert bowl.dish().name().equals("うどん"):bowl.dish();
        int level=bowl.blocks().stream().filter(b->"p1".equals(b.token())).mapToInt(b->b.y()+b.h()).max().orElseThrow();
        assert bowl.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.y()<level);
        assert bowl.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.y()+b.h()>level);
        String lifted=soup+";lift p0 13 chopsticks";
        var first=make(lifted);assert first.blocks().stream().anyMatch(b->b.name().equals("chopsticks")&&b.token()==null);
        var half=make(lifted+";slurp p0 22;slurp p0 35");
        assert volume(half,"p0")<volume(first,"p0")&&half.biteDetail()!=null;
        assert Math.abs(half.snapshot().activeMg()-308000)<10:half.snapshot();
        assert volume(first,"p1")==volume(half,"p1");
        var tail=make(lifted+";slurp p0 100");
        int tip=tail.blocks().stream().filter(b->"p0".equals(b.token())).mapToInt(b->b.y()).min().orElseThrow();
        int jaw=first.blocks().stream().filter(Noodles529::tool).findFirst().orElseThrow().y();
        assert tip>=jaw-2&&volume(tail,"p0")<volume(half,"p0");
        tail.apply("slurp p0 5");
        assert volume(tail,"p1")==volume(first,"p1");
        assert tail.blocks().stream().noneMatch(b->b.name().equals("broth_drip")||Noodles529.tool(b));
        assert half.snapshot().parts().stream().anyMatch(p->p.token().equals("p1")&&p.massMg()==260000);
        half.apply("slurp p0 100");assert half.snapshot().activeMg()==260000&&half.blocks().stream().noneMatch(Noodles529::tool);
        reject(half,"slurp p1 1");reject(first,"lift p0 13 spoon");reject(first,"twirl p0 0");reject(first,"slurp p0 -1");
        var pasta=make("layer jp01064 120;lift p0 12 fork");var rolled=make("layer jp01064 120;twirl p0 3 12");
        assert rolled.blocks().stream().anyMatch(b->b.name().equals("fork"))&&!pasta.blocks().equals(rolled.blocks());
        var bottom=make("pour stock409 260;layer jp01039 105;lift p1 2;eat p1 20");
        assert bottom.snapshot().activeMg()==345000&&bottom.blocks().stream().anyMatch(Noodles529::tool);
        var high=make(soup+";twirl p0 5 24");
        assert high.blocks().stream().noneMatch(b->b.y()+b.h()>32);
        var sip=make(soup+";slurp p0 5");
        var released=make(soup+";slurp p0 5;settle");
        for(String token:List.of("p0","p1"))assert volume(sip,token)==volume(released,token);
        assert released.blocks().stream().noneMatch(Noodles529::tool);
        assert released.blocks().stream().filter(b->"p0".equals(b.token())).mapToInt(b->b.y()+b.h()).max().getAsInt()
                <sip.blocks().stream().filter(b->"p0".equals(b.token())).mapToInt(b->b.y()+b.h()).max().getAsInt();
        assert sip.snapshot().activeMg()==360000&&sip.blocks().stream().anyMatch(Noodles529::tool);
        var table=new SharedTable(rolled);var eaten=table.slurp("a",0,"p0",20);assert Math.abs(eaten.removedMg()-20000)<10;
        assert SharedTable.load(table.save()).blocks().equals(table.blocks());
        var old=Menu54.meal("ramen");var id=old.snapshot().parts().stream().filter(Ramen54::noodle).findFirst().orElseThrow().token();
        old.apply("lift "+id+" 10");old.apply("slurp "+id+" 12");assert CurryModel.Meal.load(old.save()).blocks().equals(old.blocks());
        System.out.println("TestNoodles529 OK: broth, utensils, profile, shortening, intake, classic ramen and replay");
    }
}
