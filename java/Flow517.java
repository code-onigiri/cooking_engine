package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import cooking.engine.CookingEngine.Part;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Flow, measured droplet portions and batter adhesion on a serving plate. */
final class Flow517 {
    private Flow517() {}

    static double viscosity(Part p){return viscosity(p,false);}
    static double viscosity(Part p,boolean legacy) {
        double water = Material58.moisture(p);
        boolean honey=Material58.role(p,"honey")||Material58.role(p,"jam");
        boolean batter=Material58.role(p,"batter")||Material58.role(p,"ketchup")||Material58.role(p,"mayonnaise");
        boolean fatty=Material58.role(p,"oil")||Material58.role(p,"butter");
        boolean syrup=Material58.role(p,"syrup");
        double base = honey ? .82 : syrup ? .58 : batter ? .68
            : Material58.role(p,"sauce")||Material58.role(p,"cream") ? .38
            : fatty ? (legacy?.24:.42) : .08;
        if(legacy)return clamp((base+(1-water)*.18)*exp((20-p.tempC())*.008),.02,1.);
        // Water loss and dissolved/suspended solids thicken a liquid. Oil's base
        // already is its room-temperature viscosity; do not count missing water twice.
        double solids=(honey?.24:batter?.22:fatty?0:.16)*(1-water);
        // Fats and sugar syrups have a much stronger temperature dependence than broth.
        double arrhenius=fatty?.018:honey||syrup?.012:batter?.009:.007;
        return clamp((base+solids)*exp((20-p.tempC())*arrhenius),.02,1.);
    }

    /** Oil, viscous sauce or thin broth: spreading, wetting and residue all key off this. */
    static String kind(Part p){
        if(Liquids511.oil(p))return "oil";
        return viscosity(p)>=.3?"sauce":"broth";
    }

    /** How readily the liquid wicks into porous solids. Oil coats instead of hydrating. */
    static double wetting(Part p){
        if(Liquids511.oil(p))return .3;
        return clamp(1.15-viscosity(p),.4,1.);
    }

    /** Absolute film mass (mg) clinging to vessel walls after pouring; never a ratio,
     * so repeated pours cannot erode it. Watery broth drains clean; batter and dough
     * are scraped out by tool, not left as pour residue. */
    static long residueMg(Part p){
        if(!Liquids511.liquid(p)||p.tempC()<0)return 0;
        if(Material58.role(p,"batter")||Material58.role(p,"dough")||Noodles529.noodle(p))return 0;
        double v=viscosity(p);
        long film=Liquids511.oil(p)?3000+round(v*4000):v<.3?0:1500+round(12000*v*v);
        return min(p.massMg(),film);
    }

    /** Most mass (mg) a pour can move out of the vessel; excess under 10 mg stays for scraping. */
    static long pourableMg(Part p){
        long movable=p.massMg()-residueMg(p);
        return movable<10?0:movable;
    }

    /** Gravity-driven speed relative to thin broth at reference viscosity .08. */
    private static double mobility(double viscosity){
        return max(.025,pow(max(0,(1-viscosity)/(1-.08)),1.35));
    }

    /** A single pour: tip through the freeboard angle, then return upright. Solids stay behind. */
    static long tipped(Part liquid,int degrees,int capacityMl,long contentsMg){
        check((liquid.main()||Liquids511.liquid(liquid))&&liquid.tempC()>=0,"凍っていない液体を選んでください");
        return tipped(pourableMg(liquid),degrees,capacityMl,contentsMg,viscosity(liquid));
    }
    private static long tipped(long available,int degrees,int capacityMl,long contentsMg,double viscosity){
        check(degrees>0&&degrees<=120,"傾きは1〜120度です");
        double fill=min(1.,contentsMg/(capacityMl*1000.));
        double threshold=toDegrees(atan(1.5*(1-fill)));
        check(degrees>threshold,"液面が縁に届きません。もう少し傾けてください");
        double head=min(1.,(degrees-threshold)/(90-threshold));
        // A thin liquid already runs at the reference viscosity .08. Normalize the
        // impulse there, then make yield-like sauces disproportionately slower.
        double speed=mobility(viscosity);
        // The same wall film as every other pour: tilting cannot drain the residue either.
        long mg=round(min(available,capacityMl*1000.*.35*pow(head,1.5)*speed));
        check(mg>=10,"注げる量が少なすぎます。残りは道具で掻き出してください");
        return mg;
    }

