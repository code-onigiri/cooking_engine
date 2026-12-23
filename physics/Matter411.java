import java.util.*;
import static java.lang.Math.*;

/** Extensive origin rows. First seven columns integer mg. Markers are subsets, never added to mass. */
class Matter411 {
    static final int N=14;
    static class Stock {
        final LinkedHashMap<String,double[]> rows=new LinkedHashMap<>();
        double[] row(String key){return rows.computeIfAbsent(key,k->new double[N+7]);}
        void add(String key,int k,double n){if(n!=0)row(key)[k]+=n;}
        double total(int k){
            double n=0;for(double[] a:rows.values())n+=a[k];return n;
        }
        void marker(Stock dst,int k,double fraction){
            if(fraction<=0)return;
            for(var entry:rows.entrySet()){
                double[] a=entry.getValue();
                if(a[k]<=0)continue;
                double amount=a[k]*min(1,fraction);
                dst.add(entry.getKey(),k,amount);a[k]-=amount;
            }
        }
        void move(Stock dst,int k,long amount,long available){
            if(amount==0)return;
            if(amount<0||amount>available||dst==this||total(k)!=available)
                throw new IllegalStateException("origin stock mismatch "+k+" "+available+" "+total(k));
            // Carry signed apportionment errors across repeated sub-mg transfers.
            long left=amount;
            for(var entry:rows.entrySet()){
                double[] a=entry.getValue();
                if(a[k]==0)continue;
                double quota=a[k]*amount/available;
                long n=(long)floor(quota);
                a[N+k]+=quota-n;
                dst.add(entry.getKey(),k,n);
                left-=n;a[k]-=n;
            }
            while(left-->0){
                Map.Entry<String,double[]> best=null;
                for(var entry:rows.entrySet()){
                    double[] a=entry.getValue();
                    if(a[k]>0&&(best==null||a[N+k]>best.getValue()[N+k]))best=entry;
                }
                if(best==null)throw new IllegalStateException("empty donor");
                double[] a=best.getValue();
                a[k]--;a[N+k]--;dst.add(best.getKey(),k,1);
            }
            for(double[] a:rows.values())if(a[k]==0)a[N+k]=0;
        }
        void write(String node){
            for(var entry:rows.entrySet()){
                double[] a=entry.getValue();
                StringBuilder b=new StringBuilder("#stock411,"+node+","+entry.getKey());
                boolean used=false;
                for(int k=0;k<N;k++){
                    if(!Double.isFinite(a[k])||a[k]<0)throw new IllegalStateException("invalid origin");
                    used|=a[k]>0;b.append(',');
                    if(k<7)b.append((long)a[k]);else b.append(a[k]);
                }
                if(used)System.out.println(b);
            }
        }
    }
    static void exchange(Stock a,Stock b,int k,double d,double x,double y){
        if(a==null||d==0)return;
        if(d>0)a.marker(b,k,d/x);else b.marker(a,k,-d/y);
    }
    final Stock input=new Stock(),cloud=new Stock(),out=new Stock();
    int serial;
    String id;
    void cell(Forge24.Cell c,String name){
        if(c.origin==null&&c.mass()==0)return;
        for(int k=0;k<7;k++)if(c.origin.total(k)!=c.q[k])throw new IllegalStateException(name+" component "+k);
        for(int j=0;j<3;j++)if(abs(c.origin.total(7+j)-c.taste[j])>1e-6)
            throw new IllegalStateException(name+" taste "+j);
        c.origin.write(name);
        System.out.println("#structure415,"+name+","+c.soft+","+c.burn);
        System.out.println("#rx412,"+name+","+c.t+","+c.den+","+c.gel+","+c.brown+","+c.rx.soluble()+","+c.rx.hydro+","+c.rx.bound);
    }
    void write(Forge24.Engine e){
        input.write("input");cloud.write("steam");out.write("exhaust");
        for(var entry:e.all.entrySet()){
            var b=entry.getValue();String key=entry.getKey();
            if(b.thermal instanceof Material32 grid){
                for(int i=0;i<grid.n;i++)cell(grid.cells[i],key+"/"+i);
            }else{
                cell(b.shell,key+"/surface");cell(b.core,key+"/center");
            }
            if(b.notes411!=null){
                for(int i=3;i<7;i++)if(abs(b.notes411.total(7+i)-b.notes[i])>1e-7)
                    throw new IllegalStateException("aroma "+key);
                b.notes411.write(key+"/aroma");
            }
        }
    }
}
