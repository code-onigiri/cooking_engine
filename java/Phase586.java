package cooking.engine;

import java.util.*;
import cooking.engine.CookingEngine.Part;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static cooking.engine.Material58.role;
import static java.lang.Math.*;

/** A stirred suspension occupies the selected serving cells; the session owns heat and mass. */
final class Phase586 {
    private record Texture(double emulsion,double load,double gel,double sediment,double clock,double resistance) {}
    private static final Texture CLEAR=new Texture(0,0,0,0,0,1);
    static boolean powder(Part p){
        return !p.inputs().isEmpty()&&switch(CookingEngine.role(p.inputs().getFirst())){
            case "flour","wheat","riceflour","starch" -> true;
            default -> false;
        };
    }
    // A viscous continuous phase slows both creaming and settling. Heat breaks fragile films.
    private static double mobility(Part bath,double gel){
        return exp(clamp((bath.tempC()-20)*.017,-1.,1.5))/
            ((1+4*baseViscosity(bath))*(1+36*gel*gel));
    }
    private static double retention(Part bath,Texture t,double elapsed){
        return exp(-elapsed*mobility(bath,t.gel)/(13*t.resistance));
    }
    private static double settled(Part bath,Part grain,double gel,double elapsed){
        double size=powder(grain)?.6:clamp(grain.mm(),.15,2.);
        return -expm1(-elapsed*mobility(bath,gel)*size*size/9);
    }
    // Dissolved solids resist flow; the oil phase thickens especially quickly when chilled.
    static double baseViscosity(Part p){return baseViscosity(p,false);}
    static double baseViscosity(Part p,boolean legacy){
        double base=Flow517.viscosity(p,legacy);
        if(Liquids511.oil(p))return min(1.,base*exp(.016*max(0,20-p.tempC())));
        double solids=1-Material58.moisture(p);
        double dissolved=clamp(max(p.flavorMg()/p.massMg(),solids*solids)*exp(.006*(20-p.tempC())),0.,1.);
        return base+(1-base)*dissolved;
    }
    static double tension(Part p){
        return (.09+.12*Material58.moisture(p))*clamp(1+(20-p.tempC())*.002,.7,1.1);
    }
    record Flow(double viscosity,double tension) {}
    static final class State {
        private final Map<String,Texture> texture=new HashMap<>();
        State copy(){var next=new State();next.texture.putAll(texture);return next;}
        double emulsion(String id){return texture.getOrDefault(id,CLEAR).emulsion;}
        double gel(String id){return texture.getOrDefault(id,CLEAR).gel;}
        double sediment(String id){return texture.getOrDefault(id,CLEAR).sediment;}
        double floatingOil(String id){return 1-emulsion(id);}
        void rest(Part bath,Part p,double now,double seconds){
            var t=texture.getOrDefault(p.token(),CLEAR);
            if(t==CLEAR&&Liquids511.liquid(p))return;
            double elapsed=t==CLEAR?seconds:now-t.clock;
            double e=t.emulsion*retention(bath,t,elapsed);
            double s=t.sediment;
            if(!Liquids511.liquid(p))s+=(1-s)*settled(bath,p,t.gel,elapsed);
            texture.put(p.token(),new Texture(e<.06?0:e,t.load,t.gel,s,now,t.resistance));
        }
        void forget(String id){texture.remove(id);}
        void inherit(String from,String to){if(texture.containsKey(from))texture.put(to,texture.get(from));}
        void receive(State src,String from,String to){if(src.texture.containsKey(from))texture.put(to,src.texture.get(from));}
        double viscosity(Part p){
            var t=texture.get(p.token());double base=baseViscosity(p);
            if(t==null)return base;
            double gel=t.gel*clamp(1-(p.tempC()-20)*.004,.65,1.);
            return base+(1-base)*(1-(1-gel)*(1-t.emulsion*t.load));
        }
        Flow flow(Part p,Block material){
            var t=texture.get(p.token());
            double v=viscosity(p);
            // Whisk marks both phases as mixed until rest separates them.
            double mixed=t!=null?t.emulsion:material.tile()==61?.45:0;
            if(t==null)v+=(1-v)*mixed;
            return new Flow(v,tension(p)*(1-.55*mixed));
        }
    }

