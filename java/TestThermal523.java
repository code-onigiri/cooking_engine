package cooking.engine;

import java.util.*;

/** Focused checks for spatial exchange equivalence and cold vessel overflow. */
public final class TestThermal523 {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}

    static Forge24.Body piece(Forge24.Engine e,String token,double temp,double x,double y){
        if(e.pieces==null)e.pieces=new Pieces52(e);
        Forge24.Body b=new Forge24.Body(10);
        b.shell.add(Forge24.W,1000,temp);
        e.all.put(token,b);
        e.pieces.place(token,x,y);
        return b;
    }

    static void reference(List<Forge24.Body> items,Pieces52 p,double seconds){
        for(int i=0;i<items.size();i++){
            Forge24.Body a=items.get(i);Pieces52.Slot sa=p.slots.get(a);
            for(int j=i+1;j<items.size();j++){
                Forge24.Body b=items.get(j);Pieces52.Slot sb=p.slots.get(b);
                double dx=sa.x-sb.x,dy=sa.y-sb.y;
                double touch=Math.exp(-(dx*dx+dy*dy)/(Pieces52.CONTACT*Pieces52.CONTACT));
                if(touch<1e-4)continue;
                double ca=a.shell.cap(),cb=b.shell.cap();
                double k=Pieces52.CONTACT_K*touch*Math.cbrt(Math.min(a.mass(),b.mass())/1000.0);
                double before=a.shell.t;
                Forge24.exchange(a.shell,b.shell,k,seconds);
                double q=Math.abs(ca*(a.shell.t-before));
                sa.contactJ+=q;sb.contactJ+=q;
            }
        }
    }

    static void exchangeChecks(){
        Forge24.Engine fast=new Forge24.Engine(),slow=new Forge24.Engine();
        List<Forge24.Body> a=new ArrayList<>(),b=new ArrayList<>();
        for(int i=0;i<64;i++){
            double x=(i%8)*.14,y=(i/8)*.14,temp=25+i*2;
            a.add(piece(fast,"p"+i,temp,x,y));
            b.add(piece(slow,"p"+i,temp,x,y));
        }
        // Isolated distant bodies must not exchange; close bodies do.
        fast.pieces.exchange(a,.3);
        reference(b,slow.pieces,.3);
        for(int i=0;i<a.size();i++)
            check(Double.doubleToLongBits(a.get(i).shell.t)==Double.doubleToLongBits(b.get(i).shell.t),"ordered dense exchange "+i);
        check(a.get(0).shell.t>25,"close pieces exchange heat");
        Forge24.Engine far=new Forge24.Engine();
        Forge24.Body f0=piece(far,"p0",100,-.9,-.9),f1=piece(far,"p1",20,.9,.9);
        far.pieces.exchange(List.of(f0,f1),1);
        check(f0.shell.t==100&&f1.shell.t==20,"far pieces do not exchange");
    }

    static void overflowChecks(){
        Forge24.Engine e=new Forge24.Engine();
        e.station=new Station435(e);e.station.use("pot","pot");
        e.boil=new Boil51(e);
        Forge24.Body main=new Forge24.Body(0);
        main.shell.add(Forge24.W,140000,20);main.shell.add(Forge24.F,10000,20);
        main.shell.add(Forge24.S,10000,20);
        e.all.put("main",main);
        Forge24.Body solid=new Forge24.Body(10);solid.shell.add(Forge24.P,100000,20);
        e.all.put("p0",solid);
        long[] before=new long[Forge24.K];
        for(int k=0;k<Forge24.K;k++)before[k]=main.q(k)+solid.q(k);
        e.boil.capacity(200);
        e.boil.overflow("pot");
        check(Boil51.liquid(main)==100000,"solid displacement and capacity overflow");
        check(e.boil.spilled()==53333,"spilled liquid and dissolved mass tracked");
        long sink=0,after=0;
        for(int k=0;k<Forge24.K;k++){sink+=e.station.sink[k];after+=main.q(k)+solid.q(k)+e.station.sink[k];}
        long total=0;for(long q:before)total+=q;
        check(after==total&&sink==53333,"overflow mass conserved");
        check(main.q(Forge24.S)<10000,"dissolved material follows liquid");
    }

    public static void main(String[] args)throws Exception{
        Forge24.initialize();exchangeChecks();overflowChecks();
    }
}
