package cooking.engine;

import cooking.engine.CookingEngine.Part;
import java.util.BitSet;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

final class Bond556 {
    private Bond556(){}
    record Surface(double friction,double adhesion,double gel){}

    static boolean seaweed(Part p){
        return p.inputs().stream().anyMatch(k->CookingEngine.family(k).equals("seaweed"));
    }

    // Absorbed ingredients don't turn the substrate itself into a peelable film.
    static String primary(Part p){
        return p.inputs().isEmpty()?p.product():CookingEngine.role(p.inputs().getFirst());
    }

    static double tack(Part p){
        if(p.product().equals("batter"))return .65+.25*Matter554.cooked(p);
        return switch(primary(p)){
            case "crumb","flour" -> .08+.4*Material58.moisture(p);
            case "cheese" -> p.tempC()>=43?Body525.meltFraction(p):0;
            case "egg","white","yolk" -> .3+.6*Matter554.cooked(p);
            case "sauce","ketchup","mayonnaise","jam","honey","syrup","batter" -> Flow517.viscosity(p);
            default -> 0;
        };
    }

    static Surface surface(Part p){
        double gel=seaweed(p)?clamp((Material58.moisture(p)-.12)*3,0,1):0;
        return new Surface(.15+.65*Matter554.of(p).friction(),Body525.of(p).adhesion(),max(gel,tack(p)));
    }

    // Equivalent load in mg supported by a single contacting face.
    static double strength(Surface a,Surface b){
        return 90*sqrt(a.adhesion*b.adhesion)+650*max(a.gel,b.gel);
    }

    static void apply(Craft59 g){
        g.syntax(2,2,1,1);
        int force=g.number(0,1,100);
        String top=g.ids.getFirst(),base=g.ids.getLast();
        var p=g.part(top);
        var contacts=new BitSet();
        for(int i=4096;i<g.cells.length;i++)if(g.is(i,top)&&g.is(i-1024,base))contacts.set(i);
        int area=contacts.cardinality();
        check(area>0,"土台の上に触れている食材を先に選んでください");
        // Already peeled patches on the plate no longer weigh on this interface.
        boolean film=tack(p)>0;
        double mass=p.massMg();
        if(film){
            int attached=0;
            for(int i=contacts.nextSetBit(0);i>=0;i=contacts.nextSetBit(i+1))
                for(int j=i;g.is(j,top);j+=1024)attached++;
            mass*=attached/(double)g.cellsFor(top);
        }
        double grip=strength(surface(p),surface(g.part(base)));
        // The weld through a fried crust scales with its crispness: steam-softened breading lets go.
        // A frozen film pops free as ice breaks the bond.
        var substrate=g.part(base);
        boolean fried=p.frySeconds()>0||substrate.frySeconds()>0;
        double crust=max(p.crisp(),substrate.crisp());
        if(fried)grip*=max(.15,crust);
        grip*=1-clamp((0-p.tempC())/25.,0,.55);
        double load=mass+area*grip;
        double release=100*load/(load+20000);
        boolean partial=force<release;
        if(partial){
            check(film&&area>1&&force>=release*.3,"密着しています。力を強めてください");
        }
        // Lift complete columns from one edge of the film; leave the rest attached.
        var moving=new BitSet();
        int peel=partial?max(1,(int)(area*force/release)):area;
        if(film){
            int left=peel;
            for(int i=contacts.nextSetBit(0);i>=0&&left-->0;i=contacts.nextSetBit(i+1))
                for(int j=i;g.is(j,top);j+=1024)moving.set(j);
        }else{
            // A rigid sheet carries its overhangs with it.
            for(int i=3072;i<g.cells.length;i++)if(g.is(i,top))moving.set(i);
        }
        int x0=32,z0=32,x1=0,z1=0;
        for(int i=moving.nextSetBit(0);i>=0;i=moving.nextSetBit(i+1)){
            x0=min(x0,x(i));z0=min(z0,z(i));x1=max(x1,x(i));z1=max(z1,z(i));
        }
        int best=Integer.MAX_VALUE,offset=0;
        for(int z=0;z+z1-z0<32;z++)for(int x=0;x+x1-x0<32;x++){
            int dx=x-x0,dz=z-z0,dist=dx*dx+dz*dz;
            if(dist>=best)continue;
            boolean clear=true;
            for(int i=moving.nextSetBit(0);i>=0;i=moving.nextSetBit(i+1)){
                int nx=x(i)+dx,nz=z(i)+dz;
                if(!g.ware.contains(nx,nz)||g.top(nx,nz)>3){clear=false;break;}
            }
            if(clear){best=dist;offset=dx+32*dz;}
        }
        check(best<Integer.MAX_VALUE,"剥がした食材を置く空きがありません");
        offset-=1024*(y(moving.nextSetBit(0))-3);
        for(int i=moving.nextSetBit(0);i>=0;i=moving.nextSetBit(i+1)){
            g.cells[i+offset]=g.cells[i];g.cells[i]=null;
        }
        g.effect=(partial?"一部剥がれた":"土台から剥がした")+" · 剥離面 "+peel+" / 接触面 "+area+" / 力 "+force;
    }
}