    static void apply(Craft59 g){
        boolean rest=g.op.equals("rest");
        if(!rest)g.syntax(1,24,2,2);
        String mode=rest?"separate":g.args[0];
        boolean stir=mode.equals("emulsify"),settle=mode.equals("settle"),gel=mode.equals("thicken"),reduce=mode.equals("reduce");
        boolean heat=gel||reduce;
        check(stir||settle||heat||mode.equals("separate"),"phase TOKENS emulsify|separate|settle|thicken|reduce SECONDS");
        int seconds=g.number(rest?0:1,1,heat?600:stir?3600:86400);
        var solids=new HashSet<String>();var oils=new HashSet<String>();
        Part bath=null;long mass=0,fat=0,water=0,starch=0;
        double viscosity=0,emulsion=0,thickness=0;int count=0;
        for(String id:g.ids){
            var p=g.part(id);long mg=p.massMg();
            check(p.tempC()>=0,"Thaw before mixing");
            if(Liquids511.liquid(p)){
                if(Liquids511.oil(p)){oils.add(id);fat+=mg;}
                else {
                    water+=p.waterMg();
                    if(bath==null||p.waterMg()>bath.waterMg())bath=p;
                }
            }else{
                boolean powder=powder(p)||role(p,"flour")||role(p,"wheat")||role(p,"riceflour")||role(p,"starch");
                check(powder||role(p,"crumb")||p.mm()<=2||p.breakdown()>.35,"Use powder or finely ground particles");
                if(powder)starch+=mg-p.waterMg();
                solids.add(id);
            }
            count+=g.shape(id).volume();mass+=mg;viscosity+=mg*g.phase.viscosity(p);
            var prior=g.phase.texture.get(id);
            if(prior!=null){emulsion+=mg*prior.emulsion;thickness+=mg*prior.gel;}
        }
        check(water>0,"Select an aqueous liquid");
        if(settle)check(!solids.isEmpty(),"Select suspended particles");
        else if(gel)check(starch>0,"Select starch or flour");
        else if(!reduce)check(fat>0,"Select oil and water");
        viscosity/=mass;emulsion/=mass;thickness/=mass;
        var previous=g.phase.texture.getOrDefault(bath.token(),CLEAR);
        double resistance=previous.resistance,load=fat==0?previous.load:min(.85,2.*fat/mass);
        double clock=g.session.snapshot().clockSeconds();
        var selected=new HashSet<>(g.ids);
        int[] slots=new int[count];int n=0;
        for(int i=3072;i<g.cells.length;i++)if(g.cells[i]!=null&&selected.contains(g.cells[i].token()))slots[n++]=i;
        String label;
        if(heat){
            String plate=g.session.snapshot().station().name(),pot=g.temp("pot");
            for(String id:g.ids)g.session.move(plate,id);
            long vapor=g.session.snapshot().vaporMg();
            Boil5136.capacity(g);
            g.session.execute("steep "+bath.token()+(gel?" simmer ":" reduce ")+seconds+(gel?" 100":" 115"));
            String spill=Boil5136.message(g,pot);
            g.session.use(plate);g.session.move(pot,"all");
            var hot=g.part(bath.token());
            long remaining=0;for(String id:g.ids)remaining+=g.part(id).massMg();
            long loss=mass-remaining;
            double warmup=clamp((60-bath.tempC())/max(1,hot.tempC()-bath.tempC()),0.,1.);
            double dose=seconds*(1-warmup)*clamp((hot.tempC()-60)/25,0.,1.)/65;
            emulsion*=retention(hot,previous,seconds);
            // Concentrate existing gel once; the new starch target already uses remaining water.
            thickness=min(.96,thickness*mass/remaining);
            double target=min(.94,12.*starch/max(1,water-loss));
            thickness+=max(0,target-thickness)*-expm1(-dose);
            // Remove evaporated volume from the free surface, not holes under suspended particles.
            int lost=clamp(round(count*loss/(double)mass),0,g.cellsFor(bath.token())-1);
            int end=count;
            for(int i=count-1;i>=0&&lost>0;i--)if(g.is(slots[i],bath.token())){
                g.cells[slots[i]]=g.cells[slots[--end]];g.cells[slots[end]]=null;lost--;
            }
            mix(g,slots,end,1-exp(-seconds/35.),thickness>.05?59:-1);
            Liquids511.bubbles(g,bath.token());
            label=(gel?"とろみ":"煮詰め")+" · "+(g.session.snapshot().vaporMg()-vapor)/1000.+" g 蒸発"+spill;
        }else{
            g.session.waitSeconds(seconds);
            if(stir){
                double fraction=-expm1(-seconds/(20+40*viscosity));
                emulsion+=(1-emulsion)*fraction;
                double binder=role(bath,"yolk")||role(bath,"egg")||role(bath,"cream")?3:1;
                resistance=binder*(1+7*emulsion*emulsion);
                mix(g,slots,count,fraction,61);
                label="乳化";
            }else{
                double elapsed=seconds+(previous==CLEAR?0:clock-previous.clock);
                double keep=retention(bath,previous,elapsed);
                emulsion*=keep;
                if(emulsion<.06)emulsion=0;
                if(fat>0)stratify(g,slots,oils,false,emulsion==0&&previous.emulsion>0?1:1-keep);
                label=settle?"沈降":emulsion==0?"油水分離":"乳化を維持";
            }
        }
        double now=g.session.snapshot().clockSeconds();
        for(String id:g.ids){
            double sediment=0;
            if(solids.contains(id)&&!heat&&!stir){
                var t=g.phase.texture.getOrDefault(id,CLEAR);
                double fraction=settled(bath,g.part(id),thickness,t==CLEAR?seconds:now-t.clock);
                sediment=t.sediment+(1-t.sediment)*fraction;
                stratify(g,slots,Set.of(id),true,fraction);
            }
            g.phase.texture.put(id,new Texture(emulsion,load,thickness,sediment,now,resistance));
        }
        g.effect=label+" · "+seconds+"秒 · 粘度 "+round(100*g.phase.viscosity(g.part(bath.token())))
            +(fat>0?" · 乳化 "+round(100*emulsion)+"%":"");
    }

