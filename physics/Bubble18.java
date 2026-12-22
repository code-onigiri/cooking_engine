import java.nio.file.*;
import java.util.*;
public class Bubble18 {
    double small,medium,large,escaped,fixed,pores;
    static double expand(double t,double h) {
        double k=Math.min(373,t+273.15),a,b,c;
        if(k<304){a=5.40221;b=1838.675;c=-31.737;}
        else if(k<334){a=5.20389;b=1733.926;c=-39.485;}
        else if(k<344){a=5.0768;b=1659.793;c=-45.854;}
        else{a=5.08354;b=1663.125;c=-45.622;}
        return (t+273.15)/293.15*(1.01325-h*Math.pow(10,5.40221-1838.675/(293.15-31.737)))/(1.01325-h*Math.pow(10,a-b/(k+c)));
    }
    void step(double add,double merge,double loss,double temp,double set,double geometry,double humidity){
        small+=.6*add;medium+=.3*add;large+=.1*add;
        double r=-Math.expm1(-merge),x=medium*r;
        large+=x;medium-=x;x=small*r;medium+=x;small-=x;
        double s=small*(-Math.expm1(-loss*.6)),m=medium*(-Math.expm1(-loss)),l=large*(-Math.expm1(-loss*2));
        escaped+=s+m+l;small-=s;medium-=m;large-=l;
        double v=(small+medium+large)*set;
        small*=1-set;medium*=1-set;large*=1-set;
        fixed+=v;pores+=v*geometry*expand(temp,humidity);
    }
    static volatile double sink;
    public static void main(String[] args)throws Exception{
        int n=0;double diff=0;
        for(String line:Files.readAllLines(Path.of("reference18.txt"))){
            double[] a=Arrays.stream(line.split(" ")).mapToDouble(Double::parseDouble).toArray();
            Bubble18 b=new Bubble18();b.small=a[0];b.medium=a[1];b.large=a[2];
            b.step(a[3],a[4],a[5],a[6],a[7],a[8],a[9]);
            double[] vals={b.small,b.medium,b.large,b.escaped,b.fixed,b.pores};
            for(int i=0;i<6;i++) diff=Math.max(diff,Math.abs(vals[i]-a[10+i]));
            n++;
        }
        if(!(diff<1e-8))throw new AssertionError(diff);
        System.err.println(n+" kernel cases, maximum error "+diff);
        System.out.println("total,updated,p50_ms,p95_ms,p99_ms");
        for(int size:new int[]{64,256,1024})for(int stride=1;stride<=2;stride++){
            Bubble18[] b=new Bubble18[size];Arrays.setAll(b,i->new Bubble18());
            long[] t=new long[4000]; double sum=0;
            for(int j=-2000;j<4000;j++){
                long start=System.nanoTime();
                for(int i=stride==1?0:j&1;i<size;i+=stride){
                    Bubble18 f=b[i];
                    f.step(.15,.0005,.0007,60+(i+j+2048)%38,.002,.54,.94);
                    sum+=f.pores+f.small+f.medium+f.large+f.escaped+f.fixed;
                }
                long elapsed=System.nanoTime()-start;if(j>=0)t[j]=elapsed;
            }
            sink=sum;Arrays.sort(t);
            System.out.printf(Locale.ROOT,"%d,%d,%.5f,%.5f,%.5f%n",size,size/stride,t[1999]/1e6,t[3799]/1e6,t[3959]/1e6);
        }
    }
}
