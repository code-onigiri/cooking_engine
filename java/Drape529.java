package cooking.engine;

import java.util.*;
import static java.lang.Math.*;
import static cooking.engine.Craft59.check;

/** Drape a thin sheet over the food already on the plate. */
final class Drape529 {
    private Drape529() {}
    private static final int[] SIDES={-1,1,-32,32};

    static void apply(Craft59 g) {
        String id=g.ids.getFirst();
        g.syntax(1,1,2,3);
        boolean slice=g.args[0].equals("slice");
        check(slice||g.args[0].equals("leaf")&&g.args.length==2,"drape TOKEN leaf WIDTH | slice WIDTH [DEPTH]");
        int width=g.number(1,5,22);
        var shape=g.shape(id);
        g.clear(id);
        boolean hot=g.part(id).tempC()>=55;
        int spread=hot?max(3,(int)round(width*.82)):width;
        int depth=g.args.length==3?g.number(2,2,22):clamp((int)round(spread*(slice?.45:.76)),3,22);
        int cx=shape.cx(),cz=shape.cz();
        record Site(int i,double rank,int fold) {}
        var sites=new ArrayList<Site>();
        int[] bed=new int[1024];
        int peak=0;
        for(int z=4;z<28;z++)for(int x=2;x<30;x++){
            if(!g.ware.contains(x,z))continue;
            double rank;
            int fold=0;
            if(slice){
                int u=abs(2*(x-cx+spread/2)+1-spread),v=abs(2*(z-cz+depth/2)+1-depth);
                if(u>=spread||v>=depth||depth>=4&&u==spread-1&&v==depth-1)continue;
                rank=u/(double)spread+v/(double)depth;
            }else{
                double dx=(x-cx)/(spread/2.0),dz=(z-cz-1.5*sin(dx*3))/(depth/2.0);
                double edge=dx*dx+dz*dz;
                double wrinkle=sin(x*.83+z*.37)*.12+cos(z*.71-x*.23)*.09;
                if(edge+wrinkle+sin(x*.31+z*.57)*.08>1)continue;
                rank=edge+sin(x*1.71+z*.93)*.035+cos(z*1.13-x*.41)*.025;
                fold=(int)round(abs(sin(x*.61+z*.47))*(hot?3:2));
            }
            int i=x+32*z,y=g.top(x,z);
            if(y==32)continue;
            bed[i]=y;
            peak=max(peak,y);
            sites.add(new Site(i,rank,fold));
        }
        check(!sites.isEmpty(),"No room to drape on the plate");
        // Bridge hollows along both axes. A softened sheet can turn down a steeper edge.
        int bend=hot?2:1;
        for(var s:sites){
            int i=s.i();
            bed[i]=max(bed[i],max(bed[i-1],bed[i-32])-bend);
        }
        for(var s:sites.reversed()){
            int i=s.i();
            bed[i]=max(bed[i],max(bed[i+1],bed[i+32])-bend);
        }
        sites.sort(Comparator.comparingDouble(Site::rank));
        var material=Craft59.pixel(shape.material(),id);
        int remaining=shape.volume();
        int[] next=new int[1024];
        // Start on a real support. Grow only through shared faces, paying for the
        // vertical seam on the lower side of each bend out of the sheet itself.
        boolean grew;
        do{
            grew=false;
            for(var s:sites){
                int i=s.i();
                if(next[i]!=0)continue;
                int low=bed[i],high=low,join=remaining==shape.volume()&&low==peak?low:0;
                for(int d:SIDES){
                    high=max(high,bed[i+d]);
                    if(next[i+d]!=0)join=max(low,bed[i+d]);
                }
                if(join==0)continue;
                for(int y=join;y>=low;y--){
                    g.put(i%32,y,i/32,material);
                    if(--remaining==0)break;
                }
                for(int y=join+1;y<=high&&remaining>0;y++){
                    g.put(i%32,y,i/32,material);remaining--;
                }
                if(remaining==0)break;
                next[i]=high+1;
                grew=true;
            }
        }while(grew&&remaining>0);
        // Thicken the connected sheet, leaving ridges along the leaf folds.
        for(int pass=1;remaining>0&&pass<=32;pass++)for(var s:sites){
            int i=s.i();
            if(next[i]==0||next[i]>=32||pass<=s.fold())continue;
            g.put(i%32,next[i]++,i/32,material);
            if(--remaining==0)break;
        }
        check(remaining==0,"Not enough room to preserve draped ingredient mass");
        g.effect=(slice?"薄切りを具に沿わせた":"葉をふんわり広げた")+(hot?" · 熱で縮みしんなり":"");
    }
}
