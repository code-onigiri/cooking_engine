package cooking.engine;

import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

final class Fiber569 {
    static void apply(Craft59 g,boolean across){
        g.syntax(1,1,1,1);
        int force=g.number(0,1,100);
        String id=g.ids.getFirst();
        var part=g.part(id);
        String family=CookingEngine.family(part.inputs().isEmpty()?part.product():part.inputs().getFirst());
        boolean fish=family.equals("fish");
        check(!part.main()&&(fish||family.equals("meat")),"肉か魚の身を選んでください");
        var s=g.shape(id);
        // Along the grain opens long strips. Cross-grain tension breaks fewer, shorter sections.
        boolean splitX=across==(s.w()>=s.d());
        int cuts=2+(int)((force-1)*(1+.5*Matter554.cooked(part))/(fish?50:across?32:18));
        int cols=fish||splitX?min(s.w(),cuts):1;
        int rows=fish||!splitX?min(s.d(),cuts):1;
        int[] counts=new int[cols*rows];
        int[] source=new int[s.volume()];
        int n=0;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            source[n++]=i;
            counts[group(s,i,cols,rows)]++;
        }
        // Uneven edges and skin make equal fractions inaccurate; portion by actual voxel count.
        String[] tokens=new String[counts.length];
        String plate=g.session.snapshot().station().name(),tray=null;
        int remaining=s.volume();
        for(int k=counts.length-1;k>=0;k--){
            int count=counts[k];
            if(count==0)continue;
            if(count==remaining){tokens[k]=id;break;}
            if(tray==null)tray=g.temp("fiber");
            g.session.use(plate);g.session.portion(id,tray,count/(double)remaining);
            String child=g.session.use(tray).parts().getFirst().token();
            g.session.use(plate);g.session.move(tray,child);
            g.children.put(child,id);tokens[k]=child;remaining-=count;
        }
        check(!g.children.isEmpty(),"これ以上細かくほぐせません");
        Block[] pieces=new Block[n];
        for(int j=0;j<n;j++){
            pieces[j]=g.cells[source[j]];
            g.cells[source[j]]=null;
        }
        Block[] colors=new Block[tokens.length];
        for(int j=0;j<n;j++){
            int i=source[j],k=group(s,i,cols,rows);
            Block b=pieces[j];
            if(colors[k]==null||colors[k].tile()!=b.tile()||!colors[k].name().equals(b.name()))
                colors[k]=pixel(b,tokens[k]);
            int dx=k%cols-cols/2,dz=k/cols-rows/2;
            if(!fish){
                int stagger=(k%3)-1;
                if(splitX)dz=stagger;else dx=stagger;
            }
            g.put(x(i)+dx,y(i),z(i)+dz,colors[k]);
        }
        g.effect=(fish?"魚の身をほぐした":across?"繊維を断って裂いた":"繊維に沿って裂いた")+": "+id+" / "+String.join(" / ",g.children.keySet());
    }

    private static int group(Shape s,int i,int cols,int rows){
        return (z(i)-s.z())*rows/s.d()*cols+(x(i)-s.x())*cols/s.w();
    }
}
