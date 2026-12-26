import java.io.*;
import static java.lang.Math.*;

/** Stateless across servings. The input stream carries the mechanical release curve in mg. */
public class Sensory410 {
    static double salty(double pct){
        double mM=pct*10000/58.44;
        if(mM==0)return 0;
        if(mM<100||mM>400)return Double.NaN;
        return mM<=200?17.6+2.6*log(mM/100)/log(2):20.2+7.1*log(mM/200)/log(2);
    }
    static double[] calculate(double[] a){
        double mass=a[0],salt=a[1],mobileSalt=a[2],temp=a[3],peak=0,peakSalt=0;
        double escaped=0,aroma=0,adapt=0,saliva=0,concentration=0;
        boolean mechanical=a[5]<0;
        int start=mechanical?8:5;
        double cycles=0,hz=mechanical&&a[5]!=-1?-a[5]:1.2;
        for(int i=start;i<a.length;i++){
            double sec=(i-start)/10.,chews=hz*sec;
            if(mechanical&&i>start)cycles+=.1*hz*min(2.,a[7]*pow(sin(PI*(chews%1)),2)/a[6]);
            if(i>start)temp+=(37-temp)*(1-exp(-.012*(1+chews/(8+chews))));
            saliva=rint(sec*3.31*1000/60);
            escaped=a[i];
            double access=a[4]>0?escaped/a[4]:0;
            concentration=100*(mobileSalt*access+(salt-mobileSalt)*(1-exp(-.12*(mechanical?cycles:chews))))/(mass+saliva);
            peakSalt=max(peakSalt,concentration);
            aroma=escaped/mass*exp(-.08*sec)*(1+temp/50);
            adapt+=(aroma-adapt)*(1-exp(-.1/8));
            peak=max(peak,aroma/(1+adapt));
        }
        return new double[]{temp,saliva,concentration,peakSalt,salty(peakSalt),peak};
    }
    public static void main(String[] args)throws IOException{
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in));
        for(String line;(line=in.readLine())!=null;){
            String[] fields=line.split(" ");
            double[] values=new double[fields.length];
            for(int i=0;i<fields.length;i++)values[i]=Double.parseDouble(fields[i]);
            StringBuilder s=new StringBuilder();
            for(double v:calculate(values))s.append(v).append(' ');
            System.out.println(s);
        }
    }
}
