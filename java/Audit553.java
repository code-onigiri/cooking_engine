package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;

/** Inspect the serving, not the transient utensil preview. */
public final class Audit553 {
    private Audit553() {}
    private static final int[] STEPS={-1,1,-32,32,-1024,1024};

    public static List<String> inspect(CurryModel.Meal meal){return meal.geometryAudit();}

    /** Visual advice only: use the resting geometry, never the utensil preview. */
    public static List<String> review(CurryModel.Meal meal){
        synchronized(meal){
            var blocks=meal.qualityBlocks();
            var held=new HashSet<String>();
            held.add(meal.lifted());
            held.add(meal.gripped());
            var fluids=new HashSet<String>();
            boolean chopsticks=blocks.stream().anyMatch(Noodles529::tool);
            for(var p:meal.snapshot().parts()){
                if(chopsticks&&Noodles529.noodle(p))held.add(p.token());
                if(!held.contains(p.token())&&(Noodles529.broth(p)||p.coreSet()<.65&&Liquids511.liquid(p)
                        &&(Material58.role(p,"milk")||Material58.role(p,"juice")||Material58.role(p,"oil")))
                        &&meal.qualitySurface().phase.viscosity(p)<.55)
                    fluids.add(p.token());
            }
            var advice=new LinkedHashSet<String>();
            var cells=new Block[32768];
            var food=new BitSet(cells.length);
            int axis=raster(blocks,cells,food,advice,true);
            int[] queue=new int[food.cardinality()];
            int liquidTop=-1;
            var pools=new BitSet();
            // A side contact can connect an entire serving without supporting this particular piece.
            for(int start=food.nextSetBit(0);start>=0;start=food.nextSetBit(start+1)){
                String id=cells[start].token();
                int left=31,right=0,front=31,back=0,top=0,end=1;
                boolean supported=false,attached=false;
                queue[0]=start;food.clear(start);
                for(int j=0;j<end;j++){
                    int i=queue[j];
                    left=Math.min(left,x(i));right=Math.max(right,x(i));
                    front=Math.min(front,z(i));back=Math.max(back,z(i));top=Math.max(top,y(i));
                    if(y(i)==axis&&z(i)==16&&x(i)>=2&&x(i)<30)attached=true;
                    if(y(i)==0||cells[i-1024]!=null&&!id.equals(cells[i-1024].token()))supported=true;
                    for(int step:STEPS){
                        int n=neighbor(i,step);
                        if(n>=0&&food.get(n)&&id.equals(cells[n].token())){food.clear(n);queue[end++]=n;}
                    }
                }
                if(attached||held.contains(id)||cells[start].name().equals("broth_drip"))continue;
                if(fluids.contains(id)){
                    // Drops coating a solid or dispersed through a mixture aren't a free pool.
                    int wet=0;
                    for(int j=0;j<end;j++){
                        int i=queue[j];
                        var below=i<1024?null:cells[i-1024];
                        if(below==null||below.token()==null||fluids.contains(below.token()))wet++;
                    }
                    if(wet*2>=end){
                        liquidTop=Math.max(liquidTop,top);
                        for(int j=0;j<end;j++)pools.set(queue[j]);
                    }
                    continue;
                }
                int height=top-y(start)+1,span=Math.max(right-left,back-front)+1;
                if(!supported&&end>=8)advice.add(id+" が浮いて見えます。下に支えを置くか、settle で下ろしてください。");
                if(height>=8&&height>=4*span){
                    // A thin strip inside a filling is not a freestanding tower.
                    var exposed=new BitSet(32);
                    for(int j=0;j<end;j++)for(int step:STEPS)if(Math.abs(step)<1024){
                        int neighbor=neighbor(queue[j],step);
                        if(neighbor<0||cells[neighbor]==null){exposed.set(y(queue[j]));break;}
                    }
                    if(exposed.cardinality()>=4*span)
                        advice.add(id+" の縦横比が不自然です。高さ "+height+" に対して幅・奥行きが小さすぎます。");
                }
            }
            if(liquidTop>=0)leaks(cells,pools,liquidTop,advice);
            return List.copyOf(advice);
        }
    }

    // Trace escape paths backwards from outside: free liquid can flow sideways or down, never uphill.
    private static void leaks(Block[] cells,BitSet pools,int top,Set<String> advice){
        int limit=(top+1)*1024;
        var seen=new BitSet(limit);
        var reported=new HashSet<String>();
        int[] queue=new int[limit];
        int end=0;
        for(int i=0;i<limit;i++){
            if(i>=1024&&x(i)!=0&&x(i)!=31&&z(i)!=0&&z(i)!=31)continue;
            seen.set(i);queue[end++]=i;
        }
        for(int j=0;j<end;j++){
            int i=queue[j];
            var b=cells[i];
            if(b!=null){
                if(!pools.get(i))continue;
                if(reported.add(b.token()))advice.add(b.token()+" の液体が器の外へ漏れる経路があります。器を深くするか、量を減らしてください。");
            }
            for(int step:STEPS){
                if(step==-1024)continue;
                int n=neighbor(i,step);
                if(n>=0&&n<limit&&!seen.get(n)){seen.set(n);queue[end++]=n;}
            }
        }
    }

