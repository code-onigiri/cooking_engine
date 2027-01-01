package cooking.engine;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static cooking.engine.TestCraft59.*;

public final class TestAudit553 {
    private static void clean(String steps)throws Exception{
        var meal=make(steps);
        var before=meal.save();
        var issues=Audit553.inspect(meal);
        assert issues.isEmpty():steps+" : "+issues;
        assert Arrays.equals(before,meal.save());
    }
    private static void advice()throws Exception{
        var tower=make("layer tofu 50;size p0 3 3 15");
        var saved=tower.save();
        assert Audit553.inspect(tower).isEmpty();
        assert Audit553.review(tower).stream().anyMatch(s->s.contains("p0")&&s.contains("縦横比"));
        assert Arrays.equals(saved,tower.save());
        var filled=CurryModel.Meal.empty();
        filled.qualityBlocks().add(new CurryModel.Block("filling",2,16,3,16,1,8,1,"p0"));
        for(int step:new int[]{1,-1,32,-32})
            filled.qualityBlocks().add(new CurryModel.Block("wrapper",25,16+step%32,3,16+step/32,1,8,1,"p1"));
        assert Audit553.review(filled).stream().noneMatch(s->s.contains("p0")&&s.contains("縦横比"));
        var soup=make("ware bowl;pour water 180");
        assert Audit553.review(soup).isEmpty();
        soup.qualityBlocks().removeIf(b->b.name().equals("wall"));
        assert Audit553.review(soup).stream().anyMatch(s->s.contains("漏れ"));
        assert Audit553.review(make("ware bowl;pour water 180;cascade p0 60 75")).isEmpty();
        assert Audit553.review(make("layer jp01064 120;lift p0 12 fork")).isEmpty();
        var plate=CurryModel.Meal.empty();
        plate.qualityBlocks().add(new CurryModel.Block("piece",2,16,3,16,2,5,2,"p0"));
        plate.qualityBlocks().add(new CurryModel.Block("piece",2,18,6,16,2,2,2,"p1"));
        assert Audit553.inspect(plate).isEmpty();
        assert Audit553.review(plate).stream().anyMatch(s->s.contains("p1")&&s.contains("浮"));
        plate.qualityBlocks().add(new CurryModel.Block("piece",2,16,2,16,1,1,1,"p2"));
        assert Audit553.review(plate).stream().anyMatch(s->s.contains("p2")&&s.contains("めり込"));
    }
    private static void edges()throws Exception{
        String filled="layer flour 60;layer cheese 20;layer tomato 15;mould p0,p1,p2 sealed 13 16";
        clean(filled);clean(filled+";bite 16 16 3");
        clean("layer ham 40;size p0 8 6 2;equip board;tongs p0 grip;tongs held move 10 12");
        clean("layer jp01064 120;lift p0 12 fork");
        reject(make(filled),"mould p0,p1 sealed 0 12");

        var m=Ware526.PLATE.empty();
        m.token="p0";m.box("leg",2,16,3,16,1,3,1);
        m.token="p1";m.box("bridge",2,12,6,16,9,1,1);
        assert Audit553.inspect(m,List.of()).isEmpty();
        m.box("loose",2,21,7,16,1,1,1);
        m.token="p2";m.box("wall",2,16,2,16,1,1,1);
        m.token="p3";m.box("overflow",2,31,3,16,Integer.MAX_VALUE,1,1);
        m.token="p4";m.box("flat",2,10,3,16,1,0,1);
        m.token="p5";m.box("duplicate",2,16,3,16,1,1,1);
        var issues=Audit553.inspect(m,List.of());
        assert issues.stream().anyMatch(s->s.contains("p1")&&s.contains("浮")):issues;
        assert issues.stream().anyMatch(s->s.contains("p2")&&s.contains("器")):issues;
        assert issues.stream().anyMatch(s->s.contains("p3")&&s.contains("範囲外")):issues;
        assert issues.stream().anyMatch(s->s.contains("p4")&&s.contains("寸法")):issues;
        assert issues.stream().anyMatch(s->s.contains("p0")&&s.contains("p5")):issues;

        var exposed=Ware526.PLATE.empty();
        exposed.token="p0";exposed.box("skin",2,15,3,15,3,1,3);
        exposed.token="p1";exposed.box("fill",2,16,4,16,1,1,1);
        for(String seal:List.of("mould p0,p1 sealed 13 16","pleat p0,p1 pocket")){
            var leak=Audit553.inspect(exposed,List.of(seal));
            assert leak.stream().anyMatch(s->s.contains("p0")&&s.contains("p1")&&s.contains("露出")):leak;
            assert Audit553.inspect(exposed,List.of(seal,"knife p0,p1 cut 2")).isEmpty();
            assert Audit553.inspect(exposed,List.of(seal,"bite 16 16 3")).isEmpty();
        }
    }
    public static void main(String[] args)throws Exception{
        edges();
        advice();
        int checked=0,flagged=0;
        try(var rows=new BufferedReader(new InputStreamReader(TestAudit553.class.getResourceAsStream("/cooking/world514.tsv"),StandardCharsets.UTF_8))){
            for(String row;(row=rows.readLine())!=null;){
                String[] fields=row.split("\t",2);
                var meal=CurryModel.Meal.empty();
                for(String step:fields[1].split(";"))meal.apply(step);
                var issues=Audit553.inspect(meal);
                checked++;
                if(!issues.isEmpty()){
                    flagged++;
                    for(String issue:issues)System.out.println(fields[0]+"\t"+issue);
                }
            }
        }
        System.out.println("5.53 形状監査: "+checked+" 品中 "+flagged+" 品に指摘");
        assert checked>0&&flagged==0;
    }
}
