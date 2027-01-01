package cooking.engine;

import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

final class Stack579 {
    private static final int UP=1024;
    private static final int[] SIDES={-1,1,-32,32};

    static void apply(Craft59 g){
        if(g.op.equals("stackpress"))press(g);
        else wrap(g,g.op.equals("rewrap"));
    }

    // Tilted layers can interleave in height without occupying the same cells.
    private static int landing(Craft59 g,String below,String id,Shape s,int h,int dx,int dz){
        int drop=32;
        boolean supported=false;
        for(int i=s.y()*UP;i<(s.y()+s.h())*UP;i++)if(g.is(i,id)&&!g.is(i-UP,id)){
            int a=x(i)+dx,b=z(i)+dz;
            if(!g.ware.contains(a,b))return -1;
            int level=s.y()+(y(i)-s.y())*h/s.h();
            int floor=3;
            for(int j=at(a,level,b);j>=3*UP;j-=UP){
                if(g.cells[j]==null||g.is(j,id))continue;
                floor=y(j)+1;break;
            }
            int distance=level-floor;
            if(distance<drop){drop=distance;supported=false;}
            if(distance==drop&&g.is(at(a,floor-1,b),below))supported=true;
        }
        return supported?drop:-1;
    }

    private static void press(Craft59 g){
        g.syntax(2,24,2,2);
        double force=g.number(0,1,100)/100.,angle=toRadians(g.number(1,0,359));
        var layers=g.ids.stream().map(g::shape).toList();
        for(int k=1;k<layers.size();k++){
            var upper=layers.get(k);
            check(landing(g,g.ids.get(k-1),g.ids.get(k),upper,upper.h(),0,0)==0,
                "接している層を下から順に選んでください");
        }
        int drop=0,slip=0;
        for(int k=0;k<layers.size();k++){
            String id=g.ids.get(k);var s=layers.get(k);var body=Body525.of(g.part(id));
            double strain=force*(1-body.hardness());
            int h=s.h()-(int)round((s.h()-1)*strain);
            // The plate anchors the bottom layer. A thicker soft layer shears further before losing contact.
            int shift=k==0?0:(int)round(s.h()*strain*(1-.7*body.adhesion()));
            int dx,dz;
            while(true){
                dx=(int)round(shift*cos(angle));dz=(int)round(shift*sin(angle));
                if(k==0)break;
                drop=landing(g,g.ids.get(k-1),id,s,h,dx,dz);
                if(drop>=0)break;
                check(shift>0,"層がずれて支えがありません");shift--;
            }
            slip=max(slip,shift);
            // Move low planes first and the leading edge first within a plane, so no source is overwritten.
            int offset=dx+32*dz;
            for(int j=0;j<s.h();j++)for(int c=0;c<UP;c++){
                int i=(s.y()+j)*UP+(offset>0?UP-1-c:c);
                if(!g.is(i,id))continue;
                int level=s.y()-drop+j*h/s.h(),target=at(x(i)+dx,level,z(i)+dz);
                if(i==target)continue;
                check(g.ware.contains(x(i)+dx,z(i)+dz),"層が皿からはみ出します");
                if(!g.is(target,id))g.put(x(i)+dx,level,z(i)+dz,g.cells[i]);
                g.cells[i]=null;
            }
            drop+=s.h()-h;
        }
        g.effect="重ね押し · 沈み "+drop+" セル / 横ずれ "+slip+" セル";
    }

    private static void wrap(Craft59 g,boolean close){
        g.syntax(2,24,0,0);
        String skin=g.ids.getFirst();var s=g.shape(skin);
        var filling=g.ids.subList(1,g.ids.size());
        boolean changed=false;
        for(int i=3*UP;i<g.cells.length;i++){
            if(g.cells[i]==null||!filling.contains(g.cells[i].token()))continue;
            int floor=at(x(i),s.y(),z(i));
            check(i>floor&&g.is(floor,skin)&&(i-UP==floor||g.cells[i-UP]!=null&&filling.contains(g.cells[i-UP].token())),
                "皮の上に具を載せてください");
            for(int d:SIDES){
                int n=i+d;
                if(g.is(n,skin)){if(!close)changed=true;continue;}
                if(g.cells[n]!=null&&filling.contains(g.cells[n].token()))continue;
                check(close&&g.is(floor+d,skin),"具が皮からはみ出しています");
                g.put(x(n),y(n),z(n),s.material());changed=true;
            }
            if(close&&!g.is(i+UP,skin)&&(y(i)==31||g.cells[i+UP]==null||!filling.contains(g.cells[i+UP].token()))){
                g.put(x(i),y(i)+1,z(i),s.material());changed=true;
            }
        }
        check(changed,close?"すでに包まれています":"具を包んだ皮を選んでください");
        // Unfold the walls and lid into the existing sheet, without moving or rebuilding the filling.
        if(!close)for(int i=(s.y()+1)*UP;i<(s.y()+s.h())*UP;i++)if(g.is(i,skin))g.cells[i]=null;
        g.effect=close?"具に沿って包み直した":"皮を開いて具を出した";
    }
}
