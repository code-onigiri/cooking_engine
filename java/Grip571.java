package cooking.engine;

import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Force is applied before travel. Only a successful grip moves the serving grid. */
final class Grip571 {
    static void apply(Craft59 g){
        g.syntax(1,1,3,3);
        String id=g.ids.getFirst(),tool=g.args[0];
        int force=g.number(1,1,100),height=g.number(2,1,12);
        boolean blade=tool.equals("spatula"),sticks=tool.equals("sticks");
        check(blade||sticks||tool.equals("tongs"),"Expected spatula, sticks or tongs");
        var p=g.part(id);
        var s=g.shape(id);
        var m=Matter554.of(p);
        boolean liquid=Liquids511.liquid(p)&&!(Material58.role(p,"egg")&&p.coreSet()>0);
        boolean crush=!blade&&force>=(sticks?45:55)+55*m.compression();
        double grip=blade?1.5:(sticks?.62:1)*(.4+m.friction());
        boolean slip=liquid||force*grip<6+p.massMg()/6000.;
        int rise=crush||slip?0:height;
        for(var b:Tools539.layout(g.source,id,tool,false).blocks)clearPath(g,id,b,blade?1:0,rise);
        if(crush){
            if(Membrane561.openCore(g,id,force/4))return;
            if(!Liquids511.liquid(p))for(var filling:g.session.snapshot().parts())
                if(Liquids511.liquid(filling)&&g.hasCells(filling.token())&&Membrane561.openShell(g,id,filling.token(),force/4)){
                    g.ruptured=true;
                    return;
                }
            if(!liquid){
                crush(g,id,s,force);
                g.effect="挟む力が強く、つぶれた · "+force;
                return;
            }
        }
        if(slip){g.effect="滑って皿に戻った · "+force;return;}
        int end=(s.y()+s.h())*1024;
        check(end+height*1024<=g.cells.length,"食材が範囲を超えます");
        for(int i=s.y()*1024;i<end;i++)if(g.is(i,id)&&!g.is(i+1024,id)){
            for(int j=i+1024;j<=i+height*1024;j+=1024){
                if(g.is(j,id))break;
                check(g.cells[j]==null,"持ち上げる経路に別の食材があります");
            }
        }
        for(int i=end-1;i>=s.y()*1024;i--)if(g.is(i,id)){
            g.cells[i+height*1024]=g.cells[i];g.cells[i]=null;
        }
        g.grid.supported=g.liftToken=id;
        g.grid.gripHeight=s.y()+height;
        g.liftTool=tool;
        g.effect=(blade?"すくい上げた":"つまみ上げた")+" · "+height+" セル";
    }

    // Sweep the entire path, including the jaws and handle, not just the destination.
    private static void clearPath(Craft59 g,String id,CurryModel.Block b,int start,int rise){
        if(start>rise)return;
        int top=b.y()+b.h()+rise;
        check(top<=32&&b.x()>=0&&b.x()+b.w()<=32&&b.z()>=0&&b.z()+b.d()<=32,"道具または食材が範囲を超えます");
        for(var other:g.source.blocks)if(!id.equals(other.token())&&other.y()<top&&other.y()+other.h()>b.y()+start
                &&other.x()<b.x()+b.w()&&other.x()+other.w()>b.x()&&other.z()<b.z()+b.d()&&other.z()+other.d()>b.z())
            throw new IllegalArgumentException("持ち上げる経路に障害物があります");
    }

    // Compact each continuous row between the jaws without bridging a gap or erasing a thin wall.
    private static void crush(Craft59 g,String id,Shape s,int force){
        for(int y=s.y();y<s.y()+s.h();y++)for(int z=s.z();z<s.z()+s.d();z++){
            int end=at(s.x()+s.w(),y,z);
            for(int i=at(s.x(),y,z);i<end;){
                if(!g.is(i,id)){i++;continue;}
                int first=i;
                while(i<end&&g.is(i,id))i++;
                int lost=(int)round((i-first-1)*force/160.);
                for(int n=0;n<lost;n++)g.cells[n%2==0?first+n/2:i-1-n/2]=null;
            }
        }
    }
}
