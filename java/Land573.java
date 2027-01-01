package cooking.engine;

import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

final class Land573 {
    private static final int[] SIDE={1,32,-1,-32};

    static void apply(Craft59 g){
        if(g.op.equals("lean")){
            g.syntax(1,1,2,2);
            int force=g.number(0,1,100),angle=g.number(1,0,359);
            Stress559.squeeze(g,force,angle);
            g.effect="斜め "+angle+"° · "+g.effect;
        }else{
            g.syntax(1,1,3,3);
            drop(g,g.ids.getFirst(),g.number(0,1,30),g.number(1,1,30),g.number(2,1,24));
        }
    }

    static void drop(Craft59 g,String id,int cx,int cz,int height){
        var s=g.shape(id);
        int[] target=new int[s.volume()];
        Block[] food=new Block[s.volume()];
        int count=0;
        // Lift before measuring clearance: the old footprint can overlap the new one.
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            int x=cx+x(i)-s.cx(),z=cz+z(i)-s.cz();
            check(g.ware.contains(x,z),"落とす位置が器の外です");
            target[count]=at(x,y(i)-s.y(),z);
            food[count++]=g.cells[i];g.cells[i]=null;
        }
        int base=3;
        for(int i:target)base=max(base,g.top(x(i),z(i))-y(i));
        for(int n=0;n<count;n++){
            int i=target[n]+=base*1024;
            g.put(x(i),y(i),z(i),food[n]);
        }

        var part=g.part(id);
        double impact=height*(1-Body525.of(part).hardness());
        int radius=(int)round(impact/5);
        // Compute the portion from the original white/yolk ratio, before stretching the white.
        boolean broken=height>=10+10*part.coreSet()&&Membrane561.openCore(g,id,height);
        // Only original contact cells feed the skirt. A yolk retains its membrane until rupture.
        if(radius>0)for(int i:target){
            if(!g.is(i,id)||g.cells[i].tile()==24||y(i)>3&&(g.cells[i-1024]==null||g.is(i-1024,id)))continue;
            for(int d:SIDE)for(int n=1;n<=radius;n++){
                int j=i+n*d;
                if(!g.ware.contains(x(j),z(j))||g.cells[j]!=null)break;
                g.cells[j]=g.cells[i];
            }
        }
        g.effect="高さ "+height+" から落下 · 広がり "+radius+" マス"+(broken?" · "+g.effect:"");
    }
}
