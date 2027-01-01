package cooking.engine;

import cooking.engine.CookingEngine.Part;
import cooking.engine.CurryModel.Block;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import static java.lang.Math.*;
import static cooking.engine.Craft59.at;
import static cooking.engine.Craft59.x;
import static cooking.engine.Craft59.y;
import static cooking.engine.Craft59.z;

/** Loose granular heaps, capillary wetting and cohesive flour clumps. */
final class Powder5214 {
    private Powder5214() {}

    private static final int N=32,FLOOR=3;
    private static final Set<String> DOUGH=Set.of("dough","wrapper","batter","bread","noodle","pasta");

    static boolean powder(Part p){
        if(p.inputs().isEmpty()||DOUGH.contains(p.product()))return false;
        return switch(CookingEngine.role(p.inputs().getFirst())){
            case "flour","wheat","riceFlour","riceflour","starch","crumb" -> true;
            default -> false;
        };
    }

    private static boolean crumb(Part p){
        return !p.inputs().isEmpty()&&CookingEngine.role(p.inputs().getFirst()).equals("crumb")||p.product().equals("crumb");
    }

    private static int mix(long seed,int a,int b){
        long h=seed*0x9e3779b97f4a7c15L+a*0x9e3779b9L+b*0x85ebca6bL;
        h^=h>>>33;h*=0xff51afd7ed558ccdL;h^=h>>>33;
        return (int)h;
    }

    private static final class Grain {
        int x,y,z;
        final String token,name;
        final int tile;
        final boolean loose;
        Grain(int x,int y,int z,String token,String name,int tile,boolean loose){
            this.x=x;this.y=y;this.z=z;this.token=token;this.name=name;this.tile=tile;this.loose=loose;
        }
        boolean same(Grain o){
            return o!=null&&token.equals(o.token)&&tile==o.tile&&loose==o.loose&&name.equals(o.name);
        }
    }

    /** Deposits a loose heap, then avalanches every loose powder cell that the addition destabilizes. */
    static void place(CurryModel model,String action,Part part,int cx,int cz,Ware526 ware,
                      List<Part> before,long variation,int tile){
        var tokens=new HashSet<String>();
        tokens.add(part.token());
        var parts=new HashMap<String,Part>();
        parts.put(part.token(),part);
        for(var p:before)if(powder(p)){tokens.add(p.token());parts.put(p.token(),p);}
        boolean[] fixed=new boolean[32768],occupied=new boolean[32768];
        var grains=new ArrayList<Grain>();
        var kept=new ArrayList<Block>();
        for(var b:model.blocks){
            boolean loosePowder=b.token()!=null&&tokens.contains(b.token())&&b.loose();
            if(!loosePowder)kept.add(b);
            for(int yy=b.y();yy<b.y()+b.h();yy++)for(int zz=b.z();zz<b.z()+b.d();zz++)for(int xx=b.x();xx<b.x()+b.w();xx++){
                int i=at(xx,yy,zz);
                if(loosePowder)grains.add(new Grain(xx,yy,zz,b.token(),"powder_heap",b.tile(),true));
                else fixed[i]=true;
                occupied[i]=true;
            }
        }
        int[] top=tops(occupied);
        int volume=clamp((int)round(part.massMg()/1000.*1.15),1,1600);
        int ideal=clamp((int)ceil(cbrt(3.*volume/PI)),1,11);
        var columns=new ArrayList<int[]>();
        for(int dz=-ideal-1;dz<=ideal+1;dz++)for(int dx=-ideal-1;dx<=ideal+1;dx++){
            int a=cx+dx,b=cz+dz;
            if(ware.contains(a,b))columns.add(new int[]{a+32*b,dx*dx+dz*dz,mix(variation,dx,dz)&1023});
        }
        Craft59.check(!columns.isEmpty(),"器の内側に粉を置けません");
        columns.sort(Comparator.<int[]>comparingInt(c->c[1]).thenComparingInt(c->c[2]));
        int peak=max(1,(int)round(ideal*(crumb(part)?.62:.82)));
        int[] need=new int[1024];
        int planned=0;
        for(var c:columns){
            double distance=sqrt(c[1]);
            int h=max(0,(int)round(peak*(1-distance/(ideal+.55))+(c[2]/1023.-.5)*.7));
            need[c[0]]=h;planned+=h;
        }
        int remaining=volume;
        // Scale the ideal cone to the measured portion, favouring its centre with any remainder.
        while(planned>volume){
            boolean cut=false;
            for(var c:columns)if(planned>volume&&need[c[0]]>0){need[c[0]]--;planned--;cut=true;}
            if(!cut)break;
        }
        for(var c:columns){
            while(need[c[0]]>0&&remaining>0){
                if(add(grains,occupied,top,c[0],part,tile)){need[c[0]]--;remaining--;}
                else break;
            }
        }
        while(remaining>0){
            boolean progress=false;
            for(var c:columns)if(remaining>0&&add(grains,occupied,top,c[0],part,tile)){remaining--;progress=true;}
            if(!progress)break;
        }
        Craft59.check(remaining==0,"器に粉が入りきりません");
        avalanche(grains,occupied,fixed,top,ware,parts,variation);
        model.blocks.clear();
        model.blocks.addAll(kept);
        emit(model,grains);
    }

