package cooking.engine;

import cooking.engine.CookingEngine.Part;
import static java.lang.Math.*;

/** Relative game coefficients, not SI measurements. The first input is the substrate, not its absorbed sauce. */
record Matter554(double tensile,double compression,double modulus,double viscosity,double plasticity,
                 double friction,double retention,double absorption,double expansion){
    private static final Matter554
        GEL=new Matter554(.09,.14,.16,.16,.74,.30,.87,.26,.08),
        CRISP=new Matter554(.15,.76,.91,.03,.02,.58,.50,.61,.15),
        MOCHI=new Matter554(.87,.52,.42,.89,.45,.73,.81,.31,.31),
        BREAD=new Matter554(.50,.29,.48,.14,.09,.62,.85,.96,.52),
        DOUGH=new Matter554(.64,.38,.30,.73,.71,.68,.78,.61,.54),
        GRAIN=new Matter554(.30,.37,.33,.47,.58,.58,.91,.78,.87),
        STRAND=new Matter554(.58,.43,.46,.56,.31,.36,.89,.91,.94),
        EGG=new Matter554(.06,.06,.05,.38,.90,.18,.77,.06,.04),
        LEAF=new Matter554(.45,.23,.54,.21,.28,.42,.76,.18,.10),
        ROOT=new Matter554(.51,.84,.79,.20,.21,.52,.76,.36,.24),
        MUSCLE=new Matter554(.72,.59,.54,.52,.32,.45,.64,.21,.06),
        PULP=new Matter554(.19,.28,.32,.57,.62,.32,.71,.31,.08),
        SKIN=new Matter554(.79,.42,.58,.09,.22,.51,.57,.14,.05),
        BONE=new Matter554(.86,.99,.98,.01,.01,.35,.38,.03,.01),
        SEED=new Matter554(.48,.81,.82,.08,.12,.34,.55,.21,.34),
        CHEESE=new Matter554(.53,.41,.47,.65,.43,.52,.59,.10,.05),
        SEAWEED=new Matter554(.36,.22,.65,.09,.11,.47,.93,.98,.38),
        OTHER=new Matter554(.44,.45,.45,.38,.36,.48,.67,.35,.20);

    private static Matter554 base(Part p){
        if(p.product().equals("dough")||p.product().equals("wrapper"))return DOUGH;
        String key=p.inputs().isEmpty()?p.product():p.inputs().getFirst();
        if(p.product().equals("bone"))return BONE;
        if(p.product().equals("skin"))return SKIN;
        if(p.product().equals("seed"))return SEED;
        if(CookingEngine.family(key).equals("fruit")||!Anatomy589.seedOp(key).isEmpty())return PULP;
        return switch(CookingEngine.role(key)){
            case "tofu" -> GEL;
            case "jp15048","jp15049","jp15050","jp15051","jp15052","jp15057","jp15058","jp15059","jp15060","jp01178" -> CRISP;
            case "jp01117","jp01003" -> MOCHI;
            case "bun","loaf","crumb" -> BREAD;
            case "rice","grain" -> GRAIN;
            case "noodle","pasta" -> STRAND;
            case "egg","white","yolk" -> EGG;
            case "cheese" -> CHEESE;
            case "carrot","potato","onion" -> ROOT;
            default -> switch(CookingEngine.family(key)){
                case "vegetable" -> LEAF;
                case "meat","fish" -> MUSCLE;
                case "tuber" -> ROOT;
                case "seaweed" -> SEAWEED;
                case "egg" -> EGG;
                default -> OTHER;
            };
        };
    }
    static double fat(String key){return Forge24.library.get(key)[Forge24.F]/100.;}
    private static double fiber(Part p){
        return switch(p.cut()){
            case "grate","mince" -> .18;
            case "dice","julienne" -> .54;
            case "slice" -> .76;
            default -> 1.;
        };
    }
    static boolean leaf(Part p){return base(p)==LEAF;}
    static boolean mochi(Part p){return base(p)==MOCHI;}
    static boolean cracker(Part p){return base(p)==CRISP;}
    private static double unit(double v){return clamp(v,0.,1.);}
    static double cooked(Part p){return max(unit(p.coreSet()),unit((p.tempC()-52)/26.));}
    static Matter554 of(Part p){
        var b=base(p);
        double heat=cooked(p),wet=Material58.moisture(p),damage=unit(p.breakdown());
        double soak=unit(p.brothMg()/max(1.,p.massMg())*3);
        double soften=b==LEAF?.81*heat:b==ROOT?.56*heat:b==PULP?.66*heat:b==CHEESE?.85*heat:b==MOCHI?.65*heat:
                b==SEAWEED||b==CRISP?.88*wet:0;
        double set=b==EGG?.62*heat:b==MUSCLE?.26*heat:b==DOUGH?.45*heat:0;
        double intact=(1-.8*damage)*(1-.65*soak);
        double grain=b==MUSCLE||b==PULP||b==ROOT||b==LEAF?fiber(p):1.;
        double lipid=b==MUSCLE?fat(p.inputs().getFirst()):0;
        return new Matter554(unit((b.tensile+set)*(1-.7*soften)*intact*grain*(1-lipid)),unit((b.compression+set)*(1-soften)*intact),
            unit((b.modulus+set)*(1-soften)*intact*(1-lipid)),unit(b.viscosity*(1-.5*heat)+.16*soak+.25*(1-grain)-.22*lipid*heat),
            unit(b.plasticity*(1-set)+.34*soften+.27*damage),unit(b.friction*(1-.45*soak)),
            unit(b.retention-.16*set-.2*damage),unit(b.absorption*(1+.18*heat)),b.expansion);
    }
    static Body525 body(Part p,double hard,double elastic,double adhesion,double brittle,double stretch){
        var b=base(p);
        double heat=cooked(p),wet=Material58.moisture(p),damage=unit(p.breakdown());
        if(b==GEL)return new Body525(.16+.06*heat,.08,adhesion,.79+.2*damage,.01);
        if(b==CRISP)return new Body525(.87-.68*wet,.03+.21*wet,adhesion,.96-.85*wet,.01);
        if(b==MOCHI)return new Body525(.49-.39*heat,.66+.22*heat,.62+.28*heat,.03,.81+.16*heat);
        if(b==BREAD)return new Body525(hard,.75-.48*damage-.35*unit(p.brothMg()/max(1.,p.massMg())*3),adhesion,brittle,.19);
        if(b==EGG)return new Body525(.04+.58*heat,.04+.33*heat,adhesion,.04+.27*heat,.02);
        if(b==SEAWEED)return new Body525(.65-.56*wet,.08+.35*wet,adhesion+.52*wet,.83-.72*wet,.07*wet);
        if(b==LEAF||b==ROOT)return new Body525(b.modulus*(1-(b==LEAF?.81:.56)*heat),elastic,adhesion,brittle*(1-heat),stretch);
        if(b==PULP||b==SEED||b==BONE||b==SKIN)return new Body525(of(p).modulus(),elastic,adhesion,b==BONE?.75:brittle,stretch);
        if(b==MUSCLE)hard=max(hard,.24+.38*heat)*(1-.55*fat(p.inputs().getFirst()))*(.6+.4*fiber(p));
        return new Body525(hard,elastic,adhesion,brittle,stretch);
    }
}