    private static void mix(Craft59 g,int[] slots,int count,double fraction,int tile){
        var random=new Random(586);
        var colors=new HashMap<String,Block>();
        for(int n=count-1;n>=0;n--){
            int i=slots[n],j=random.nextDouble()<fraction?slots[random.nextInt(n+1)]:i;
            Block b=g.cells[j];g.cells[j]=g.cells[i];
            g.cells[i]=tile<0?b:colors.computeIfAbsent(b.token(),id->Contact511.surface(b,tile));
        }
    }

    /** Exchange the most inverted pair first. The selected footprint and every token's volume stay fixed. */
    private static void stratify(Craft59 g,int[] slots,Set<String> phase,boolean sink,double fraction){
        int low=0,high=slots.length-1,pairs=0;
        var colors=new HashMap<String,Block>();
        for(String id:g.ids)colors.put(id,Contact511.surface(g.shape(id).material(),Plating.layerTile(g.part(id))));
        while(low<high){
            int i=slots[low],j=slots[high];
            if(phase.contains(g.cells[i].token())==sink){low++;continue;}
            if(phase.contains(g.cells[j].token())!=sink){high--;continue;}
            if(round(++pairs*fraction)>round((pairs-1)*fraction)){
                Block b=g.cells[i];g.cells[i]=colors.get(g.cells[j].token());g.cells[j]=colors.get(b.token());
            }
            low++;high--;
        }
        if(!sink&&fraction>.98)for(int i:slots)if(g.cells[i].tile()==61)g.cells[i]=colors.get(g.cells[i].token());
    }
}
