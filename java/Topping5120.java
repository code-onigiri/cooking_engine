package cooking.engine;

import java.util.*;
import static java.lang.Math.*;
import static cooking.engine.Craft59.*;

/** Drop pinches on exposed cells of the selected support, not its bounding rectangle. */
final class Topping5120 {
    private record Site(int cell,double score){}
    private static final int[] NEIGHBORS={1,32,-1,-32};

    static void heap(Craft59 g){
        g.syntax(1,64,2,2);
        int height=g.number(0,2,12),bias=g.number(1,-100,100);
        var selected=new HashSet<>(g.ids);
        double adhesion=0,mass=0;
        for(String id:g.ids){
            var part=g.part(id);
            check(!Liquids511.liquid(part),"液体は山盛りにできません");
            check(!g.grid.pierced(id),"串から外してから盛ってください");
            adhesion+=Body525.of(part).adhesion()*part.massMg();
            mass+=part.massMg();
        }
        var grains=new ArrayList<CurryModel.Block>();
        double cx=0,cz=0;
        for(int i=3072;i<g.cells.length;i++){
            var block=g.cells[i];
            if(block==null||!selected.contains(block.token()))continue;
            var above=i+1024<g.cells.length?g.cells[i+1024]:null;
            check(above==null||selected.contains(above.token()),"上の食材も選んでください");
            grains.add(loosePixel(block));
            cx+=x(i);cz+=z(i);
            g.cells[i]=null;
        }
        int volume=grains.size();
        check(volume>0,"盛り付ける食材がありません");
        var rng=new SplittableRandom(g.session.variation()^selected.hashCode());
        // Fill a noisy cone from the bottom up. Penalized columns leave gaps at the fringe.
        double radius=sqrt(3.*volume/(PI*height));
        cx=cx/volume+bias*.05;
        cz/=volume;
        var sites=new PriorityQueue<>(Comparator.comparingDouble(Site::score).thenComparingInt(Site::cell));
        int[] bottom=new int[1024],level=new int[1024];
        for(int c=0;c<1024;c++){
            int a=x(c),b=z(c);
            if(!g.ware.contains(a,b))continue;
            int y=g.top(a,b);
            if(y==32)continue;
            bottom[c]=level[c]=y;
            double roughness=rng.nextDouble(-.85,.85)+(rng.nextInt(9)==0?height:0);
            sites.add(new Site(c,y+height*hypot(a-cx,b-cz)/radius+roughness));
        }
        for(int i=0;i<volume;i++){
            var site=sites.poll();
            check(site!=null,"器に収まりません");
            int c=site.cell();
            if(++level[c]<min(32,bottom[c]+height))sites.add(new Site(c,site.score()+1));
        }
        // Each slide lowers potential energy; only the deposited food can move.
        int slope=2+(int)round(adhesion/mass*2),slides=0;
        boolean moved;
        do{
            moved=false;
            for(int c=0;c<1024;c++){
                if(level[c]==bottom[c])continue;
                int dest=c,start=rng.nextInt(4);
                for(int j=0;j<4;j++){
                    int n=c+NEIGHBORS[(start+j)%4];
                    if(n<0||n>=1024||abs(x(n)-x(c))>1||bottom[n]==0)continue;
                    if(level[n]<level[dest]&&level[n]-bottom[n]<height)dest=n;
                }
                if(level[c]-level[dest]<=slope)continue;
                level[c]--;level[dest]++;
                slides++;moved=true;
            }
        }while(moved);
        for(int c=0;c<1024;c++)for(int y=bottom[c];y<level[c];y++){
            int k=rng.nextInt(grains.size());
            g.put(x(c),y,z(c),grains.get(k));
            var last=grains.removeLast();
            if(k<grains.size())grains.set(k,last);
        }
        g.effect=slides==0?"山盛りにした":"山盛りにした · 斜面が崩れた "+slides+" か所";
    }

    static void apply(Craft59 g){
        g.syntax(2,2,1,2);
        String id=g.ids.getFirst(),base=g.ids.getLast();
        check(!g.grid.pierced(id),"串から外してから載せてください");
        int bias=g.args.length==2?g.number(1,-100,100):0;
        int radius=switch(g.args[0]){
            case "sprinkle" -> 0;
            case "scatter" -> 1;
            case "tear" -> 2;
            default -> throw new IllegalArgumentException("top SOURCE,BASE sprinkle|scatter|tear [−100..100]");
        };
        var part=g.part(id);
        check(!Liquids511.liquid(part),"液体は「かける」を使ってください");
        var shape=g.shape(base);
        var material=g.shape(id).material();
        g.clear(id);
        var rng=new SplittableRandom(g.session.variation()^id.hashCode()^((long)base.hashCode()<<32));
        int[] height=new int[1024];
        long[] sites=new long[shape.w()*shape.d()];
        int count=0,space=0;
        for(int a=shape.x();a<shape.x()+shape.w();a++)for(int b=shape.z();b<shape.z()+shape.d();b++){
            if(!g.ware.contains(a,b))continue;
            int y=g.top(a,b),c=a+32*b;
            if(y==32||!g.is(at(a,y-1,b),base))continue;
            height[c]=y;space+=32-y;
            double offset=(a-shape.cx())/(double)shape.w();
            long priority=round(1e6*(rng.nextDouble()-bias*.018*offset));
            sites[count++]=(priority<<10)|c;
        }
        check(count>0,"載せる面が隠れています");
        Arrays.sort(sites,0,count);
        // A dusting represents a thinner layer than torn or diced food.
        int amount=max(1,(int)round(part.massMg()/(radius==0?300.:500.)));
        check(amount<=space,"具が多すぎます。広い面を選んでください");
        int placed=0;
        while(placed<amount){
            int start=placed;
            for(int k=0;k<count&&placed<amount;k++){
                int c=(int)sites[k]&1023;
                if(height[c]>=32||start==0&&g.is(c+1024*(height[c]-1),id))continue;
                for(int j=0;j<=radius*radius*3&&placed<amount;j++){
                    int a=x(c)+(j==0?0:rng.nextInt(-radius,radius+1));
                    int b=z(c)+(j==0?0:rng.nextInt(-radius,radius+1));
                    if(a<0||a>=32||b<0||b>=32)continue;
                    int site=a+32*b,y=height[site];
                    if(y==0||y==32||j>0&&abs(y-height[c])>2)continue;
                    if(start==0&&g.is(at(a,y-1,b),id))continue;
                    int layers=radius==2&&rng.nextBoolean()?2:1;
                    while(layers-->0&&height[site]<32&&placed<amount){
                        g.put(a,height[site]++,b,material);placed++;
                    }
                }
            }
        }
        g.effect=switch(radius){case 0->"振りかけた";case 1->"散らした";default->"ちぎって載せた";};
    }
}