    private static int[] tops(boolean[] occupied){
        int[] top=new int[1024];
        for(int c=0;c<1024;c++){
            int yy=FLOOR;
            for(int scan=N-1;scan>=FLOOR;scan--)if(occupied[at(x(c),scan,z(c))]){yy=scan+1;break;}
            top[c]=yy;
        }
        return top;
    }

    private static boolean add(List<Grain> grains,boolean[] occupied,int[] top,int column,Part part,int tile){
        int yy=top[column];
        if(yy>=N)return false;
        int a=x(column),b=z(column),i=at(a,yy,b);
        if(occupied[i])return false;
        occupied[i]=true;top[column]=yy+1;
        grains.add(new Grain(a,yy,b,part.token(),"powder_heap",part.inputs().isEmpty()?47:tileFor(part,tile),true));
        return true;
    }

    private static int tileFor(Part part,int fallback){
        return crumb(part)?32:fallback;
    }

    private static void avalanche(List<Grain> grains,boolean[] occupied,boolean[] fixed,int[] top,Ware526 ware,
                                  Map<String,Part> parts,long variation){
        var order=new ArrayList<Integer>();
        for(int i=0;i<grains.size();i++)order.add(i);
        var rng=new SplittableRandom(variation^0x50d4aL);
        for(int i=order.size()-1;i>0;i--){
            int j=rng.nextInt(i+1);int tmp=order.get(i);order.set(i,order.get(j));order.set(j,tmp);
        }
        boolean moved=true;
        for(int pass=0;pass<grains.size()*5+40&&moved;pass++){
            moved=false;
            for(int index:order){
                var grain=grains.get(index);
                if(!grain.loose)continue;
                int column=grain.x+32*grain.z;
                if(grain.y+1!=top[column])continue;
                int best=-1,bestTop=grain.y+1;
                for(int step:new int[]{-1,1,-32,32}){
                    int next=column+step;
                    if(next<0||next>=1024||abs(x(next)-grain.x)+abs(z(next)-grain.z)!=1)continue;
                    if(!ware.contains(x(next),z(next)))continue;
                    int level=top[next];
                    if(level<bestTop){bestTop=level;best=next;}
                }
                if(best<0)continue;
                var part=parts.get(grain.token);
                int repose=part!=null&&crumb(part)?2:1;
                double moisture=part==null?0:part.waterMg()/(double)part.massMg();
                if(moisture>.18||grain.tile==59)repose++;
                if((mix(variation,grain.x,grain.z)&3)==0)repose++;
                if(grain.y+1-bestTop<=repose)continue;
                int from=at(grain.x,grain.y,grain.z),to=at(x(best),bestTop,z(best));
                if(bestTop>=N||occupied[to]||fixed[to])continue;
                occupied[from]=false;occupied[to]=true;
                top[column]=grain.y;top[best]=bestTop+1;
                grain.x=x(best);grain.y=bestTop;grain.z=z(best);
                moved=true;
            }
        }
    }

    private static void emit(CurryModel model,List<Grain> grains){
        Grain[] cells=new Grain[32768];
        for(var g:grains)cells[at(g.x,g.y,g.z)]=g;
        for(int yy=0;yy<N;yy++)for(int zz=0;zz<N;zz++)for(int xx=0;xx<N;xx++){
            int base=at(xx,yy,zz);var first=cells[base];
            if(first==null)continue;
            int w=1;
            while(xx+w<N&&first.same(cells[base+w]))w++;
            int d=1;
            depth:while(zz+d<N){
                for(int a=0;a<w;a++)if(!first.same(cells[base+a+32*d]))break depth;
                d++;
            }
            int h=1;
            height:while(yy+h<N){
                for(int j=0;j<d;j++)for(int a=0;a<w;a++)
                    if(!first.same(cells[base+a+32*j+1024*h]))break height;
                h++;
            }
            for(int k=0;k<h;k++)for(int j=0;j<d;j++)for(int a=0;a<w;a++)
                cells[base+a+32*j+1024*k]=null;
            model.blocks.add(new Block(first.name,first.tile,xx,yy,zz,w,h,d,first.token,first.loose));
        }
    }

