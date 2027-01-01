package cooking.engine;

import java.util.BitSet;
import static java.lang.Math.*;
import static cooking.engine.Craft59.*;

final class Fracture554 {
    static void apply(Craft59 g){
        g.syntax(1,1,1,1);
        String id=g.ids.getFirst();
        var p=g.part(id);
        check(!Liquids511.liquid(p),"固形の食材を選んでください");
        int force=g.number(0,1,100);
        var body=Body525.of(p);
        double stress=force*.01*body.brittleness()*(1-body.elasticity());
        double ratio=stress/(.08+Matter554.of(p).tensile());
        if(ratio<.5){g.effect="衝撃を吸収した";return;}
        g.session.execute("thin "+id+" 1 "+min(.65,.25*ratio));
        var s=g.shape(id);
        boolean across=s.w()>=s.d();
        int length=max(s.w(),s.d());
        if(ratio<1||length<2){
            var crack=new CurryModel.Block("crack",57,0,0,0,1,1,1,id);
            int span=across?s.d():s.w();
            for(int j=0;j<max(1,span*3/4);j++){
                int offset=length>3?(j/2)%2:0;
                int x=across?s.cx()-offset:s.x()+j,z=across?s.z()+j:s.cz()-offset;
                if(!g.ware.contains(x,z))continue;
                int i=at(x,g.top(x,z)-1,z);
                if(g.is(i,id))g.cells[i]=crack;
            }
            g.effect="衝撃でひびが入った";return;
        }
        int count=min(length,min(8,2*(int)ratio));
        boolean crumble=count>=4&&min(s.w(),s.d())>=2;
        if(crumble)count=count>=8&&s.w()>=4?8:4;
        g.divide(count,crumble||across?"x":"z",crumble?"mince":"tear");
        // Open the fracture lines from the outside in, without displacing other food.
        int n=1;
        for(String child:g.children.keySet()){
            if(crumble)shift(g,child,n%(count/2)>=count/4?1:-1,n>=count/2?1:-1);
            else if(n==count-1)shift(g,child,across?1:0,across?0:1);
            n++;
        }
        shift(g,id,crumble||across?-1:0,crumble||!across?-1:0);
        g.effect=(crumble?"砕けた: ":"割れた: ")+id+" / "+String.join(" / ",g.children.keySet());
    }

    private static void shift(Craft59 g,String id,int dx,int dz){
        int step=dx+32*dz;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            if(!g.ware.contains(x(i)+dx,z(i)+dz)||g.cells[i+step]!=null&&!g.is(i+step,id))return;
        }
        for(int i=step>0?g.cells.length-1:3072;i>=3072&&i<g.cells.length;i+=step>0?-1:1)if(g.is(i,id)){
            g.cells[i+step]=g.cells[i];g.cells[i]=null;
        }
    }

    static boolean bend(Craft59 g,String id,int seconds){
        var p=g.part(id);
        var body=Body525.of(p);
        if(p.main()||body.brittleness()<.55||body.elasticity()>=.5)return false;
        var s=g.shape(id);
        int left=32,right=-1,front=32,back=-1;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)&&(y(i)==3||g.cells[i-1024]!=null&&!g.is(i-1024,id))){
            left=min(left,x(i));right=max(right,x(i));front=min(front,z(i));back=max(back,z(i));
        }
        if(right<0)return false;
        int xSpan=max(left-s.x(),s.x()+s.w()-1-right),zSpan=max(front-s.z(),s.z()+s.d()-1-back);
        boolean across=xSpan>=zSpan;
        // Cantilever root stress scales with distributed weight times span² / thickness².
        double load=p.massMg()/(1000.*s.volume()*s.h())*body.brittleness()*-expm1(-seconds/25.);
        double resistance=12*(.08+Matter554.of(p).tensile());
        int remaining=s.volume();
        for(int side=-1;side<=1;side+=2){
            int edge=across?(side<0?left:right):(side<0?front:back);
            int start=across?s.x():s.z();
            int span=side<0?edge-start:start+(across?s.w():s.d())-1-edge;
            if(load*span*span<resistance)continue;
            var end=new BitSet();
            int drop=32;
            for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)&&side*((across?x(i):z(i))-edge)>0){
                end.set(i);
                if(g.is(i-1024,id))continue;
                int d=0;
                while(d<drop&&y(i)-d>3&&g.cells[i-1024*(d+1)]==null)d++;
                drop=d;
            }
            int volume=end.cardinality();
            String plate=g.session.snapshot().station().name(),tray=g.temp("fracture");
            g.session.use(plate);g.session.portion(id,tray,volume/(double)remaining);
            String child=g.session.use(tray).parts().getFirst().token();
            g.session.use(plate);g.session.move(tray,child);
            g.children.put(child,id);
            for(int i=end.nextSetBit(0);i>=0;i=end.nextSetBit(i+1)){
                g.cells[i-1024*drop]=pixel(g.cells[i],child);g.cells[i]=null;
            }
            remaining-=volume;
        }
        if(remaining==s.volume())return false;
        g.session.waitSeconds(seconds);
        g.effect="自重でひびが入り、端が割れ落ちた: "+String.join(" / ",g.children.keySet());
        return true;
    }
}
