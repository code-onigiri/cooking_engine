package cooking.engine;

import java.util.*;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** A finite pour impulse. Only exposed parcels move; the rim retains the liquid. */
final class Stream570 {
    private Stream570(){}

    static void apply(Craft59 g){
        g.syntax(1,1,2,2);
        String id=g.ids.getFirst();int seconds=g.number(0,1,600),degrees=g.number(1,0,359);
        var p=g.part(id);
        check(Liquids511.liquid(p)||Material58.role(p,"cheese")&&p.tempC()>=45,"液体か溶けたチーズを選んでください");
        run(g,id,seconds,degrees);
        g.session.waitSeconds(seconds);
    }

    static void run(Craft59 g,String id,int seconds,int degrees){
        var p=g.part(id);
        boolean cheese=Material58.role(p,"cheese");
        var rheology=g.phase.flow(p,g.shape(id).material());
        double viscosity=cheese?clamp(.95-(p.tempC()-45)*.004,.6,.95):rheology.viscosity();
        double tension=cheese?.04:rheology.tension();
        double dx=cos(toRadians(degrees)),dz=sin(toRadians(degrees));
        // The pulse dies away; a viscous film advances fewer grid cells and pins sooner.
        // Oil sheets out wider than its viscosity suggests; sauce keys off its yield stress instead.
        double spread=switch(Flow517.kind(p)){case "oil"->1.25;case "sauce"->.8;default->1.;};
        int steps=(int)ceil((1-.84*viscosity)*32*(-expm1(-seconds/21.))*spread);
        var solids=new HashSet<String>();
        for(var q:g.session.snapshot().parts())if(!Liquids511.liquid(q))solids.add(q.token());
        int[] top=new int[1024];
        for(int i=3072;i<g.cells.length;i++)if(g.cells[i]!=null)top[i%1024]=y(i)+1;
        var fixed=new BitSet(1024);
        var moved=new BitSet(1024);

        // Sweep downstream first. Unlike index arithmetic, this respects the pour bearing
        // and can never wrap a parcel across the opposite edge of the plate.
        var columns=new Integer[1024];
        for(int c=0;c<1024;c++)columns[c]=c;
        Arrays.sort(columns,(a,b)->{
            double pa=dx*x(a)+dz*z(a),pb=dx*x(b)+dz*z(b);
            return pa==pb?a-b:Double.compare(pb,pa);
        });
        int sx=dx<0?-1:1,sz=dz<0?-1:1;
        int[] stepX={sx,0,-sx,0},stepZ={0,sz,0,-sz};
        double xShare=abs(dx)/(abs(dx)+abs(dz));
        int strings=0;
        var splashes=new BitSet(1024);
        for(int tick=0;tick<steps;tick++){
            moved.clear();
            // Alternate the leading axis in proportion to the bearing, rather
            // than rounding every diagonal to its nearest cardinal direction.
            boolean leadX=round((tick+1)*xShare)>round(tick*xShare);
            double axisX=leadX?1:.62,axisZ=leadX?.62:1;
            double[] push={abs(dx)*axisX,abs(dz)*axisZ,-abs(dx)*axisX,-abs(dz)*axisZ};
            for(int c:columns){
                int h=top[c]-1,i=c+h*1024;
                if(h<3||fixed.get(c)||moved.get(c)||!g.is(i,id))continue;
                int cx=x(c),cz=z(c);
                int hash=floorMod(c*37+cx*cz*11+tick*23,101);
                int best=-1,bestX=0,bestZ=0;
                double score=.1+.5*viscosity+.12*tension;
                for(int d=0;d<4;d++){
                    int nx=cx+stepX[d],nz=cz+stepZ[d];
                    if(nx<0||nx>31||nz<0||nz>31)continue;
                    int n=nx+32*nz;
                    if(!g.ware.contains(nx,nz)||fixed.get(n)||moved.get(n))continue;
                    // top is the first empty cell. Compare with the exposed surface below
                    // it, so a powered stream can climb over a level meniscus instead of
                    // stopping at every equally deep neighbour.
                    int drop=h-max(2,top[n]-1);
                    if(drop<0)continue;
                    double drive=drop+push[d]+.14*sin(n*13+tick*7);
                    if(drive>score){score=drive;best=n;bestX=nx;bestZ=nz;}
                }
                if(best<0)continue;
                int floor=max(3,top[best]);
                // Feed a hanging thread from behind the lip. Keep the lip itself
                // and its support intact, even when there isn't enough to reach the floor.
                if(h-floor>=2&&viscosity>.3&&hash<85*viscosity&&g.cells[i-1024]!=null){
                    int ux=Integer.signum(bestX-cx),uz=Integer.signum(bestZ-cz),length=0;
                    int limit=min(h-floor+1,1+(int)round(viscosity*min(seconds,10)));
                    for(int k=1;k<=limit;k++){
                        int px=cx-ux*k,pz=cz-uz*k;
                        if(px<0||px>31||pz<0||pz>31)break;
                        int donor=px+32*pz;
                        if(!g.ware.contains(px,pz)||top[donor]!=h+1||fixed.get(donor)||moved.get(donor)||!g.is(donor+1024*h,id))break;
                        int source=donor+1024*h;
                        g.cells[best+1024*(h-length++)]=g.cells[source];g.cells[source]=null;
                        lower(g,top,donor);
                    }
                    if(length>0){
                        fixed.set(c);fixed.set(best);top[best]=h+1;strings++;
                        coat(g,best+1024*h,solids);
                        continue;
                    }
                }
                if(hash<viscosity*68)continue;

                // A low-viscosity stream necks into separate drops. A fast drop which
                // clears the surface can spray sideways on impact instead of stacking
                // into a mathematically convenient but physically false vertical column.
                int target=best;
                boolean airborne=h-floor>=2&&viscosity<.55;
                boolean impact=seconds>=6&&viscosity<.45&&hash<2+seconds/2;
                if(airborne||impact){
                    int scattered=scatter(g,best,dx,dz,seconds>=12?2:1,hash,top);
                    if(scattered!=target){
                        target=scattered;floor=max(3,top[target]);splashes.set(target);
                    }
                }
                g.cells[target+1024*floor]=g.cells[i];g.cells[i]=null;
                lower(g,top,c);top[target]=floor+1;moved.set(target);
                coat(g,target+1024*floor,solids);
            }
        }
        int beads=cheese||viscosity>=.45?0:droplets(g,id);
        g.effect=(cheese?"チーズの糸引き":"滴り")+" · "+seconds+"秒 / "+degrees+"° / 粘度 "+round(100*viscosity)
            +(cheese?" / 糸 "+strings+"本":" / 滴 "+beads+"個"+(splashes.isEmpty()?"":" / 飛沫 "+splashes.cardinality()));
    }

