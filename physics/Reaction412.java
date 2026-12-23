import java.util.*;
import static java.lang.Math.*;

/** Local heat history. Soluble collagen in expressed juice is an observation
 * proxy, not a measurement of gelatin retained in the tissue. */
public class Reaction412 {
    double age,fast,slow,enzyme=1,hydro,bound;
    static final double[] early={3.5,6,6.7,8.8}, late={6.1,15.1,21.5,40.5};
    static final double[] a=new double[4],b=new double[4];
    static {
        for(int i=0;i<4;i++){
            double h=-log1p(-early[i]/100);
            b[i]=(-log1p(-late[i]/100)-h)/(i<2?24:18);
            a[i]=h-2*b[i];
        }
    }
    static double unit(double x){return min(1,max(0,x));}
    void step(double t,double dt,double gel,double wet,boolean protein,boolean starch,boolean sugar){
        if(protein && t>50){
            double u=min(3,max(0,(t-60)/10));
            int i=min(2,(int)u);
            double f=u-i, hours=dt*unit((t-50)/10)/3600;
            fast+=((1-f)*a[i]+f*a[i+1])*min(hours,max(0,1-age));
            age+=hours;
            slow+=((1-f)*b[i]+f*b[i+1])*hours;
        }
        if(starch){
            double decay=max(0,t-70)*.003*dt;
            double active=decay==0?1:-expm1(-decay)/decay;
            hydro+=(1-hydro)*-expm1(-.001*dt*enzyme*active*gel*wet*unit((t-40)/20));
            enzyme*=exp(-decay);
        }
        if(sugar&&protein&&t>108)
            bound+=(1-bound)*-expm1(-.0008*dt*(1-wet)*unit((t-108)/55));
    }
    double soluble(){return -expm1(-fast-slow);}
    void mix(Reaction412 r,int k,double f){
        if(k==2){age+=f*(r.age-age);fast+=f*(r.fast-fast);slow+=f*(r.slow-slow);}
        if(k==3){hydro+=f*(r.hydro-hydro);enzyme+=f*(r.enzyme-enzyme);}
        if(k==4)bound+=f*(r.bound-bound);
    }
    public static void main(String[] args){
        for(int t=60;t<=90;t+=10){
            Reaction412 r=new Reaction412();
            for(int h=1;h<=26;h++){
                for(int i=0;i<3600;i++)r.step(t,1,0,1,true,false,false);
                System.out.println(t+","+h+","+100*r.soluble());
            }
        }
        for(int n:new int[]{4,16,32}){
            Reaction412[] cells=new Reaction412[64*n];
            Arrays.setAll(cells,i->new Reaction412());
            long[] samples=new long[2000];
            double sum=0;
            for(int j=-2000;j<samples.length;j++){
                long start=System.nanoTime();
                for(int i=0;i<cells.length;i++){
                    Reaction412 c=cells[i];
                    c.step(55+((i+j+4000)%90),.05,.7,.6,true,true,true);
                    sum+=c.soluble()+c.bound+c.hydro;
                }
                if(j>=0)samples[j]=System.nanoTime()-start;
            }
            Arrays.sort(samples);
            System.out.println("bench,"+n+","+samples[1000]+","+samples[1900]+","+sum);
        }
    }
}
