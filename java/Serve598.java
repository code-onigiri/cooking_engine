package cooking.engine;

import java.util.*;
import cooking.engine.CookingEngine.Part;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Lower the heavier pieces first, then distribute finite liquid parcels over exposed faces. */
final class Serve598 {
    private record Portion(Part part,Shape shape,int[] positions,Block[] food) {}

    static void apply(Craft59 g){
        g.syntax(1,64,0,0);
        var solids=new ArrayList<Portion>();var fluids=new ArrayList<Portion>();
        var liquids=new HashSet<String>();
        for(var part:g.session.snapshot().parts())
            if(Liquids511.liquid(part)&&part.coreSet()<.65)liquids.add(part.token());
        for(String id:g.ids){
            check(!g.grid.pierced(id),"串から外してから盛り付けてください");
            var p=g.part(id);var s=g.shape(id);
            var piece=new Portion(p,s,new int[s.volume()],new Block[s.volume()]);
            int n=0;
            for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
                piece.positions[n]=i;piece.food[n++]=g.cells[i];g.cells[i]=null;
            }
            (liquids.contains(id)?fluids:solids).add(piece);
        }
        solids.sort(Comparator.comparingLong((Portion a)->a.part.massMg()).reversed());
        int[] top=new int[1024];
        for(int c=0;c<1024;c++)if(g.ware.contains(x(c),z(c)))top[c]=g.top(x(c),z(c));
        int stacked=0,coated=0,total=0;
        for(var piece:solids)if(lower(g,piece,top,liquids))stacked++;
        var adhesion=new HashMap<String,Double>();
        for(String id:liquids)adhesion.put(id,0.);
        for(var piece:fluids){
            coated+=pour(g,piece,top,adhesion);total+=piece.food.length;
        }
        g.effect="盛り付け · 重なり "+stacked+"点"+(total==0?"":" · 付着 "+round(100.*coated/total)+"% / 液だまり "+(total-coated)+"マス");
    }

    private static boolean lower(Craft59 g,Portion a,int[] top,Set<String> liquids){
        var s=a.shape;
        int[] bottom=new int[s.w()*s.d()];int n=0;
        double cx=0,cz=0;
        // Input is in ascending height order; only the lowest face of each column can land.
        var seen=new BitSet(1024);
        double[] angles=new double[4*bottom.length];
        for(int i:a.positions){
            cx+=x(i)+.5;cz+=z(i)+.5;
            if(!seen.get(i%1024)){seen.set(i%1024);bottom[n++]=i;}
        }
        cx/=s.volume();cz/=s.volume();
        double best=Double.POSITIVE_INFINITY;int shift=0;boolean stacked=false;
        // Try the cook's position first. Search the whole dish only if it cannot balance.
        int width=33-s.w(),original=s.x()+width*s.z();
        outer:for(int candidate=-1;candidate<width*(33-s.d());candidate++){
            if(candidate==original)continue;
            int dx=candidate<0?0:candidate%width-s.x(),dz=candidate<0?0:candidate/width-s.z();
            int offset=dx+32*dz,base=3;
            for(int j=0;j<n;j++){
                int i=bottom[j],h=top[i%1024+offset];
                if(h==0||h>3&&liquids.contains(g.cells[i%1024+offset+1024*(h-1)].token()))continue outer;
                base=max(base,h-y(i)+s.y());
            }
            if(base+s.h()>32)continue;
            int count=0,l=32,r=0,f=32,b=0;boolean onFood=false;
            for(int j=0;j<n;j++){
                int i=bottom[j],h=top[i%1024+offset];
                if(h!=base+y(i)-s.y())continue;
                count++;onFood|=h>3;
                l=min(l,x(i));r=max(r,x(i)+1);f=min(f,z(i));b=max(b,z(i)+1);
            }
            if(cx<=l||cx>=r||cz<=f||cz>=b)continue;
            // Prefer a modest stagger over a tower, but never trade away the support footprint.
            double u=cx+dx-16-(onFood?s.w()*.18:0),v=cz+dz-16;
            double score=u*u+v*v+2*(base-3)+8*(1.-count/(double)n);
            if(score>=best)continue;
            // A diagonal ledge can pass both axis checks but miss the centre of mass.
            // Contact corners surround the projection iff no angular gap exceeds half a turn.
            int k=0;
            for(int j=0;j<n;j++){
                int i=bottom[j];
                if(top[i%1024+offset]!=base+y(i)-s.y())continue;
                for(int aX=x(i);aX<=x(i)+1;aX++)for(int aZ=z(i);aZ<=z(i)+1;aZ++)
                    if(aX!=cx||aZ!=cz)angles[k++]=atan2(aZ-cz,aX-cx);
            }
            Arrays.sort(angles,0,k);
            if(angles[k-1]-angles[0]<=PI)continue;
            for(int j=1;j<k;j++)if(angles[j]-angles[j-1]>=PI)continue outer;
            best=score;shift=offset+1024*(base-s.y());stacked=onFood;
            if(candidate<0)break;
        }
        if(!Double.isFinite(best))return lowerPieces(g,a,top,liquids);
        for(int j=0;j<a.positions.length;j++){
            int i=a.positions[j]+shift;g.cells[i]=a.food[j];top[i%1024]=y(i)+1;
        }
        return stacked;
    }

    // Stirring can leave one ingredient in several disconnected pieces. They need not balance as a single slab.
    private static boolean lowerPieces(Craft59 g,Portion a,int[] top,Set<String> liquids){
        var left=new BitSet();
        for(int i:a.positions)left.set(i);
        int[] queue=new int[a.positions.length];
        boolean stacked=false;
        for(int first=left.nextSetBit(0);first>=0;first=left.nextSetBit(first+1)){
            int n=1,l=32,r=0,f=32,b=0,high=0;
            queue[0]=first;left.clear(first);
            for(int j=0;j<n;j++){
                int i=queue[j];
                l=min(l,x(i));r=max(r,x(i));f=min(f,z(i));b=max(b,z(i));high=max(high,y(i));
                for(int d:Coat549.FACES)if(!Coat549.edge(i,d)&&left.get(i+d)){
                    queue[n++]=i+d;left.clear(i+d);
                }
            }
            check(n<a.positions.length,"安定して載せられる場所がありません。器を広げてください");
            int[] positions=Arrays.copyOf(queue,n);
            Arrays.sort(positions);
            Block[] blocks=new Block[n];
            for(int j=0;j<n;j++)blocks[j]=a.food[Arrays.binarySearch(a.positions,positions[j])];
            var shape=new Shape(l,y(first),f,r-l+1,high-y(first)+1,b-f+1,n,blocks[0]);
            stacked|=lower(g,new Portion(a.part,shape,positions,blocks),top,liquids);
        }
        return stacked;
    }

    private record Face(int cell,double head,boolean coat) {}
    private static int pour(Craft59 g,Portion a,int[] top,Map<String,Double> adhesion){
        double viscosity=g.phase.viscosity(a.part);
        int rim=3+g.ware.depth,coated=0;
        var free=new PriorityQueue<>(Comparator.comparingDouble(Face::head).thenComparingInt(Face::cell));
        for(int c=0;c<1024;c++){
            int h=top[c];if(h==0||h>=32)continue;
            var below=g.cells[c+1024*(h-1)];
            double grip=below==null?0:adhesion.computeIfAbsent(below.token(),id->.5+.5*Material58.adhesion(g.part(id)));
            boolean coat=grip>0&&viscosity*grip>.14;
            if(h>=rim&&!coat)continue;
            double dx=x(c)-15.5,dz=z(c)-15.5;
            double head=(h-3)*(1-viscosity*grip)-6*viscosity*grip+(.001+.055*viscosity*viscosity)*(dx*dx+dz*dz);
            free.add(new Face(c+1024*h,head,coat));
        }
        for(Block parcel:a.food){
            check(!free.isEmpty(),"液体が器からあふれます。深い器を使ってください");
            var face=free.remove();int i=face.cell;
            if(face.coat)coated++;
            g.cells[i]=parcel;top[i%1024]=y(i)+1;
            if(y(i)+1<rim)free.add(new Face(i+1024,face.head+1+(face.coat?6*viscosity:0),false));
        }
        return coated;
    }
}
