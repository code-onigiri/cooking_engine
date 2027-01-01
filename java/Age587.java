package cooking.engine;

import static java.lang.Math.*;

/** Cumulative gameplay changes, not food safety estimates. Only the engine moves water. */
final class Age587 {
    record State(double drying,double oxidation,double spoilage,double maturation,double freezerBurn,int reheats) {}
    static final State FRESH=new State(0,0,0,0,0,0);

    private static double advance(double old,double dose){
        return old-(1-old)*expm1(-dose);
    }

    static State update(State old,CookingEngine.Part p,String mode,int seconds){
        State s=old==null?FRESH:old;
        double days=seconds/86400.,wet=Material58.moisture(p),t=p.surfaceC();
        double exposure=clamp(10/max(1.,p.mm()),.4,3.);
        double ice=clamp(-t/12,0.,1.);
        double air=switch(mode){
            case "freeze" -> .05;
            case "chill" -> .16;
            case "thaw" -> .24;
            case "room" -> .42;
            case "warm" -> 1.5;
            default -> throw new IllegalArgumentException("Unknown storage mode");
        };
        // Relative rates per day. Cold slows oxidation; warm holding suppresses maturation.
        double oxidation=pow(2,(clamp(t,-18.,60.)-20)/15)*(.08+.24*(1-wet));
        double growth=clamp((t+2)/22,0.,1.)*clamp((55-t)/20,0.,1.);
        double ripening=clamp((t+2)/6,0.,1.)*clamp((38-t)/25,0.,1.);
        return new State(advance(s.drying,days*exposure*wet*air),
            advance(s.oxidation,days*exposure*oxidation),
            advance(s.spoilage,days*wet*growth*growth*2),
            advance(s.maturation,days*wet*(1-wet)*ripening),
            advance(s.freezerBurn,days*exposure*wet*ice*.12),s.reheats);
    }

    static void apply(Craft59 g){
        g.syntax(1,1,2,2);
        int seconds=g.number(0,1,600),temp=g.number(1,60,180);
        String id=g.ids.getFirst();
        var before=g.part(id);
        new Material58(g).bake();
        var after=g.part(id);
        State s=g.age==null?FRESH:g.age;
        double loss=max(0L,before.waterMg()-after.waterMg())/(double)before.massMg();
        double heat=seconds/3600.*clamp((after.surfaceC()-20)/80,0.,2.);
        g.age=new State(advance(s.drying,loss+heat*.12),advance(s.oxidation,heat*.08),
            s.spoilage,s.maturation,s.freezerBurn,s.reheats+1);
        g.effect="再加熱 "+g.age.reheats+"回目 · "+temp+"℃ / "+seconds+"秒 · 中心 "+round(after.centerC())+"℃"+
            (g.effect.isEmpty()?"":" · "+g.effect);
    }
}
