package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static java.lang.Math.*;
import static cooking.engine.Craft59.*;

/** Heat-driven meat contraction, rendered-fat loss and asymmetric curling.
    The heat field decides where mass leaves and which face shrinks more;
    this class only moves cells on the grid accordingly. */
final class Protein5225 {
    record Result(int removed,int lifted){}

    record Heated(Heat565 field,double dose){}

    /** Cook the piece's heat field once on its pre-op shape, ahead of the geometry pass.
        Plate512.changed reuses the entry in g.cooked instead of cooking a second time. */
    static Heat565 cookField(Craft59 g,String key){
        var field=Heat565.shape(g.source.blocks,key,g.heat.get(key),null);
        double dose=field.cook(g);
        if(g.cooked==null)g.cooked=new HashMap<>();
        g.cooked.put(key,new Protein5225.Heated(field,dose));
        return field;
    }

    private static final class Column {
        final int x,z;
        final List<Integer> cells=new ArrayList<>(); // bottom-to-top grid indices, contiguous
        double set,expelled,botSet,topSet;
        int exposed,floated;
        Column(int x,int z){this.x=x;this.z=z;}
    }

    /** Remove up to {@code budget} cells of {@code key}, distributed by local setting and
        expelled mass; cupping edges float off the pan instead of sliding back down. */
    static Result shrink(Block[] cells,String key,Heat565 field,int budget){
        reseat(cells,key);
        var columns=new Column[1024];
        var list=new ArrayList<Column>();
        for(int gx=0;gx<32;gx++)for(int gz=0;gz<32;gz++){
            var column=new Column(gx,gz);
            for(int gy=3;gy<32;gy++){
                int i=at(gx,gy,gz);
                if(cells[i]!=null&&key.equals(cells[i].token()))column.cells.add(i);
            }
            if(column.cells.isEmpty())continue;
            int n=0;double sumSet=0,sumExp=0;
            for(int idx:column.cells){
                int fi=field.gridCell(x(idx),y(idx),z(idx));
                if(fi<0)continue;
                n++;sumSet+=field.setAt(fi);sumExp+=field.expelledAt(fi);
            }
            if(n==0)continue;
            column.set=sumSet/n;column.expelled=sumExp/n;
            column.botSet=faceSet(field,column.cells.getFirst());
            column.topSet=faceSet(field,column.cells.getLast());
            columns[gx*32+gz]=column;
            list.add(column);
        }
        if(list.isEmpty())return new Result(0,0);
        // Exposure counts horizontal neighbours without meat, with hard bounds at the grid rim.
        for(var c:list){
            c.exposed=0;
            if(c.x==0||columns[(c.x-1)*32+c.z]==null)c.exposed++;
            if(c.x==31||columns[(c.x+1)*32+c.z]==null)c.exposed++;
            if(c.z==0||columns[c.x*32+c.z-1]==null)c.exposed++;
            if(c.z==31||columns[c.x*32+c.z+1]==null)c.exposed++;
        }
        smooth(columns,list);
        return contract(cells,list,field,budget,key);
    }

    // A flipped piece lands on whatever face is down. Hot meat is pliable: each column
    // slumps under gravity until it meets the pan or whatever is already underneath,
    // so the cook continues from a fully seated piece rather than a rocking one.
    private static void reseat(Block[] cells,String key){
        for(int gx=0;gx<32;gx++)for(int gz=0;gz<32;gz++){
            // Read the column bottom-to-top, then rewrite it against its support.
            var blocks=new ArrayList<Block>();
            int top=-1;
            for(int gy=3;gy<32;gy++){
                int i=at(gx,gy,gz);
                if(cells[i]!=null&&key.equals(cells[i].token())){blocks.add(cells[i]);top=gy;}
            }
            if(blocks.isEmpty())continue;
            // Support is the first non-key voxel below the column base, or the plate floor.
            int base=-1;
            for(int gy=3;gy<32;gy++){
                int i=at(gx,gy,gz);
                if(cells[i]!=null&&key.equals(cells[i].token())){base=gy;break;}
            }
            int support=3;
            for(int gy=base-1;gy>=3;gy--){
                int i=at(gx,gy,gz);
                if(cells[i]!=null&&!key.equals(cells[i].token())){support=gy+1;break;}
            }
            int gap=base-support;
            if(gap<=0)continue;
            // Never crush another ingredient interleaved in the drop path.
            boolean blocked=false;
            for(int k=0;k<blocks.size();k++){
                int i=at(gx,support+k,gz);
                if(cells[i]!=null&&!key.equals(cells[i].token())){blocked=true;break;}
            }
            if(blocked)continue;
            for(int gy=3;gy<=top;gy++){
                int i=at(gx,gy,gz);
                if(cells[i]!=null&&key.equals(cells[i].token()))cells[i]=null;
            }
            int gy=support;
            for(var b:blocks)cells[at(gx,gy++,gz)]=b;
        }
    }

