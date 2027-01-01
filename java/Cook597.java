package cooking.engine;

import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Steeping changes occupied volume, not the portions accounted for by the session. */
final class Cook597 {
    static void apply(Craft59 g){
        boolean fry=g.op.equals("fry");
        boolean wet=g.op.equals("simmer")||g.op.equals("boil");
        if(!fry&&!wet&&!g.op.equals("pan")&&!g.op.equals("bake")&&!g.op.equals("steam"))return;
        String bath=wet||fry?g.ids.getFirst():"";
        int changed=0;
        for(var p:g.session.snapshot().parts()){
            String id=p.token();
            if(id.equals(bath)||!g.ids.contains(id))continue;
            if(fry){
                if(p.frySeconds()<=0)continue;
                double steam=.75*-expm1(-p.frySeconds()/30.);
                for(int i=4096;i<g.cells.length-1024;i++){
                    // One bubble over a film on a solid substrate. Re-frying cannot stack bubbles.
                    if(!g.is(i,id)||g.cells[i].tile()!=63||g.cells[i-1024]==null||g.cells[i-1024].tile()==63
                            ||floorMod(47*i,101)>=101*steam)continue;
                    int j=i+1024;
                    while(g.is(j,bath))j+=1024;
                    if(j>=g.cells.length||g.cells[j]!=null)continue;
                    for(;j>i;j-=1024)g.cells[j]=g.cells[j-1024];
                    changed++;
                }
                continue;
            }
            if(p.inputs().isEmpty()||Liquids511.liquid(p)||Noodles529.noodle(p)||p.product().equals("bone"))continue;
            String key=p.inputs().getFirst(),family=CookingEngine.family(key);
            double heat=Matter554.cooked(p),damage=heat*p.breakdown();
            if(heat==0)continue;
            boolean fish=family.equals("fish"),tofu=CookingEngine.hasRole(key,"tofu");
            if(fish||tofu){
                if(damage>(fish?.12:.25)){
                    boolean across=p.craft()!=null&&"across".equals(p.craft().fiber());
                    int n=split(g,id,bath,fish,across);
                    if(n>0)g.effect+=(fish?" · 身がほぐれた ":" · 豆腐に亀裂 ")+n+" か所";
                }
                continue;
            }
            if(!wet)continue; // Material58 already contracts dry meat and wilts leaves.
            if(family.equals("meat")){
                double shrink=.16*heat*-expm1(-Integer.parseInt(g.args[0])/180.);
                int n=trim(g,id,bath,false,shrink);
                if(n>0)g.effect+=" · 肉が収縮 "+n+" か所";
                continue;
            }
            if((family.equals("vegetable")||family.equals("tuber"))&&damage>.12){
                int n=trim(g,id,bath,true,.15*damage);
                if(n>0)g.effect+=" · 軟化して角が丸くなった "+n+" か所";
            }
            if(p.breakdown()>.5){
                double erosion=(p.breakdown()-.5)*2*(1-Matter554.of(p).tensile())*heat;
                changed+=crumble(g,id,bath,erosion);
            }
        }
        if(changed>0)g.effect+=(fry?" · 衣が膨らんだ ":" · 煮崩れ ")+changed+" か所";
    }

    // Only a bath can move with the surface. A topping shields the entire column.
    private static int surface(Craft59 g,int x,int z,String bath){
        int i=at(x,g.top(x,z)-1,z);
        while(g.is(i,bath))i-=1024;
        return i;
    }

    private static void lower(Craft59 g,int i,String bath){
        while(g.is(i+1024,bath)){g.cells[i]=g.cells[i+1024];i+=1024;}
        g.cells[i]=null;
    }

    // Roots lose sharp corners first; muscle contracts along the whole exposed rim.
    private static int trim(Craft59 g,String id,String bath,boolean corners,double fraction){
        var s=g.shape(id);
        int budget=(int)round(s.volume()*fraction);
        if(budget==0)return 0;
        // Classify before moving: a rounded corner must not expose a whole row in one pass.
        var rim=new java.util.BitSet();
        for(int z=s.z();z<s.z()+s.d();z++)for(int x=s.x();x<s.x()+s.w();x++){
            if(!g.ware.contains(x,z))continue;
            int i=surface(g,x,z,bath);
            if(!g.is(i,id)||!g.is(i-1024,id))continue;
            boolean side=x==s.x()||x==s.x()+s.w()-1||!g.is(i-1,id)||!g.is(i+1,id);
            boolean end=z==s.z()||z==s.z()+s.d()-1||!g.is(i-32,id)||!g.is(i+32,id);
            if(corners?side&&end:side||end)rim.set(i);
        }
        int count=rim.cardinality(),n=min(count,budget),step=0;
        for(int i=rim.nextSetBit(0);i>=0;i=rim.nextSetBit(i+1)){
            step+=n;
            if(step>=count){lower(g,i,bath);step-=count;}
        }
        return n;
    }

    // Fold a surface voxel onto its neighbour: repeated oblique flakes along fish
    // grain, one jagged central fissure in a gel. Leave the supporting layer intact.
    private static int split(Craft59 g,String id,String bath,boolean fish,boolean across){
        var s=g.shape(id);
        int width=across?s.d():s.w(),depth=across?s.w():s.d(),n=0;
        for(int v=0;v<depth;v++){
            int start=fish?1+v/2%3:width/2-1+v/2%2;
            for(int u=max(0,start);u+1<width;u+=fish?3:width){
                int x=s.x()+(across?v:u),z=s.z()+(across?u:v);
                int a=x+(across?0:1),b=z+(across?1:0);
                if(!g.ware.contains(x,z)||!g.ware.contains(a,b))continue;
                int i=surface(g,x,z,bath),j=surface(g,a,b,bath);
                if(!g.is(i,id)||!g.is(i-1024,id)||!g.is(j,id)||y(j)>y(i)||g.cells[i].name().equals("skin"))continue;
                int top=at(a,g.top(a,b),b);
                if(top>=g.cells.length)continue;
                for(int k=top;k>j+1024;k-=1024)g.cells[k]=g.cells[k-1024];
                g.cells[j+1024]=g.cells[i];
                lower(g,i,bath);n++;
            }
        }
        return n;
    }

    // Slough exposed edges into lower neighbouring columns, leaving toppings and the core intact.
    private static int crumble(Craft59 g,String id,String bath,double erosion){
        int moved=0;
        for(int z=0;z<32;z++)for(int x=0;x<32;x++){
            if(!g.ware.contains(x,z)||floorMod(x*47+z*31,101)>=101*erosion)continue;
            int i=surface(g,x,z,bath),y=y(i);
            if(!g.is(i,id)||!g.is(i-1024,id))continue;
            for(int n=0;n<4;n++){
                int dir=(n+x+z)%4;
                int u=x+(dir==0?1:dir==1?-1:0),v=z+(dir==2?1:dir==3?-1:0);
                if(!g.ware.contains(u,v))continue;
                int h=g.top(u,v),j=at(u,h,v);
                if(h>=y||h>3&&!g.is(j-1024,bath)&&!g.is(j-1024,id))continue;
                g.cells[j]=g.cells[i];
                lower(g,i,bath);moved++;break;
            }
        }
        return moved;
    }
}
