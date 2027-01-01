package cooking.engine;

import java.util.HashSet;
import cooking.engine.CookingEngine.Part;
import static cooking.engine.Craft59.check;
import static java.lang.Math.*;

/** Sensory intensities on the recipient. Only infuse moves ingredients and nutrients. */
final class Season592 {
    record State(double extraction,double aroma,double volatility,double pungency,
                 double penetration,double marinade,double compound) {}
    static final State FRESH=new State(0,0,0,0,0,0,0);

    private static double uptake(double old,double dose){return old-(1-old)*expm1(-dose);}

    static State heated(State s,double temperature,double seconds){
        // Top notes escape much faster than pepper heat; salt continues to diffuse.
        double dose=seconds/43200*pow(2,(clamp(temperature,-20.,200.)-20)/14);
        double retained=s.aroma*exp(-dose);
        double salt=s.penetration>0?uptake(s.penetration,seconds/7200*max(0,temperature+5)/25):0;
        return new State(s.extraction,retained,s.extraction-retained,
            s.pungency*exp(-dose*.045),salt,s.marinade,s.compound);
    }

    private static double heat(String key){
        return switch(key){
            case "jp06172","jp17072","jp17073" -> 1;
            case "jp06171","jp06322","jp17057","jp17058","jp17080","jp17081","jp17006" -> .65;
            case "jp17063","jp17064","jp17065","jp17066","jp17004","jp17005","jp17115" -> .42;
            case "jp17059","jp17060","jp17061","jp17068","jp17069","jp17075","jp17076","jp17128" -> .18;
            default -> switch(CookingEngine.role(key)){
                case "garlic","ginger" -> .18;
                default -> 0;
            };
        };
    }

    private static double scent(String key){
        return switch(key){
            case "salt","sugar","water","oil","msg","citric","caffeine","jp17012","jp17013","jp17014","jp17089","jp17146","jp17147" -> 0;
            case "vanilla","jp17055","jp17056","jp17062","jp17067","jp17070","jp17071","jp17074","jp17077","jp17078","jp17079" -> 1;
            default -> heat(key)>0?.86:switch(CookingEngine.role(key)){
                case "onion","chive","leek","kelp","shiitake","basil" -> .38;
                default -> switch(CookingEngine.family(key)){
                    case "seasoning","beverage","fruit" -> .15;
                    default -> 0;
                };
            };
        };
    }

    static void apply(Craft59 g){
        g.syntax(2,16,2,2);
        String mode=g.args[0],id=g.ids.getFirst();
        int seconds=g.number(1,1,86400);
        Part target=g.part(id);
        double temp=target.surfaceC(),rate=pow(2,(clamp(temp,-20.,140.)-20)/36);
        double depth=sqrt(seconds*rate)/max(1.,target.mm());
        double diffusion=-expm1(-depth*(.15+.35*Material58.moisture(target)));
        boolean marinate=mode.equals("marinate"),blend=mode.equals("blend");
        double fraction=switch(mode){
            case "bloom" -> {
                check(!target.inputs().isEmpty()&&CookingEngine.family(target.inputs().getFirst()).equals("fat"),"Bloom in fat");
                yield .38*uptake(0,seconds*rate/85);
            }
            case "steep" -> {
                check(Material58.moisture(target)>.45,"Steep in a wet base");
                yield .24*uptake(0,seconds*rate/180);
            }
            case "rub" -> .25+.64*diffusion;
            case "marinate" -> .60*diffusion;
            case "blend" -> .95*uptake(0,seconds*rate/25);
            default -> throw new IllegalArgumentException("Expected bloom, steep, rub, marinate or blend");
        };
        var sources=g.ids.subList(1,g.ids.size()).stream().map(g::part).toList();
        var kinds=new HashSet<String>();
        long available=0,water=0;
        boolean aromatic=false;
        for(Part p:sources){
            check(!p.inputs().isEmpty(),"Select a seasoning ingredient");
            String key=p.inputs().getFirst();
            State prior=g.season.get(p.token());
            boolean scented=scent(key)>0||prior!=null&&prior.aroma>0;
            aromatic|=scented;
            boolean carrier=key.equals("water")||key.equals("oil");
            check(carrier||scent(key)>0||prior!=null&&prior.compound>0||switch(CookingEngine.family(key)){
                case "seasoning","sugar","fat" -> true;
                default -> false;
            },"Select seasoning sources");
            if(!carrier||prior!=null)kinds.add(key);
            available+=p.massMg();water+=p.waterMg();
        }
        check(kinds.size()>=(blend?2:1),"Select distinct seasonings");
        check(!marinate||water>.10*available,"Marinade needs liquid");
        check(!mode.equals("bloom")&&!mode.equals("steep")||aromatic,"Select an aromatic source");
        if(marinate)fraction=min(fraction,.25*target.massMg()/available*diffusion);
        long salt=g.session.saltMg(id);
        double aroma=0,spice=0,compound=0;
        for(Part p:sources){
            String source=p.token(),key=p.inputs().getFirst();
            g.session.execute("infuse "+source+" "+id+" "+fraction);
            long moved=p.massMg()-g.part(source).massMg();
            State prior=g.season.get(source);
            aroma+=moved*(prior==null?scent(key):prior.aroma);
            spice+=moved*(prior==null?heat(key):prior.pungency);
            if(prior!=null)compound+=moved*prior.compound;
        }
        Part after=g.part(id);
        long moved=after.massMg()-target.massMg();
        double mass=after.massMg(),dilution=target.massMg()/mass;
        double saltDose=(g.session.saltMg(id)-salt)/mass*100*diffusion;
        State old=g.season.getOrDefault(id,FRESH);
        double extracted=uptake(old.extraction*dilution,aroma*55/mass);
        double lost=old.volatility*dilution;
        double mixed=kinds.size()>1?moved*(kinds.size()-1.):0;
        State state=heated(new State(extracted,extracted-lost,lost,
            uptake(old.pungency*dilution,spice*100/mass),uptake(old.penetration,max(0,saltDose)),
            uptake(old.marinade,marinate?moved*12/mass:0),uptake(old.compound*dilution,(mixed+compound)*8/mass)),temp,seconds);
        g.season.put(id,state);
        g.effect="調味 "+mode+" · "+moved+"mg · 香り "+round(100*state.aroma)+"% · 辛味 "+round(100*state.pungency)+"% · 塩の浸透 "+round(100*state.penetration)+"%";
    }
}
