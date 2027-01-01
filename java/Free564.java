package cooking.engine;

import java.util.BitSet;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Gravity lowers the free surface; liquid contacts reduce exposed surface area. */
final class Free564 {
    private Free564() {}
    private static final int[] SIDE={1,32,-1,-32};

    static void apply(Craft59 g){
        g.syntax(1,1,1,1);
        String id=g.ids.getFirst();int seconds=g.number(0,1,600);
        var p=g.part(id);
        var material=g.shape(id).material();
        String name=material.name();
        check(p.tempC()>=0&&(Liquids511.liquid(p)||p.product().equals("juice")||name.equals("juices")||name.equals("condensate")),
            "凍っていない液体・肉汁・ソースを選んでください");
        if(Material58.role(p,"egg")&&!name.equals("yolk"))
            throw new IllegalArgumentException("全卵は先に膜を破り、流れ出た黄身を選択してください");
        check(!name.equals("yolk")||p.coreSet()<.82,"固まった黄身は流れません");
        var flow=g.phase.flow(p,material);
        double viscosity=flow.viscosity();
        spread(g,id,seconds,viscosity,flow.tension());
        g.session.waitSeconds(seconds);
        var surface=new BitSet(1024);
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id))surface.set(i%1024);
        g.effect="液だまり · "+seconds+"秒 / 粘度 "+round(100*viscosity)+" / 底面積 "+surface.cardinality()+"マス";
    }

    private static int fall(Craft59 g,int i){
        while(i>=4096&&g.cells[i-1024]==null)i-=1024;
        return i;
    }

    static int bonds(Craft59 g,int i,String id){
        int n=g.is(i-1024,id)?1:0;
        for(int d:SIDE)if(g.is(i+d,id))n++;
        return n;
    }

    /** Geometry only: the caller owns time and portion accounting. */
    static void spread(Craft59 g,String id,int seconds,double viscosity){
        spread(g,id,seconds,viscosity,Phase586.tension(g.part(id)));
    }

    private static void spread(Craft59 g,String id,int seconds,double viscosity,double tension){
        var cells=g.cells;
        for(int i=4096;i<cells.length;i++)if(g.is(i,id)){
            int dest=fall(g,i);
            if(dest!=i){cells[dest]=cells[i];cells[i]=null;}
        }
        int steps=max(1,(int)round(seconds*2/(1+15*viscosity*viscosity)));
        double yieldStress=.65*viscosity*viscosity;
        var moved=new BitSet(cells.length);
        int[] queue=new int[1024],seen=new int[1024];int stamp=0;
        for(int tick=0;tick<steps;tick++){
            moved.clear();
            for(int index=cells.length-1;index>=3072;index--){
                int i=index^((tick&1)==0?0:1023);
                if(!g.is(i,id)||moved.get(i)||i+1024<cells.length&&cells[i+1024]!=null)continue;
                int old=bonds(g,i,id),best=i;double gain=0;
                var parcel=cells[i];cells[i]=null;
                // Pressure can travel over an already wet terrace, but not through a dry wall.
                queue[0]=i;seen[i%1024]=++stamp;
                int end=1;
                for(int head=0;head<end;head++){
                    int c=queue[head];
                    for(int k=0;k<4;k++){
                        int j=c+SIDE[(k+tick)&3];
                        if(seen[j%1024]==stamp||cells[j]!=null||!g.ware.contains(x(j),z(j)))continue;
                        seen[j%1024]=stamp;
                        int dest=fall(g,j);
                        if(dest==j&&g.is(j-1024,id)&&g.is(i-1024,id))queue[end++]=j;
                        if(dest==j&&head!=0)continue;
                        double score=y(i)-y(dest)+tension*(bonds(g,dest,id)-old)-yieldStress;
                        if(score>gain){gain=score;best=dest;}
                    }
                    if(best!=i&&y(best)<y(i))break;
                }
                cells[best]=parcel;
                if(best!=i)moved.set(best);
            }
            if(moved.isEmpty())break;
        }
    }
}
