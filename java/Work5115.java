package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Move actual food cells. ServingGrid settles disconnected and newly unsupported pieces. */
final class Work5115 {
    static void apply(Craft59 g){
        g.syntax(1,64,3,4);
        String action=g.args[0];
        if(action.equals("tilt")){
            g.syntax(1,64,3,3);
            tilt(g);return;
        }
        boolean place=action.equals("place");
        check(place?g.args.length==4:action.equals("slide")&&g.args.length==3,
            "work TOKENS place X Z TURN | slide X Z | tilt DEGREES left|right|front|back");
        int tx=g.number(1,0,31),tz=g.number(2,0,31),turns=place?g.number(3,0,3):0;
        int left=32,front=32,right=0,back=0,count=0;
        for(String id:g.ids){
            check(!g.grid.pierced(id),"串から外してから移動してください");
            var s=g.shape(id);count+=s.volume();
            left=min(left,s.x());front=min(front,s.z());right=max(right,s.x()+s.w());back=max(back,s.z()+s.d());
        }
        int[] pos=new int[count];Block[] food=new Block[count];int n=0;
        var selected=new HashSet<>(g.ids);
        for(int i=3072;i<g.cells.length;i++)if(g.cells[i]!=null&&selected.contains(g.cells[i].token())){
            pos[n]=i;food[n++]=g.cells[i];g.cells[i]=null;
        }
        if(place){
            int w=right-left,d=back-front,dy=-32;
            for(int j=0;j<count;j++){
                int i=pos[j],u=x(i)-left,v=z(i)-front;
                int a=tx+switch(turns){case 1->d-1-v;case 2->w-1-u;case 3->v;default->u;}-((turns&1)==0?w:d)/2;
                int b=tz+switch(turns){case 1->u;case 2->d-1-v;case 3->w-1-u;default->v;}-((turns&1)==0?d:w)/2;
                dy=max(dy,g.top(a,b)-y(i));pos[j]=at(a,y(i),b);
            }
            for(int j=0;j<count;j++)g.put(x(pos[j]),y(pos[j])+dy,z(pos[j]),ServingGrid.orient(food[j],false,turns));
            for(String id:g.ids)g.cutSides.computeIfPresent(id,(key,mask)->ServingGrid.orient(mask,false,turns));
            g.effect="置いた · "+tx+","+tz+" / "+(turns*90)+"°";
        }else{
            int cx=(left+right)/2,cz=(front+back)/2;
            int offset=slide(g.ware,g.cells,pos,pos.length,tx-cx,tz-cz);
            for(int j=0;j<count;j++)g.cells[pos[j]+offset]=food[j];
            int end=pos[0]+offset;
            g.effect="滑らせた · "+(cx+x(end)-x(pos[0]))+","+(cz+z(end)-z(pos[0]));
        }
    }

    // Cross one cell face at a time, even diagonally. Never climb over a blocking face.
    private static int slide(Ware526 ware,Block[] cells,int[] pos,int count,int dx,int dz){
        int nx=abs(dx),nz=abs(dz),offset=0;
        for(int a=0,b=0;a<nx||b<nz;){
            boolean alongX=(2*a+1)*nz<=(2*b+1)*nx;
            int sx=alongX?Integer.signum(dx):0,sz=alongX?0:Integer.signum(dz);
            int step=sx+32*sz;
            for(int n=0;n<count;n++){
                int p=pos[n]+offset;
                if(!ware.contains(x(p)+sx,z(p)+sz)||cells[p+step]!=null)return offset;
            }
            offset+=step;
            if(alongX)a++;else b++;
            fall:while(true){
                for(int n=0;n<count;n++){
                    int i=pos[n]+offset;
                    if(i<4096||cells[i-1024]!=null)break fall;
                }
                offset-=1024;
            }
        }
        return offset;
    }

    private record Motion(boolean liquid,double grip,int travel){}
    private static final int[] SIDES={1,-1,32,-32};
    private static final int[] FACES={1,-1,32,-32,1024,-1024};

