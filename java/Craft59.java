package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import cooking.engine.CookingEngine.Part;
import static java.lang.Math.*;

/** One transient serving grid. The session remains authoritative for mass and nutrition. */
final class Craft59 {
    static final Set<String> VERBS=Set.of("divide","hollow","hole","ball","grip","stretch","spread","dust","pipe","skewer","press","close","pinch","peel","bake",
        "knife","grate","rollingpin","piping","ladle","sieve","whisk","rest","pan","foldover","soak","shed","noodle","proof","grain","bloom","simmer","fry",
        "mash","grind","knead","melt","flow","drip","batter","board","steam","boil",
        "pull","load","compress","flex","tear","sculpt","drape","crimp","pizza","reduce","contact","balance","cascade","stir",
        "crescent","slot","pleat","mould","relax","adhere","loosen","impact","detach","hydrate","dry","squeeze",
        "breach","pool","residual","blend","bond","shred","trickle","handle","drop","lean","bath","stackpress","unwrap","rewrap",
        "lot","prep","vessel","dough","phase","reheat","anatomy","process","season","natural","carve","arrange","layout","work","top","heap","section");
    Map<String,Season592.State> season;
    Lot582.Traits lot;
    Map<String,Set<String>> preparations;
    Vessel584.State vessel;
    Dough585.State dough;
    Map<String,Dough585.State> doughs=Map.of();
    Map<String,Heat565> heat=Map.of();
    Map<String,Protein5225.Heated> cooked;
    long spilledBefore;
    Liquids511.Reduction reduction;
    Phase586.State phase=new Phase586.State();
    Age587.State age;
    final CookingEngine.Session session;
    final CurryModel source;
    final ServingGrid grid;
    final Block[] cells;
    List<String> ids;
    static final int HEAT_LIMIT=128;
    final boolean wholeHeat;
    boolean legacy,preAbsorption;
    Map<String,String> initialForms;
    List<String> pooled=List.of();
    final String[] args;
    final String op;
    String effect="";
    Map<String,Integer> cutSides;
    String cutAxis;
    // Separation vector of a section cut: positive-side translation minus negative-side, per axis.
    int cutDx,cutDz;
    Section5128.Stroke stroke;
    Ware526 ware=Ware526.PLATE;
    Body525.Spring spring;
    boolean across,ruptured;
    String liftToken,liftTool;
    final Map<String,String> children=new LinkedHashMap<>();
    static void check(boolean ok,String why){if(!ok)throw new IllegalArgumentException(why);}
    Craft59(CurryModel m,CookingEngine.Session session,String[] words){
        this.session=session;
        source=m;
        check(words.length>=2&&VERBS.contains(words[0]),"Expected operation and ingredient token");
        op=words[0];
        wholeHeat=switch(op){
            case "pan","bake","steam" -> words[1].equals("all");
            case "boil","simmer","fry" -> words[1].endsWith(",all");
            default -> false;
        };
        if(wholeHeat){
            var parts=session.snapshot().parts();
            check(parts.size()<=HEAT_LIMIT,"一度に加熱できる量を超えています");
            ids=new ArrayList<>(parts.size());
            String bath=words[1].equals("all")?null:words[1].substring(0,words[1].length()-4);
            if(bath!=null)ids.add(bath);
            for(var p:parts)if(!p.token().equals(bath))ids.add(p.token());
            check(ids.size()==parts.size(),"加熱する液体がありません");
        }else ids=(op.equals("contact")||op.equals("balance")||op.equals("arrange")||op.equals("layout")||op.equals("work")||op.equals("heap")||op.equals("section"))&&words[1].equals("all")?session.snapshot().parts().stream().map(Part::token).toList():List.of(words[1].split(",",-1));
        check(!ids.isEmpty(),"対象の食材がありません");
        args=Arrays.copyOfRange(words,2,words.length);
        check(new HashSet<>(ids).size()==ids.size(),"Duplicate token");
        grid=new ServingGrid(m,CurryModel.Kind.PLATE);cells=grid.food;
        if(!wholeHeat)for(String id:ids)part(id);
    }
    Part part(String id){return session.snapshot().parts().stream().filter(p->p.token().equals(id)).findFirst().orElseThrow(()->new IllegalArgumentException("Unknown ingredient: "+id));}
    static int at(int x,int y,int z){return y*1024+z*32+x;}
    static int x(int i){return i%32;}
    static int z(int i){return i/32%32;}
    static int y(int i){return i/1024;}
    boolean is(int i,String id){return i>=0&&i<cells.length&&cells[i]!=null&&cells[i].token().equals(id);}
    int top(int x,int z){
        check(ware.contains(x,z),"Outside plate");
        int y=32;while(y>3&&cells[at(x,y-1,z)]==null)y--;return y;
    }
    void put(int x,int y,int z,Block b){
        check(ware.contains(x,z)&&y>=3&&y<32,"Not enough space on plate");
        int i=at(x,y,z);check(cells[i]==null,"Food would overlap");cells[i]=b;
    }
    static Block pixel(Block b,String token){return new Block(b.name(),b.tile(),0,0,0,1,1,1,token,b.loose());}
    static Block loosePixel(Block b){return new Block(b.name(),b.tile(),0,0,0,1,1,1,b.token(),true);}
    record Shape(int x,int y,int z,int w,int h,int d,int volume,Block material){
        int cx(){return x+w/2;}int cz(){return z+d/2;}
    }
    boolean hasCells(String id){
        for(int i=3072;i<cells.length;i++)if(is(i,id))return true;
        return false;
    }
    int cellsFor(String id){
        int n=0;for(int i=3072;i<cells.length;i++)if(is(i,id))n++;return n;
    }
    Shape shape(String id){
        int l=32,b=32,f=32,r=0,t=0,k=0,n=0;Block material=null;
        for(int i=3072;i<cells.length;i++)if(is(i,id)){
            l=min(l,x(i));r=max(r,x(i));b=min(b,y(i));t=max(t,y(i));f=min(f,z(i));k=max(k,z(i));n++;
            if(material==null)material=cells[i];
        }
        check(n>0,"No geometry for "+id);return new Shape(l,b,f,r-l+1,t-b+1,k-f+1,n,material);
    }
    void clear(String id){for(int i=3072;i<cells.length;i++)if(is(i,id))cells[i]=null;}
    static boolean fryingOil(Part p){
        return !p.inputs().isEmpty()&&CookingEngine.hasRole(p.inputs().getFirst(),"oil")&&Liquids511.liquid(p);
    }
    static boolean plainWater(Part p){
        return Liquids511.liquid(p)&&!p.inputs().isEmpty()&&p.inputs().stream().allMatch("water"::equals);
    }
    void moveToHeat(String plate){
        if(wholeHeat)session.move(plate,"all");
        else for(String key:ids)session.move(plate,key);
    }
    private void steep(){
        syntax(2,wholeHeat?HEAT_LIMIT:24,2,2);
        boolean fry=op.equals("fry"),oil=fry||op.equals("bloom");
        boolean boil=op.equals("boil");
        int secs=number(0,1,600),temp=number(1,fry?145:boil?90:40,oil?220:100);
        String id=ids.getFirst(),plate=session.snapshot().station().name();
        var liquid=part(id);
        check(oil?Material58.role(liquid,"oil")||Material58.role(liquid,"butter"):liquid.waterMg()>.45*liquid.massMg(),
            oil?"Select oil first":"Select broth first");
        // Pool only whole-vessel doses. Explicit token selections remain independent.
        if(wholeHeat&&(fry&&fryingOil(liquid)||!oil&&plainWater(liquid))){
            pooled=session.snapshot().parts().stream().filter(p->!p.token().equals(id)&&(fry?fryingOil(p):plainWater(p))).map(Part::token).toList();
            for(String key:pooled){
                session.execute("combine "+id+" "+key);
                if(fry){
                    for(int i=3072;i<cells.length;i++)if(is(i,key))cells[i]=pixel(cells[i],id);
                }else clear(key);
            }
            ids.removeAll(pooled);
        }
        String vessel=temp(oil?"pan":"pot");
        moveToHeat(plate);
        if(!oil)Boil5136.capacity(this);
        session.execute("steep "+id+" "+(oil&&!fry?"stir":op)+" "+secs+" "+temp);
        session.use(plate);session.move(vessel,"all");
        for(String key:ids.subList(1,ids.size())){
            if(!oil){
                var target=part(key);
                if(target.product().equals("bone")){
                    double extracted=.15*(-expm1(-secs*temp/24000.));
                    if(extracted*target.massMg()>=5)session.execute("infuse "+key+" "+id+" "+extracted);
                    continue;
                }
                if(!legacy&&Noodles529.noodle(target))Boil5136.absorb(this,key,id,secs,temp);
                else {
                    double f=min(.40,target.massMg()*.24/part(id).massMg())*(-expm1(-secs*temp/13000.));
                    if(f*part(id).massMg()>=5)session.execute("infuse "+id+" "+key+" "+f);
                }
                var cooked=part(key);
                boolean wilt=Matter554.leaf(cooked)&&cooked.tempC()>=60;
                if(Egg5229.eggPortion(cooked))Egg5229.setCooked(this,key);
                else if(!preAbsorption&&plainWater(liquid)&&(Material58.role(target,"grain")||Material58.role(target,"rice")))
                    Contact511.set(this,key,2,false);
                else if(!boil||wilt)Contact511.set(this,key,wilt?57:59,wilt);
                if(!Noodles529.noodle(cooked))Hydrate558.swell(this,key,target.massMg());
            }
        }
        Shape bath=null;
        if(!oil)for(String key:ids.subList(1,ids.size()))if(Noodles529.noodle(part(key))){
            if(bath==null){bath=shape(id);clear(id);}
            var s=shape(key);clear(key);
            Noodles529.nest(cells,part(key),s.cx(),s.cz(),3,Math.clamp(s.w()/2,4,10),4,session.variation(),1,null,ware,legacy);
        }
        if(bath!=null||ware.deep()&&Noodles529.broth(part(id))){
            if(bath==null)bath=shape(id);
            Noodles529.bath(cells,part(id),bath.cx(),bath.cz(),ware);
        }
        if(!oil&&temp>=95)Liquids511.bubbles(this,id);
        effect=(fry?"油で揚げた":oil?"香味油に抽出":boil?"鍋で茹でた":"煮汁を浸透")+" · "+secs+"秒 / "+temp+"℃";
        Cook597.apply(this);
        if(fry)Boil5136.crumbs(this);
        if(!oil)effect+=Boil5136.message(this,vessel);
        if(!preAbsorption&&wholeHeat&&!oil&&plainWater(liquid))Grain550.finish(this,id);
    }
    int number(int i,int lo,int hi){int n=Integer.parseInt(args[i]);check(n>=lo&&n<=hi,"Expected "+lo+".."+hi);return n;}
    void syntax(int min,int max,int least,int most){check(ids.size()>=min&&ids.size()<=max&&args.length>=least&&args.length<=most,"Invalid operands for "+op);}
    CurryModel run(){
        check(!ids.isEmpty(),"食材を選んでください");
        String id=ids.getFirst();
        Moisture5132.cut(this);
        switch(op){
            case "pull","load","compress","flex","tear","relax" -> Body525.apply(this);
            case "batter","adhere" -> Coat549.apply(this);
            case "loosen" -> Grain550.apply(this);
            case "impact" -> Fracture554.apply(this);
            case "detach" -> Bond556.apply(this);
            case "hydrate","dry" -> Hydrate558.apply(this);
            case "squeeze" -> Stress559.apply(this);
            case "breach" -> Membrane561.apply(this);
            case "pool" -> Free564.apply(this);
            case "residual" -> Heat565.apply(this);
            case "blend" -> Stir545.blend(this);
            case "bond" -> Coat549.bond(this);
            case "shred" -> Fiber569.apply(this,across);
            case "trickle" -> Stream570.apply(this);
            case "handle" -> Grip571.apply(this);
            case "drop","lean" -> Land573.apply(this);
            case "bath" -> Bath576.apply(this);
            case "lot" -> {
                check(lot==null,"個体差は食材ごとに一度だけ指定できます");
                lot=Lot582.apply(this);
            }
            case "prep" -> Prep583.apply(this);
            case "anatomy" -> Anatomy589.apply(this);
            case "natural" -> Nature595.apply(this);
            case "carve" -> Cut596.apply(this);
            case "arrange" -> Serve598.apply(this);
            case "layout" -> Layout5101.apply(this);
            case "work" -> Work5115.apply(this);
            case "top" -> Topping5120.apply(this);
            case "heap" -> Topping5120.heap(this);
            case "section" -> Section5128.apply(this);
            case "process" -> Process590.apply(this);
            case "season" -> Season592.apply(this);
            case "vessel" -> Vessel584.apply(this);
            case "dough" -> Dough585.apply(this);
            case "phase" -> Phase586.apply(this);
            case "reheat" -> Age587.apply(this);
            case "stackpress","unwrap","rewrap" -> Stack579.apply(this);
            case "sculpt","crimp" -> Form526.apply(this);
            case "drape" -> Drape529.apply(this);
            case "stir" -> Stir545.apply(this);
            case "crescent" -> Arc546.apply(this);
            case "slot" -> Slot546.apply(this);
            case "pleat" -> Fold546.apply(this);
            case "mould" -> Mould546.apply(this);
            case "divide" -> divide();
            case "hollow" -> hollow(id);
            case "ball","hole","grip" -> mold(id);
            case "pipe" -> pipe(id);
            case "skewer" -> skewer();
            case "close","pinch" -> seal(id);
            case "spread","dust" -> coat(id);
            case "stretch","press","peel","bake","pan","steam" -> new Material58(this).apply();
            case "knife","grate","rollingpin","piping","board" -> Knife510.apply(this);
            case "mash","grind","knead","melt" -> Deform516.apply(this);
            case "flow","drip","cascade" -> Flow517.apply(this);
            case "balance" -> Balance540.apply(this);
            case "ladle","sieve","whisk","rest","reduce" -> Liquids511.apply(this);
            case "contact" -> Contact538.rest(this);
            case "bloom","simmer","fry","boil" -> steep();
            case "noodle","proof","pizza" -> Strands511.apply(this);
            case "foldover","soak","shed","grain" -> Contact511.apply(this);
            default -> throw new IllegalArgumentException(op);
        }
        Moisture5132.rest(this);
        var parts=session.snapshot().parts();
        if(parts.stream().anyMatch(Part::main)&&!hasCells("main")){
            Material58.pool(this,parts);
            parts=session.snapshot().parts();
        }
        var result=grid.model();
        var live=new HashSet<String>();for(Block b:result.blocks)if(b.token()!=null)live.add(b.token());
        for(Part p:parts)check(live.remove(p.token()),"Too small to preserve "+p.token());
        check(live.isEmpty(),"Missing mass for geometry");return result;
    }
    void divide(){
        syntax(1,64,1,2);divide(number(0,2,64),args.length==1?"x":args[1]);
    }
    void divide(int n,String axis){divide(n,axis,"slice");}
    void divide(int n,String axis,String kind){divide(n,axis,kind,0);}
    void divide(int n,String axis,String kind,double width){
        check(n>=2&&n<=64,"Expected 2..64 pieces");
        check(Set.of("x","z","radial").contains(axis),"divide TOKEN COUNT [x|z|radial]");
        cutAxis=axis;
        int l=32,r=0,f=32,k=0;
        for(String id:ids){var s=shape(id);l=min(l,s.x);r=max(r,s.x+s.w);f=min(f,s.z);k=max(k,s.z+s.d);}
        Map<String,List<String>> pieces=new LinkedHashMap<>();
        Set<String> known=new HashSet<>();for(var p:session.snapshot().parts())known.add(p.token());
        for(String id:ids){
            List<String> group=new ArrayList<>();group.add(id);
            var frame=session.slice(id,kind,n,width>0?width:max(.1,part(id).mm()/n));
            for(var p:frame.parts())if(known.add(p.token())){group.add(p.token());children.put(p.token(),id);}
            pieces.put(id,group);
        }
        Map<Block,Map<String,Block>> colors=new HashMap<>();
        int rows=kind.equals("mince")?(int)sqrt(n):1;while(n%rows!=0)rows--;
        for(int i=3072;i<cells.length;i++){
            Block b=cells[i];if(b==null||!pieces.containsKey(b.token()))continue;
            int cut=switch(axis){
                case "x" -> (z(i)-f)*rows/(k-f)*(n/rows)+(x(i)-l)*(n/rows)/(r-l);
                case "z" -> (z(i)-f)*n/(k-f);
                default -> (int)((atan2(2*z(i)+1-f-k,2*x(i)+1-l-r)+PI)*n/(2*PI))%n;
            };
            if(width>0){
                // Leave a groove between adjacent bundles. Never erase a lone strand tip.
                int pos=axis.equals("x")?x(i)-l:z(i)-f,span=axis.equals("x")?r-l:k-f;
                int stride=axis.equals("x")?1:32;
                if((pos+1)*n/span!=cut&&pos+1<span&&pos>0&&(pos-1)*n/span==cut
                        &&cells[i-stride]!=null&&is(i+stride,b.token())){
                    cells[i]=null;continue;
                }
            }
            String child=pieces.get(b.token()).get(cut);
            cells[i]=colors.computeIfAbsent(b,q->new HashMap<>()).computeIfAbsent(child,q->width>0?Noodles529.strand(q):pixel(b,q));
        }
        var labels=new StringJoiner(" / ");
        for(int i=0;i<n;i++){var group=new StringJoiner(",");for(var row:pieces.values())group.add(row.get(i));labels.add(group.toString());}
        effect="分割: "+labels;
        if(op.equals("divide"))Curd5227.bridge(this);
    }
    private void hollow(String id){
        syntax(1,1,0,1);var s=shape(id);int wall=args.length==0?1:number(0,1,12);
        int w=s.w-2*wall,d=s.d-2*wall;
        check(w>0&&d>0&&s.h>wall,"Thicken the food before hollowing it");
        var plug=new BitSet();
        for(int i=3072;i<cells.length;i++)if(is(i,id)&&y(i)>=s.y+wall&&x(i)>=s.x+wall&&x(i)<s.x+s.w-wall&&z(i)>=s.z+wall&&z(i)<s.z+s.d-wall)plug.set(i);
        check(!plug.isEmpty()&&plug.cardinality()<s.volume,"No removable core");
        int[] site=space(w,d);
        String plate=session.snapshot().station().name(),tray=temp("core");
        session.use(plate);session.portion(id,tray,plug.cardinality()/(double)s.volume);
        String token=session.use(tray).parts().getFirst().token();session.use(plate);session.move(tray,token);
        children.put(token,id);
        for(int i=plug.nextSetBit(0);i>=0;i=plug.nextSetBit(i+1)){
            put(site[0]+x(i)-s.x-wall,y(i)-s.y-wall+3,site[1]+z(i)-s.z-wall,pixel(cells[i],token));cells[i]=null;
        }
        effect="くり抜いた中身: "+token;
    }
    String temp(String prefix){
        var names=new HashSet<String>();
        String device=switch(prefix){case "oven","pan","pot","steamer" -> prefix;default -> "plate";};
        for(var v:session.snapshot().station().vessels()){
            names.add(v.name());
            if(!v.active()&&v.name().matches("serving_"+prefix+"[0-9]+")&&v.device().equals(device)&&v.massMg()==0&&v.burnerMethod().isEmpty()){
                session.use(v.name());return v.name();
            }
        }
        int i=0;while(names.contains("serving_"+prefix+i))i++;
        String name="serving_"+prefix+i;session.use(name,device);return name;
    }
    int[] space(int w,int d){
        int[] site=findSpace(w,d);
        check(site!=null,"Make room on the plate first");return site;
    }
    int[] findSpace(int w,int d){
        for(int z=4;z+d<=28;z++)for(int x=2;x+w<=30;x++){
            boolean ok=true;
            outer:for(int a=x;a<x+w;a++)for(int b=z;b<z+d;b++)if(!ware.contains(a,b)||top(a,b)>3){ok=false;break outer;}
            if(ok)return new int[]{x,z};
        }
        return null;
    }
    private void mold(String id){
        syntax(1,op.equals("grip")?2:1,0,op.equals("ball")?0:1);
        String mode=op.equals("grip")?(args.length==0?"oval":args[0]):op;
        check(op.equals("grip")?Set.of("oval","triangle","barrel").contains(mode):true,"grip TOKEN [oval|triangle|barrel]");
        Shape s=shape(id),core=ids.size()==2?shape(ids.get(1)):null;
        int r=clamp((int)round(cbrt((s.volume+(core==null?0:core.volume))*.24)),2,10);
        int hole=op.equals("hole")?(args.length==0?max(1,r/3):number(0,1,10)):0;
        boolean triangle=mode.equals("triangle");
        int rx=mode.equals("oval")||triangle?r+2:r,rz=triangle?max(2,(r+1)/2):r;
        int h=switch(mode){case "oval","hole" -> max(2,r);case "barrel" -> r+2;default -> 2*r+1;};
        if(hole>0){rx=rz=max(r+1,s.w/2);check(hole<rx,"Hole wider than food");}
        clear(id);if(core!=null)clear(ids.get(1));
        int bottom=3;
        for(int dx=-rx;dx<=rx;dx++)for(int dz=-rz;dz<=rz;dz++){
            int x=s.cx()+dx,z=s.cz()+dz;
            if(Plating.inner(x,z))bottom=max(bottom,top(x,z));
        }
        for(int dx=-rx;dx<=rx;dx++)for(int dz=-rz;dz<=rz;dz++)for(int j=0;j<h;j++){
            double a=dx/(double)rx,b=dz/(double)rz,c=(2*j+1.)/h-1,q=a*a+b*b;
            boolean inside=switch(mode){
                case "triangle" -> abs(dx)<=rx-(j==0?1:(int)round((rx-1.)*(j-1)/(h-2)))
                        &&(abs(dz)<rz||abs(dx)<=rx-2&&j<h-1);
                case "barrel" -> q<=1-.18*pow(c,6);
                case "hole" -> q<=1-.25*c*c&&dx*dx+dz*dz>=hole*hole;
                default -> q+c*c<=1.04;
            };
            if(!inside)continue;
            boolean center=core!=null&&abs(a)<=.28&&abs(b)<.58&&abs(c)<.42;
            put(s.cx()+dx,bottom+j,s.cz()+dz,center?core.material:s.material);
        }
        if(triangle&&bottom>3){
            Block base=cells[at(s.cx(),bottom-1,s.cz())];
            if(base!=null&&base.tile()==25&&shape(base.token()).h()==1)band(shape(id),base);
        }
    }
    // Fold a sheet around the lower third, leaving the filling and the peak intact.
    private void band(Shape food,Block sheet){
        clear(sheet.token());
        int half=min((food.w()-1)/2-1,max(1,food.w()/5));
        int base=max(3,food.y()-1);
        for(int dx=-half;dx<=half;dx++){
            int x=food.cx()+dx;
            for(int z=food.z();z<food.z()+food.d();z++){
                int i=at(x,base,z);
                if(is(i,food.material().token()))cells[i]=null;
                put(x,base,z,sheet);
            }
            for(int y=base;y<food.y()+(food.h()+1)/2;y++){
                put(x,y,food.z()-1,sheet);
                put(x,y,food.z()+food.d(),sheet);
            }
        }
    }
    CurryModel foldSheet(String foodId){
        Shape food=shape(foodId);
        Block sheet=shape(ids.getFirst()).material();
        if(sheet.tile()!=25||food.w()<5||food.d()<3||food.h()<3)return grid.model();
        band(food,sheet);
        return grid.model();
    }
    private void pipe(String id){
        syntax(1,1,0,1);Shape s=shape(id);int width=args.length==0?1:number(0,1,4);
        clear(id);int len=clamp((int)round(sqrt(s.volume)*1.6),6,19);
        for(int i=0;i<len;i++)for(int j=0;j<width;j++){
            int x=s.cx()+i-len/2,z=s.cz()+abs(i%8-4)-2+j;
            put(x,top(x,z),z,s.material);
            if(i>0&&j==0&&width==1){int q=s.cz()+abs((i-1)%8-4)-2;put(x,top(x,q),q,s.material);}
        }
    }
    private void skewer(){
        syntax(2,9,0,0);int step=22/ids.size(),start=16-step*ids.size()/2;
        var pieces=ids.stream().map(this::shape).toList();ids.forEach(this::clear);
        int radius=0;
        for(int i=0;i<ids.size();i++)radius=max(radius,skewerSize(pieces.get(i),ids.get(i),step)/2);
        for(int i=0;i<ids.size();i++){
            Shape s=pieces.get(i);int size=skewerSize(s,ids.get(i),step);
            boolean round=initialForms!=null&&"ball".equals(initialForms.get(ids.get(i)));
            int width=min(round?step:step-1,size);
            for(int dx=0;dx<width;dx++)for(int dy=0;dy<size;dy++)for(int dz=0;dz<size;dz++){
                if(round){
                    int x=2*dx+1-width,y=2*dy+1-size,z=2*dz+1-size;
                    if(x*x+y*y+z*z>size*size)continue;
                }
                if(size>=4&&(dy==0||dy==size-1)&&(dz==0||dz==size-1))continue;
                put(start+i*step+(step-width)/2+dx,3+radius-size/2+dy,16-size/2+dz,s.material);
            }
        }
        grid.skewerAxis=3+radius;
    }
    private int skewerSize(Shape piece,String id,int step){
        return initialForms!=null&&"ball".equals(initialForms.get(id))?min(step,piece.h):clamp((int)round(cbrt(piece.volume)),2,step);
    }
    private void seal(String id){
        syntax(1,1,0,0);Shape s=shape(id);int lid=s.y+s.h;
        for(int x=s.x;x<s.x+s.w;x++)for(int z=s.z;z<s.z+s.d;z++)lid=max(lid,top(x,z));
        if(op.equals("pinch")&&s.w>=6&&s.d>=5&&s.h>=3){
            // Only fold a cup with a continuous floor. Keep unrelated items and external leaks in place.
            var filling=new LinkedHashMap<String,Block>();
            boolean cup=true;
            for(int x=s.x;x<s.x+s.w;x++)for(int z=s.z;z<s.z+s.d;z++){
                cup&=is(at(x,s.y,z),id);
                for(int y=s.y+1;y<s.y+s.h;y++){
                    var b=cells[at(x,y,z)];
                    if(b!=null&&!id.equals(b.token()))filling.put(b.token(),b);
                }
            }
            if(cup&&!filling.isEmpty()){
                pinch(s,new ArrayList<>(filling.values()));
                return;
            }
        }
        for(int x=s.x;x<s.x+s.w;x++)for(int z=s.z;z<s.z+s.d;z++)put(x,lid,z,s.material);
    }
    boolean insideSkin(int i,Block skin,boolean closed){
        if(cells[i-1024]!=skin||closed&&(i>=cells.length-1024||cells[i+1024]!=skin))return false;
        for(int dx=-1;dx<=1;dx++)for(int dz=-32;dz<=32;dz+=32)
            if(cells[i+dx+dz]!=skin)return false;
        return true;
    }
    private void pinch(Shape s,List<Block> filling){
        int seed=Long.hashCode(session.variation())^s.material.token().hashCode();
        int half=clamp((s.d+1)/4,2,5),rise=clamp(s.h-1,3,half+1);
        for(int x=s.x;x<s.x+s.w;x++)for(int z=s.z;z<s.z+s.d;z++)
            for(int y=s.y;y<s.y+s.h;y++)cells[at(x,y,z)]=null;
        var interior=new ArrayList<Integer>();
        for(int i=0;i<s.w;i++){
            double u=(2.*i+1)/s.w-1,arch=1-u*u;
            int x=s.x+i,r=(int)round(half*sqrt(arch)),peak=2+(int)round((rise-1)*arch);
            int mid=clamp(s.cz()+(int)round((.7-arch)*half),s.z+r,s.z+s.d-1-r);
            int pleat=floorMod(i+seed,3);
            for(int y=0;y<peak;y++){
                int span=(int)round(r*sqrt(max(0,1-pow(y/(double)peak,2))));
                for(int dz=-span;dz<=span;dz++){
                    put(x,s.y+y,mid+dz,s.material);
                    if(i>0&&i<s.w-1&&y>0&&y<peak-1&&abs(dz)<span)
                        interior.add(at(x,s.y+y,mid+dz));
                }
            }
            put(x,s.y+peak,mid,s.material);
            if(i>0&&i<s.w-1){
                if(pleat!=2)put(x,s.y+peak,mid+1,s.material);
                if(pleat==0)put(x,s.y+peak+1,mid+1,s.material);
            }
        }
        // Keep a continuous skin even where the curved outline changes by several cells per column.
        interior.removeIf(i->!insideSkin(i,s.material,true));
        check(interior.size()>=filling.size(),"具材を包みきれません。皮を広げてください");
        int air=interior.size()>=filling.size()+8?interior.size()/10:0;
        for(int j=0;j<interior.size();j++){
            int i=interior.get(j);
            if(air>0&&y(i)>s.y+2&&abs(x(i)-s.cx())<=s.w/4){cells[i]=null;air--;}
            else cells[i]=filling.get(j*filling.size()/interior.size());
        }
        for(var b:filling)check(hasCells(b.token()),"具材を包みきれません");
    }
    private void coat(String id){
        syntax(2,2,0,1);Shape src=shape(id);clear(id);String target=ids.get(1);Shape dst=shape(target);
        boolean dust=op.equals("dust");int thickness=args.length==0?1:number(0,1,4);
        int count=0;
        for(int x=dst.x;x<dst.x+dst.w;x++)for(int z=dst.z;z<dst.z+dst.d;z++){
            if(!ware.contains(x,z))continue;
            int y=top(x,z);if(!is(at(x,y-1,z),target))continue;
            if(dust&&count++>0&&floorMod(31*x+17*z+7*x*z,11)>3)continue;
            for(int j=0;j<thickness;j++)put(x,y+j,z,src.material);
        }
    }
}