    // Contraction is continuous tissue mechanics, not per-column noise: anything resting on
    // the piece needs locally flat surface, so severity spreads across neighbour columns.
    private static void smooth(Column[] columns,List<Column> list){
        var copy=new double[list.size()][4];
        int index=0;
        for(var c:list){
            double set=0,exp=0,bot=0,top=0;int n=0;
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                int nx=c.x+dx,nz=c.z+dz;
                if(nx<0||nx>31||nz<0||nz>31)continue;
                var nb=columns[nx*32+nz];
                if(nb==null)continue;
                n++;set+=nb.set;exp+=nb.expelled;bot+=nb.botSet;top+=nb.topSet;
            }
            copy[index++]=new double[]{set/n,exp/n,bot/n,top/n};
        }
        index=0;
        for(var c:list){
            c.set=copy[index][0];c.expelled=copy[index][1];c.botSet=copy[index][2];c.topSet=copy[index][3];
            index++;
        }
    }

    // Setting saturates within seconds on a hot pan; expelled mass keeps the
    // time-integrated contraction signal that separates a hard sear from a warm-up.
    private static double faceSet(Heat565 field,int index){
        int fi=field.gridCell(x(index),y(index),z(index));
        return fi<0?0:field.setAt(fi)+field.expelledAt(fi);
    }

    // Columns that set harder or lost more moisture shed first; inside a column the more-cooked
    // face recedes and rendered marbling melts away. Meat shrinks in plane first: thin dry
    // edges pull inward while the thick center holds its height. Quotas proportional to
    // severity concentrate the loss there; round-robin would shave every column evenly and
    // bowl the whole surface. A cupping perimeter column does not slide back down: its base
    // floats off the pan while the top surface stays flat, so anything resting on the piece
    // keeps contact. Interior columns always compact under gravity.
    private static Result contract(Block[] cells,List<Column> columns,Heat565 field,int budget,String key){
        var order=new ArrayList<>(columns);
        var weights=new IdentityHashMap<Column,Double>();
        double total=0;
        for(var c:columns){
            double w=max(1e-9,(c.set*.5+c.expelled*1.5)*(.5+c.exposed*.9));
            weights.put(c,w);total+=w;
        }
        order.sort((a,b)->Double.compare(weights.get(b),weights.get(a)));
        var quota=new IdentityHashMap<Column,Integer>();
        int passed=0;
        for(var c:order){
            int q=(int)Math.floor(budget*weights.get(c)/total);
            quota.put(c,q);passed+=q;
        }
        // Hand the rounding remainder to the severest columns one cell at a time.
        int rest=budget-passed;
        for(int k=0;rest>0&&k<order.size();k=(k+1)%order.size()){
            quota.merge(order.get(k),1,Integer::sum);rest--;
        }
        double stick=field.sticking();
        int removed=0,lifted=0;
        boolean progress=true;
        while(removed<budget&&progress){
            progress=false;
            for(var column:order){
                if(removed>=budget)break;
                if(quota.get(column)<=0||column.cells.size()<=1)continue;
                int baseY=y(column.cells.getFirst());
                int bottom=column.cells.getFirst();
                int target=pickCell(column,field);
                if(target<0)continue;
                cells[target]=null;
                column.cells.remove(Integer.valueOf(target));
                double curl=clamp(column.botSet-column.topSet,0,1)*(.5+.25*column.exposed)*(1-stick);
                boolean cups=target==bottom&&column.exposed>0&&column.floated<1&&curl>.45&&!column.cells.isEmpty();
                if(cups){
                    column.floated++;lifted++;
                    // A hard curl is deformation, not only mass loss: the rim rises visibly
                    // above the piece. Mild cupping only floats the base off the pan.
                    if(curl>.7)raise(cells,column);
                }
                else compact(cells,column,baseY,key);
                quota.merge(column,-1,Integer::sum);
                removed++;progress=true;
            }
        }
        return new Result(removed,lifted);
    }

    private static int pickCell(Column column,Heat565 field){
        // Rendered fat drains wherever it liquefied, even inside the piece.
        int fatty=-1;double richest=.35;
        for(int idx:column.cells){
            int fi=field.gridCell(x(idx),y(idx),z(idx));
            if(fi>=0&&field.fatAt(fi)&&field.renderAt(fi)>richest){richest=field.renderAt(fi);fatty=idx;}
        }
        if(fatty>=0)return fatty;
        // The face that set harder contracts more; strip it one cell at a time.
        return column.botSet>=column.topSet?column.cells.getFirst():column.cells.getLast();
    }

    // The whole column rides one cell upward, keeping it contiguous. Blocked or tall
    // columns simply do not rise; the float already cups them.
    private static void raise(Block[] cells,Column column){
        int baseY=y(column.cells.getFirst()),topY=y(column.cells.getLast());
        if(topY+1>=32)return;
        int above=at(column.x,topY+1,column.z);
        if(cells[above]!=null)return;
        var blocks=new ArrayList<Block>();
        for(int idx:column.cells){blocks.add(cells[idx]);cells[idx]=null;}
        column.cells.clear();
        int gy=baseY+1;
        for(var b:blocks){
            int i=at(column.x,gy,column.z);
            cells[i]=b;
            column.cells.add(i);
            gy++;
        }
    }

    // Cells above a void slide down inside the column's own footprint. The slide stops
    // short of any voxel another ingredient occupies, keeping the hole rather than
    // crushing what flowed in.
    private static void compact(Block[] cells,Column column,int baseY,String key){
        int need=column.cells.size();
        boolean blocked=false;
        for(int k=0;k<need;k++){
            int i=at(column.x,baseY+k,column.z);
            if(cells[i]!=null&&!key.equals(cells[i].token())&&!column.cells.contains(i)){blocked=true;break;}
        }
        if(blocked)return;
        var blocks=new ArrayList<Block>();
        for(int idx:column.cells){blocks.add(cells[idx]);cells[idx]=null;}
        column.cells.clear();
        int gy=baseY;
        for(var b:blocks){
            int i=at(column.x,gy,column.z);
            cells[i]=b;
            column.cells.add(i);
            gy++;
        }
    }
}
