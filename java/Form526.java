package cooking.engine;

import static cooking.engine.Craft59.check;
import static java.lang.Math.*;

/** Organic shaping and folded closures. */
final class Form526 {
    private Form526() {}

    static void apply(Craft59 g) {
        String id=g.ids.getFirst();
        switch(g.op) {
            case "sculpt" -> sculpt(g,id);
            case "crimp" -> crimp(g,id);
            default -> throw new IllegalArgumentException(g.op);
        }
    }

    private static void sculpt(Craft59 g,String id) {
        g.syntax(1,1,2,2);
        var s=g.shape(id);
        String form=g.args[0];
        int size=g.number(1,2,24);
        check(form.equals("ball")||form.equals("tube")||form.equals("rough"),"sculpt TOKEN ball|tube|rough SIZE");
        int cx=s.cx(),cz=s.cz(),base=s.y(),radius=size/2,height=size;
        long seed=g.session.variation()^id.hashCode()^s.material().tile();
        check(cx-radius>=0&&cx+radius<32&&cz-radius>=0&&cz+radius<32&&base+height<=32,"Shape does not fit");
        g.clear(id);
        for(int y=0;y<height;y++)for(int z=-radius;z<=radius;z++)for(int x=-radius;x<=radius;x++){
            double nx=x/(double)radius,nz=z/(double)radius,ny=(2.0*y+1-height)/height;
            double edge=form.equals("tube")?nx*nx+nz*nz:nx*nx+nz*nz+ny*ny;
            if(form.equals("rough")){
                seed=mix(seed+y*1009L+z*37L+x);
                edge+=(Long.remainderUnsigned(seed,1000)-500)/1800.0;
            }
            if(edge<=1.0&&(!form.equals("tube")||edge>=.38))g.put(cx+x,base+y,cz+z,s.material());
        }
        g.effect="形を整えた";
    }
    private static long mix(long z){z=(z^(z>>>30))*0xbf58476d1ce4e5b9L;z=(z^(z>>>27))*0x94d049bb133111ebL;return z^(z>>>31);}

    private static void crimp(Craft59 g,String id) {
        g.syntax(1,1,1,1);
        String mode=g.args[0];
        check(mode.equals("pleat")||mode.equals("twist")||mode.equals("open"),"crimp TOKEN pleat|twist|open");
        var s=g.shape(id);var skin=s.material();
        check(s.w()>=4&&s.d()>=4,"Cup is too small to crimp");
        boolean open=mode.equals("open"),twist=mode.equals("twist");
        var filling=new java.util.ArrayList<CurryModel.Block>();
        // Only the contents inside this cup move with the wrapper, never garnishes above it.
        for(int x=s.x()+1;x<s.x()+s.w()-1;x++)for(int z=s.z()+1;z<s.z()+s.d()-1;z++)
            for(int y=s.y()+1;y<s.y()+s.h()-1;y++){
                int i=Craft59.at(x,y,z);var b=g.cells[i];
                if(b!=null&&!id.equals(b.token())){filling.add(b);g.cells[i]=null;}
            }
        check(!filling.isEmpty(),"具を詰めた皮を選んでください");
        g.clear(id);
        // Curve the seam and taper both ends. A vertical cross-section is floor, filling, folded skin.
        int w=s.w(),d=s.d(),sites=0;
        int[] front=new int[w],back=new int[w];
        for(int u=0;u<w;u++){
            double t=(u+.5)*2/w-1;
            double mid=d*(.40+.24*t*t),half=max(1.5,d*.39*sqrt(1-t*t));
            front[u]=max(0,(int)floor(mid-half));back[u]=min(d-1,(int)ceil(mid+half)-1);
            if(u>0&&u<w-1)sites+=max(0,back[u]-front[u]-1);
        }
        check(sites>0,"皮が小さすぎます");
        int column=0;
        for(int u=0;u<w;u++)for(int v=front[u];v<=back[u];v++){
            int x=s.x()+u,z=s.z()+v;
            boolean edge=u==0||u==w-1||v==front[u]||v==back[u];
            int h=s.h()-2;
            g.put(x,s.y(),z,skin);
            if(!edge){
                for(int j=0;j<h;j++)g.put(x,s.y()+1+j,z,filling.get((column*h+j)*filling.size()/(sites*h)));
                column++;
                if(open)continue;
            }
            double f=(v-front[u])/(double)max(1,back[u]-front[u]),t=(u+.5)*2/w-1;
            double seam=twist?.5+.16*sin(PI*t):.5+.08*cos(PI*u);
            int ridge=open?0:(int)round((1-t*t)*max(0,1-abs(f-seam)*2)*(twist?3.5:2+(u%3==1?2:0)));
            for(int j=edge?1:h+1;j<=h+1+ridge;j++){
                int i=Craft59.at(x,s.y()+j,z);
                check(i<g.cells.length,"閉じる高さが足りません");
                if(g.cells[i]!=null)break;
                g.put(x,s.y()+j,z,skin);
            }
        }
        g.effect=open?"具を見せて開いた":twist?"口をひねって閉じた":"ひだを寄せて閉じた";
    }
}
