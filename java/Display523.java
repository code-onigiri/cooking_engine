package cooking.engine;

import java.util.*;

/** Conservative display-only geometry reduction and revisioned list patches. */
public final class Display523 {
    private Display523() {}

    // Representative distances for lod(). Hysteresis keeps walking at a boundary from rebaking every frame.
    static int detail(double squared,int previous){
        if(squared>(previous==32?23*23:25*25))return 32;
        return squared>(previous==0?9*9:7*7)?16:0;
    }

    public static List<CurryModel.Block> lod(List<CurryModel.Block> blocks, double distance) {
        if(!Double.isFinite(distance)||distance<0)throw new IllegalArgumentException("invalid viewing distance");
        if(distance<=8)return List.copyOf(blocks);
        var result=new ArrayList<>(blocks);
        boolean far=distance>24;
        if(far)result.removeIf(b->switch(b.name()){case "grain","cobalt","lip"->true;default->false;});
        // A merge on z can unlock an x merge. Repeat only while geometry shrinks.
        int previous;
        do{
          previous=result.size();
          for(int axis=0;axis<3;axis++){
            result.sort(switch(axis){
                case 0 -> Comparator.comparingInt(CurryModel.Block::x);
                case 1 -> Comparator.comparingInt(CurryModel.Block::y);
                default -> Comparator.comparingInt(CurryModel.Block::z);
            });
            var ends=new HashMap<Edge,Integer>();
            int size=0;
            for(var b:result){
                int start=axis==0?b.x():axis==1?b.y():b.z();
                int end=start+(axis==0?b.w():axis==1?b.h():b.d());
                var hit=ends.remove(edge(b,axis,start,far));
                int pos=hit==null?size++:hit;
                if(hit!=null){
                    var a=result.get(hit);
                    b=new CurryModel.Block(a.name(),a.tile(),a.x(),a.y(),a.z(),
                        axis==0?a.w()+b.w():a.w(),axis==1?a.h()+b.h():a.h(),axis==2?a.d()+b.d():a.d(),a.token());
                }
                result.set(pos,b);
                ends.put(edge(b,axis,end,far),pos);
            }
            result.subList(size,result.size()).clear();
          }
        }while(result.size()<previous);
        int[] visible=visibleFaces(result);
        int kept=0;
        for(int i=0;i<visible.length;i++)if(visible[i]!=0)result.set(kept++,result.get(i));
        return List.copyOf(result.subList(0,kept));
    }
    private record Edge(String name,String token,int tile,int plane,int u,int v,int w,int h){}
    private static Edge edge(CurryModel.Block b,int axis,int plane,boolean far){
        return new Edge(far?null:b.name(),b.token(),b.tile(),plane,axis==0?b.y():b.x(),axis==2?b.y():b.z(),
            axis==0?b.h():b.w(),axis==2?b.h():b.d());
    }

