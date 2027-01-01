package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static java.lang.Math.*;

/** Shape operations change the serving grid, never the underlying portions. */
final class PlateOps {
    private PlateOps() {}
    private static final Set<String> FORMS=Set.of("wrap","roll","fold","stuff");
    static boolean accepts(String verb){
        return FORMS.contains(verb)||switch(verb){case "move","turn","align","size","flatten","flip" -> true; default -> false;};
    }
    private static void require(boolean ok,String message){if(!ok)throw new IllegalArgumentException(message);}
    static CurryModel apply(CurryModel model,String[] p){
        require(p.length>=2&&accepts(p[0]),"Expected operation and part tokens");
        boolean form=FORMS.contains(p[0]);
        var selected=new LinkedHashMap<String,List<Block>>();
        for(int i=1;i<(form?p.length:2);i++)for(String token:p[i].split(",",-1)){
            require(token.matches("p[0-9]+")&&selected.putIfAbsent(token,new ArrayList<>())==null,"Expected distinct tokens: p0,p1,...");
        }
        var next=new CurryModel();
        for(Block b:model.blocks){
            List<Block> group=selected.get(b.token());
            if(group==null)next.blocks.add(b);else group.add(b);
        }
        for(var e:selected.entrySet())require(!e.getValue().isEmpty(),"Missing part: "+e.getKey());
        // Set down anything left above the space vacated by a lifted ingredient.
        next=new ServingGrid(next,CurryModel.Kind.PLATE).model();
        if(form)enclose(next,p[0],new ArrayList<>(selected.values()));
        else transform(next,p,selected.values().stream().flatMap(List::stream).toList());
        for(Block b:next.blocks)selected.remove(b.token());
        require(selected.isEmpty(),"Too small to keep all ingredients");
        return new ServingGrid(next,CurryModel.Kind.PLATE).model();
    }
    private record Bounds(int x,int y,int z,int w,int h,int d){}
    private static Bounds bounds(List<Block> blocks){
        int x=32,y=32,z=32,u=0,v=0,t=0;
        for(Block b:blocks){
            x=min(x,b.x());y=min(y,b.y());z=min(z,b.z());
            u=max(u,b.x()+b.w());v=max(v,b.y()+b.h());t=max(t,b.z()+b.d());
        }
        return new Bounds(x,y,z,u-x,v-y,t-z);
    }
    private static int floor(CurryModel m,int x,int z,int w,int d){
        int base=3;
        for(Block b:m.blocks)if(b.token()!=null&&x<b.x()+b.w()&&z<b.z()+b.d()&&x+w>b.x()&&z+d>b.z())
            base=max(base,b.y()+b.h());
        return base;
    }
    private static void add(CurryModel m,Block b,int x,int y,int z,int w,int h,int d){
        if(w==0||h==0||d==0)return;
        require(w>0&&h>0&&d>0&&y>=3&&y+h<=32,"積み上げる高さが足りません");
        for(int row=z;row<z+d;row++)require(Plating.inner(x,row)&&Plating.inner(x+w-1,row),"縁からはみ出します。中央に寄せてください");
        m.token=b.token();m.box(b.name(),b.tile(),x,y,z,w,h,d,b.loose());
    }
    private static int scale(int edge,int old,int size){return (edge*size+old/2)/old;}
    // Preserve the bounding dimensions even when a rounded silhouette ends in a single texel.
    private static int boundary(int edge,int old,int size){
        int value=scale(edge,old,size);
        if(old%2==1&&size%2==0&&size>=4&&edge>old/2)value=max(value,size/2+1);
        return edge>0&&edge<old&&size>=3?clamp(value,1,size-1):value;
    }
    private static void transform(CurryModel m,String[] p,List<Block> blocks){
        Bounds a=bounds(blocks);
        int cx=a.x+a.w/2,cz=a.z+a.d/2,w=a.w,h=a.h,d=a.d,turns=0;
        boolean flip=false;
        int[] args=Arrays.stream(p,2,p.length).mapToInt(Integer::parseInt).toArray();
        switch(p[0]){
            case "move" -> {
                require(args.length==2||args.length==3,"move TOKEN X Z [QUARTER_TURNS]");
                cx=args[0];cz=args[1];ServingGrid.bounds(cx,cz,1);
                if(args.length==3){
                    require(args[2]>=-3&&args[2]<=3,"move TOKEN X Z QUARTER_TURNS (±1..3)");
                    turns=floorMod(args[2],4);
                }
            }
            case "size" -> {
                require(args.length==2||args.length==3,"size TOKEN WIDTH DEPTH [HEIGHT]");
                w=args[0];d=args[1];require(w>=1&&w<=32&&d>=1&&d<=32,"Width and depth: 1..32");
                h=args.length==3?args[2]:max(1,round(a.w*a.h*a.d/(float)(w*d)));
            }
            case "flatten" -> {
                require(args.length==1&&args[0]>0&&args[0]<=h,"flatten TOKEN HEIGHT (no taller than original)");
                h=args[0];double factor=sqrt(a.h/(double)h);w=(int)round(w*factor);d=(int)round(d*factor);
            }
            case "turn" -> {
                require(args.length==1&&args[0]>=-3&&args[0]<=3&&args[0]!=0,"turn TOKEN QUARTER_TURNS (±1..3)");
                turns=floorMod(args[0],4);
            }
            case "align" -> {
                require(args.length==0||args.length==2,"align TOKEN [X Z]");
                int aimX=args.length==2?args[0]:cx,aimZ=args.length==2?args[1]:cz;
                cx=clamp((int)round(aimX/4.)*4,4,28);cz=clamp((int)round(aimZ/4.)*4,4,28);
                if(d>w)turns=1;
            }
            case "flip" -> {require(args.length==0,"flip TOKEN");flip=true;}
            default -> throw new IllegalArgumentException("Unknown transform");
        }
        require(h>=1&&h<=29&&w<=32&&d<=32,"Shape too large or too thin");
        int width=turns%2==0?w:d,depth=turns%2==0?d:w;
        int x=cx-width/2,z=cz-depth/2,y=floor(m,x,z,width,depth);
        // Project a single uneven ingredient onto one layer instead of slicing through empty space.
        Block[] top=h==1&&a.h>1&&blocks.stream().allMatch(b->b.token().equals(blocks.getFirst().token()))
            ?new Block[w*d]:null;
        for(Block b:blocks){
            int left=boundary(b.x()-a.x,a.w,w),right=boundary(b.x()+b.w()-a.x,a.w,w);
            int front=boundary(b.z()-a.z,a.d,d),back=boundary(b.z()+b.d()-a.z,a.d,d);
            int low=boundary(b.y()-a.y,a.h,h),high=boundary(b.y()+b.h()-a.y,a.h,h);
            if(top!=null){
                for(int row=front;row<back;row++)for(int col=left;col<right;col++){
                    int i=row*w+col;
                    if(top[i]==null||top[i].y()+top[i].h()<b.y()+b.h())top[i]=b;
                }
                continue;
            }
            int bw=right-left,bd=back-front,bh=high-low;
            if(flip){low=h-high;front=d-back;}
            for(int i=0;i<turns;i++){
                int tmp=left;left=(i%2==0?d:w)-front-bd;front=tmp;
                tmp=bw;bw=bd;bd=tmp;
            }
            add(m,ServingGrid.orient(b,flip,turns),x+left,y+low,z+front,bw,bh,bd);
        }
        if(top!=null)for(int i=0;i<top.length;i++)
            if(top[i]!=null)add(m,top[i],x+i%w,y,z+i/w,1,1,1);
    }
    /** Rotate block rectangles exactly as a simple turn does, without requiring room at their current position. */
    static List<Block> turned(List<Block> blocks,int quarterTurns){
        int turns=floorMod(quarterTurns,4);
        if(turns==0)return blocks;
        Bounds a=bounds(blocks);
        int cx=a.x+a.w/2,cz=a.z+a.d/2,w=a.w,d=a.d;
        int width=turns%2==0?w:d,depth=turns%2==0?d:w;
        int x=cx-width/2,z=cz-depth/2;
        var result=new ArrayList<Block>(blocks.size());
        for(Block b:blocks){
            int left=b.x()-a.x,front=b.z()-a.z;
            int bw=b.w(),bd=b.d();
            for(int i=0;i<turns;i++){
                int tmp=left;left=(i%2==0?d:w)-front-bd;front=tmp;
                tmp=bw;bw=bd;bd=tmp;
            }
            result.add(new Block(ServingGrid.orient(b,false,turns).name(),b.tile(),x+left,b.y(),z+front,bw,b.h(),bd,b.token(),b.loose()));
        }
        return result;
    }
    private static int volume(Block b){return b.w()*b.h()*b.d();}
    private static Block material(List<Block> part){return Collections.max(part,Comparator.comparingInt(PlateOps::volume));}
    private static void enclose(CurryModel m,String verb,List<List<Block>> parts){
        require(parts.size()>=2,"Specify the outer ingredient, then one or more fillings");
        Bounds a=bounds(parts.getFirst());Block skin=material(parts.getFirst());
        int n=parts.size()-1;
        Block[] filling=new Block[n];int bulk=0;
        int[] cumulative=new int[n];
        for(int i=0;i<n;i++){
            var part=parts.get(i+1);filling[i]=material(part);
            for(Block b:part)bulk+=volume(b);
            cumulative[i]=bulk;
        }
        boolean roll=verb.equals("roll"),fold=verb.equals("fold"),stuff=verb.equals("stuff");
        int w=roll?max(5,(int)round(a.w/PI)+2):fold?max(4,(a.w+1)/2):a.w;
        int d=a.d;
        require(w>=4&&d>=4,"Enlarge the outer ingredient first");
        int h=roll?w:2+max(fold?n:1,(int)ceil(bulk/(double)(fold?(w-1)*d:(w-2)*(d-2))));
        if(!fold&&!roll)h=min(h,max(5,min(w,d)-1));
        int x=a.x+a.w/2-w/2,z=a.z,y=floor(m,x,z,w,d);
        require(y+h+(verb.equals("wrap")?1:0)<=32,"Too much filling for this size");
        if(roll){
            // Open ends show the outer sheet, a bed of the first filling and the central strips.
            // A diagonal step needs a face-connected sheet, or gravity drops the side strips.
            double r=w/2.,inner=r-sqrt(2);int core=max(1,(w-2)/2);
            require(n-1<=core,"Enlarge the sheet for more fillings");
            for(int u=0;u<w;u++)for(int v=0;v<w;v++){
                double dx=abs(u+.5-r),dy=abs(v+.5-r);
                if(dx*dx+dy*dy>r*r)continue;
                Block b=skin;
                if(dx*dx+dy*dy<=inner*inner){
                    b=filling[0];int col=u-(w-core)/2;
                    if(n>1&&col>=0&&col<core&&dy<=core*.5)b=filling[1+col*(n-1)/core];
                }
                add(m,b,x+u,y+v,z,1,1,d);
            }
            return;
        }
        if(fold){
            add(m,skin,x,y,z,w,1,d);
            add(m,skin,x,y+1,z,1,h-2,d);
            for(int i=0;i<n;i++){
                int bottom=i+(i==0?0:scale(cumulative[i-1],bulk,h-2-n));
                int top=i+1+scale(cumulative[i],bulk,h-2-n);
                add(m,filling[i],x+1,y+1+bottom,z,w-1,top-bottom,d);
            }
            add(m,skin,x,y+h-1,z,w-1,1,d);
            return;
        }
        require(n<=w-2,"Enlarge the shell for more fillings");
        // The ends of a folded sheet tuck inward. Leave the top open for stuffed food.
        int bevel=stuff?0:min(3,min((w-2)/2,(d-2)/2));
        for(int row=0;row<d;row++){
            int edge=min(row,d-1-row),cut=max(0,bevel-edge);
            int left=x+cut,right=x+w-cut;
            if(edge==0){
                add(m,skin,left,y,z+row,right-left,h,1);
                continue;
            }
            add(m,skin,left,y,z+row,right-left,1,1);
            int wall=h-1;
            add(m,skin,left,y+1,z+row,1,wall,1);
            add(m,skin,right-1,y+1,z+row,1,wall,1);
            int prev=left+1;
            for(int i=0;i<n;i++){
                int end=min(right-1,x+2+i+scale(cumulative[i],bulk,w-2-n));
                if(end>prev)add(m,filling[i],prev,y+1,z+row,end-prev,h-2,1);
                prev=max(prev,end);
            }
            if(!stuff){
                add(m,skin,left+1,y+h-1,z+row,right-left-2,1,1);
                int seam=clamp(x+w/2+(row<d/3?-1:row>=d-d/3?1:0),left,right-1);
                add(m,skin,seam,y+h,z+row,1,1,1);
            }
        }
    }
}