    // A separated top layer leaves first. An emulsion flows as one dose, in mass proportion.
    static List<Part> pourPhases(CurryModel.Meal meal){
        var phase=meal.qualitySurface().phase;
        var frame=meal.snapshot();
        var liquids=new ArrayList<Part>();
        Part floating=null;
        for(var p:frame.parts()){
            if(!Liquids511.needsSpoon(p,meal.qualityBlocks())||!Liquids511.liquid(p)||pourableMg(p)==0)continue;
            liquids.add(p);
            if(Liquids511.oil(p)&&phase.floatingOil(p.token())>.5
                    &&(floating==null||p.massMg()>floating.massMg()))floating=p;
        }
        if(liquids.isEmpty())return List.of();
        if(floating!=null)return List.of(floating);
        var emulsified=new ArrayList<Part>();
        for(var p:liquids)if(phase.emulsion(p.token())>=.5)emulsified.add(p);
        return emulsified.size()>1?emulsified:List.of(liquids.getFirst());
    }
    static Map<String,Long> dose(CurryModel.Meal meal,int degrees,long limit){
        var pouring=pourPhases(meal);
        check(!pouring.isEmpty(),"注げる液体がありません。付着した分はゴムべらで移せます");
        var phase=meal.qualitySurface().phase;
        var frame=meal.snapshot();
        long available=0;double viscous=0;
        for(var p:pouring){
            long cap=pourableMg(p);available+=cap;viscous+=cap*phase.viscosity(p);
        }
        viscous/=available;
        long mg=min(limit,tipped(available,degrees,meal.ware().capacityMl,frame.activeMg(),viscous));
        check(mg>=10,"残りはゴムべらで移してください");
        if(pouring.size()==1){
            Part first=pouring.getFirst();
            mg=fitDose(first,mg);
            check(mg>=10,"残りはゴムべらで移してください");
            return Map.of(first.token(),mg);
        }
        var portions=allocate(pouring,mg);
        check(!portions.isEmpty(),"もう少し傾けてください");
        return portions;
    }

    /** Engine portions are milligram-exact, but a partial piece may not leave a sub-10 mg crumb. */
    private static boolean feasibleShare(Part p,long share){
        if(share==0)return true;
        long left=p.massMg()-share;
        return share>=10&&share<=pourableMg(p)&&(left==0||left>=10);
    }
    private static long fitDose(Part p,long desired){
        desired=min(desired,pourableMg(p));
        if(desired<10)return 0;
        if(feasibleShare(p,desired))return desired;
        long partial=p.massMg()-10;
        return partial>=10?partial:0;
    }

