package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import cooking.engine.CookingEngine.Part;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Gameplay mechanics on top of the engine's measured mass, moisture and temperatures. */
final class Material58 {
    private final Craft59 g;
    private final String id;
    Material58(Craft59 grid){g=grid;id=g.ids.getFirst();}
    static double moisture(Part p){return p.waterMg()/(double)p.massMg();}
    static boolean role(Part p,String role){return role.equals(p.product())||p.inputs().stream().anyMatch(k->CookingEngine.hasRole(k,role));}
    static double adhesion(Part p){
        if(p.craft()!=null&&p.craft().blend()!=null)return clamp((p.craft().blend().hydration()-.27)*1.45,.015,.98);
        double wet=moisture(p);
        double binder=role(p,"jam")||role(p,"batter")||role(p,"honey")?.72:role(p,"rice")?.48:role(p,"cheese")?(p.tempC()>48?.88:.3):.06;
        double soaked=min(.22,p.brothMg()/max(1.,p.massMg())*2);
        return clamp(binder+wet*(1-wet)+p.craft().adhesion()*.25+soaked,0.,1.);
    }
    void apply(){
        switch(g.op){
            case "stretch" -> stretch();
            case "press" -> press();
            case "peel" -> peel();
            case "bake","pan","steam" -> bake();
            default -> throw new IllegalArgumentException(g.op);
        }
    }
    private void stretch(){
        g.syntax(1,1,2,2);int w=g.number(0,2,28),d=g.number(1,2,26);Shape s=g.shape(id);Part p=g.part(id);
        check(w!=s.w()||d!=s.d(),"Specify different stretch dimensions");
        Body525 body=Body525.of(p);
        double wet=g.session.hydration(id);if(wet<=0)wet=moisture(p);
        double strain=w*d/(double)(s.w()*s.d());
        double limit=1.15+wet*2.5+body.stretch()*3-.4*p.breakdown();
        int h=max(1,round(s.volume()/(float)(w*d)));g.clear(id);
        boolean tear=strain>limit;
        for(int a=0;a<w;a++)for(int b=0;b<d;b++){
            if(tear&&a==w/2+(b/3%2)&&w>=4)continue;
            for(int j=0;j<h;j++)g.put(s.cx()-w/2+a,s.y()+j,s.cz()-d/2+b,s.material());
        }
        if(tear)g.effect="伸びの限界を超えて破れた";
    }
    private void peel(){
        g.syntax(1,1,0,1);int force=g.args.length==0?50:g.number(0,0,100);
        Shape s=g.shape(id);double bond=0;
        int stuck=0;
        for(var cell:g.cells)if(cell!=null&&id.equals(cell.token())&&cell.name().equals("fond"))stuck=max(stuck,cell.tile()==6?80:45);
        if(stuck>0){
            check(force>=stuck,"焦げ付きをこそげるには力が"+stuck+"以上必要です");
            for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)&&g.cells[i].name().equals("fond"))
                g.cells[i]=new Block("scraped",63,0,0,0,1,1,1,id);
            g.effect="鍋底の焦げ付きを剥がした";return;
        }
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            Block below=g.cells[i-1024];if(below!=null&&!below.token().equals(id))
                bond=max(bond,max(adhesion(g.part(id)),adhesion(g.part(below.token()))));
        }
        check(bond>0,"No adhered surface underneath");
        check(force>=round(bond*100),"Adhered; peel force needs "+round(bond*100));
        // Fold the lifted sheet into a smaller footprint when there isn't room beside the base.
        int w=s.w(),d=s.d();
        int[] dest=g.findSpace(w,d);
        while(dest==null&&(w>1||d>1)){
            if(w>=d)w=(w+1)/2;else d=(d+1)/2;
            dest=g.findSpace(w,d);
        }
        check(dest!=null,"Make room on the plate first");
        var lifted=new ArrayList<Block>();
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){lifted.add(g.cells[i]);g.cells[i]=null;}
        for(int i=0;i<lifted.size();i++)g.put(dest[0]+i%w,3+i/(w*d),dest[1]+i/w%d,lifted.get(i));
        g.effect="剥離";
    }
    private void press(){
        g.syntax(1,24,0,1);int force=g.args.length==0?45:g.number(0,1,100);
        var parts=g.ids.stream().map(g::shape).toList();var base=parts.getFirst();
        double grams=0;for(String key:g.ids)grams+=g.part(key).massMg()/1000.;
        var original=g.part(id);
        boolean juicy=parts.size()==1&&!original.product().equals("pomace")&&moisture(original)>.55
                &&!original.inputs().isEmpty()&&(role(original,"tomato")||CookingEngine.family(original.inputs().getFirst()).equals("fruit"));
        g.ids.forEach(g::clear);int level=base.y();
        double strength=1+adhesion(g.part(id))*4;
        boolean collapse=g.ids.size()>1&&(grams/(base.w()*base.d())*(.3+force/100.)>strength*3||g.ids.size()>base.w());
        for(int k=0;k<parts.size();k++){
            var s=parts.get(k);var p=g.part(g.ids.get(k));
            double water=moisture(p);
            int h=max(1,(int)round(s.h()*(1-force*(.35+.5*water)/100.)));
            int w=min(20,max(s.w(),(int)ceil(s.w()*sqrt(s.h()/(double)h))));
            int d=min(20,max(s.d(),(int)ceil(s.d()*sqrt(s.h()/(double)h))));
            boolean crumble=force>35+95*water+20*adhesion(p);
            int offset=collapse&&k>0?(k%2==0?-1:1)*min(6,base.w()/2+2):0;
            if(!collapse&&k>0&&k<parts.size()-1&&force>=40){
                var body=Body525.of(p);
                double slip=(1-body.hardness())*(1-body.adhesion()*.7);
                int bulge=(int)round(force*.055*slip);
                w=min(26,w+bulge*2);d=min(24,d+bulge);
                offset=(k%2==0?-1:1)*bulge;
                if(bulge>0)g.effect="押されて具が横にはみ出した";
            }
            if(juicy){
                w=min(w,s.w()+2);d=min(d,s.d()+2);
            }
            for(int a=0;a<w;a++)for(int b=0;b<d;b++){
                if(juicy){
                    double dx=(2.*a+1-w)/w,dz=(2.*b+1-d)/d;
                    if(dx*dx+dz*dz>1+.08*sin(a*3+b*2))continue;
                }
                if(crumble&&((a+2*b)%5==0||a==w/2&&w>3))continue;
                int x=base.cx()-w/2+a+offset,z=base.cz()-d/2+b;
                if(!Plating.inner(x,z))continue;
                int bottom=collapse||crumble?g.top(x,z):level;
                for(int j=0;j<h;j++)g.put(x,bottom+j,z,s.material());
            }
            if(crumble)g.effect="水分不足で崩れた";
            level+=h;
        }
        if(collapse)g.effect="荷重で崩落";else if(g.effect.isEmpty())g.effect="圧着";
        if(juicy&&force>=70){
            var session=g.session;
            String plate=session.snapshot().station().name(),tray=g.temp("press");
            session.move(plate,id);
            session.execute("thin "+id+" "+(1-.006*force)+" "+force/100.);
            session.execute("process press");
            session.use(plate);session.move(tray,"all");
            long juice=original.massMg()-g.part(id).massMg();
            if(juice>0){
                pool(g,List.of(original));
                g.effect="押し潰して果汁が出た · "+juice+" mg";
            }
        }
    }
    /** An overfilled parcel expels some of the filling onto the plate, not out of the ledger. */
    static CurryModel leak(CurryModel model,CookingEngine.Session session,String[] words,StringBuilder message){
        var tokens=String.join(",",Arrays.copyOfRange(words,1,words.length)).split(",");
        var grid=new Craft59(model,session,new String[]{"press",String.join(",",tokens)});
        Shape skin=grid.shape(tokens[0]);long fill=0;
        for(int i=1;i<tokens.length;i++)fill+=grid.part(tokens[i]).massMg();
        Part wrapper=grid.part(tokens[0]);
        double capacity=max(180000.,(skin.w()-2)*(skin.d()-2)*1900.+wrapper.massMg()*2);
        if(fill<=capacity)return model;
        // Fill the nearest free cells first. At a rim the spill can flow to either side.
        int lip=skin.z()+skin.d();
        List<Integer> free=new ArrayList<>();
        for(int x=2;x<30;x++)for(int z=3;z<29;z++)
            if(Plating.inner(x,z)&&grid.top(x,z)==3)free.add(at(x,3,z));
        free.sort(Comparator.comparingInt(i->(x(i)-skin.cx())*(x(i)-skin.cx())+2*(z(i)-lip)*(z(i)-lip)));
        int spilled=0;
        for(int t=1;t<tokens.length;t++){
            String key=tokens[t];Shape s=grid.shape(key);int count=min(s.volume()-1,(int)ceil(s.volume()*(1-capacity/fill)));
            for(int i=grid.cells.length-1;i>=3072&&count>0&&spilled<free.size();i--)if(grid.is(i,key)){
                grid.cells[free.get(spilled++)]=grid.cells[i];grid.cells[i]=null;count--;
            }
        }
        check(spilled>0,"No room for overflowing filling");message.append("包みきれず具が漏れた");return grid.grid.model();
    }
    private static double spring(Part p){
        return clamp((p.tempC()-40)/40,0,1);
    }
    void bake(){
        boolean pan=g.op.equals("pan"),steam=g.op.equals("steam");
        g.syntax(1,g.wholeHeat?Craft59.HEAT_LIMIT:24,2,2);int seconds=g.number(0,1,600),temp=g.number(1,steam?60:40,steam?100:300);
        var session=g.session;String plate=session.snapshot().station().name();
        var before=g.ids.stream().map(g::part).toList();
        g.temp(steam?"steamer":pan?"pan":"oven");g.moveToHeat(plate);
        var cooked=session.cook(steam?"steam":pan?"sear":"bake",seconds,temp,0);
        boolean liquid=cooked.parts().stream().anyMatch(Part::main);
        session.use(plate);session.move(cooked.station().name(),"all");
        var effects=new LinkedHashSet<String>();
        if(pan)effects.add("接地面を加熱");else if(steam)effects.add("蒸気で加熱");
        for(var raw:before){
            String key=raw.token();var p=g.part(key);
            boolean melt=(role(p,"cheese")||role(p,"butter"))&&p.tempC()>=45;
            double loss=1-p.massMg()/(double)raw.massMg();
            boolean meat=p.inputs().stream().anyMatch(CookingEngine::meat);
            boolean fish=p.inputs().stream().anyMatch(k->CookingEngine.family(k).equals("fish"));
            boolean leaf=p.inputs().stream().anyMatch(k->CookingEngine.family(k).equals("vegetable"));
            boolean shrink=p.tempC()>55&&loss>.02;
            if(Egg5229.eggPortion(p)){
                Egg5229.setCooked(g,key);
                if(Egg5229.whiteSet(p)||Egg5229.yolkSet(p))effects.add(Egg5229.whole(p)&&!Egg5229.yolkSet(p)?"白身が凝固・黄身は半熟":"凝固");
            }else if(p.tempC()>=60&&leaf){
                Contact511.set(g,key,57,!g.grid.pierced(key));effects.add("軟化");
            }else if(melt){
                Contact511.melt(g,key,g.shape(key));effects.add("溶融");
            }else if(role(p,"loaf")||role(p,"dough")){
                // Gas and steam expand until the crumb sets; reheating a hot
                // portion must not grant another full oven spring.
                var dough=g.doughs.get(key);
                double air=dough==null?0:dough.porosity();
                double vapor=clamp(moisture(raw)*3,0,1);
                double expansion=vapor*((role(p,"loaf")?.22:.04)+air*.48);
                double growth=(spring(p)-spring(raw))*expansion/(1+spring(raw)*expansion);
                if(Strands511.expand(g,key,g.shape(key),growth,false))effects.add("膨張");
                if(!steam&&!pan&&temp>=140&&p.tempC()>=55&&air>.25&&loss>0)
                    Strands511.crust(g,key);
            }else if(shrink||(meat||fish)&&p.tempC()>55){
                Shape s=g.shape(key);
                int remove=min(s.volume()-1,(int)ceil(s.volume()*max(fish?.10*p.coreSet():0,loss)));
                // Exposed skin contracts first at the perimeter under dry heat.
                if(!steam&&temp>=120&&(meat||fish)&&remove>0){
                    var edge=new BitSet();
                    for(int i=3072;i<g.cells.length;i++)if(g.is(i,key)&&g.cells[i].name().equals("skin")&&
                            (i>=31744||g.cells[i+1024]==null)&&g.is(i-1024,key)&&
                            (!g.is(i-1,key)||!g.is(i+1,key)||!g.is(i-32,key)||!g.is(i+32,key)))edge.set(i);
                    int count=min(remove,(int)ceil(edge.cardinality()*clamp(p.coreSet(),0.,1.)));
                    if(count>0){
                        effects.add("皮が縮んだ");
                        int step=edge.cardinality(),index=0;
                        for(int i=edge.nextSetBit(0);i>=0;i=edge.nextSetBit(i+1)){
                            index+=count;
                            if(index>=step){g.cells[i]=null;remove--;index-=step;}
                        }
                    }
                }
                if(!g.legacy&&meat&&!fish&&!steam&&!g.grid.pierced(key)){
                    // The heat field decides where the piece shrinks: the pan-side face sets and
                    // dries harder, sheds first and cups the perimeter upward. Rendered marbling
                    // drains out of the column it liquefied in. Cooked once here; Plate512 reuses it.
                    var field=Protein5225.cookField(g,key);
                    var result=Protein5225.shrink(g.cells,key,field,remove);
                    if(result.lifted()>0)effects.add("肉が反り返った");
                    if(field.renderedFat()>.25)effects.add("脂が滲んだ");
                }else{
                    for(int i=g.cells.length-1;i>=3072&&remove>0;i--)if(g.is(i,key)&&
                         (!fish||x(i)==s.x()||x(i)==s.x()+s.w()-1||z(i)==s.z()||z(i)==s.z()+s.d()-1)){
                        g.cells[i]=null;remove--;
                    }
                    for(int i=g.cells.length-1;i>=3072&&remove>0;i--)if(g.is(i,key)){g.cells[i]=null;remove--;}
                    if(meat&&!fish&&!g.grid.pierced(key)){
                        // Raise the whole outer column, keeping the crust connected to its neighbour.
                        for(int x=s.x();x<s.x()+s.w();x++)for(int z=s.z();z<s.z()+s.d();z++){
                            if(x!=s.x()&&x!=s.x()+s.w()-1&&z!=s.z()&&z!=s.z()+s.d()-1)continue;
                            if(!g.ware.contains(x,z))continue;
                            int top=g.top(x,z);if(top>=32||!g.is(at(x,top-1,z),key))continue;
                            for(int y=top-1;y>=s.y()&&g.is(at(x,y,z),key);y--){g.cells[at(x,y+1,z)]=g.cells[at(x,y,z)];g.cells[at(x,y,z)]=null;}
                        }
                        effects.add("肉が反り返った");
                    }
                }
                if(shrink||fish)effects.add("収縮");
            }
        }
        if(liquid)pool(g,before);
        g.effect=String.join("・",effects);
        Cook597.apply(g);
    }
    static void pool(Craft59 g,List<Part> before){
            var frame=g.session.execute("deposit");
            var drip=frame.parts().stream().filter(p->!p.main()&&!g.hasCells(p.token())).findFirst().orElseThrow();
            var origin=g.shape(g.ids.getFirst());
            boolean savory=before.stream().flatMap(p->p.inputs().stream()).anyMatch(k->CookingEngine.meat(k)||CookingEngine.family(k).equals("fish"));
            boolean juice=drip.product().equals("juice");
            int tile=juice?(role(drip,"tomato")?43:38):savory?29:45;
            var pool=new Block(juice?"juice":savory?"juices":"condensate",tile,0,0,0,1,1,1,drip.token());
            poolAt(g,pool,drip.massMg(),origin.cx(),origin.cz());
            g.children.put(drip.token(),"main");
    }
    static void poolAt(Craft59 g,Block pool,long massMg,int x0,int z0){
            int cells=max(1,(int)ceil(massMg/1500.));
            // Pool around the nearest exposed site. A full plate retains the juices on its food.
            int site=-1,nearest=Integer.MAX_VALUE;
            for(int i=0;i<1024;i++){
                int x=x(i),z=z(i);if(!g.ware.contains(x,z)||g.top(x,z)!=3)continue;
                int dx=x-x0,dz=z-z0,distance=dx*dx+dz*dz;
                if(distance<nearest){nearest=distance;site=i;}
            }
            int cx=site<0?x0:x(site),cz=site<0?z0:z(site);
            // Score a column once per level. The low ten bits are its position.
            var sites=new PriorityQueue<Integer>();
            for(int i=0;i<1024;i++)if(g.ware.contains(x(i),z(i))){
                int y=g.top(x(i),z(i)),dx=x(i)-cx,dz=z(i)-cz;
                if(y<32)sites.add(((y*2048+dx*dx+dz*dz)<<10)|i);
            }
            while(cells-->0){
                check(!sites.isEmpty(),"肉汁のために皿に空きを作ってください");
                int rank=sites.remove(),i=rank&1023,y=rank>>>21;
                g.put(x(i),y,z(i),pool);
                if(y<31)sites.add(rank+(1<<21));
            }
    }
}
