package cooking.engine;

import java.util.*;

/** Direct checks for Boil51: capacity, conserved overflow, foam drivers, dry-pan char. */
public final class TestBoil51 {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static final double EPS=1e-9;

    static Forge24.Engine engine(String vessel){
        Forge24.Engine e=new Forge24.Engine();
        e.station=new Station435(e);
        e.station.use(vessel,"pot");
        e.device=new Device435(e);
        e.device.select();
        return e;
    }

    static Forge24.Body bath(Forge24.Engine e,long waterMg,double t){
        Forge24.Body b=new Forge24.Body(0);
        b.shell.add(Forge24.W,waterMg,t);
        e.all.put("main",b);
        e.input[Forge24.W]+=waterMg;
        return b;
    }

    static long sink(Forge24.Engine e){
        long n=0;for(long x:e.station.sink)n+=x;return n;
    }

    static double runFoam(boolean starch,double stir,boolean lid,boolean steam){
        Forge24.Engine e=engine("foam");
        Forge24.Body b=bath(e,100000,100);
        if(starch){
            long s=5000;
            b.shell.q[Forge24.S]+=s;
            e.input[Forge24.S]+=s;
        }
        e.device.gear.lid=lid;
        e.steam409=steam;
        Boil51 boil=new Boil51(e);
        boil.capacity(2000);
        List<Forge24.Body> items=List.of();
        for(int i=0;i<60;i++)boil.step(b,items,100,stir,.1);
        return boil.foam();
    }

    public static void main(String[] args){
        Forge24.Engine e=engine("a");
        Boil51 boil=new Boil51(e);
        check(boil.capacity()>=3000,"default capacity at least 3 L");
        for(int bad:new int[]{49,100001}){
            try{boil.capacity(bad);throw new AssertionError("capacity accepted "+bad);}
            catch(IllegalArgumentException expected){}
        }
        boil.capacity(200);
        check(boil.capacity()==200,"capacity set");

        // Cold overfill must not spill or alter stock.
        Forge24.Body cold=bath(e,250000,20);
        boil.step(cold,List.of(),20,0,1);
        check(boil.spilled()==0&&sink(e)==0&&cold.shell.q[Forge24.W]==250000,"cold overfill untouched");

        // Boiling overflow moves hot liquid (and dissolved salt) to the sink.
        Forge24.Engine over=engine("boil");
        Forge24.Body ob=bath(over,250000,100);
        long salt=1000;
        ob.shell.q[Forge24.N]+=salt;
        over.input[Forge24.N]+=salt;
        Boil51 obo=new Boil51(over);
        obo.capacity(200);
        obo.step(ob,List.of(),100,0,.1);
        check(obo.spilled()>0,"boiling over capacity spills");
        check(sink(over)==obo.spilled(),"spilled matches station ledger");
        check(over.station.sink[Forge24.N]>0,"dissolved salt carried with spill");
        check(ob.shell.q[Forge24.W]+ob.shell.q[Forge24.F]<=200000+1,"liquid back within capacity");
        long total=0;for(int k=0;k<Forge24.K;k++)total+=ob.q(k)+over.station.sink[k];
        long input=0;for(long x:over.input)input+=x;
        check(total==input,"overflow conserves every component");

        // Below capacity: no stock movement even at a hard boil.
        Forge24.Engine safe=engine("safe");
        Forge24.Body sb=bath(safe,100000,100);
        Boil51 sbo=new Boil51(safe);
        sbo.capacity(200);
        for(int i=0;i<50;i++)sbo.step(sb,List.of(),100,0,.1);
        check(sbo.spilled()==0&&sink(safe)==0&&sb.shell.q[Forge24.W]==100000,"no spill below capacity");
        check(sbo.foam()>0,"boiling accumulates foam");

        // Foam drivers: starch/protein stabilize, stirring breaks, lid and steam suppress.
        double plain=runFoam(false,0,false,false);
        double starchy=runFoam(true,0,false,false);
        check(starchy>plain,"starch increases foam");
        check(runFoam(true,1,false,false)<starchy,"stirring breaks foam");
        check(runFoam(true,0,true,false)<starchy,"lid suppresses foam");
        check(runFoam(true,0,false,true)<starchy,"steam mode suppresses boilover foam");

        // Dry-pan neglect chars the actual food fraction without double-browning bodies.
        Forge24.Engine dry=engine("dry");
        Forge24.Body empty=bath(dry,0,20);
        Forge24.Body food=new Forge24.Body(10);
        long protein=5000;
        food.shell.q[Forge24.P]+=protein;
        dry.input[Forge24.P]+=protein;
        dry.all.put("p0",food);
        Boil51 dbo=new Boil51(dry);
        dbo.capacity(1000);
        dbo.step(empty,List.of(food),20,0,5);
        check(dbo.charred()==0,"cold pan does not char");
        dbo.step(empty,List.of(food),250,0,10);
        check(dbo.charred()>0&&dbo.charred()<=1,"dry hot food chars");
        check(food.shell.burn==0&&food.shell.brown==0&&food.charred==0,"no duplicate browning added");

        // Wet boiling food stays uncharred.
        Forge24.Engine wet=engine("wet");
        Forge24.Body wb=bath(wet,100000,100);
        Forge24.Body wf=new Forge24.Body(10);
        wf.shell.add(Forge24.W,5000,100);
        wet.input[Forge24.W]+=5000;
        Boil51 wbo=new Boil51(wet);
        wbo.step(wb,List.of(wf),100,0,10);
        check(wbo.charred()==0,"boiling wet food does not char");

        // Capacity and spilled state are per active vessel.
        Forge24.Engine vs=engine("x");
        vs.station.use("y","pot");
        Boil51 vbo=new Boil51(vs);
        vbo.capacity(150);
        check(vbo.capacity()==150,"vessel y capacity");
        vs.station.use("x");
        check(vbo.capacity()>=3000,"vessel x keeps default");
        vbo.capacity(250);
        vs.station.use("y");
        check(vbo.capacity()==150,"vessel y state retained");

        System.out.println("TestBoil51 OK");
    }
}