    static CurryModel carry(CurryModel model,Ware526 ware,List<CookingEngine.Part> parts,Phase586.State phase,int dx,int dz){
        var grid=new ServingGrid(model,CurryModel.Kind.PLATE);
        var cells=grid.food;
        int span=max(abs(dx),abs(dz));
        double slope=hypot(dx,dz)/8;
        var motion=new HashMap<String,Motion>();
        for(var p:parts){
            if(grid.pierced(p.token()))continue;
            boolean liquid=Liquids511.needsSpoon(p,model.blocks);
            var body=Body525.of(p);
            double grip=.7*Matter554.of(p).friction()+.65*body.adhesion()+.15*(1-body.hardness());
            int travel=liquid?(int)ceil(span/(1+4*phase.viscosity(p))):(int)ceil(span*(slope-grip));
            motion.put(p.token(),new Motion(liquid,grip,travel));
        }
        // A vertical contact carries the stack; side contact only joins the same piece.
        var seen=new BitSet(cells.length);
        int[] pile=new int[cells.length];
        // Downhill pieces vacate their cells before the pieces behind them move.
        int reverse=(dx>0?31:0)|(dz>0?992:0);
        for(int k=3072;span>0&&k<cells.length;k++){
            int start=k^reverse;
            var b=cells[start];
            if(b==null||b.loose()||seen.get(start))continue;
            var base=motion.get(b.token());
            if(base==null||base.liquid)continue;
            int count=1;
            pile[0]=start;seen.set(start);
            for(int n=0;n<count;n++){
                int i=pile[n];
                for(int d:FACES){
                    int j=i+d;
                    if(j<3072||j>=cells.length||seen.get(j)||cells[j]==null||cells[j].loose())continue;
                    if(abs(d)<1024&&(!cells[i].token().equals(cells[j].token())||abs(x(i)-x(j))+abs(z(i)-z(j))!=1))continue;
                    var m=motion.get(cells[j].token());
                    if(m==null||m.liquid)continue;
                    seen.set(j);pile[count++]=j;
                }
            }
            if(base.travel<=0)continue;
            var food=new Block[count];
            for(int n=0;n<count;n++){food[n]=cells[pile[n]];cells[pile[n]]=null;}
            int distance=min(span,base.travel);
            int offset=slide(ware,cells,pile,count,(int)round(dx*distance/(double)span),(int)round(dz*distance/(double)span));
            for(int n=0;n<count;n++){
                int j=pile[n]+offset;
                cells[j]=food[n];seen.set(j);
            }
        }
        // A loose surface can avalanche even below static friction. Never climb through a solid.
        for(int tick=0;tick<max(1,span);tick++){
            boolean moved=false;
            seen.clear();
            for(int k=3072;k<cells.length;k++){
                int i=k^reverse;
                var b=cells[i];
                if(b==null||seen.get(i))continue;
                var m=motion.get(b.token());
                if(m==null||!m.liquid&&!b.loose())continue;
                int best=i;
                while(best>=4096&&cells[best-1024]==null)best-=1024;
                double gain=y(i)-y(best);
                for(int d:SIDES){
                    if(!ware.contains(x(i)+d%32,z(i)+d/32)||cells[i+d]!=null)continue;
                    int j=i+d;
                    while(j>=4096&&cells[j-1024]==null)j-=1024;
                    double drive=(dx*(d%32)+dz*(d/32))/8.;
                    int drop=y(i)-y(j);
                    // Surface grains slide farther than grains pinned to the bottom of the heap.
                    int travel=m.travel+(b.name().equals("powder_heap")?min(span,y(i)-3):0);
                    if(drop==0&&(tick>=travel||drive<=0))continue;
                    double score=drop+drive-(m.liquid||drop==0?0:2*m.grip);
                    if(score>gain){gain=score;best=j;}
                }
                // A full basin has no empty lateral face. Pressure pushes the exposed
                // parcel along a continuous liquid row if the downhill head pays for a rise.
                if(best==i&&m.liquid&&tick<m.travel&&i<31744&&cells[i+1024]==null){
                    int d=abs(dx)>=abs(dz)?Integer.signum(dx):32*Integer.signum(dz);
                    for(int n=1;n<32;n++){
                        int j=i+n*d;
                        if(!ware.contains(x(i)+n*(d%32),z(i)+n*(d/32))||cells[j]==null
                                ||!b.token().equals(cells[j].token())||cells[j+1024]!=null)break;
                        if(n*span>8){best=j+1024;break;}
                    }
                }
                if(best!=i){cells[best]=b;cells[i]=null;seen.set(best);moved=true;}
            }
            if(!moved)break;
        }
        return grid.model();
    }

    private static void tilt(Craft59 g){
        int degrees=g.number(1,1,75);
        int step=switch(g.args[2]){
            case "left"->-1;case "right"->1;case "front"->-32;case "back"->32;
            default->throw new IllegalArgumentException("left|right|front|back");
        };
        record Travel(int distance,double tension,double drive){}
        var travel=new HashMap<String,Travel>();int ticks=0;
        double slope=sin(toRadians(degrees));
        for(String id:g.ids){
            var part=g.part(id);var material=g.shape(id).material();String name=material.name();
            if(part.tempC()<0||!(Liquids511.liquid(part)||part.product().equals("juice")||name.equals("juices")||name.equals("condensate")))continue;
            if(Material58.role(part,"egg")&&!name.equals("yolk")||name.equals("yolk")&&part.coreSet()>=.82)continue;
            var flow=g.phase.flow(part,material);
            double drag=flow.viscosity()*flow.viscosity();
            int distance=max(1,(int)round(32*slope/(1+7*drag)));
            travel.put(id,new Travel(distance,flow.tension(),slope-.12*drag));ticks=max(ticks,distance);
        }
        check(ticks>0,"傾けて流す油や肉汁を選んでください");
        // Downstream and bottom cells move first, so each parcel advances at most once per tick.
        for(int tick=0;tick<ticks;tick++){
            boolean moved=false;
            for(int k=3072;k<g.cells.length;k++){
                int i=step>0?k^1023:k;var parcel=g.cells[i];
                if(parcel==null)continue;
                String id=parcel.token();var motion=travel.get(id);
                if(motion==null||motion.distance<=tick)continue;
                int j=i;
                if(g.ware.contains(x(i)+step%32,z(i)+step/32)&&g.cells[i+step]==null){
                    // A level advance must overcome lost contacts. A drop over a lip runs freely.
                    int lost=Free564.bonds(g,i,id)-Free564.bonds(g,i+step,id)+1;
                    if(i>=4096&&g.cells[i+step-1024]==null||motion.drive>.5*motion.tension*max(1,lost))j+=step;
                }
                while(j>=4096&&g.cells[j-1024]==null)j-=1024;
                if(j!=i){g.cells[j]=parcel;g.cells[i]=null;moved=true;}
            }
            if(!moved)break;
        }
        g.effect="傾けた · "+degrees+"° / "+g.args[2];
    }
}
