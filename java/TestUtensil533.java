package cooking.engine;

import java.util.*;
import static cooking.engine.Craft59.*;
import static cooking.engine.TestCraft59.*;

public class TestUtensil533 {
    private static void box(CurryModel model,String token,int x,int y,int z,int w,int h,int d){
        model.token=token;model.box(token,4,x,y,z,w,h,d);model.token=null;
    }
    private static void exactMorsel(Utensil533 serving){
        var cells=new BitSet();
        for(var b:serving.morsel())for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)
            for(int x=b.x();x<b.x()+b.w();x++){
                int i=at(x,y,z);assert !cells.get(i);cells.set(i);
            }
        assert cells.cardinality()==serving.selected().cardinality();
        int low=serving.selected().stream().map(Craft59::y).min().orElseThrow();
        int base=serving.morsel().stream().mapToInt(CurryModel.Block::y).min().orElseThrow();
        var expected=new BitSet();
        for(int i:serving.selected().stream().toArray())
            expected.set(at(x(i),base+y(i)-low,z(i)));
        assert cells.equals(expected);
    }
    private static void coherentGrip(){
        var crossed=new CurryModel();
        box(crossed,"p0",14,3,14,5,1,5);
        box(crossed,"p1",14,4,14,5,1,5);
        box(crossed,"p0",14,5,14,5,1,5);
        var before=new ArrayList<>(crossed.blocks);
        var grip=Utensil533.pick(crossed,Ware526.PLATE,List.of(),"pluck",16,16,2,31,true);
        var legacy=Utensil533.pick(crossed,Ware526.PLATE,List.of(),"pluck",16,16,2,31,false);
        assert crossed.blocks.equals(before);
        assert legacy.selected().stream().anyMatch(i->y(i)==3);
        assert grip.selected().stream().allMatch(i->y(i)==5);
        assert grip.morsel().size()<grip.selected().cardinality();
        exactMorsel(grip);

        var split=new CurryModel();
        box(split,"p0",16,5,16,1,1,1);
        box(split,"p0",18,5,16,1,1,1);
        grip=Utensil533.pick(split,Ware526.PLATE,List.of(),"pluck",16,16,2,31,true);
        legacy=Utensil533.pick(split,Ware526.PLATE,List.of(),"pluck",16,16,2,31,false);
        assert grip.selected().cardinality()==1&&legacy.selected().cardinality()==2;
        exactMorsel(grip);

        var stack=new CurryModel();
        box(stack,"p0",16,3,16,1,1,1);
        box(stack,"p1",16,5,16,1,1,1);
        box(stack,"p0",16,6,16,1,1,1);
        grip=Utensil533.pick(stack,Ware526.PLATE,List.of(),"pierce",16,16,2,31,true);
        legacy=Utensil533.pick(stack,Ware526.PLATE,List.of(),"pierce",16,16,2,31,false);
        assert grip.selected().stream().noneMatch(i->y(i)==3)&&legacy.selected().stream().anyMatch(i->y(i)==3);
        assert grip.morsel().stream().map(b->b.token()).toList().containsAll(List.of("p0","p1"));
        exactMorsel(grip);
    }
    private static void endToEndGrip(String layers)throws Exception{
        var initial=make(layers);
        var returned=make(layers);
        returned.apply("pluck 16 16 2 4 grip");
        assert returned.holding();
        returned.apply("return");
        assert returned.blocks().equals(initial.blocks())&&returned.snapshot().equals(initial.snapshot());
        assert CurryModel.Meal.load(returned.save()).blocks().equals(initial.blocks());

        var live=make(layers);
        long before=live.snapshot().activeMg();
        live.apply("pluck 16 16 2 4 grip");
        long swallowed=live.swallow();
        assert swallowed>0&&live.snapshot().activeMg()+swallowed==before;
        assert live.snapshot().parts().getFirst().massMg()<60000&&live.snapshot().parts().getLast().massMg()==20000;
        assert !live.mouthful().isEmpty()&&live.mouthful().stream().allMatch(b->"p0".equals(b.token()));
        var replay=CurryModel.Meal.load(live.save());
        assert replay.snapshot().equals(live.snapshot())&&replay.blocks().equals(live.blocks());
        assert live.biteDetail()!=null&&live.lastBite()!=null;
        double size=Math.min(1,live.lastBite().massG()/25);
        assert Math.abs(live.biteDetail().satiety()-live.lastBite().satiety()*size)<1e-9;

        var pierced=make(layers+";pierce 16 16 2 grip;swallow");
        assert pierced.mouthful().stream().anyMatch(b->"p0".equals(b.token()));
        assert pierced.mouthful().stream().anyMatch(b->"p1".equals(b.token()));
    }

    public static void main(String[] args)throws Exception{
        String layers="layer loaf 60;size p0 10 10 3;layer ham 20;size p1 10 10 1";
        var initial=make(layers);
        var side=make(layers+";pluck 16 16 2 4;swallow");
        assert side.snapshot().parts().getFirst().massMg()<60000&&side.snapshot().parts().getLast().massMg()==20000;
        assert CurryModel.Meal.load(side.save()).blocks().equals(side.blocks());
        reject(initial,"pluck 16 16 2 32");
        for(String tool:new String[]{"pluck","pierce","spoon"}){
            var meal=make(layers+";"+tool+" 16 16 3");
            assert meal.holding()&&meal.lastBite()==null&&meal.snapshot().activeMg()==80000;
            assert meal.blocks().stream().anyMatch(b->b.token()==null&&b.y()>8);
            reject(meal,"spoon 16 16 2");reject(meal,"eat all 100");
            meal.apply("return");assert meal.blocks().equals(initial.blocks())&&meal.snapshot().equals(initial.snapshot());
            var eaten=make(layers+";"+tool+" 16 16 3;swallow");
            var bite=eaten.mouthful();
            assert bite.stream().allMatch(b->b.token()!=null);
            assert bite.stream().anyMatch(b->b.token().equals("p1"));
            assert bite.stream().anyMatch(b->b.token().equals("p0"))!=tool.equals("pluck");
            assert eaten.snapshot().activeMg()<80000&&eaten.lastBite()!=null&&!eaten.holding();
            assert (eaten.snapshot().parts().getFirst().massMg()==60000)==tool.equals("pluck");
            reject(eaten,"swallow");
        }
        String morsel="layer tofu 5;size p0 1 1 1;move p0 16 16";
        for(String tool:new String[]{"pluck","pierce","spoon"}){
            var edge=make(morsel+";"+tool+" 16 13 3");
            assert volume(edge,"p0")==1;
            if(tool.equals("pluck"))for(var b:edge.blocks())if(b.name().equals("chopsticks"))
                assert Math.abs(b.z()-16)==1;
            assert edge.swallow()==5000&&edge.snapshot().activeMg()==0;
            assert edge.mouthful().size()==1&&edge.mouthful().getFirst().w()==1;
            reject(make(morsel),tool+" 16 13 2");
        }
        for(String tool:new String[]{"pierce","pluck"}){
            var egg=make("layer egg 55");
            reject(egg,tool+" 16 16 3");
            egg.apply("pan p0 sear 120 140");
            long before=egg.snapshot().activeMg();
            egg.apply(tool+" 16 16 3");
            long bite=egg.swallow();
            assert bite>0&&egg.snapshot().activeMg()+bite==before;
        }
        var soup=make("ware bowl;pour water 150");
        reject(soup,"pluck 16 16 2");reject(soup,"pierce 16 16 2");reject(soup,"spoon 16 16 7");
        var table=new SharedTable(soup);table.shape("sam",0,"spoon 16 16 3");
        var resumed=SharedTable.load(table.save());
        try{resumed.swallow("sam",1);throw new AssertionError("old table revision accepted");}
        catch(SharedTable.StaleRevisionException expected){}
        var result=resumed.swallow("sam",resumed.revision());
        assert result.removedMg()>0&&resumed.snapshot().activeMg()+result.removedMg()==150000;
        assert SharedTable.load(resumed.save()).blocks().equals(resumed.blocks());
        var last=make("ware bowl;pour stock409 125");
        long swallowed=0;
        while(last.snapshot().activeMg()>0){
            int before=volume(last,"p0");
            last.apply("spoon 16 16 4");
            int preview=last.blocks().stream().filter(b->"p0".equals(b.token())&&b.y()==3)
                .mapToInt(b->b.w()*b.d()).sum();
            assert preview<before;
            swallowed+=last.swallow();
            assert last.mouthful().stream().mapToInt(b->b.w()*b.h()*b.d()).sum()==before-preview;
            assert volume(last,"p0")==preview;
            assert last.snapshot().activeMg()+swallowed==125000;
        }
        assert last.blocks().equals(Ware526.BOWL.empty().blocks);
        reject(last,"spoon 16 16 4");
        var ramen=make("ware bowl;layer jp01048 115;pour stock409 355;slurp p0 115;eat soup 354.99;spoon 16 16 1;swallow");
        assert ramen.snapshot().activeMg()==0&&ramen.blocks().equals(last.blocks());
        var gnawed=make(layers+";gnaw 16 16 2");
        assert gnawed.mouthful().stream().anyMatch(b->b.token().equals("p1"));
        assert !make("ware bowl;layer jp01048 115;slurp p0 15").mouthful().isEmpty();
        assert gnawed.snapshot().activeMg()<80000&&TestPlateOps.at(gnawed,16,3,16)!=null;
        coherentGrip();
        endToEndGrip(layers);
        System.out.println("TestUtensil533 OK");
    }
}