    /** Mass-proportional largest-remainder allocation: exact to 1 mg, deterministic, and capacity-safe. */
    private static Map<String,Long> allocate(List<Part> parts,long target){
        int n=parts.size();
        long[] cap=new long[n],weight=new long[n],share=new long[n];
        boolean[] active=new boolean[n];
        long total=0;
        for(int i=0;i<n;i++){
            cap[i]=pourableMg(parts.get(i));weight[i]=parts.get(i).massMg();active[i]=true;total+=cap[i];
        }
        target=min(target,total);

        // Water-fill capacities without changing the bulk emulsion ratio: only a phase
        // which reaches its wall-film limit stops participating in later proportions.
        long remaining=target;
        for(int pass=0;pass<n;pass++){
            long activeWeight=0;for(int i=0;i<n;i++)if(active[i])activeWeight+=weight[i];
            boolean capped=false;
            for(int i=0;i<n;i++)if(active[i]){
                long room=cap[i];
                if((double)remaining*weight[i]/activeWeight>=room){
                    share[i]=room;remaining-=room;active[i]=false;capped=true;
                }
            }
            if(!capped)break;
        }
        long activeWeight=0;int activeCount=0;
        for(int i=0;i<n;i++)if(active[i]){activeWeight+=weight[i];activeCount++;}
        if(activeCount>0&&remaining>0){
            long assigned=0,quota=remaining,denominator=activeWeight;
            long[] remainder=new long[n];
            var order=new Integer[activeCount];int m=0;
            for(int i=0;i<n;i++)if(active[i]){
                share[i]=quota*weight[i]/denominator;assigned+=share[i];
                remainder[i]=quota*weight[i]%denominator;order[m++]=i;
            }
            Arrays.sort(order,0,m,(a,b)->remainder[b]!=remainder[a]?Long.compare(remainder[b],remainder[a])
                :parts.get(a).token().compareTo(parts.get(b).token()));
            for(long left=remaining-assigned,j=0;left>0;left--,j=(j+1)%m)share[order[(int)j]]++;
        }

        // Quotas can be below the engine's 10 mg transfer resolution or can leave a
        // sub-resolution remainder. Move those milligrams to another phase while
        // keeping the requested dose exact whenever the capacities permit it.
        for(int pass=0;pass<32;pass++){
            long deficit=target;
            for(long s:share)deficit-=s;
            int bad=-1;
            for(int i=0;i<n;i++)if(!feasibleShare(parts.get(i),share[i])){bad=i;break;}
            if(bad<0&&deficit==0)break;
            if(bad>=0){
                long s=share[bad],mass=parts.get(bad).massMg();
                share[bad]=s<10?0:max(0,mass-10);
                if(!feasibleShare(parts.get(bad),share[bad]))share[bad]=0;
                deficit=target;for(long s2:share)deficit-=s2;
            }
            if(deficit==0)continue;
            int best=-1;long room=0;
            for(int i=0;i<n;i++){
                long add=addition(parts.get(i),share[i],deficit);
                if(add>room){room=add;best=i;}
            }
            if(best<0)break;
            share[best]+=room;
        }
        var portions=new LinkedHashMap<String,Long>();
        for(int i=0;i<n;i++)if(share[i]>0)portions.put(parts.get(i).token(),share[i]);
        return portions;
    }
    private static long addition(Part p,long share,long desired){
        long cap=pourableMg(p),mass=p.massMg();
        if(share>=cap)return 0;
        if(cap==mass&&share+desired>=mass)return mass-share;
        long upper=cap==mass?mass-10:cap;
        long next=min(upper,share+desired);
        if(next<=share||share==0&&next<10)return 0;
        return next-share;
    }

    /** Initial capillary uptake; longer soaking is handled by Contact511. */
    static String absorb(CurryModel model,Part liquid,List<Part> parts,CookingEngine.Session session){
        if(parts.isEmpty())return "";
        ServingGrid grid=null;
        long remaining=liquid.massMg();
        double mobile=1-viscosity(liquid)*.8;
        for(var base:parts){
            if(base.tempC()<0||base.inputs().isEmpty())continue;
            switch(CookingEngine.role(base.inputs().getFirst())){
                case "rice","grain","loaf","crumb","bun" -> {}
                default -> {continue;}
            }
            if(grid==null)grid=new ServingGrid(model,CurryModel.Kind.PLATE);
            double permeability=Matter554.of(base).absorption()*mobile;
            var contact=Hydrate558.contact(grid.food,liquid.token(),base.token(),1+(int)round(2*permeability));
            if(contact.supply().isEmpty())continue;
            // The interstitial fraction travels with the substrate. The free film stays scoopable.
            double capacity=(.82*base.massMg()-base.waterMg())*contact.accessible();
            double uptake=min(capacity,min(remaining*min(.18,contact.available()),contact.pores().cardinality()*55*permeability)*wetting(liquid));
            if(uptake<10)continue;
            var infused=session.execute("infuse "+liquid.token()+" "+base.token()+" "+uptake/remaining);
            long after=infused.parts().stream().filter(p->p.token().equals(liquid.token())).findFirst().orElseThrow().massMg();
            contact.wet(grid.food);
            contact.drain(grid.food,liquid.token(),1-after/(double)remaining);
            remaining=after;
        }
        if(remaining==liquid.massMg())return "";
        var wet=grid.model();model.blocks.clear();model.blocks.addAll(wet.blocks);
        return "染み込み · "+(liquid.massMg()-remaining)/1000.+" g";
    }

