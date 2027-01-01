package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static java.lang.Math.*;

/** Temperatures in Celsius travel with the meat. Setting and browning cannot cool away. */
final class Heat565 {
    static void apply(Craft59 g){
        g.syntax(1,1,1,1);
        int seconds=g.number(0,1,600);
        g.session.waitSeconds(seconds);
        g.effect="余熱で休ませた · "+seconds+"秒";
    }

    static final class Bounds {
        int x=32,y=32,z=32,r,t,b;
        void add(Block v){add(v,0,0);}
        void add(Block v,int dx,int dz){
            x=min(x,v.x()-dx);y=min(y,v.y());z=min(z,v.z()-dz);
            r=max(r,v.x()+v.w()-dx);t=max(t,v.y()+v.h());b=max(b,v.z()+v.d()-dz);
        }
    }
    private static final double AIR=Double.NEGATIVE_INFINITY;
    private final int w,h,d,row,plane;
    private double[] heat;
    private final double[] color;
    // Cumulative expelled mass per cell: dry is surface water loss, render liquefied marbling fat.
    private final double[] dry,render;
    private final byte[] fat;
    private boolean grounded;
    private int left,front,base;
    // Pan adhesion: raw protein bonds before the crust sets, scorching welds it. Oil lubricates.
    private double stick;
    double sticking(){return stick;}
    void release(){stick=0;}
    private Heat565(int w,int h,int d){
        this.w=w;this.h=h;this.d=d;row=w+2;plane=row*(d+2);
        heat=new double[plane*(h+2)];color=new double[heat.length];
        dry=new double[heat.length];render=new double[heat.length];fat=new byte[heat.length];
        Arrays.fill(heat,AIR); // One cell of padding around the shape.
    }
    private int at(int x,int y,int z){return x+1+(z+1)*row+(y+1)*plane;}
    private int sample(int x,int y,int z,Bounds a){
        return at((x-a.x)*w/(a.r-a.x),(y-a.y)*h/(a.t-a.y),(z-a.z)*d/(a.b-a.z));
    }
    Heat565 turn(boolean flip,int turns){
        turns=floorMod(turns,4);
        if(!flip&&turns==0)return this;
        var out=turns%2==0?new Heat565(w,h,d):new Heat565(d,h,w);
        for(int y=0;y<h;y++)for(int z=0;z<d;z++)for(int x=0;x<w;x++){
            int u=x,v=flip?d-1-z:z;
            for(int n=0;n<turns;n++){int old=u;u=(n%2==0?d:w)-1-v;v=old;}
            int i=at(x,y,z),j=out.at(u,flip?h-1-y:y,v);
            out.heat[j]=heat[i];out.color[j]=color[i];
            out.dry[j]=dry[i];out.render[j]=render[i];out.fat[j]=fat[i];
        }
        out.stick=stick;
        return out;
    }
    static Heat565 shape(List<Block> blocks,String id,Heat565 old,Bounds source){
        var a=new Bounds();for(var v:blocks)if(id.equals(v.token()))a.add(v);
        var out=new Heat565(a.r-a.x,a.t-a.y,a.b-a.z);
        out.grounded=a.y==3;
        out.left=a.x;out.front=a.z;out.base=a.y;
        if(old!=null)out.stick=old.stick;
        int[] bottom=new int[out.plane],top=new int[out.plane];
        Arrays.fill(bottom,out.h);
        for(var v:blocks)if(id.equals(v.token()))
            for(int y=v.y();y<v.y()+v.h();y++)for(int z=v.z();z<v.z()+v.d();z++)for(int x=v.x();x<v.x()+v.w();x++){
                int i=out.at(x-a.x,y-a.y,z-a.z),column=i%out.plane;
                out.heat[i]=20;
                if(v.name().equals("fat"))out.fat[i]=1;
                bottom[column]=min(bottom[column],y-a.y);
                top[column]=max(top[column],y-a.y);
            }
        if(old==null)return out;
        // Curling and contraction move both faces. Sample within the occupied column,
        // not the global box: shaving a row must not erase the crust on the flipped side.
        for(int z=0;z<out.d;z++)for(int x=0;x<out.w;x++){
            int column=out.at(x,0,z)%out.plane,lo=bottom[column],hi=top[column];
            if(hi<lo)continue;
            int j=old.sample(x+a.x,a.y,z+a.z,source==null?a:source)%old.plane+old.plane;
            int k=j+(old.h-1)*old.plane;
            while(j<=k&&old.heat[j]==AIR)j+=old.plane;
            while(k>=j&&old.heat[k]==AIR)k-=old.plane;
            if(j>k)continue;
            for(int y=lo;y<=hi;y++){
                int i=out.at(x,y,z);
                if(out.heat[i]==AIR)continue;
                int prev=j+(int)round((y-lo)*((k-j)/old.plane)/(double)max(1,hi-lo))*old.plane;
                if(old.heat[prev]!=AIR){
                    out.heat[i]=old.heat[prev];out.color[i]=old.color[prev];
                    out.dry[i]=old.dry[prev];out.render[i]=old.render[prev];out.fat[i]=old.fat[prev];
                }
            }
        }
        return out;
    }
    // A curled rim changes the bounding box, not the depth of the core under the probe.
    private double center(boolean set){
        int nearest=Integer.MAX_VALUE,count=0;
        double sum=0;
        for(int z=0;z<d;z++)for(int x=0;x<w;x++){
            int dx=2*x+1-w,dz=2*z+1-d,dist=dx*dx+dz*dz;
            if(dist>nearest)continue;
            int lo=at(x,0,z),hi=lo+(h-1)*plane;
            while(lo<=hi&&heat[lo]==AIR)lo+=plane;
            if(lo>hi)continue;
            while(heat[hi]==AIR)hi-=plane;
            if(dist<nearest){nearest=dist;sum=0;count=0;}
            int mid=(hi-lo)/plane/2;
            int a=lo+mid*plane,b=hi-mid*plane;
            while(a>=lo&&heat[a]==AIR&&heat[b]==AIR){a-=plane;b+=plane;}
            if(heat[a]!=AIR){sum+=set?min(1,color[a]/.32):heat[a];count++;}
            if(a!=b&&heat[b]!=AIR){sum+=set?min(1,color[b]/.32):heat[b];count++;}
        }
        return sum/count;
    }
    double centerC(){return center(false);}
    // Grid-coordinate bridge for geometry ops: the field only knows its own bounding box.
    int gridCell(int gx,int gy,int gz){
        int ix=gx-left,iy=gy-base,iz=gz-front;
        if(ix<0||iy<0||iz<0||ix>=w||iy>=h||iz>=d)return -1;
        int i=at(ix,iy,iz);
        return heat[i]==AIR?-1:i;
    }
    double tempAt(int i){return heat[i];}
    double setAt(int i){return min(1,color[i]/.32);}
    double dryAt(int i){return dry[i];}
    double renderAt(int i){return render[i];}
    boolean fatAt(int i){return fat[i]!=0;}
    // Fraction of the cell's original mobile mass expelled: water for muscle, fat once it renders.
    double expelledAt(int i){return max(dry[i],fat[i]!=0?render[i]:0);}
    double renderedFat(){
        int n=0;double sum=0;
        for(int i=0;i<heat.length;i++)if(fat[i]!=0&&heat[i]!=AIR){n++;sum+=render[i];}
        return n==0?0:sum/n;
    }
    double hottestC(){
        double hottest=AIR;
        for(double t:heat)hottest=max(hottest,t);
        return hottest;
    }
    double coreSet(){return center(true);}
    void stored(double centerC,int seconds){
        // Long storage equilibrates the field to the session's chilled/frozen/held core.
        double fraction=-expm1(-seconds/300.);
        for(int i=0;i<heat.length;i++)if(heat[i]!=AIR){
            heat[i]+=fraction*(centerC-heat[i]);
            color[i]=max(color[i],setting(heat[i]));
        }
    }
    private static double setting(double c){return .32*clamp((c-40)/38,0.,1.);}
    double cook(Craft59 g){
        boolean pan=g.op.equals("pan"),rest=g.op.equals("residual");
        int seconds=Integer.parseInt(g.args[0]),target=rest?20:Integer.parseInt(g.args[1]);
        int[] offsets={1,-1,row,-row,plane,-plane};
        double[] next=heat.clone();
        double dose=0;
        boolean oily=pan&&g.session.snapshot().parts().stream().anyMatch(Craft59::fryingOil);
        // Four-second steps keep the six-neighbour diffusion weight below one.
        for(int remaining=seconds;remaining>0;remaining-=4){
            int dt=min(4,remaining);
            double peak=0,weld=0,grease=0,fatRender=0;
            int contactCells=0,fatCells=0;
            for(int y=0;y<h;y++)for(int z=0;z<d;z++)for(int x=0;x<w;x++){
                int i=at(x,y,z);double t=heat[i];if(t==AIR)continue;
                double flux=0;int exposed=0,sides=0;
                for(int offset:offsets){
                    double neighbour=heat[i+offset];
                    if(neighbour==AIR){exposed++;if(abs(offset)!=plane)sides++;}
                    else flux+=neighbour-t;
                }
                // Only cells on the vessel floor conduct directly. Edges lose contact
                // but receive a little convection along the exposed vertical faces.
                boolean touching=grounded&&y==0;
                double rate=rest?0:pan?.002*sides:.023*exposed;
                double contact=0;
                if(pan&&touching){
                    contact=(1-.25*(pow((2.*x+1-w)/w,2)+pow((2.*z+1-d)/d,2)))/(1+sides);
                    if(g.ware.pan()||g.ware.metalPot()){
                        double dx=x+left-15.5,dz=z+front-15.5;
                        contact*=max(.35,1-.65*(dx*dx+dz*dz)/(g.ware.radius*g.ware.radius));
                    }
                    rate+=.09*contact;
                }
                next[i]=t+dt*(flux*.011+rate*(target-t)-exposed*(t-20)*.0008);
                // Exposed cells above ~65℃ dry out; marbling fat liquefies anywhere in the
                // piece past ~55℃. Both are mass the geometry will shed, and rendered fat
                // reaching the pan lubricates it like oil.
                if(exposed>0&&next[i]>65)dry[i]=min(1,dry[i]+dt*exposed*(next[i]-65)/9000);
                if(fat[i]!=0&&next[i]>55)render[i]=min(1,render[i]+dt*(next[i]-55)/2000);
                if(fat[i]!=0){fatCells++;fatRender+=render[i];}
                if(pan&&touching){
                    // Raw protein bonds to the metal until a crust sets; sustained scorching welds it fast.
                    contactCells++;
                    double raw=(1-color[i])*max(0,min(next[i],230)-140)/90;
                    double scorch=max(0,next[i]-200)/50;
                    weld+=contact*(raw+scorch);
                    grease+=render[i];
                }
                double brown=exposed==0||pan&&!touching&&sides==0?0:dt*max(0,next[i]-110)/17500;
                color[i]=min(1,max(setting(next[i]),color[i])+brown);
                if(!rest&&(!pan||touching))peak=max(peak,brown);
            }
            // Rendered marbling drains downward through the piece, so the whole pool
            // lubricates the pan face, not only the fat cells touching it this step.
            double lubricant=contactCells==0?0:max(grease/contactCells,fatCells>0?fatRender/fatCells:0);
            if(contactCells>0)stick=min(1,stick+dt*weld/contactCells*(oily?.3:1)*(1-.6*lubricant)/300);
            dose+=peak;
            double[] previous=heat;heat=next;next=previous;
        }
        if(rest){
            g.effect+=" · 最高 "+round(hottestC())+"℃ / 中心 "+round(centerC())+"℃";
        }
        return dose/.82;
    }
    void display(Block b,Bounds a,List<Block> out){
        for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++){
            int end=b.x()+b.w();
            for(int x=b.x();x<end;){
                int tile=Plate512.level(color[sample(x,y,z,a)]),start=x++;
                while(x<end&&Plate512.level(color[sample(x,y,z,a)])==tile)x++;
                int front=z;
                if(z>b.z()){
                    Block last=out.getLast();
                    if(last.tile()==tile&&last.x()==start&&last.w()==x-start&&last.z()+last.d()==z){
                        front=last.z();out.removeLast();
                    }
                }
                out.add(new Block(b.name(),tile,start,y,front,x-start,1,z-front+1,b.token(),b.loose()));
            }
        }
    }
}
