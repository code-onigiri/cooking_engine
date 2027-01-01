package cooking.engine;

import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** A contained liquid is either a core within a portion or a separately wrapped filling. */
final class Membrane561 {
    static void apply(Craft59 g){
        g.syntax(1,2,1,1);
        String skin=g.ids.getFirst();int seconds=g.number(0,1,600);
        if(g.ids.size()==1)check(openCore(g,skin,seconds),"流れる中心がありません。黄身が固まる前に開いてください");
        else check(openShell(g,skin,g.ids.getLast(),seconds),"皮に包まれた液体と出口の空きが必要です");
        g.session.waitSeconds(seconds);
    }

    static boolean openCore(Craft59 g,String id,int seconds){
        var p=g.part(id);
        if(!Egg5229.whole(p)||Egg5229.yolkSet(p)||p.massMg()<10)return false;
        int count=0,white=0;
        for(var b:g.cells)if(b!=null&&id.equals(b.token())){
            if(b.tile()==24)count++;
            else if(b.tile()==23||b.tile()==56)white++;
        }
        if(count==0||white==0)return false;
        String plate=g.session.snapshot().station().name(),tray=g.temp("core");
        g.session.use(plate);g.session.portion(id,tray,clamp(count/(double)(count+white),.1,.34));
        String liquid=g.session.use(tray).parts().getFirst().token();
        g.session.use(plate);g.session.move(tray,liquid);
        g.children.put(liquid,id);
        var yolk=new CurryModel.Block("yolk",24,0,0,0,1,1,1,liquid);
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)&&g.cells[i].tile()==24)g.cells[i]=yolk;
        Free564.spread(g,liquid,seconds,.16+.66*p.coreSet());
        g.effect="膜が破れて黄身が流れ出た · "+liquid;
        return true;
    }

    static boolean openShell(Craft59 g,String skin,String liquid,int seconds){
        var p=g.part(liquid);
        check(Liquids511.liquid(p)&&!Liquids511.liquid(g.part(skin)),"外皮、液体の具の順に選択してください");
        var s=g.shape(liquid);
        int outlet=-1,step=0;
        for(int y=s.y();y<s.y()+s.h()&&outlet<0;y++)for(int d:new int[]{32,1,-32,-1}){
            int i=at(s.cx(),y,s.cz());
            if(!g.is(i,liquid))continue;
            while(g.is(i+d,liquid))i+=d;
            if(!g.is(i+d,skin))continue;
            int j=i+d;while(g.is(j,skin))j+=d;
            if(!g.ware.contains(x(j),z(j))||g.top(x(j),z(j))>y)continue;
            outlet=i;step=d;break;
        }
        if(outlet<0||!g.is(at(s.cx(),s.y()-1,s.cz()),skin))return false;
        int end=outlet+step;
        while(g.is(end,skin)){
            g.put(x(end),g.top(x(end),z(end)),z(end),g.cells[end]);g.cells[end]=null;end+=step;
        }
        // Drain the exposed channel, leaving the rest inside until it can reach the opening.
        for(int j=end;j!=outlet&&g.is(outlet,liquid);j-=step){
            int source=outlet;while(g.is(source+1024,liquid))source+=1024;
            int y=y(j);while(y>3&&g.cells[at(x(j),y-1,z(j))]==null)y--;
            g.put(x(j),y,z(j),g.cells[source]);g.cells[source]=null;
        }
        double viscosity=g.phase.viscosity(p);
        int drain=min(s.volume()/2,(int)ceil(seconds*(1-.85*viscosity)));
        // Pressure feeds the outlet from the highest layer, independently of where the roof rests.
        for(int i=g.cells.length-1;i>=3072&&drain>0;i--){
            if(!g.is(i,liquid)||y(i)<s.y()||g.is(i+1024,liquid))continue;
            int level=g.top(x(end),z(end));
            if(level>=32||level>y(outlet)+2)break;
            if(i==at(x(end),level-1,z(end)))continue;
            g.put(x(end),level,z(end),g.cells[i]);g.cells[i]=null;drain--;
            if(level>3)Free564.spread(g,liquid,1,viscosity);
        }
        Free564.spread(g,liquid,seconds,viscosity);
        g.effect="皮が開いて中身が流れ出た · "+liquid;
        return true;
    }
}
