package cooking.engine;

import java.util.*;
import static java.lang.Math.*;
import cooking.engine.CurryModel.Block;
import cooking.engine.CookingEngine.Part;

/** Per-piece surface history. Stored by replay, never by matching the dish name. */
final class Plate512 {
    record Face(double up,double down,boolean across){
        Face flipped(){return new Face(down,up,across);}
        double edge(){return min(.62,(up+down)*.34);}
    }
    private static final Face RAW=new Face(0,0,false);
    final Map<String,Face> faces=new HashMap<>();
    final Map<String,Heat565> heat=new HashMap<>();
    private final Map<String,Liquids511.Reduction> reductions=new HashMap<>();
    final Map<String,Lot582.Traits> lots=new HashMap<>();
    final Map<String,Age587.State> ages=new HashMap<>();
    final Map<String,Dough585.State> doughs=new HashMap<>();
    Map<String,Set<String>> preparations=new HashMap<>();
    Map<String,Season592.State> season=new HashMap<>();
    Vessel584.State vessel;
    Phase586.State phase=new Phase586.State();
    void prepare(Craft59 g){
        var id=g.ids.getFirst();
        g.lot=lots.get(id);
        g.age=ages.get(id);
        g.doughs=doughs;
        g.heat=heat;
        if(g.op.equals("reduce"))g.reduction=reductions.get(id);
        g.dough=doughs.get(id);
        g.vessel=vessel;
        g.phase=switch(g.op){
            case "phase","whisk","rest","bath" -> phase.copy();
            default -> phase;
        };
        if(g.op.equals("prep")||g.op.equals("anatomy")||g.op.equals("natural"))g.preparations=new HashMap<>(preparations);
        if(g.op.equals("season"))g.season=new HashMap<>(season);
    }
    String held;
    String effect="";
    boolean tossFlipped;
    int tossTurns;
    static boolean tool(String op){return op.equals("tongs")||op.equals("spatula")||op.equals("pan");}
    String[] command(String[] w){
        if(!tool(w[0]))return w;
        Craft59.check(w.length>=3,"Expected tool TOKEN technique");
        String id=w[1];
        boolean heldReference=id.equals("held");
        if(heldReference){
            Craft59.check(held!=null&&w[0].equals("tongs"),"Nothing in the tongs");id=held;
        }
        if(w[0].equals("tongs")&&w[2].equals("release")){
            Craft59.check(heldReference&&w.length==3,"tongs held release");
            return new String[]{"release"};
        }
        Craft59.check(!heldReference||!w[2].equals("grab")&&!w[2].equals("grip"),"The tongs already hold food");
        boolean release=w[0].equals("spatula")&&(w[2].equals("flip")||w[2].equals("scrape"));
        if(!release&&(w[2].equals("flip")||w[2].equals("toss"))){
            var field=heat.get(id);
            Craft59.check(field==null||field.sticking()<.5,"焦げ付いて返せません。フライ返しで剥がしてください");
        }
        String op=switch(w[0]+":"+w[2]){
            case "tongs:grab","tongs:grip" -> "grab";
            case "tongs:move" -> "move";
            case "tongs:flip","pan:flip","spatula:flip" -> "flip";
            case "pan:toss" -> "toss";
            case "pan:sear" -> "pan";
            case "spatula:scrape" -> "peel";
            case "spatula:press" -> "press";
            case "spatula:fold" -> "foldover";
            default -> throw new IllegalArgumentException("Unsupported tool technique");
        };
        var args=new String[w.length-1];args[0]=op;args[1]=id;System.arraycopy(w,3,args,2,w.length-3);return args;
    }
    /** A measured pan toss: food always leaves the pan, but weight and mechanical control decide the landing. */
    CurryModel toss(CurryModel model,CookingEngine.Session session,String[] w){
        String id=w[1];
        int strength=Integer.parseInt(w[2]);
        Craft59.check(strength>=1&&strength<=100,"Expected toss strength 1..100");
        var part=session.snapshot().parts().stream().filter(p->p.token().equals(id)).findFirst()
            .orElseThrow(()->new IllegalArgumentException("Unknown ingredient: "+id));
        int left=32,right=-1,front=32,back=-1;
        for(var b:model.blocks)if(id.equals(b.token())){
            left=min(left,b.x());right=max(right,b.x()+b.w());
            front=min(front,b.z());back=max(back,b.z()+b.d());
        }
        Craft59.check(right>=0,"Missing part: "+id);
        var body=Body525.of(part);
        double mass=clamp(sqrt(part.massMg()/100000.),.65,1.45); // 100 g is the reference portion.
        double gripNeed=(18+32*mass)*(.8+body.hardness()*.35+body.adhesion()*.25-body.elasticity()*.15);
        int needed=(int)ceil(clamp(gripNeed,8,92));
        tossFlipped=strength>=needed;
        int width=right-left,depth=back-front;
        double aspect=abs(width-depth)/(double)max(1,width+depth);
        double stability=clamp(.30+body.elasticity()*.35+body.adhesion()*.25+body.hardness()*.15-body.brittleness()*.20,.15,.9);
        double spin=(strength/100.)*(1.45-stability)*2.8/mass+aspect*.35;
        tossTurns=(int)floor(clamp(spin,0,3.999));
        var next=model;
        if(tossFlipped)next=PlateOps.apply(next,new String[]{"flip",id});
        if(tossTurns>0)next=PlateOps.apply(next,new String[]{"turn",id,Integer.toString(tossTurns)});
        effect=(tossFlipped?"振って返した":"跳ねたが裏返らなかった")+" · 力"+strength+" / 必要"+needed
            +(tossTurns>0?"・"+tossTurns*90+"°回転":"");
        return next;
    }
    void stored(CookingEngine.Snapshot snapshot,int seconds){
        for(var p:snapshot.parts()){
            var field=heat.get(p.token());
            if(field!=null)field.stored(p.centerC(),seconds);
        }
    }
    void changed(Craft59 g,CurryModel next){
        if(g.op.equals("work")&&g.args[0].equals("place")){
            int turns=Integer.parseInt(g.args[3]);
            if(turns!=0)turn(g.ids,false,turns);
        }
        if(g.op.equals("residual")){
            String id=g.ids.getFirst();
            if(heat.containsKey(id)){
                var field=Heat565.shape(next.blocks,id,heat.get(id),null);
                field.cook(g);heat.put(id,field);
            }
        }
        if(g.op.equals("vessel")){
            changed(Vessel584.surface(g),next);
            vessel=g.vessel;
            return;
        }
        if(g.op.equals("pan")||g.op.equals("bake")||g.op.equals("grain")||g.op.equals("reheat"))for(String id:g.ids){
            Part p=g.part(id);Face old=faces.getOrDefault(id,RAW);
            if(g.op.equals("grain"))faces.put(id,new Face(old.up,old.down,g.args[0].equals("across")));
            else if(p.inputs().stream().anyMatch(CookingEngine::meat)){
                var cooked=g.cooked==null?null:g.cooked.get(id);
                var field=Heat565.shape(next.blocks,id,cooked==null?heat.get(id):cooked.field(),null);
                double dose=cooked==null?field.cook(g):cooked.dose();
                heat.put(id,field);
                faces.put(id,new Face(min(1,old.up+(g.op.equals("pan")?0:dose)),min(1,old.down+dose),old.across));
            }
        }
        // Immersion replaces dry surface tiles and returns thermal control to the session.
        switch(g.op){
            case "steam","boil","simmer","fry","bloom" -> g.ids.forEach(heat::remove);
        }
        if(g.op.equals("peel"))reductions.remove(g.ids.getFirst());
        if(g.op.equals("process")){
            for(String id:g.ids){
                heat.remove(id);faces.remove(id);
                preparations.remove(id);doughs.remove(id);phase.forget(id);
                if(!id.equals(g.ids.getFirst()))forget(id);
            }
        }
        if(!season.isEmpty()&&Set.of("pan","bake","reheat","steam","fry","boil","simmer","bloom").contains(g.op)){
            int seconds=Integer.parseInt(g.args[0]),temperature=Integer.parseInt(g.args[1]);
            for(String id:g.ids)season.computeIfPresent(id,(key,s)->Season592.heated(s,temperature,seconds));
        }
        if(!g.children.isEmpty())for(String id:g.ids)if(heat.containsKey(id)&&g.children.containsValue(id)){
            var source=new Heat565.Bounds();
            // Reassemble the uncut sampling frame in parent coordinates before mapping either half.
            for(var b:next.blocks){
                if(id.equals(b.token()))source.add(b);
                else if(id.equals(g.children.get(b.token())))source.add(b,g.cutDx,g.cutDz);
            }
            var old=heat.get(id);
            heat.put(id,Heat565.shape(next.blocks,id,old,source));
            source.x+=g.cutDx;source.z+=g.cutDz;source.r+=g.cutDx;source.b+=g.cutDz;
            for(var e:g.children.entrySet())if(id.equals(e.getValue()))
                heat.put(e.getKey(),Heat565.shape(next.blocks,e.getKey(),old,source));
        }
        String first=g.ids.getFirst();
        switch(g.op){
            case "lot" -> lots.put(first,g.lot);
            case "reduce" -> reductions.put(first,g.reduction);
            case "prep","anatomy","natural" -> preparations=g.preparations;
            case "season" -> season=g.season;
            case "phase","whisk","rest","bath" -> phase=g.phase;
            case "knead","dough","proof","rollingpin","knife" -> {if(g.dough!=null)doughs.put(first,g.dough);}
            case "reheat" -> ages.put(first,g.age);
        }
        for(var e:g.children.entrySet()){
            inherit(e.getValue(),e.getKey());
            Face parent=faces.get(e.getValue());if(parent!=null)faces.put(e.getKey(),parent);
        }
    }
    void receive(Plate512 src,String from,String to){
        if(src.heat.containsKey(from))heat.put(to,src.heat.get(from));else heat.remove(to);
        if(src.faces.containsKey(from))faces.put(to,src.faces.get(from));else faces.remove(to);
        if(src.lots.containsKey(from))lots.put(to,src.lots.get(from));
        if(src.ages.containsKey(from))ages.put(to,src.ages.get(from));
        if(src.preparations.containsKey(from))preparations.put(to,src.preparations.get(from));
        if(src.doughs.containsKey(from))doughs.put(to,src.doughs.get(from));
        if(src.season.containsKey(from))season.put(to,src.season.get(from));
        phase.receive(src.phase,from,to);
    }
    void inherit(String from,String to){
        inherit(lots,from,to);inherit(ages,from,to);
        inherit(preparations,from,to);inherit(doughs,from,to);
        inherit(season,from,to);
        phase.inherit(from,to);
    }
    void forget(String token){
        lots.remove(token);ages.remove(token);preparations.remove(token);doughs.remove(token);
        reductions.remove(token);
        phase.forget(token);
        season.remove(token);
    }
    private static <T> void inherit(Map<String,T> history,String from,String to){
        if(history.containsKey(from))history.putIfAbsent(to,history.get(from));
    }
    void turn(List<String> ids,boolean flipped,int turns){
        for(String id:ids){
            if(heat.containsKey(id))heat.put(id,heat.get(id).turn(flipped,turns));
            Face f=faces.get(id);
            if(f==null)continue;
            if(flipped)f=f.flipped();
            if(turns%2!=0)f=new Face(f.up,f.down,!f.across);
            faces.put(id,f);
        }
    }
    static int level(double heat){return 48+(int)round(heat*7);}
    CurryModel spatial(CurryModel model){
        if(heat.isEmpty())return model;
        var view=new CurryModel();
        display(model.blocks,view.blocks);
        return view;
    }
    List<Block> display(List<Block> src){
        if(heat.isEmpty())return List.copyOf(src);
        var out=new ArrayList<Block>(src.size());
        display(src,out);
        return List.copyOf(out);
    }
    private void display(List<Block> src,List<Block> out){
        var bounds=new HashMap<String,Heat565.Bounds>();
        for(var b:src)if(heat.containsKey(b.token()))bounds.computeIfAbsent(b.token(),k->new Heat565.Bounds()).add(b);
        for(var b:src){
            var field=heat.get(b.token());
            if(field==null)out.add(b);
            else field.display(b,bounds.get(b.token()),out);
        }
    }
    record Sensory(double roasted,double burnt,double soaked,double loose,double smooth,double soft,double set,double strands,double across,
                   double ripe,double fat,double stale,double dry,double oxidation,double mature,double gluten,
                   double aroma,double pungency,double penetration,double marinade,double compound,double volatility){}
    Sensory sensory(CookingEngine.Snapshot snap,List<Block> blocks,Map<String,String> forms,Map<String,Double> portions){
        double roasted=0,burnt=0,across=0,strings=0,set=0;
        double ripe=0,fat=0,stale=0,dry=0,oxidation=0,mature=0,gluten=0;
        double aroma=0,pungency=0,penetration=0,marinade=0,compound=0,volatility=0;
        var volumes=new HashMap<String,Integer>();
        for(var b:blocks)if(b.token()!=null)volumes.merge(b.token(),b.w()*b.h()*b.d(),Integer::sum);
        Map<String,Double> density=new HashMap<>();
        double total=portions.isEmpty()?snap.activeMg():snap.parts().stream().mapToDouble(p->p.massMg()*portions.getOrDefault(p.token(),0.)).sum();
        for(var p:snap.parts()){
            double w=p.massMg()*(portions.isEmpty()?1:portions.getOrDefault(p.token(),0.))/total;
            Face f=faces.get(p.token());
            var field=heat.get(p.token());
            if(field!=null)set+=w*field.coreSet();
            if(f!=null){double h=max(f.up,f.down);burnt+=w*max(0,(h-.75)*4);roasted+=w*max(0,1-abs(h-.57)/.43);if(f.across)across+=w;}
            if(Noodles529.noodle(p))strings+=w*(.4+.6*Noodles529.profile(p).firmness());
            else if("noodle".equals(forms.get(p.token())))strings+=w;
            var lot=lots.get(p.token());
            if(lot!=null){
                stale+=w*(1-lot.freshness());
                if(p.inputs().stream().anyMatch(CookingEngine::meat))fat+=w*(lot.fat()-.5);
                else ripe+=w*(lot.ripeness()-.5);
            }
            var age=ages.get(p.token());
            if(age!=null){
                dry+=w*max(age.drying(),age.freezerBurn());
                oxidation+=w*age.oxidation();
                mature+=w*age.maturation()*(1-age.spoilage());
                stale+=w*age.spoilage();
            }
            var sp=season.get(p.token());
            if(sp!=null){
                aroma+=w*sp.aroma();pungency+=w*sp.pungency();penetration+=w*sp.penetration();
                marinade+=w*sp.marinade();compound+=w*sp.compound();volatility+=w*sp.volatility();
            }
            var dough=doughs.get(p.token());
            if(dough!=null)gluten+=w*dough.strength();
            density.put(p.token(),w/volumes.getOrDefault(p.token(),1));
        }
        double[] share=new double[64];
        for(Block b:blocks)if(b.token()!=null)share[b.tile()]+=b.w()*b.h()*b.d()*density.getOrDefault(b.token(),0.);
        return new Sensory(roasted,burnt,share[59],share[63],share[58]+share[61]+share[62],share[57]+share[60],min(1,share[56]+set),strings,across,
            ripe,fat,min(1,stale),dry,oxidation,mature,gluten,aroma,pungency,penetration,marinade,compound,volatility);
    }
}