    /** Shaggy dough keeps separate wet clumps and loose dry bits until work develops cohesion. */
    static void knead(Craft59 g,String id,Craft59.Shape shape,int cx,int cz,int radius,int height,
                      double hydration,int work,int floor){
        double water=clamp(1-abs(hydration-.52)*2.2,0,1);
        double cohesion=water*clamp(work/80.,0,1);
        double disorder=1-cohesion;
        long seed=g.session.variation()^id.hashCode();
        for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++){
            int a=cx+dx,b=cz+dz,r2=dx*dx+dz*dz;
            if(r2>radius*radius||!g.ware.contains(a,b))continue;
            int grain=Math.floorMod(17*dx+13*dz+dx*dz,11);
            int region=mix(seed,(dx+radius+64)/3,(dz+radius+64)/3);
            boolean gap=cohesion<.78&&r2>3&&(region&1023)<1024*disorder*.55;
            if(hydration<.32&&grain<3&&r2>4)gap=true;
            if(gap)continue;
            int uneven=cohesion<.65?(region>>>10&3)-1:0;
            int h=hydration>.70?1:max(1,height-r2*height/(radius*radius+1)-(hydration<.32?grain%3:0)+uneven);
            boolean loose=disorder>.42&&r2>radius*radius*.45&&(grain&3)==0;
            int tile=hydration>=.30&&(region&1)==0?59:shape.material().tile();
            var cell=new Block(shape.material().name(),tile,0,0,0,1,1,1,id,loose);
            for(int yy=0;yy<h;yy++)g.put(a,floor+yy,b,cell);
        }
    }

    /** Initial absorption into flour. Wet coherent patches are the clumps; dry powder remains loose. */
    static String absorb(CurryModel model,Part liquid,List<Part> parts,CookingEngine.Session session,boolean legacy){
        if(!Liquids511.liquid(liquid)||parts.isEmpty())return "";
        // Flow517 may already have fed bread or rice from this pour. Measure the live remainder,
        // never the stale pre-absorption part object handed to this hook.
        Part wet=session.snapshot().parts().stream().filter(p->p.token().equals(liquid.token())).findFirst().orElse(liquid);
        ServingGrid grid=null;
        long remaining=wet.massMg(),taken=0;
        int clumps=0;
        for(var base:parts){
            if(!powder(base)||crumb(base)||base.tempC()<0||remaining<10)continue;
            if(grid==null)grid=new ServingGrid(model,CurryModel.Kind.PLATE);
            var matter=Matter554.of(base);
            var contact=Hydrate558.contact(grid.food,wet.token(),base.token(),1+(int)round(2*matter.absorption()));
            if(contact.supply().isEmpty())continue;
            long dry=base.massMg()-base.waterMg();
            double capacity=max(0,.72*dry-base.waterMg())*contact.accessible();
            double cellMg=base.massMg()/(double)max(1,contact.targetVolume());
            double capillary=contact.pores().cardinality()*cellMg*(.16+.24*matter.absorption())*Flow517.wetting(liquid);
            double uptake=legacy?min(capacity,min(remaining*.35,contact.pores().cardinality()*85*matter.absorption())*Flow517.wetting(liquid))
                :min(capacity,min(remaining*.35,capillary));
            if(uptake<10)continue;
            long before=remaining;
            var infused=session.execute("infuse "+wet.token()+" "+base.token()+" "+min(.9,uptake/remaining));
            long after=infused.parts().stream().filter(p->p.token().equals(wet.token())).findFirst().orElseThrow().massMg();
            contact.wet(grid.food);
            contact.drain(grid.food,liquid.token(),1-after/(double)before);
            clumps+=legacy?consolidateLegacy(grid,base.token(),contact.pores(),(before-after)/(double)max(1,dry),session.variation())
                :consolidate(grid,base.token(),contact.pores(),(before-after)/(double)max(1,dry),session.variation(),Flow517.viscosity(liquid));
            taken+=before-after;remaining=after;
            if(remaining<10)break;
        }
        if(taken==0||grid==null)return "";
        var wetted=grid.model();model.blocks.clear();model.blocks.addAll(wetted.blocks);
        return "粉に吸水 · "+taken/1000.+" g"+(clumps>0?" · ダマ "+clumps+"か所":"");
    }

    private static final int[][] FACES6={{1,0,0},{-1,0,0},{0,0,1},{0,0,-1},{0,1,0},{0,-1,0}};

    private static int faceCell(int x0,int y0,int z0,int[] direction,int distance){
        int a=x0+direction[0]*distance,b=y0+direction[1]*distance,c=z0+direction[2]*distance;
        return a<0||a>=N||b<FLOOR||b>=N||c<0||c>=N?-1:at(a,b,c);
    }

    private static boolean stick(Block[] cells,int i,String token,double chance,long variation,BitSet stuck){
        if(i<0||stuck.get(i))return false;
        var cell=cells[i];
        if(cell==null||!token.equals(cell.token()))return false;
        if((mix(variation^token.hashCode(),i%1024,i/1024)&1023)>=chance*1024)return false;
        cells[i]=new Block("powder_clump",59,0,0,0,1,1,1,token,false);
        stuck.set(i);
        return true;
    }

    private static int consolidateLegacy(ServingGrid grid,String token,BitSet pores,double dose,long variation){
        int made=0;
        boolean centerUsed=false;
        int radius=dose>.08?2:1;
        for(int pore=pores.nextSetBit(0);pore>=0;pore=pores.nextSetBit(pore+1)){
            boolean center=(mix(variation,x(pore),z(pore))&3)==0||!centerUsed;
            if(!center)continue;
            centerUsed=true;made++;
            double strength=clamp(.42+dose*4,.45,.95);
            for(int dy=-1;dy<=1;dy++)for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++){
                int a=x(pore)+dx,b=y(pore)+dy,c=z(pore)+dz;
                if(a<0||a>=N||b<FLOOR||b>=N||c<0||c>=N)continue;
                int distance=max(max(abs(dx),abs(dz)),abs(dy));
                double chance=distance==0?1:strength-distance*.24+((mix(variation,a+c,b)&7)-3)*.035;
                if((mix(variation^token.hashCode(),a+32*c,b)&1023)>=chance*1024)continue;
                int i=at(a,b,c);var cell=grid.food[i];
                if(cell==null||!token.equals(cell.token()))continue;
                grid.food[i]=new Block("powder_clump",59,0,0,0,1,1,1,token,false);
            }
        }
        return made;
    }

    /** Convert connected face-neighbourhoods around wet pores; dry powder outside them stays loose. */
    static int consolidate(ServingGrid grid,String token,BitSet pores,double dose,long variation,double tack){
        var order=new ArrayList<Integer>();
        for(int pore=pores.nextSetBit(0);pore>=0;pore=pores.nextSetBit(pore+1))order.add(pore);
        if(order.isEmpty())return 0;
        long seed=variation^token.hashCode();
        order.sort(Comparator.comparingInt(i->mix(seed,i%1024,i/1024)));
        int radius=dose>.08||tack>.55?2:1;
        int wanted=clamp((int)round(order.size()/(dose>.08?7.:12.)),1,6);
        double strength=clamp(.42+dose*4+tack*.25,.45,.95);
        var fresh=new ArrayList<Integer>();
        for(int pore:order){
            var cell=grid.food[pore];
            if(cell!=null&&token.equals(cell.token())&&!"powder_clump".equals(cell.name()))fresh.add(pore);
        }
        var candidates=fresh.isEmpty()?order:fresh;
        var chosen=new ArrayList<Integer>();
        for(int pore:candidates){
            boolean clear=true;
            for(int other:chosen)if(max(max(abs(x(pore)-x(other)),abs(z(pore)-z(other))),abs(y(pore)-y(other)))<radius*2+1){clear=false;break;}
            if(clear)chosen.add(pore);
            if(chosen.size()>=wanted)break;
        }
        if(chosen.isEmpty())chosen.add(candidates.getFirst());
        int made=0;
        for(int pore:chosen){
            var cell=grid.food[pore];
            if(cell==null||!token.equals(cell.token()))continue;
            var stuck=new BitSet();
            if("powder_clump".equals(cell.name()))stuck.set(pore);
            else{
                grid.food[pore]=new Block("powder_clump",59,0,0,0,1,1,1,token,false);
                stuck.set(pore);made++;
            }
            for(var direction:FACES6)
                stick(grid.food,faceCell(x(pore),y(pore),z(pore),direction,1),token,strength,seed,stuck);
            if(radius>1)for(var direction:FACES6){
                int near=faceCell(x(pore),y(pore),z(pore),direction,1);
                if(near>=0&&stuck.get(near))
                    stick(grid.food,faceCell(x(pore),y(pore),z(pore),direction,2),token,strength-.28,seed,stuck);
            }
        }
        return made;
    }
}
