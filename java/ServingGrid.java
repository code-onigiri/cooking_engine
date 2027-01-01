package cooking.engine;

import cooking.engine.CurryModel.Block;
import cooking.engine.CookingEngine.Part;
import java.util.*;
import static java.lang.Math.*;

/** Temporary 32³ food grid per action. Ceramics and stains are never edible. */
final class ServingGrid {
    final Block[] food=new Block[32768];
    String supported;
    int gripHeight;
    private final CurryModel out=new CurryModel();
    private final boolean burger;
    private final Map<String,Integer> totals=new LinkedHashMap<>();
    private final BitSet sauce=new BitSet(1024);
    private final BitSet debris=new BitSet(1024);
    private final BitSet grains=new BitSet();
    private static int index(int x,int y,int z){return x+32*z+1024*y;}
    private final boolean free;
    ServingGrid(CurryModel model,CurryModel.Kind kind){
        free=kind==CurryModel.Kind.PLATE;
        burger=kind==CurryModel.Kind.BURGER;
        for(Block b:model.blocks){
            if(b.token()==null){
                if(Noodles529.tool(b))continue;
                if(b.name().equals("skewer")){skewerAxis=b.y();continue;}
                if(b.name().equals("stain"))sauce.set(index(b.x(),0,b.z()),index(b.x()+b.w(),0,b.z()));
                else if(b.name().equals("crumb")){
                    int i=index(b.x(),0,b.z());
                    debris.set(i);
                    if(b.tile()==2)grains.set(i);
                }
                else out.blocks.add(b);
                continue;
            }
            if(free)Craft59.check(b.x()>=0&&b.y()>=3&&b.z()>=0&&b.w()>0&&b.h()>0&&b.d()>0
                    &&b.w()<=32-b.x()&&b.h()<=32-b.y()&&b.d()<=32-b.z(),"食材が盛り付け範囲を超えます");
            totals.merge(b.token(),b.w()*b.d()*b.h(),Integer::sum);
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                if(!burger&&(b.token().equals("main")||b.tile()==30))sauce.set(index(x,0,z));
                for(int y=b.y();y<b.y()+b.h();y++){
                    int i=index(x,y,z);
                    if(free)Craft59.check(food[i]==null,"食材が重なっています");
                    food[i]=b;
                }
            }
        }
    }
    int skewerAxis;
    private static final int ROD_START=index(2,0,16),ROD_END=index(30,0,16);
    private boolean rodHeld;
    boolean pierced(String id){
        if(skewerAxis==0)return false;
        for(int x=2;x<30;x++){
            var b=food[index(x,skewerAxis,16)];
            if(b!=null&&id.equals(b.token()))return true;
        }
        return false;
    }
    private void stick(){
        int axis=skewerAxis;
        int start=2;
        for(int x=2;x<=30;x++)if(x==30||food[index(x,axis,16)]!=null){
            if(x>start&&x-start<28)out.box("skewer",33,start,axis,16,x-start,1,1);
            start=x+1;
        }
    }
    static void bounds(int x,int z,int r){
        if(x<0||x>31||z<0||z>31||r<1||r>32)throw new IllegalArgumentException("Grid: X,Z 0..31; radius 1..32");
    }
    boolean mix(int x,int z,int r,Set<String> mixed){
        bounds(x,z,r);
        if(free?totals.size()<2:!totals.containsKey("rice")||!totals.containsKey("main"))return false;
        // Turn a spoonful half a turn, keeping columns intact and leaving old bites empty.
        boolean changed=false;
        for(int dz=-r;dz<=0;dz++)for(int dx=-r;dx<=r;dx++){
            if(dx*dx+dz*dz>r*r||(dz==0&&dx>=0)||abs(dx)>min(x,31-x)||abs(dz)>min(z,31-z))continue;
            int a=index(x+dx,3,z+dz),b=index(x-dx,3,z-dz);
            if(food[a]==null||food[b]==null)continue;
            if(free){
                int u=a,v=b;
                while(u+1024<food.length&&food[u+1024]!=null)u+=1024;
                while(v+1024<food.length&&food[v+1024]!=null)v+=1024;
                if(food[u].token().equals(food[v].token())){
                    // Fold alternating spoonfuls up from the bottom instead of turning one half solid.
                    boolean left=((dx/2+dz/2)&1)==0;
                    int top=left?u:v;
                    int bottom=left?a:b;
                    while(bottom<top&&food[top].token().equals(food[bottom].token()))bottom+=1024;
                    if(bottom==top)continue;
                    mixed.add(food[top].token());mixed.add(food[bottom].token());
                    Block tmp=food[top];food[top]=food[bottom];food[bottom]=tmp;
                    changed=true;
                    continue;
                }
            }else if(!(food[a].token().equals("rice")&&food[b].token().equals("main")||food[b].token().equals("rice")&&food[a].token().equals("main")))continue;
            changed=true;
            for(;a<food.length;a+=1024,b+=1024){
                if(food[a]!=null)mixed.add(food[a].token());
                if(food[b]!=null)mixed.add(food[b].token());
                Block tmp=food[a];food[a]=tint(food[b]);food[b]=tint(tmp);
            }
        }
        return changed;
    }
    private static Block tint(Block b){
        if(b==null||!b.token().equals("rice")||b.tile()==30)return b;
        return new Block("mixed_rice",30,0,0,0,1,1,1,"rice");
    }
    Map<String,Double> removeSelected(BitSet selected){
        var removed=new LinkedHashMap<String,Double>();
        for(int i=selected.nextSetBit(0);i>=0;i=selected.nextSetBit(i+1)){
            removed.merge(food[i].token(),1.,Double::sum);
        }
        cut(selected);
        removed.replaceAll((k,v)->v/totals.get(k));
        return removed;
    }
    Map<String,Double> scoop(int x,int z,int r){return scoop(x,z,r,false);}
    Map<String,Double> scoop(int x,int z,int r,boolean gnaw){
        bounds(x,z,r);
        boolean alongX=false;
        if(burger||gnaw){
            // Teeth meet the nearest exposed edge, never drill a hole through the centre.
            int nearest=Integer.MAX_VALUE,bx=x,bz=z;
            var footprint=new BitSet(1024);
            for(int i=0;i<food.length;i++)if(food[i]!=null)footprint.set(i%1024);
            for(int i=0;i<1024;i++){
                int a=i%32,b=i/32;
                if(!footprint.get(i)||a>0&&a<31&&b>0&&b<31&&footprint.get(i-1)&&footprint.get(i+1)&&footprint.get(i-32)&&footprint.get(i+32))continue;
                int dist=(x-a)*(x-a)+(z-b)*(z-b);
                if(dist<nearest){nearest=dist;bx=a;bz=b;}
            }
            if(nearest>r*r&&!footprint.get(index(x,0,z)))return Map.of();
            alongX=bz==0||bz==31||!footprint.get(bx+32*(bz-1))||!footprint.get(bx+32*(bz+1));
            x=bx;z=bz;
        }
        var bitten=new BitSet();
        for(int a=max(0,x-r);a<=min(31,x+r);a++)for(int b=max(0,z-r);b<=min(31,z+r);b++){
            int distance=(a-x)*(a-x)+(b-z)*(b-z);
            if(distance>r*r)continue;
            // Two cells per incisor, with a shallower groove between adjacent teeth.
            if(gnaw){
                int across=abs(alongX?a-x:b-z);
                if(r>=3&&across%3==2&&distance>(r-2)*(r-2))continue;
            }else if(free&&distance>0&&distance>=(r-1)*(r-1)&&((a*31+b*17+x*13+z*7)&3)==0)continue;
            for(int i=index(a,0,b);i<food.length;i+=1024)if(food[i]!=null)bitten.set(i);
        }
        return removeSelected(bitten);
    }
    private void cut(BitSet bitten){
        for(int i=bitten.nextSetBit(0);i>=0;i=bitten.nextSetBit(i+1)){
            Block removed=food[i];
            food[i]=null;
            // A flowing pool has no cut face; its surface reforms after removal.
            if(removed.name().equals("broth")||removed.name().equals("broth_drip"))continue;
            String token=removed.token();
            if(i%32>0&&!bitten.get(i-1))expose(i-1,4,token);
            if(i%32<31&&!bitten.get(i+1))expose(i+1,5,token);
            if(i%1024>=32&&!bitten.get(i-32))expose(i-32,3,token);
            if(i%1024<992&&!bitten.get(i+32))expose(i+32,2,token);
            if(i>=1024&&!bitten.get(i-1024))expose(i-1024,0,token);
            if(i<food.length-1024&&!bitten.get(i+1024))expose(i+1024,1,token);
        }
    }
    // Carry the actual exposed faces through settling, cuboid merging and replay.
    static int biteMask(String name){
        return name.startsWith("bite_")?Integer.parseInt(name,5,name.indexOf('_',5),10):0;
    }
    void expose(int i,int side,String token){
        Block b=food[i];
        if(b==null||!token.equals(b.token()))return;
        String name=b.name();
        int mask=biteMask(name);
        if((mask&(1<<side))!=0)return;
        if(mask!=0)name=name.substring(name.indexOf('_',5)+1);
        food[i]=new Block("bite_"+(mask|1<<side)+"_"+name,b.tile(),0,0,0,1,1,1,b.token(),b.loose());
    }
    static int orient(int mask,boolean flip,int turns){
        if(flip)mask=(mask&48)|((mask&1)<<1)|((mask&2)>>1)|((mask&4)<<1)|((mask&8)>>1);
        for(int j=0;j<(turns&3);j++)mask=(mask&3)|((mask&4)<<2)|((mask&16)>>1)|((mask&8)<<2)|((mask&32)>>3);
        return mask;
    }
    static Block orient(Block b,boolean flip,int turns){
        if(!flip&&(turns&3)==0)return b;
        int old=biteMask(b.name()),mask=orient(old,flip,turns);
        if(old==mask)return b;
        return new Block("bite_"+mask+b.name().substring(b.name().indexOf('_',5)),b.tile(),b.x(),b.y(),b.z(),b.w(),b.h(),b.d(),b.token(),b.loose());
    }
    private static final int[] STEPS={-1,1,-32,32,-1024,1024};
    private int grounded(int bottom,int[] queue,BitSet held,int top){
        held.clear();
        int end=0;
        for(int i=bottom;i<bottom+1024;i++)if(food[i]!=null){held.set(i);queue[end++]=i;}
        if(supported!=null)for(int i=max(bottom+1024,gripHeight*1024);i<top;i++)
            if(food[i]!=null&&supported.equals(food[i].token())){held.set(i);queue[end++]=i;}
        // A skewer links portions, but is not itself an anchor in mid-air.
        rodHeld=false;
        for(int j=0;j<end;j++){
            int i=queue[j];
            if(skewerAxis!=0&&!rodHeld&&i%1024>=ROD_START&&i%1024<ROD_END
                    &&(i/1024==skewerAxis||i/1024==skewerAxis-1)){
                rodHeld=true;
                for(int x=2;x<30;x++){
                    int axis=index(x,skewerAxis,16);
                    for(int k=axis;k<=axis+1024&&k<food.length;k+=1024)
                        if(food[k]!=null&&!held.get(k)){held.set(k);queue[end++]=k;}
                }
            }
            for(int step:STEPS){
                int k=i+step;
                if(k<0||k>=food.length||food[k]==null||held.get(k))continue;
                if(abs(step)==1&&i/32!=k/32||abs(step)==32&&i/1024!=k/1024)continue;
                // A component supports the food above it, not another portion hanging off its side.
                boolean coherent=food[i].token().equals(food[k].token())&&!food[i].loose()&&!food[k].loose();
                if(step!=1024&&!coherent)continue;
                held.set(k);queue[end++]=k;
            }
        }
        return end;
    }
    // Lifted strands may cross a rim above its top, never through its wall.
    private void checkWalls(){
        for(var b:out.blocks)if(b.y()+b.h()>3)
            for(int y=max(3,b.y());y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)
                for(int x=b.x();x<b.x()+b.w();x++)
                    Craft59.check(food[index(x,y,z)]==null,"食材が器の縁に当たります");
    }
    // Drop disconnected pieces together. Compacting each column would crush hollow rolls.
    private boolean settle(){
        if(skewerAxis!=0){
            int x=2;
            while(x<30&&food[index(x,skewerAxis,16)]==null)x++;
            if(x==30)skewerAxis=0;
        }
        // Tools can reshape or add cells after construction. From here on cells only fall.
        int bottom=burger?0:3072,top=food.length;
        while(top>bottom&&food[top-1]==null)top--;
        int occupied=0;
        for(int i=bottom;i<top;i++)if(food[i]!=null)occupied++;
        int[] queue=new int[occupied];
        BitSet held=new BitSet(top);
        boolean changed=false;
        while(true){
            if(grounded(bottom,queue,held,top)==occupied&&(skewerAxis<=3||rodHeld))return changed;
            boolean moved=false;
            // With no supporting surface, the entire assembly falls the same distance.
            int fall=1024;
            if(held.isEmpty()&&skewerAxis==0){
                int first=bottom+1024;
                while(first<top&&food[first]==null)first++;
                if(first>=top)return changed;
                fall=first/1024*1024-bottom;
            }
            if(skewerAxis>3&&!rodHeld){skewerAxis--;moved=true;}
            for(int i=bottom+1024;i<top;i++)if(food[i]!=null&&!held.get(i)){
                food[i-fall]=food[i];food[i]=null;moved=true;
            }
            if(!moved)return changed;
            changed=true;
        }
    }
    static CurryModel land(CurryModel fresh){
        boolean elevated=false,cleanup=false;
        for(var b:fresh.blocks){
            if(b.token()!=null)elevated|=b.y()>3;
            else cleanup|=b.name().equals("crumb")||b.name().equals("stain");
        }
        if(!elevated&&!cleanup){
            // Every piece starts on the floor, so only footprints can overlap.
            int[] rows=new int[32];
            for(var b:fresh.blocks)if(b.token()!=null){
                int mask=(-1>>>(32-b.w()))<<b.x();
                for(int z=b.z();z<b.z()+b.d();z++){
                    Craft59.check((rows[z]&mask)==0,"食材が重なっています");
                    rows[z]|=mask;
                }
            }
            return fresh;
        }
        var grid=new ServingGrid(fresh,CurryModel.Kind.PLATE);
        if(!grid.settle()&&!cleanup)return fresh;
        return grid.render();
    }
    void stain(int x,int z){if(x>=0&&x<32&&z>=0&&z<32)sauce.set(index(x,0,z));}
    /** Adds visual-only plate debris after a bite; edible cells and mass totals are untouched. */
    void crumbs(List<Block> before,List<Part> parts){
        if(!free)return;
        var byToken=new HashMap<String,Part>();
        for(Part p:parts)byToken.put(p.token(),p);
        int crumbs=0,rice=0;
        for(Block b:before){
            Part p=byToken.get(b.token());
            if(p==null)continue;
            boolean grain=Material58.role(p,"rice")||Material58.role(p,"grain");
            boolean bread=Material58.role(p,"loaf")||Material58.role(p,"bun")||Material58.role(p,"crumb")
                ||Material58.role(p,"flour")||p.product().equals("bread");
            boolean liquid=Material58.role(p,"ketchup")||Material58.role(p,"sauce");
            if(!bread&&!grain&&!liquid)continue;
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                int column=index(x,0,z);
                if(food[column+3072]!=null||food[column+1024*b.y()]!=null||!Plating.inner(x,z))continue;
                if(liquid)stain(x,z);
                int made=grain?rice:crumbs;
                if((bread||grain)&&made<6&&!debris.get(column)&&(made==0||(scatter(column)&7)==0)){
                    debris.set(column);
                    if(grain){grains.set(column);rice++;}else crumbs++;
                }
            }
        }
    }
    void residue(List<Block> before,Set<String> liquids){
        for(Block b:before)if(b.token()!=null&&liquids.contains(b.token()))
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)
                for(int y=b.y();y<b.y()+b.h();y++)if(food[index(x,y,z)]==null){stain(x,z);break;}
    }
    BitSet removal(Map<String,Double> fractions){
        var amount=new HashMap<String,Integer>();
        fractions.forEach((k,f)->{int n=totals.get(k);amount.put(k,f==1?n:min(n-1,(int)round(f*n)));});
        var bitten=new BitSet();
        for(int i=food.length-1;i>=0;i--){
            Block b=food[i];
            if(b!=null&&amount.getOrDefault(b.token(),0)>0){amount.merge(b.token(),-1,Integer::sum);bitten.set(i);}
        }
        return bitten;
    }
    void remove(Map<String,Double> fractions){
        cut(removal(fractions));
        if(free||burger)return;
        // Settle toppings after the player removes a layer underneath them.
        for(int i=3072;i<4096;i++){
            int dest=i;
            for(int j=i;j<food.length;j+=1024)if(food[j]!=null){
                Block b=food[j];food[j]=null;food[dest]=b;dest+=1024;
            }
        }
    }
    private static int scatter(int i){return Integer.rotateLeft(i*0x9e3779b9,11)^i*0x45d9f3b;}
    private boolean same(Block b,int i){
        Block c=food[i];
        return b==c||c!=null&&b.loose()==c.loose()&&c.tile()==b.tile()&&b.token().equals(c.token())&&biteMask(b.name())==biteMask(c.name());
    }
    // Released strands fold onto the nearest low surface instead of remaining a rigid tower.
    void foldStrands(Ware526 ware,Noodles529.Grip grip){
        var sites=new PriorityQueue<Integer>();
        for(int z=0;z<32;z++)for(int x=0;x<32;x++){
            int dx=x-grip.x(),dz=z-grip.z(),distance=dx*dx+dz*dz;
            if(distance>100||!ware.contains(x,z))continue;
            int c=x+32*z,y=32;
            while(y>3&&food[(y-1)*1024+c]==null)y--;
            if(y<32)sites.add(((y*32+distance)<<10)+c);
        }
        for(int i=food.length-1;i>=4096&&!sites.isEmpty();i--){
            var b=food[i];
            if(b==null||!grip.id().equals(b.token()))continue;
            int site=sites.peek(),c=site&1023;
            int dx=c%32-grip.x(),dz=c/32-grip.z();
            int y=((site>>10)-dx*dx-dz*dz)/32;
            if(y+1>=i/1024)continue;
            sites.remove();
            food[y*1024+c]=b;
            food[i]=null;
            sites.add(site+(32<<10));
        }
    }
    CurryModel model(){
        if(free||burger)settle();
        if(free)checkWalls();
        return render();
    }
    private CurryModel render(){
        if(free&&skewerAxis!=0){
            stick();
            if(skewerAxis==3){
                debris.clear(ROD_START,ROD_END);
                sauce.clear(ROD_START,ROD_END);
            }
        }
        // A few non-edible stains remain on the uncovered glaze, not a second food layer.
        sauce.andNot(debris);
        for(int i=debris.nextSetBit(0);i>=0;i=debris.nextSetBit(i+1))
            if(food[i+3072]==null)out.box("crumb",grains.get(i)?2:47,i%32,3,i/32,1,1,1);
        int first=-1;
        boolean stained=false;
        for(int i=sauce.nextSetBit(0);i>=0;i=sauce.nextSetBit(i+1)){
            int x=i%32,z=i/32;
            if(food[i+3072]!=null)continue;
            if(first<0)first=i;
            int grain=scatter(i);
            if((grain&255)>=(free?32:17))continue;
            stained=true;
            int w=1;
            while(w<2+((grain>>>8)&1)&&x+w<32&&sauce.get(i+w)&&food[i+w+3072]==null)w++;
            out.box("stain",(x+z)%3==0?29:28,x,3,z,w,1,1);
            i+=w-1;
        }
        if(free&&!stained&&first>=0)out.box("stain",28,first%32,3,first/32,1,1,1);
        // Packed loose cells separate again when the next action builds its grid.
        for(int y=0;y<32;y++)for(int z=0;z<32;z++)for(int x=0;x<32;x++){
            int i=index(x,y,z);Block b=food[i];if(b==null)continue;
            int w=1,d=1,h=1;
            while(x+w<32&&same(b,i+w))w++;
            depth:while(z+d<32){for(int a=0;a<w;a++)if(!same(b,i+d*32+a))break depth;d++;}
            height:while(y+h<32){for(int j=0;j<d;j++)for(int a=0;a<w;a++)if(!same(b,i+h*1024+j*32+a))break height;h++;}
            for(int k=0;k<h;k++)for(int j=0;j<d;j++)Arrays.fill(food,i+k*1024+j*32,i+k*1024+j*32+w,null);
            out.token=b.token();out.box(b.name(),b.tile(),x,y,z,w,h,d,b.loose());
        }
        return out;
    }
}