    private static int neighbor(int i,int step){
        int n=i+step;
        if(n<0||n>=32768||Math.abs(step)==1&&i/32!=n/32||Math.abs(step)==32&&y(i)!=y(n))return -1;
        return n;
    }
    private static String label(Block b){return b.token()==null?"器（"+b.name()+"）":b.token();}
    private static String position(int i){return " ("+x(i)+", "+y(i)+", "+z(i)+")";}

    static List<String> inspect(CurryModel model,List<String> actions){
        return inspect(model,actions,null,new BitSet());
    }
    private static int raster(List<Block> blocks,Block[] cells,BitSet food,Set<String> issues,boolean advisory){
        int axis=-1;
        for(var b:blocks){
            if(b.token()==null){
                if(b.name().equals("skewer")){axis=b.y();continue;}
                if(b.name().startsWith("tool_")||Noodles529.tool(b)||b.name().equals("spoon")||b.name().equals("stain")||b.name().equals("crumb"))continue;
            }
            if(b.w()<=0||b.h()<=0||b.d()<=0){
                if(!advisory)issues.add(label(b)+" の寸法が不正です。幅・高さ・奥行きを 1 以上にしてください。");
                continue;
            }
            if(b.x()<0||b.y()<0||b.z()<0||b.x()>32-b.w()||b.y()>32-b.h()||b.z()>32-b.d()){
                if(!advisory)issues.add(label(b)+" が範囲外です。32×32×32 に収まるよう位置や大きさを変えてください。");
                continue;
            }
            for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                int i=at(x,y,z);
                if(cells[i]!=null){
                    if(!advisory)issues.add(label(cells[i])+" と "+label(b)+" が重なっています。位置をずらしてください。");
                    else if(!Objects.equals(cells[i].token(),b.token()))
                        issues.add(label(cells[i])+" と "+label(b)+" がめり込んで見えます。接触面を確認してください。");
                    continue;
                }
                cells[i]=b;
                if(b.token()!=null)food.set(i);
            }
        }
        return axis;
    }

    static List<String> inspect(CurryModel model,List<String> actions,String lifted,BitSet ruptures){
        var issues=new LinkedHashSet<String>();
        var cells=new Block[32768];
        var food=new BitSet(cells.length);
        int axis=raster(model.blocks,cells,food,issues,false);
        if(food.isEmpty())return List.copyOf(issues);
        seals(actions,cells,food,issues,ruptures);
        // Traverse whole face-connected components: a cantilever does not need a foot in each column.
        int[] queue=new int[food.cardinality()];
        for(int start=food.nextSetBit(0);start>=0;start=food.nextSetBit(start+1)){
            boolean supported=false;
            queue[0]=start;food.clear(start);
            int end=1;
            for(int j=0;j<end;j++){
                int i=queue[j];
                if(cells[i].token().equals(lifted)||y(i)==0||cells[i-1024]!=null&&cells[i-1024].token()==null||
                    y(i)==axis&&z(i)==16&&x(i)>=2&&x(i)<30||
                    model.grip!=null&&model.grip.id().equals(cells[i].token())&&y(i)>=model.grip.height())supported=true;
                for(int step:STEPS){
                    int n=neighbor(i,step);
                    if(n>=0&&food.get(n)){food.clear(n);queue[end++]=n;}
                }
            }
            if(!supported)issues.add(label(cells[start])+position(start)+" が浮いています。器や食材の上に置き直してください（settle）。");
        }
        return List.copyOf(issues);
    }

    private static void seals(List<String> actions,Block[] cells,BitSet food,Set<String> issues,BitSet ruptures){
        var seals=new ArrayList<List<String>>();
        for(int index=0;index<actions.size();index++){
            String action=actions.get(index);
            if(seals.isEmpty()&&!action.startsWith("mould ")&&!action.startsWith("pleat ")&&!action.startsWith("wrap ")&&!action.startsWith("rewrap "))continue;
            String[] w=action.split(" ");
            switch(ruptures.get(index)?"breach":w[0]){
                case "bite","gnaw","swallow","eat","mix" -> seals.clear();
                case "mould","pleat","knife","carve","divide","section","heap","tear","peel","grate","hole","hollow","wrap","stuff","roll","foldover","breach","unwrap","rewrap" -> {
                    if(w[1].equals("all")){seals.clear();continue;}
                    var ids=Arrays.asList((w[0].equals("wrap")?action.substring(5).replace(' ',','):w[1]).split(","));
                    seals.removeIf(s->!Collections.disjoint(s,ids));
                    if(w[0].equals("wrap")||w[0].equals("rewrap")||w[0].equals("mould")&&w[2].equals("sealed")||w[0].equals("pleat")&&w[2].equals("pocket"))seals.add(ids);
                }
            }
        }
        for(var ids:seals){
            for(int i=food.nextSetBit(0);i>=0;i=food.nextSetBit(i+1)){
                String id=cells[i].token();
                if(ids.indexOf(id)<=0)continue;
                for(int step:STEPS){
                    int n=neighbor(i,step);
                    if(n<0||cells[n]==null||!ids.contains(cells[n].token())){
                        issues.add(ids.getFirst()+" の包みから具 "+id+" が露出しています。皮を広げて包み直してください。");break;
                    }
                }
            }
        }
    }
}
