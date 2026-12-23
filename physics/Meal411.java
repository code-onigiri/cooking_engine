import java.io.*;
import java.util.*;
import static java.lang.Math.*;

/** Each line contains one ingested source, including its own contribution to hydrolysis. */
public class Meal411 {
    static final class Bite {
        long mass,salt,sugar,converted;
        double glu,imp,gmp,spice;
        void row(String[] r,PrintWriter out){
            long[] q=new long[7];
            for(int i=0;i<7;i++){
                q[i]=Long.parseLong(r[2+i]);
                if(q[i]<0)throw new IllegalArgumentException("negative food");
                mass+=q[i];
            }
            long w=Long.parseLong(r[9]),s=Long.parseLong(r[10]);
            if(w<0||s<0||w>q[0]||s>q[3])throw new IllegalArgumentException("overdraw");
            q[0]-=w;q[3]-=s;q[4]+=w+s;
            converted+=w+s;salt+=q[5];sugar+=q[4];
            glu+=Double.parseDouble(r[11]);imp+=Double.parseDouble(r[12]);gmp+=Double.parseDouble(r[13]);
            for(int j=14;j<18;j++)spice+=Double.parseDouble(r[j]);
            out.print(r[0]+" "+r[1]);
            for(long x:q)out.print(" "+x);
            out.println();
        }
        void summary(String id,PrintWriter out){
            if(mass<=0)throw new IllegalStateException("empty bolus");
            double factor=100./mass;
            double g=glu*factor;
            double euc=g*(1+1218*(imp+2.3*gmp)*factor);
            out.println(id+" * "+mass+" "+converted+" "+salt*factor+" "+sugar*factor+" "+euc+" "+spice);
        }
    }
    public static void main(String[] args)throws IOException{
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in));
        PrintWriter out=new PrintWriter(System.out);
        String last=null;Bite b=null;
        for(String line;(line=in.readLine())!=null;){
            String[] r=line.split(" ");
            if(!r[0].equals(last)){
                if(b!=null)b.summary(last,out);
                last=r[0];b=new Bite();
            }
            b.row(r,out);
        }
        if(b!=null)b.summary(last,out);
        out.flush();
    }
}
