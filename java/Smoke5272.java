package cooking.engine;

import java.util.*;
import static java.lang.Math.*;

/** Batch smoke exposure. Portions dry concurrently in temporary vessels; smoke is a surface seasoning. */
final class Smoke5272 {
    private Smoke5272(){}

    record Result(CurryModel model,String effect){}
    private record Wood(double aroma,double complexity,double bite){}
    private static final Map<String,Wood> WOODS=Map.ofEntries(
        Map.entry("oak",new Wood(1,.8,.35)),Map.entry("spruce",new Wood(.85,.45,.75)),
        Map.entry("birch",new Wood(.9,.55,.5)),Map.entry("jungle",new Wood(.8,.7,.45)),
        Map.entry("acacia",new Wood(.75,.6,.4)),Map.entry("dark_oak",new Wood(1.1,.85,.55)),
        Map.entry("mangrove",new Wood(.95,.7,.6)),Map.entry("cherry",new Wood(.7,1,.15)),
        Map.entry("bamboo",new Wood(.55,.35,.25)),Map.entry("crimson",new Wood(.8,.9,.85)),
        Map.entry("warped",new Wood(.65,.8,.55)),Map.entry("wood",new Wood(1,.8,.35))
    );

    private static double uptake(double old,double dose){return old-(1-old)*expm1(-dose);}
    private static double airflowSmoke(String airflow){
        return switch(airflow){case "open"->.45;case "vent"->1;case "closed"->1.35;default->throw new IllegalArgumentException("airflow open|vent|closed");};
    }
    private static String airflowLabel(String airflow){
        return switch(airflow){case "open"->"開放";case "vent"->"調整";case "closed"->"密閉";default->airflow;};
    }
    static String canonicalWood(String key){
        return WOODS.containsKey(key)?key:"wood";
    }

    private static void shrink(Craft59 job,String token,long before,long after){
        if(after>=before)return;
        int volume=job.cellsFor(token);
        if(volume<=0)throw new IllegalStateException("燻製する食材の形を読み取れません: "+token);
        int remove=min(volume-1,(int)ceil(volume*((before-after)/(double)before)));
        for(int i=job.cells.length-1;i>=3072&&remove>0;i--){
            // A portion shrinks even under another piece. The serving grid settles its load afterwards.
            if(!job.is(i,token))continue;
            job.cells[i]=null;remove--;
        }
    }

    static Result apply(CurryModel first,CookingEngine.Session session,String[] words,Plate512 surface,Ware526 ware){
        if(words.length!=5)throw new IllegalArgumentException("smoke TOKEN[,TOKEN] SECONDS WOOD open|vent|closed");
        var tokens=List.of(words[1].split(",",-1));
        if(tokens.isEmpty()||tokens.stream().anyMatch(String::isEmpty)||new HashSet<>(tokens).size()!=tokens.size())
            throw new IllegalArgumentException("燻製する固形食材を選んでください");
        int seconds=Integer.parseInt(words[2]);
        if(seconds<1||seconds>7200)throw new IllegalArgumentException("燻製時間は1〜7200秒です");
        var wood=WOODS.get(words[3]);
        if(wood==null)throw new IllegalArgumentException("未知の木材: "+words[3]);
        double smoke=airflowSmoke(words[4]);

        var before=session.snapshot();
        long nonvolatileBefore=0,waterBefore=0;
        var masses=new LinkedHashMap<String,Long>();
        for(String token:tokens){
            var part=before.parts().stream().filter(p->p.token().equals(token)).findFirst()
                .orElseThrow(()->new IllegalArgumentException("Unknown ingredient: "+token));
            if(part.main()||Liquids511.liquid(part))throw new IllegalArgumentException("固形の食材を選んでください");
            nonvolatileBefore+=part.massMg()-part.waterMg();
            waterBefore+=part.waterMg();
            masses.put(token,part.massMg());
        }

        var after=session.execute("drybatch "+words[1]+" "+seconds);
        var job=new Craft59(first,session,new String[]{"dry",tokens.getFirst(),"1","40"});
        long nonvolatileAfter=0;
        for(var part:after.parts())if(masses.containsKey(part.token())){
            shrink(job,part.token(),masses.get(part.token()),part.massMg());
            nonvolatileAfter+=part.massMg()-part.waterMg();
        }
        if(nonvolatileBefore!=nonvolatileAfter||before.grossMg()!=after.grossMg())
            throw new IllegalStateException("燻製で非揮発成分が保存されませんでした");
        var model=job.grid.model();
        ware.checkFit(model);
        double exposure=seconds/2400.*smoke;
        for(String token:tokens){
            var part=after.parts().stream().filter(p->p.token().equals(token)).findFirst().orElseThrow();
            double thickness=clamp(8/max(1.,part.mm()),.55,1.45);
            double dose=exposure*thickness;
            double concentration=log(max(1.,masses.get(token)/(double)max(1,part.massMg())));
            var old=surface.season.getOrDefault(token,Season592.FRESH);
            double aroma=uptake(uptake(old.aroma(),concentration),dose*wood.aroma);
            double compound=uptake(uptake(old.compound(),concentration),dose*.62*wood.complexity);
            double pungency=uptake(old.pungency(),dose*.16*wood.bite);
            double volatility=uptake(old.volatility(),dose*.10);
            surface.season.put(token,new Season592.State(uptake(old.extraction(),dose*.35*wood.aroma),aroma,volatility,
                pungency,old.penetration(),old.marinade(),compound));
        }
        double aroma=0;
        for(String token:tokens){
            var state=surface.season.get(token);
            if(state!=null)aroma=max(aroma,state.aroma());
        }
        long water=waterBefore-after.parts().stream().filter(p->tokens.contains(p.token())).mapToLong(CookingEngine.Part::waterMg).sum();
        return new Result(model,"燻製 · "+seconds+"秒 · "+airflowLabel(words[4])+"気流 · 水分 "+water+"mg 減少 · 香り "+Math.round(100*aroma)+"%");
    }
}
