import java.nio.file.*;
import java.util.*;
import static java.lang.Math.*;
public class Mechanics19 {
    static double[][] table;
    double h,work,tension,damage,permanent;
    Mechanics19(double h){if(!(h>=32&&h<=70))throw new IllegalArgumentException();this.h=h;}
    void knead(double w){work+=w;tension=1-(1-tension)*exp(-w/10);}
    void relax(double s){tension*=exp(-s/600);}
    double ref(int k){
        int i=1;
        while(h>table[i][0])i++;
        double[] a=table[i-1],b=table[i];
        double x=(h-a[0])/(b[0]-a[0]);
        if(x<0)return a[k]*switch(k){
            case 1->exp(.074*(a[0]-h));case 4->1-.05*x;
            case 5->exp(.035*(h-a[0]));case 6->exp(.06*(h-a[0]));default->1;};
        return a[k]+(b[k]-a[k])*x;
    }
    record State(double gp,double gpp,double peak,double span,double recovery,double stick,double net){}
    State measure(){
        double u=work/30,q=(.23+.77*u*exp(1-u))*(1-damage),j=ref(3),e=ref(5),tan=ref(2);
        double gp=ref(1)/hypot(1,tan)*q*(1+.35*tension);
        return new State(gp,gp*tan,ref(4)*q*(1+.45*tension),e*sqrt(q)*(1-.33*tension),
            j*q*(.76+.24*tension),ref(6),q*min(1,sqrt(j/.61))*min(1,e/27));
    }
    record Pull(boolean torn,double back,double force){}
    Pull pull(double mm,double hold){
        State d=measure();
        double x=mm/max(1e-12,d.span),r=1-.825*.387*hold/(1+.387*hold);
        if(x>1)damage=1;
        double back=x>1?0:mm*d.recovery*r;
        permanent+=min(mm,d.span)-back;
        tension=min(1,tension+.4*x)*exp(-hold/600);
        return new Pull(x>1,back,x>1?0:d.peak*x*r);
    }
    static double[][] read(String file)throws Exception{
        return Files.readAllLines(Path.of(file)).stream().skip(1).map(s->Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
    }
    public static void main(String[] args)throws Exception{
        table=read("wheat19.csv");
        double err=0;
        double[][] tests=read("results19.csv");
        for(double[] a:tests){
            var m=new Mechanics19(a[0]);
            m.knead(a[1]/2);m.relax(a[2]);m.knead(a[1]/2);m.relax(a[3]);
            State d=m.measure();Pull p=m.pull(a[4],a[5]);
            double[] v={d.gp,d.gpp,d.peak,d.span,d.recovery,d.stick,d.net,p.torn?1:0,p.back,p.force,m.measure().net};
            for(int i=0;i<v.length;i++)err=max(err,abs(v[i]-a[i+6]));
        }
        System.out.println(tests.length+" cases max abs "+err);
        if(!(err<1e-9))throw new AssertionError();
    }
}
