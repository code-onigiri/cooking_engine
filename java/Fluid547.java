package cooking.engine;

import java.util.ArrayList;
import java.util.Comparator;
import cooking.engine.CookingEngine.Part;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Finite-time relaxation toward a gravity-level surface in vessel coordinates. */
final class Fluid547 {
    private Fluid547() {}

    static void cascade(Craft59 g,Part liquid,int seconds,int degrees){
        var rheology=g.phase.flow(liquid,g.shape(liquid.token()).material());
        double viscosity=rheology.viscosity();
        double response=-expm1(-seconds/(1.5+36*viscosity*viscosity+8*rheology.tension()));
        g.session.waitSeconds(seconds);
        g.effect="液面 · "+seconds+"秒 / "+degrees+"° / 粘度 "+round(100*viscosity)
            +fill(g,liquid.token(),tan(toRadians(degrees)),response);
    }


    private static String fill(Craft59 g,String id,double slope,double response){
        var area=g.ware.basin();
        int depth=g.ware.depth,high=0,low=31;
        for(int c=area.nextSetBit(0);c>=0;c=area.nextSetBit(c+1)){
            high=max(high,x(c));low=min(low,x(c));
        }
        int edge=slope<0?low:high;
        var parcels=new Block[g.cellsFor(id)];
        int[] surface=new int[1024];
        int count=0;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            surface[i%1024]=min(depth,y(i)-2);
            parcels[count++]=g.cells[i];g.cells[i]=null;
        }
        // Rank free voxel centres by head relative to the downhill lip. Occupied
        // voxels displace liquid, including overhangs with space underneath.
        int columns=area.cardinality();
        record Slot(double head,int radius,int pos) {}
        var slots=new ArrayList<Slot>(columns*depth);
        for(int c=area.nextSetBit(0);c>=0;c=area.nextSetBit(c+1)){
            int dx=2*x(c)-31,dz=2*z(c)-31;
            boolean wall=!area.get(c-1)||!area.get(c+1)||!area.get(c-32)||!area.get(c+32);
            // Capillary rise tilts with the free surface. On a level surface the compact
            // footprint is the symmetric low-resolution meniscus instead.
            double rise=slope!=0&&wall&&count>=columns?.22:0;
            double head=response*slope*(edge-x(c))-rise;
            double lag=(1-response)*surface[c];
            for(int h=0;h<depth;h++){
                int pos=c+1024*(3+h);
                if(g.cells[pos]!=null)continue;
                double potential=h+.5+head;
                if(potential>depth)break;
                slots.add(new Slot(round((potential-lag)*10000)/10000.,dx*dx+dz*dz,pos));
            }
        }
        slots.sort(Comparator.comparingDouble(Slot::head).thenComparingInt(Slot::radius).thenComparingInt(Slot::pos));
        int retained=min(slots.size(),count);
        for(int j=0;j<retained;j++)g.cells[slots.get(j).pos]=parcels[j];
        return Flow517.spill(g,id,count-retained,count);
    }
}
