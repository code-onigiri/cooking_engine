package cooking.engine;

import java.util.*;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** A vertical load path ends at the first air gap. */
final class Stress559 {
    private static final int UP=1024, FLOOR=3*UP;
    private static final int[] SIDES={-1,1,-32,32};
    private record Response(double resistance,double slip) {}

    static void apply(Craft59 g){
        g.syntax(1,1,1,1);
        squeeze(g,g.number(0,1,100),-1);
    }

    static void squeeze(Craft59 g,int force,int angle){
        String id=g.ids.getFirst();
        var s=g.shape(id);
        int area=0;
        for(int i=at(0,s.y(),0);i<UP*(s.y()+s.h());i++)if(g.is(i,id)){
            check(i+UP==g.cells.length||g.cells[i+UP]==null||g.is(i+UP,id),"一番上の食材を選んでください");
            if(i<FLOOR+UP||g.cells[i-UP]!=null&&!g.is(i-UP,id))area++;
        }
        check(area>0,"下に接している面がありません");
        var response=new HashMap<String,Response>();
        byte[] spread=new byte[g.cells.length];
        double pressure=force/(double)area;
        int drop=0,shear=angle<0?0:force;
        for(int z=s.z();z<s.z()+s.d();z++)for(int x=s.x();x<s.x()+s.w();x++){
            int i=at(x,s.y()+s.h()-1,z);
            while(i>=FLOOR&&!g.is(i,id))i-=UP;
            if(i>=FLOOR)drop=max(drop,press(g,i,pressure,response,spread,shear));
        }
        // Extrude only after every column has settled, never into another ingredient.
        int bulge=0;
        double dx=cos(toRadians(angle)),dz=sin(toRadians(angle));
        for(int i=FLOOR;i<spread.length;i++)if(spread[i]>0){
            if(angle>=0){
                // Only the sandwich interior slips out; the base grips the plate.
                if(g.is(i,id))continue;
                for(int n=1;n<=spread[i];n++){
                    int x=x(i)+(int)round(dx*n),z=z(i)+(int)round(dz*n);
                    if(!g.ware.contains(x,z))break;
                    int j=at(x,y(i),z);
                    if(g.cells[j]!=null){
                        if(g.is(j,g.cells[i].token()))continue;
                        break;
                    }
                    g.cells[j]=g.cells[i];bulge++;
                }
                continue;
            }
            for(int d:SIDES)for(int n=1;n<=spread[i];n++){
                int j=i+d*n;
                if(!g.ware.contains(x(j),z(j))||g.cells[j]!=null)break;
                g.cells[j]=g.cells[i];bulge++;
            }
        }
        g.effect="押し込み · 接触 "+area+" セル / 沈み "+drop+" セル / 横へのはみ出し "+bulge+" セル";
    }

    private static int press(Craft59 g,int top,double pressure,Map<String,Response> response,byte[] spread,int shear){
        String id=g.cells[top].token();
        int base=top;
        while(base>=FLOOR+UP&&g.is(base-UP,id))base-=UP;
        if(base>=FLOOR+UP&&g.cells[base-UP]==null){
            // An overhanging column descends through air without transmitting pressure across the gap.
            int fall=1;
            while(base-(fall+1)*UP>=FLOOR&&g.cells[base-(fall+1)*UP]==null)fall++;
            fall=min(fall,(int)ceil(pressure));
            for(int i=base;i<=top;i+=UP){g.cells[i-fall*UP]=g.cells[i];g.cells[i]=null;}
            return fall;
        }
        var r=response.computeIfAbsent(id,key->{
            var p=g.part(key);
            var m=Matter554.of(p);
            var b=Body525.of(p);
            double grip=.4*m.friction()+.3*b.adhesion()+.3*m.tensile();
            return new Response(.14+.8*m.compression()+.6*m.modulus(),(1-grip)*(1-.5*m.viscosity()));
        });
        double strain=pressure/(pressure+r.resistance);
        int h=1+(top-base)/UP;
        int lost=(int)round((h-1)*strain*.85);
        int shift=base<FLOOR+UP?0:press(g,base-UP,pressure*(1-.3*strain*r.slip),response,spread,shear);
        int dst=base-shift*UP;
        for(int n=0;n<h-lost;n++)g.cells[dst+n*UP]=g.cells[base+n*UP];
        for(int i=dst+(h-lost)*UP;i<=top;i+=UP)g.cells[i]=null;
        if(shear==0||dst>=FLOOR+UP)
            spread[dst+((h-lost-1)/2)*UP]=(byte)round((shear==0?3*strain:.075*shear)*r.slip);
        return shift+lost;
    }
}
