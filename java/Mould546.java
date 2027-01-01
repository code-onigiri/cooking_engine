package cooking.engine;

import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Shape a base and its fillings in a common mould. */
final class Mould546 {
    static void apply(Craft59 g){
        g.syntax(2,16,3,3);
        String style=g.args[0];
        boolean boat=style.equals("boat"),cup=style.equals("cup"),sealed=style.equals("sealed");
        check(boat||cup||sealed||style.equals("tart"),"mould BASE,FILLINGS boat|cup|sealed|tart WIDTH DEPTH");
        int w=g.number(1,7,24),d=g.number(2,7,24);
        var base=g.shape(g.ids.getFirst());
        var filling=g.ids.stream().skip(1).map(g::shape).toList();
        for(String id:g.ids)g.clear(id);
        var inside=new java.util.BitSet();
        for(int j=0;j<d;j++)for(int i=0;i<w;i++){
            double u=abs((2.*i+1-w)/w),v=abs((2.*j+1-d)/d);
            double dist=boat?u*u+v:sealed?max(u,v):u*u+v*v;
            if(dist>1)continue;
            int x=base.cx()-w/2+i,z=base.cz()-d/2+j;
            int y=g.top(x,z);
            boolean edge=dist>(sealed?.70:boat?.71:.66);
            int h=cup?max(5,w/2):sealed?1+(int)round(4*max(0,1-1.45*(u*u+v*v))):boat?3:4;
            if(sealed&&edge)h=1+((i+j)&1);
            if(!sealed&&edge&&(!boat||u>.65))h++;
            for(int k=0;k<h;k++){
                g.put(x,y+k,z,base.material());
                if(k>0&&!edge&&(!sealed||k<h-1))inside.set(at(x,y+k,z));
            }
        }
        // Decide the entire boundary before replacing any skin with filling.
        for(int i=inside.nextSetBit(0);i>=0;i=inside.nextSetBit(i+1))
            if(!g.insideSkin(i,base.material(),sealed))inside.clear(i);
        int count=inside.cardinality();
        check(count>=filling.size(),"具が入る大きさにしてください");
        int n=0;
        for(int i=inside.nextSetBit(0);i>=0;i=inside.nextSetBit(i+1)){
            int patch=(x(i)/2*31+z(i)/2)*31+y(i);
            int index=sealed?n*filling.size()/count:n<filling.size()?n:(patch*0x9e3779b9>>>16)%filling.size();
            g.cells[i]=filling.get(index).material();
            n++;
        }
        g.effect="縁を整えて具を詰めた";
    }
}