    /** Bit order: up, down, north, south, east, west. Partial coverage keeps the whole face visible. */
    public static int[] visibleFaces(List<CurryModel.Block> blocks) {
        int[] rows=new int[1024],visible=new int[blocks.size()];
        for(var b:blocks)occupy(rows,b);
        int i=0;
        for(var b:blocks)visible[i++]=faces(rows,b);
        return visible;
    }
    // One bit per occupied texel; glaze stains are thinner than a texel.
    private static void occupy(int[] rows,CurryModel.Block b){
        if(b.x()<0||b.y()<0||b.z()<0||b.w()<1||b.h()<1||b.d()<1||b.x()>32-b.w()||b.y()>32-b.h()||b.z()>32-b.d())
            throw new IllegalArgumentException("Outside 32³ display grid");
        if(b.name().equals("stain")||b.name().equals("film_layer"))return;
        int mask=(-1>>>(32-b.w()))<<b.x();
        for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)rows[y*32+z]|=mask;
    }
    private static int faces(int[] rows,CurryModel.Block b){
        int maskFaces=0;
        int x=b.x(),y=b.y(),z=b.z(),right=x+b.w(),top=y+b.h(),back=z+b.d();
        int mask=(-1>>>(32-b.w()))<<x;
        if(top==32||open(rows,top*32+z,b.d(),1,mask))maskFaces|=1;
        if(y==0||open(rows,(y-1)*32+z,b.d(),1,mask))maskFaces|=2;
        if(z==0||open(rows,y*32+z-1,b.h(),32,mask))maskFaces|=4;
        if(back==32||open(rows,y*32+back,b.h(),32,mask))maskFaces|=8;
        if(right==32)maskFaces|=16;
        if(x==0)maskFaces|=32;
        for(int j=y;j<top&&(maskFaces&48)!=48;j++){
            if(open(rows,j*32+z,b.d(),1,1<<right))maskFaces|=16;
            if(open(rows,j*32+z,b.d(),1,1<<(x-1)))maskFaces|=32;
        }
        return maskFaces;
    }
    // Animate each token separately, retaining its contact faces. Reuse one grid
    // per bake, even for dozens of noodle bundles or minced pieces.
    static int[] movableFaces(List<CurryModel.Block> blocks){
        int n=blocks.size();
        if(n<2)return visibleFaces(blocks);
        String first=blocks.getFirst().token();
        int i=1;
        while(i<n&&Objects.equals(first,blocks.get(i).token()))i++;
        if(i==n)return visibleFaces(blocks);
        class Chain { int head=-1; }
        var groups=new HashMap<String,Chain>();
        int[] next=new int[n],visible=new int[n],rows=new int[1024];
        for(i=0;i<n;i++){
            var group=groups.computeIfAbsent(blocks.get(i).token(),k->new Chain());
            next[i]=group.head;group.head=i;
        }
        for(var group:groups.values()){
            if(next[group.head]<0){visible[group.head]=63;continue;}
            Arrays.fill(rows,0);
            for(i=group.head;i>=0;i=next[i])occupy(rows,blocks.get(i));
            for(i=group.head;i>=0;i=next[i])visible[i]=faces(rows,blocks.get(i));
        }
        return visible;
    }
    private static boolean open(int[] rows,int i,int n,int stride,int mask){
        for(;n>0;n--,i+=stride)if((rows[i]&mask)!=mask)return true;
        return false;
    }

    public record Patch(long baseRevision, long revision, int prefix, int remove, List<CurryModel.Block> insert) {
        public Patch { insert = List.copyOf(insert); }
    }
    public record State(long revision, List<CurryModel.Block> blocks) {
        public State { blocks = List.copyOf(blocks); }
    }

    public static Patch patch(long baseRevision, long revision, List<CurryModel.Block> before,
                              List<CurryModel.Block> after) {
        if (revision <= baseRevision) throw new IllegalArgumentException("revision must advance");
        int prefix = 0, limit = Math.min(before.size(), after.size());
        while (prefix < limit && before.get(prefix).equals(after.get(prefix))) prefix++;
        int suffix = 0;
        while (suffix < before.size() - prefix && suffix < after.size() - prefix
                && before.get(before.size() - 1 - suffix).equals(after.get(after.size() - 1 - suffix))) suffix++;
        return new Patch(baseRevision, revision, prefix, before.size() - prefix - suffix,
                after.subList(prefix, after.size() - suffix));
    }

    /** Returns null on a stale/out-of-order patch; otherwise applies with one list copy. */
    public static State apply(State state, Patch patch) {
        if (state.revision() != patch.baseRevision() || patch.revision() <= patch.baseRevision()) return null;
        if(patch.prefix()<0||patch.remove()<0||patch.prefix()>state.blocks().size()-patch.remove())return null;
        if(patch.remove()==0&&patch.insert().isEmpty())return new State(patch.revision(),state.blocks());
        var blocks = new ArrayList<CurryModel.Block>(state.blocks().size() - patch.remove() + patch.insert().size());
        blocks.addAll(state.blocks().subList(0, patch.prefix()));
        blocks.addAll(patch.insert());
        blocks.addAll(state.blocks().subList(patch.prefix() + patch.remove(), state.blocks().size()));
        return new State(patch.revision(), blocks);
    }
}