    /** One deterministic sideways spray candidate beyond the first downstream cell. */
    private static int scatter(Craft59 g,int c,double dx,double dz,int reach,int hash,int[] top){
        int cx=x(c),cz=z(c),side=(hash&1)==0?-1:1;
        int forward=(hash>>>1)%(reach+1),lateral=1+(hash>>>2)%reach;
        int nx=cx+(int)round(dx*forward-dz*side*lateral);
        int nz=cz+(int)round(dz*forward+dx*side*lateral);
        if(nx==cx&&nz==cz)nx+=dx<0?-1:1;
        if(nx<0||nx>31||nz<0||nz>31||!g.ware.contains(nx,nz))return c;
        int n=nx+32*nz;
        return top[n]<32?n:c;
    }

    /** Count horizontally isolated surface parcels: the voxel signature of breakup. */
    private static int droplets(Craft59 g,String id){
        int count=0;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            int x=x(i),y=y(i),z=z(i);
            if(y+1<32&&g.is(i+1024,id))continue;
            boolean joined=false;
            for(int step:new int[]{1,-1,32,-32}){
                int nx=x+step%32,nz=z+step/32;
                if(nx>=0&&nx<32&&nz>=0&&nz<32&&g.is(at(nx,y,nz),id)){joined=true;break;}
            }
            if(!joined)count++;
        }
        return count;
    }

    /** The passing stream wets the support and side walls it touches, leaving a coated sheen. */
    private static void coat(Craft59 g,int i,Set<String> solids){
        int x=x(i),y=y(i),z=z(i);
        Flow517.wet(g,x,y-1,z,solids);
        Flow517.wet(g,x-1,y,z,solids);Flow517.wet(g,x+1,y,z,solids);
        Flow517.wet(g,x,y,z-1,solids);Flow517.wet(g,x,y,z+1,solids);
    }

    private static void lower(Craft59 g,int[] top,int c){
        do{top[c]--;}while(top[c]>3&&g.cells[c+1024*(top[c]-1)]==null);
    }
}