    static void apply(Craft59 g) {
        switch (g.op) {
            case "flow" -> flow(g);
            case "drip" -> drip(g);
            case "batter" -> batter(g);
            case "cascade" -> cascade(g);
            default -> throw new IllegalArgumentException(g.op);
        }
    }

    /** Tilt-driven surface flow. Positive angles run toward +X; overflow remains parked in a vessel. */
    private static void cascade(Craft59 g) {
        g.syntax(1,1,2,2);
        String id=g.ids.getFirst();int seconds=g.number(0,1,600),degrees=g.number(1,-75,75);
        Part liquid=g.part(id);
         check(Liquids511.liquid(liquid)&&liquid.tempC()>=0,"凍っていない液体を選んでください");
         if(g.ware.deep()){
             Fluid547.cascade(g,liquid,seconds,degrees);
             return;
         }
         int volume=g.shape(id).volume();
        var rheology=g.phase.flow(liquid,g.shape(id).material());
        double viscous=rheology.viscosity(),tilt=tan(toRadians(degrees)),slope=abs(tilt);
        double resistance=.03+.65*viscous+.18*rheology.tension();
        int direction=Integer.signum(degrees);
        int steps=max(1,(int)round(seconds*(1-.82*viscous)*(.35+.65*min(1,slope))));
        var coatable=new HashSet<String>();
        for(var p:g.session.snapshot().parts())if(!Liquids511.liquid(p))coatable.add(p.token());
        g.session.waitSeconds(seconds);
        int overflow=0;boolean moved=false;
        var stepped=new BitSet(g.cells.length);
        for(int step=0;step<steps&&overflow<volume;step++){
            stepped.clear();
            int zFirst=(step&1)==0?1:-1;
            int forward=direction==0?zFirst:direction;
            int[] dirs={forward,zFirst*32,-zFirst*32,-forward};
            // Sweep downhill first so each parcel may occupy space vacated earlier in this tick.
            for(int index=g.cells.length-1;index>=3072;index--){
                int cell=direction<0?index^31:index;
                if(stepped.get(cell)||!g.is(cell,id))continue;
                int x=x(cell),y=y(cell),z=z(cell);
                boolean edge=edge(g,x,y,z,id);
                boolean pinned=coating(g,x,y,z,viscous,coatable);
                if(y>3&&g.cells[cell-1024]==null){
                    if(holds(x,y,z,step,viscous,edge))continue;
                    wetAround(g,x,y,z,coatable);
                    g.cells[cell-1024]=g.cells[cell];g.cells[cell]=null;stepped.set(cell-1024);moved=true;
                    continue;
                }
                if(y<31&&g.cells[cell+1024]!=null)continue;
                if(direction!=0&&!g.ware.contains(x+direction,z)&&slope*12+y-3>g.ware.depth+resistance&&!pinned&&!holds(x,y,z,step,viscous,edge)){
                    g.cells[cell]=null;overflow++;stepped.set(cell);moved=true;
                    continue;
                }
                boolean found=false,overEdge=false;int bestX=0,bestY=0,bestZ=0;double bestDrop=resistance;
                double source=y-tilt*x;
                for(int d:dirs){
                    int nx=x+d%32,nz=z+d/32;if(!g.ware.contains(nx,nz))continue;
                    int top=g.top(nx,nz);if(top>y+1||top>=32)continue;
                    double drop=source-(top-tilt*nx);
                    if(drop>bestDrop+1e-9){
                        bestDrop=drop;found=true;bestX=nx;bestZ=nz;overEdge=top<y;
                        bestY=overEdge?y:top;
                    }
                }
                if(!found||pinned||holds(x,y,z,step,viscous,edge))continue;
                wetAround(g,x,y,z,coatable);
                if(overEdge){
                    // Carry a short contiguous plug over the lip. The pieces then fall together as a visible rivulet.
                    int length=2+(int)round(2*(1-viscous));
                    for(int level=y,n=0;level>=3&&n<length&&g.is(at(x,level,z),id);level--,n++){
                        if(level!=y&&coating(g,x,level,z,viscous,coatable))break;
                        int to=at(bestX,level,bestZ);
                        if(g.cells[to]!=null)break;
                        wetAround(g,bestX,level,bestZ,coatable);
                        g.cells[to]=g.cells[at(x,level,z)];g.cells[at(x,level,z)]=null;stepped.set(to);moved=true;
                    }
                    continue;
                }
                int to=at(bestX,bestY,bestZ);
                wetSupport(g,bestX,bestY-1,bestZ,coatable);
                g.cells[to]=g.cells[cell];g.cells[cell]=null;stepped.set(to);moved=true;
            }
        }
        // A liquid can coat a side but cannot cantilever like a solid. Drain unsupported
        // cells in each column, then level isolated peaks into neighbouring low spots.
        for(int i=4096;i<g.cells.length;i++)if(g.is(i,id)){
            int dest=i;
            while(dest>=4096&&g.cells[dest-1024]==null&&!edge(g,x(dest),y(dest),z(dest),id))dest-=1024;
            if(dest!=i){g.cells[dest]=g.cells[i];g.cells[i]=null;moved=true;}
        }
        for(int i=g.cells.length-1;i>=5120;i--)if(g.is(i,id)&&g.is(i-1024,id)&&g.is(i-2048,id)
                &&!edge(g,x(i),y(i),z(i),id)&&g.top(x(i),z(i))==y(i)+1){
            int low=y(i)-1,dest=-1;
            for(int step:new int[]{1,-1,32,-32}){
                int nx=x(i+step),nz=z(i+step);if(!g.ware.contains(nx,nz))continue;
                int top=g.top(nx,nz);if(top<low){low=top;dest=at(nx,top,nz);}
            }
            if(dest>=0){g.cells[dest]=g.cells[i];g.cells[i]=null;moved=true;}
        }
        g.effect=(moved?"傾斜で流れ落ちた":"ほぼ静止")+" · "+seconds+"秒 / "+degrees+"° / 粘度 "+round(viscous*100)
            +spill(g,id,overflow,volume);
    }

