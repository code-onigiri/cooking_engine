package cooking.engine;

import java.util.*;
import java.util.concurrent.Executors;

/** Uses only public API, with the jar alone on the application classpath. */
public final class Smoke50 {
    static void check(boolean ok,String msg){ if(!ok)throw new AssertionError(msg); }
    static CookingEngine.Snapshot run(CookingEngine.Session s,String script){
        for(String op:script.split(";")){
            var frame=s.execute(op);
            check(frame.activeMg()==frame.parts().stream().mapToLong(CookingEngine.Part::massMg).sum(),op);
            check(frame.grossMg()==frame.activeMg()+frame.parkedMg()+frame.vaporMg()+frame.discardedMg(),op);
        }
        return s.snapshot();
    }
    public static void main(String[] args)throws Exception{
        var s=CookingEngine.open();
        var snap=run(s,"use a pot;gear steel 2;lid on;preheat 20 90;add water 200;add potato 100 20 10;burn simmer 95 .2;use b pan;add chicken 150;process grind;assemble patty .9;cook sear 30 180 .5");
        check(snap.grossMg()==450000 && snap.station().assembly().form().equals("patty"),"two vessels");
        String save=s.save();
        var resumed=CookingEngine.load(save);
        check(resumed.snapshot().equals(snap),"replay");
        for(String bad:List.of("add missing 10","move missing all","coatfrom b","cook sear NaN 160","assemble bad","drain oil -1")){
            try{resumed.execute(bad);throw new AssertionError(bad);}catch(IllegalArgumentException expected){}
            check(resumed.save().equals(save)&&resumed.snapshot().equals(snap),"rollback: "+bad);
        }
        String next="use a;wait 30;off;drain water .5;store chill 120;use c plate;move b solids;move a all";
        check(run(resumed,next).equals(run(s,next)),"resume live burners, heating, transfer");
        var branch=CookingEngine.load(save);
        check(!branch.add("salt",2).equals(s.snapshot())&&branch.snapshot().grossMg()==452000,"isolated branch");
        for(String bad:List.of("garbage",save+"use z pot\n",save.replace("COOKING-ENGINE-50 1","COOKING-ENGINE-50 2"))){
            try{CookingEngine.load(bad);throw new AssertionError("invalid save accepted");}catch(IllegalArgumentException expected){}
        }
        for(String recipe:List.of("milk churn butter","milk curdle cheese","tomato press juice","potato strain puree","loaf crumb crumb")){
            String[] x=recipe.split(" ");
            var frame=run(CookingEngine.open(),"use f pot;add "+x[0]+" 100;process "+x[1]);
            check(frame.grossMg()==100000&&frame.parts().stream().anyMatch(p->p.product().equals(x[2])&&p.massMg()>0),recipe);
        }
        var cutlet=run(CookingEngine.open(),"use bread oven;add flour 22;add water 14;knead 30 60;shape loaf;cook bake 360 190;process crumb;use fry fryer;add oil 150 175;add pork 120 20 10;fiber across;coat flour 10;coat egg 15;coatfrom bread;cook fry 150 175 .1");
        check(cutlet.grossMg()==331000&&cutlet.parkedMg()==0&&cutlet.parts().stream().anyMatch(p->p.craft().adhesion()>.8),"same bread, not new crumbs");
        int count=200,parallel=8;
        var scripts=new ArrayList<List<String>>();
        for(int i=0;i<count;i++)scripts.add(List.of("use v"+i+" pan","add chicken "+(i+50),"process grind","assemble patty","cook sear 5 160 .5"));
        try(var pool=Executors.newFixedThreadPool(parallel)){
            long start=System.nanoTime();
            var frames=CookingEngine.runBatch(scripts,pool,parallel);
            long ms=(System.nanoTime()-start)/1000000;
            for(int i=0;i<count;i++){
                var f=frames.get(i);
                check(f.grossMg()==(i+50)*1000&&f.station().name().equals("v"+i)&&f.clockSeconds()==5,"ordered session "+i);
            }
            System.out.println("Smoke50 OK: "+count+" sessions, "+parallel+" workers, "+ms+" ms");
        }
    }
}
