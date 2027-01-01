package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

final class Cut596 {
    private record Cell(int index,Block tissue) {}
    private static final class Piece {
        final List<Cell> cells=new ArrayList<>();
        int base=32;

        // Slide the intact cut to the nearest free footprint, leaving a gap between cuts.
        void place(Craft59 g,String token,boolean[] busy){
            int best=Integer.MAX_VALUE,dx=0,dz=0;
            for(int r=0;r<32 && r*r<best;r++)for(int a=-r;a<=r;a++)
                search:for(int b=-r;b<=r;b++){
                    if(max(abs(a),abs(b))!=r||a*a+b*b>=best)continue;
                    for(var c:cells){
                        int xx=x(c.index)+a,zz=z(c.index)+b;
                        if(!g.ware.contains(xx,zz)||busy[xx+32*zz])continue search;
                    }
                    best=a*a+b*b;dx=a;dz=b;
                }
            check(best<Integer.MAX_VALUE,"切り分けるための空きがありません");
            Block color=null;
            for(var c:cells){
                int xx=x(c.index)+dx,zz=z(c.index)+dz;
                if(color==null||color.tile()!=c.tissue.tile()||!color.name().equals(c.tissue.name()))color=pixel(c.tissue,token);
                g.put(xx,3+y(c.index)-base,zz,color);
                int pos=xx+32*zz;
                busy[pos]=busy[pos-1]=busy[pos+1]=busy[pos-32]=busy[pos+32]=true;
            }
        }
    }

    static void apply(Craft59 g){
        g.syntax(1,1,3,3);
        String id=g.ids.getFirst(),mode=g.args[0];
        var part=g.part(id);
        check(!part.main()&&!Liquids511.liquid(part),"固形の食材を選んでください");
        String label=switch(mode){
            case "round" -> "輪切り";
            case "roll" -> "乱切り";
            case "julienne" -> "千切り";
            case "flower" -> "花形切り";
            default -> throw new IllegalArgumentException("carve TOKEN round|roll|julienne|flower ANGLE_DEG THICKNESS");
        };
        double degrees=Double.parseDouble(g.args[1]);
        check(Double.isFinite(degrees),"角度は有限の数値で指定してください");
        boolean flower=mode.equals("flower"),julienne=mode.equals("julienne");
        double angle=toRadians(degrees%360+(julienne?90:0)),cs=cos(angle),sn=sin(angle);
        int t=g.number(2,1,32);
        var s=g.shape(id);
        if(flower)check(min(s.w(),s.d())>=5,"花形には幅と奥行きが5以上必要です");
        double span=abs(cs)*s.w()+abs(sn)*s.d();
        var pieces=new TreeMap<Integer,Piece>();
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            check(y(i)==31||g.cells[i+1024]==null||g.is(i+1024,id),"上の具を先に取り出してください");
            double u=x(i)-s.x()+.5-s.w()*.5,v=z(i)-s.z()+.5-s.d()*.5;
            int h=y(i)-s.y(),key;
            if(flower){
                double a=atan2(v/s.d(),u/s.w())-angle;
                double radius=2*hypot(u/s.w(),v/s.d());
                // Keep all five scallop trimmings as food, separate from the stamped discs.
                key=radius<=.78+.22*cos(5*a)?h/t:32+floorMod((int)floor(5*a/(2*PI)),5);
            }else{
                double along=u*cs+v*sn+span*.5;
                key=(int)floor((along+1e-9)/t);
                if(julienne)key+=64*(h/t);
                else if(mode.equals("roll")){
                    // Quarter-turn the work between strokes. Bound the tilt so blades never cross.
                    double side=v*cs-u*sn,up=h+.5-s.h()*.5;
                    key=0;
                    while((key+1)*t<span-1e-9){
                        double slope=switch(key%4){case 0->side;case 1->up;case 2->-side;default->-up;};
                        if(along<(key+1)*t+clamp(.75*slope,-.48*t,.48*t))break;
                        key++;
                    }
                }
            }
            var piece=pieces.computeIfAbsent(key,k->new Piece());
            piece.cells.add(new Cell(i,g.cells[i]));piece.base=min(piece.base,y(i));
        }
        check(pieces.size()>=2&&pieces.size()<=64,"厚みを調整して2〜64片にしてください");
        if(flower)check(pieces.firstKey()<32&&pieces.lastKey()>=32,"花形を抜けません");
        g.clear(id);
        boolean[] busy=new boolean[1024];
        for(int i=3072;i<g.cells.length;i++)if(g.cells[i]!=null)busy[i%1024]=true;
        // The new short dimension determines heat penetration in every portion.
        double ratio=min(1,t/(flower?s.h()*1.:julienne?max(span,s.h()):span));
        g.session.execute("thin "+id+" "+ratio+" "+(.08*(1-ratio)));
        String plate=g.session.snapshot().station().name(),tray=g.temp("carve");
        g.session.use(plate);
        int remaining=s.volume();
        var first=pieces.pollFirstEntry().getValue();
        first.place(g,id,busy);
        for(var piece:pieces.values()){
            int n=piece.cells.size();
            g.session.portion(id,tray,n/(double)remaining);
            String child=g.session.use(tray).parts().getFirst().token();
            g.session.use(plate);g.session.move(tray,child);
            g.children.put(child,id);piece.place(g,child,busy);
            remaining-=n;
        }
        g.effect=label+" · "+degrees+"° / "+t+" : "+id+" / "+String.join(" / ",g.children.keySet());
    }
}