    static String spill(Craft59 g,String id,int overflow,int volume){
        if(overflow==0)return "";
        long before=g.part(id).massMg();
        String plate=g.session.snapshot().station().name();
        String vessel=g.temp("cascade");
        g.session.use(plate);
        g.session.portion(id,vessel,overflow/(double)volume);
        long left=0;for(var p:g.session.snapshot().parts())if(p.token().equals(id))left=p.massMg();
        return " · 溢れ "+(before-left)/1000.+" g → "+vessel;
    }

    private static boolean holds(int x,int y,int z,int step,double viscosity,boolean edge){
        int hash=floorMod(x*31+y*17+z*13+step*19,101);
        return hash<viscosity*24+(edge?6:0);
    }
    private static boolean coating(Craft59 g,int x,int y,int z,double viscosity,Set<String> solids){
        if(y<=3)return false;
        Block below=g.cells[at(x,y-1,z)];
        return below!=null&&solids.contains(below.token())&&floorMod(x*37+y*11+z*23,101)<4+viscosity*18;
    }
    private static boolean edge(Craft59 g,int x,int y,int z,String id){
        return solidBeside(g,x-1,y,z,id)||solidBeside(g,x+1,y,z,id)||solidBeside(g,x,y,z-1,id)||solidBeside(g,x,y,z+1,id);
    }
    private static boolean solidBeside(Craft59 g,int x,int y,int z,String id){
        if(x<0||x>31||z<0||z>31)return false;
        Block b=g.cells[at(x,y,z)];
        return b!=null&&!b.token().equals(id);
    }
    private static void wetSupport(Craft59 g,int x,int y,int z,Set<String> solids){
        if(y>=3)wet(g,x,y,z,solids);
    }
    private static void wetAround(Craft59 g,int x,int y,int z,Set<String> solids){
        wetSupport(g,x,y-1,z,solids);
        wet(g,x-1,y,z,solids);wet(g,x+1,y,z,solids);wet(g,x,y,z-1,solids);wet(g,x,y,z+1,solids);
    }
    static void wet(Craft59 g,int x,int y,int z,Set<String> solids){
        if(x<0||x>31||y<3||y>31||z<0||z>31)return;
        int i=at(x,y,z);Block b=g.cells[i];
        if(b!=null&&solids.contains(b.token())&&b.tile()!=59)g.cells[i]=Contact511.surface(b,59);
    }

