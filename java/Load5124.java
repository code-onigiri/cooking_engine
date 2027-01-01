package cooking.engine;

import cooking.engine.CookingEngine.Part;
import cooking.engine.CurryModel.Block;
import java.util.*;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Incremental landing load. Compression changes bulk, never the part's measured mass. */
final class Load5124 {
    private static final int UP=1024, FLOOR=3*UP;
    private static final int[] SIDES={-32,-1,1,32};

    static CurryModel apply(CurryModel model,List<Part> parts,String added,Ware526 ware){
        if(parts.size()<2)return model;
        Part weight=null;
        boolean cap=false;
        var soft=new LinkedHashMap<String,Part>();
        for(var p:parts){
            boolean bread=Material58.role(p,"loaf")||Material58.role(p,"bun")||p.product().equals("bread");
            if(added.equals(p.token())){weight=p;cap=bread;}
            else if(bread||Material58.role(p,"rice"))soft.put(p.token(),p);
        }
        if(weight==null||soft.isEmpty()&&!cap)return model;
        var grid=new ServingGrid(model,CurryModel.Kind.PLATE);
        Block[] cells=grid.food;
        int[] base=new int[UP];
        int area=0,sx=0,sz=0,contacts=0,px=0,pz=0;
        for(var b:model.blocks)if(added.equals(b.token())){
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                int c=x+32*z,i=c+b.y()*UP;
                if(base[c]==0){area++;sx+=x;sz+=z;}
                if(base[c]==0||i<base[c])base[c]=i;
            }
        }
        for(int i:base)if(i>=FLOOR+UP&&cells[i-UP]!=null){contacts++;px+=x(i);pz+=z(i);}
        if(contacts==0)return model;
        boolean changed=false;
        if(cap){
            // An eccentric support leaves a free lever on the opposite side. Limit its slope
            // to one cell per four horizontal cells and stop at the first filling below it.
            double dx=px/(double)contacts-sx/(double)area,dz=pz/(double)contacts-sz/(double)area;
            double offset=hypot(dx,dz);
            if(offset>1)for(int i:base)if(i>FLOOR){
                double arm=(sx/(double)area-x(i))*dx+(sz/(double)area-z(i))*dz;
                int drop=0,limit=min(3,(int)round(arm/(4*offset)));
                while(drop<limit&&i-(drop+1)*UP>=FLOOR&&cells[i-(drop+1)*UP]==null)drop++;
                if(drop==0)continue;
                for(int j=i;j<cells.length&&cells[j]!=null&&added.equals(cells[j].token());j+=UP){
                    cells[j-drop*UP]=cells[j];cells[j]=null;
                }
                base[i%UP]-=drop*UP;
                changed=true;
            }
        }
        // The contact patch and surrounding elastic material share the load. Each continuous
        // column transmits the new weight once, unless a thin sheet redistributes it by bending.
        // A 12×12 effective bearing area prevents a single voxel on a dome taking the entire force.
        double pressure=weight.massMg()/(1000.*(contacts+144));
        for(var p:soft.values()){
            int strain=min(3,(int)(pressure/Matter554.of(p).compression()));
            if(strain<1)continue;
            boolean rice=Material58.role(p,"rice");
            BitSet edge=null;
            for(int i:base){
                if(i<FLOOR+2*UP)continue;
                int j=FLOOR+i%UP;
                while(j<i&&cells[j]!=null&&!soft.containsKey(cells[j].token()))j+=UP;
                if(j>=i||cells[j]==null||!p.token().equals(cells[j].token()))continue;
                int bottom=j;
                while(j<i&&cells[j]!=null&&p.token().equals(cells[j].token()))j+=UP;
                int remove=min(strain,(j-bottom)/UP-1);
                if(remove<1||thinShield(cells,FLOOR+i%UP,i,soft))continue;
                int k=j;
                while(k<i&&cells[k]!=null)k+=UP;
                if(k<i)continue;
                if(rice&&edge==null)edge=perimeter(cells,p.token(),ware);
                for(int n=0;n<remove;n++){
                    j-=UP;
                    if(rice){
                        if(edge.isEmpty())edge=perimeter(cells,p.token(),ware);
                        if(edge.isEmpty())break;
                        int nearest=-1,best=Integer.MAX_VALUE;
                        for(int c=edge.nextSetBit(0);c>=0;c=edge.nextSetBit(c+1)){
                            int dx=x(c)-x(j),dz=z(c)-z(j),distance=dx*dx+dz*dz;
                            if(distance<best){best=distance;nearest=c;}
                        }
                        cells[FLOOR+nearest]=cells[j];edge.clear(nearest);
                    }
                    cells[j]=null;changed=true;
                }
            }
        }
        return changed?grid.model():model;
    }

    // Bulk-crushing through a thin sheet would crush hidden supports before it can bend.
    private static boolean thinShield(Block[] cells,int bottom,int top,Map<String,Part> soft){
        for(int j=bottom;j<top&&cells[j]!=null;){
            String token=cells[j].token();
            int start=j;
            while(j<top&&cells[j]!=null&&token.equals(cells[j].token()))j+=UP;
            if(soft.containsKey(token)&&(j-start)/UP<=2)return true;
        }
        return false;
    }

    private static BitSet perimeter(Block[] cells,String id,Ware526 ware){
        var edge=new BitSet(UP);
        for(int c=0;c<UP;c++){
            Block b=cells[FLOOR+c];
            if(b==null||!id.equals(b.token()))continue;
            for(int d:SIDES)if(ware.contains(x(c)+d%32,z(c)+d/32)&&cells[FLOOR+c+d]==null)edge.set(c+d);
        }
        return edge;
    }
}