    private static void flow(Craft59 g) {
        g.syntax(1,1,1,1);
        int seconds=g.number(0,1,600);String id=g.ids.getFirst();Part p=g.part(id);
        check(Liquids511.liquid(p),"液体を選んでください");
        var rheology=g.phase.flow(p,g.shape(id).material());
        double viscosity=rheology.viscosity();int steps=max(1,(int)round(seconds*mobility(viscosity)));
        int slope=1+(int)(viscosity*3+rheology.tension()*2);
        g.session.waitSeconds(seconds);
        int[] dirs={-1,1,-32,32};boolean moved=false;
        for(int step=0;step<steps;step++){
            boolean changed=false;
            for(int i=g.cells.length-1;i>=3072;i--)if(g.is(i,id)){
                int x=x(i),y=y(i),z=z(i);
                if(y>3&&g.cells[i-1024]==null){g.cells[i-1024]=g.cells[i];g.cells[i]=null;changed=moved=true;continue;}
                if(y!=g.top(x,z)-1)continue;
                if(g.ware.contains(x,z)&&(x==2||x==29||z==3||z==28))g.grid.stain(x,z);
                // Move only downhill: equal-height neighbours must not exchange cells forever.
                int best=i,bestTop=y+1-slope;
                for(int d:dirs){int nx=x(i+d),nz=z(i+d);if(!g.ware.contains(nx,nz))continue;
                    int top=g.top(nx,nz);if(top<bestTop){best=at(nx,top,nz);bestTop=top;}}
                if(best!=i){g.grid.stain(x,z);g.cells[best]=g.cells[i];g.cells[i]=null;changed=moved=true;}
            }
            if(!changed)break;
        }
        g.effect=(moved?"流れた":"ほぼ静止")+" · "+seconds+"秒 / 粘度 "+round(viscosity*100);
    }

    private static void drip(Craft59 g) {
        g.syntax(1,1,3,3);String id=g.ids.getFirst();int grams=g.number(0,1,10000),cx=g.number(1,2,29),cz=g.number(2,3,28);
        Part src=g.part(id);long mg=grams*1000L;
        check(Liquids511.liquid(src),"液体を選んでください");check(g.ware.contains(cx,cz),"Point outside plate");
        check(mg<src.massMg()&&src.massMg()-mg>=10,"Drip must leave a measurable amount in the source");
        Shape shape=g.shape(id);
        check(shape.volume()>1,"滴下する量が足りません");
        String plate=g.session.snapshot().station().name(),tray=g.temp("drip");g.session.use(plate);
        g.session.portion(id,tray,mg/(double)src.massMg());
        var portioned=g.session.use(tray).parts().getFirst();
        String child=portioned.token();
        g.session.use(plate);g.session.move(tray,child);g.children.put(child,id);
        // Use the ledger-rounded child mass, not the requested nominal grams. The voxel
        // count then follows the same portion that save/replay will reconstruct.
        int count=clamp((int)round(shape.volume()*portioned.massMg()/(double)src.massMg()),1,shape.volume()-1);
        int left=count;
        for(int i=g.cells.length-1;i>=3072&&left>0;i--)if(g.is(i,id)){g.cells[i]=null;left--;}

        // A falling drop spreads on impact. Surface tension and viscosity keep sauce in
        // a tall bead; a watery drop occupies a wider, flatter splash footprint.
        var rheology=g.phase.flow(src,shape.material());
        double cohesion=clamp(rheology.viscosity()+.55*rheology.tension(),0,1);
        var columns=new ArrayList<Integer>();
        for(int dz=-14;dz<=14;dz++)for(int dx=-14;dx<=14;dx++){
            int x=cx+dx,z=cz+dz;
            if(dx*dx+dz*dz<=196&&g.ware.contains(x,z))columns.add(z*32+x);
        }
        columns.sort((a,b)->{
            int da=(x(a)-cx)*(x(a)-cx)+(z(a)-cz)*(z(a)-cz),db=(x(b)-cx)*(x(b)-cx)+(z(b)-cz)*(z(b)-cz);
            return da!=db?Integer.compare(da,db):a-b;
        });
        int[] base=new int[columns.size()];
        for(int i=0;i<base.length;i++)base[i]=g.top(x(columns.get(i)),z(columns.get(i)));
        int targetH=clamp((int)round(cbrt(count)*(.38+.72*cohesion)),1,12);
        int footprint=clamp((int)ceil(count/(double)targetH),1,columns.size());
        Block drop=pixel(shape.material(),child);int placed=0;
        while(placed<count){
            boolean advanced=false;
            for(int i=0;i<footprint&&placed<count;i++){
                int c=columns.get(i),x=x(c),z=z(c),top=g.top(x,z);
                if(top-base[i]>=targetH||top>=32)continue;
                g.put(x,top,z,drop);placed++;advanced=true;
            }
            if(advanced)continue;
            if(footprint<columns.size())footprint++;
            else if(targetH<28)targetH++;
            else break;
        }
        check(placed==count,"No room for droplet");g.effect="滴下: "+child;
    }

    private static void batter(Craft59 g) {
        g.syntax(2,2,1,1);String coat=g.ids.get(0),base=g.ids.get(1);int force=g.number(0,1,100);
        Shape source=g.shape(coat);Part coating=g.part(coat),food=g.part(base);
        boolean powder=Powder5214.powder(coating);
        check(source.volume()>1&&(powder||Liquids511.liquid(coating)),"衣用の粉・卵・ソースを先に選んでください");
        double retain=clamp(.12+.40*Material58.adhesion(food)+.30*force/100.+.22*(powder?Material58.moisture(food):g.phase.viscosity(coating)),.05,.95);
        int attached=clamp((int)round(source.volume()*retain),1,source.volume()-1);
        g.clear(coat);
        // Lift the filling one cell so the film can cover its underside too.
        for(int i=g.cells.length-1;i>=3072;i--)if(g.is(i,base)){
            g.put(x(i),y(i)+1,z(i),g.cells[i]);g.cells[i]=null;
        }
        var film=new BitSet();
        int[] faces={1,-1,32,-32,1024,-1024};
        for(int i=4096;i<g.cells.length;i++)if(g.is(i,base)){
            for(int step:faces){
                int j=i+step;
                // Only free in-plate faces take the film: a crowded bowl leaves the covered sides bare.
                if(j<3072||j>=g.cells.length||g.cells[j]!=null||!g.ware.contains(x(j),z(j)))continue;
                if((step==1||step==-1||step==32||step==-32)&&Coat549.edge(i,step))continue;
                film.set(j);
            }
        }
        check(!film.isEmpty(),"衣を塗る隙間がありません。食材を取り出してください");
        // The attached fraction travels with the food, the rest is loose outer coating.
        Block loose=Contact511.surface(source.material(),63),bound=pixel(loose,base);
        // Loose crumbs need support. Only the adherent film can cling to a vertical face.
        int credit=attached;
        for(int i=film.nextSetBit(0);i>=0;i=film.nextSetBit(i+1)){
            boolean crumb=g.is(i-1024,base)&&(credit+=source.volume()-attached)>=source.volume();
            if(crumb)credit-=source.volume();
            g.put(x(i),y(i),z(i),crumb?loose:bound);
        }
        g.session.execute("film "+coat+" "+base+" "+attached/(double)source.volume()+" "+force);
        g.effect="衣が付着 "+(coating.massMg()-g.part(coat).massMg())/1000.+" g ／ 残り "+g.part(coat).massMg()/1000.+" g";
    }
}
