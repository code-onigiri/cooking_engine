package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;

/** Settle existing voxels, not another mass-derived pour. */
final class Bath576 {
    static void apply(Craft59 g){
        g.syntax(1,24,1,1);
        int seconds=g.number(0,1,600);
        String id=g.ids.getFirst();
        var soup=g.part(id);
        check(g.ware.deep()&&Noodles529.broth(soup),"深い器で汁を先頭に選んでください");
        check(g.ids.size()==g.session.snapshot().parts().size(),"器の食材をすべて選んでください");
        var origin=g.shape(id);
        var light=new HashSet<String>();
        var oils=new LinkedHashMap<String,Shape>();
        var suspended=new LinkedHashMap<String,Integer>();
        var fine=new HashMap<String,Integer>();
        int dispersed=0;
        double now=g.session.waitSeconds(seconds).clockSeconds();
        g.phase.rest(soup,soup,now,seconds);
        for(String key:g.ids.subList(1,g.ids.size())){
            var p=g.part(key);
            if(Liquids511.oil(p)){
                g.phase.rest(soup,p,now,seconds);
                var shape=g.shape(key);
                oils.put(key,shape);
                int mixed=(int)Math.round(shape.volume()*g.phase.emulsion(key));
                suspended.put(key,mixed);dispersed+=mixed;
            }
            else if(Phase586.powder(p)){
                g.phase.rest(soup,p,now,seconds);
                int mixed=(int)Math.round(g.shape(key).volume()*(1-g.phase.sediment(key)));
                fine.put(key,mixed);
                suspended.put(key,mixed);dispersed+=mixed;
            }
            else if(Matter554.leaf(p)||Matter554.cracker(p)||Material58.role(p,"loaf")||Material58.role(p,"bun")||Material58.role(p,"crumb"))light.add(key);
        }
        var basin=g.ware.basin();
        int[] head=new int[1024],floating=new int[1024];
        Block[] raft=new Block[29];
        // Keep each solid's footprint and vertical material order. Dense cells rest on the floor.
        for(int c=basin.nextSetBit(0);c>=0;c=basin.nextSetBit(c+1)){
            int bottom=3,n=0;
            for(int i=c+3072;i<g.cells.length;i+=1024){
                var b=g.cells[i];if(b==null)continue;
                g.cells[i]=null;
                if(id.equals(b.token())||oils.containsKey(b.token()))continue;
                int mixed=fine.getOrDefault(b.token(),0);
                if(mixed>0){fine.put(b.token(),mixed-1);continue;}
                if(light.contains(b.token()))raft[n++]=b;
                else g.cells[c+1024*bottom++]=b;
            }
            for(int j=0;j<n;j++)g.cells[c+1024*(bottom+j)]=raft[j];
            floating[c]=n;
            head[c]=bottom+n/2; // half the raft displaces liquid
        }
        int tile=g.phase.emulsion(id)>0?61:g.phase.gel(id)>.05?59:Material58.role(soup,"stock409")?21:45;
        var broth=new Block("broth",tile,0,0,0,1,1,1,id);
        int remaining=origin.volume()+dispersed;
        var columns=nearest(basin,origin.cx(),origin.cz());
        for(int level=3;level<3+g.ware.depth&&remaining>0;level++)for(int site:columns){
            int c=site&1023;
            if(head[c]!=level)continue;
            int n=floating[c],base=c+1024*(level-n/2);
            check(base+1024*n<g.cells.length,"具が器からあふれます");
            for(int j=n;j>0;j--)g.cells[base+1024*j]=g.cells[base+1024*(j-1)];
            g.cells[base]=broth;
            head[c]++;
            if(--remaining==0)break;
        }
        check(remaining==0,"汁が器からあふれます");
        // Replace a quota of the pooled volume with droplets, not extra oil on top.
        int pool=origin.volume()+dispersed;
        for(var entry:suspended.entrySet()){
            int quota=entry.getValue();
            if(quota==0)continue;
            boolean oil=oils.containsKey(entry.getKey());
            var drop=new Block(oil?"oil":"suspension",oil?61:tile,0,0,0,1,1,1,entry.getKey());
            int error=pool/2;
            for(int i=3072;i<g.cells.length;i++)if(g.cells[i]==broth){
                error+=quota;
                if(error>=pool){g.cells[i]=drop;error-=pool;}
            }
            pool-=quota;
        }
        int films=0;
        // Spread each oil phase across exposed liquid before adding a second layer.
        for(var entry:oils.entrySet()){
            var s=entry.getValue();
            var film=new Block("oil",29,0,0,0,1,1,1,entry.getKey());
            remaining=s.volume()-suspended.get(entry.getKey());
            if(remaining==0)continue;
            films++;
            columns=nearest(basin,s.cx(),s.cz());
            for(int level=4;level<3+g.ware.depth&&remaining>0;level++)for(int site:columns){
                int c=site&1023;
                if(floating[c]!=0||head[c]!=level)continue;
                int i=c+1024*level;
                var below=g.cells[i-1024];
                if(!id.equals(below.token())&&!oils.containsKey(below.token()))continue;
                g.cells[i]=film;head[c]++;
                if(--remaining==0)break;
            }
            check(remaining==0,"油膜を広げる液面が足りません");
        }
        Liquids511.bubbles(g,id);
        g.effect="静置 "+seconds+"秒 · 浮いた具 "+light.size()+" · 沈んだ具 "+(g.ids.size()-1-light.size()-oils.size())+" · 油膜 "+films;
    }

    // Preserve the actual remainder while the spoon is in the air, not the pre-bite mass.
    static void refill(Block[] cells,Ware526 ware,String id){
        int remaining=0;
        Block broth=null;
        // Include the bead left on lifted strands, even above the rim.
        for(int i=3072;i<cells.length;i++){
            var b=cells[i];
            if(b==null||!id.equals(b.token()))continue;
            if(broth==null||b.name().equals("broth"))broth=b;
            remaining++;cells[i]=null;
        }
        if(remaining==0)return;
        fill(cells,ware,broth,remaining);
    }
    static void fill(Block[] cells,Ware526 ware,Block broth,int remaining){
        int limit=(3+ware.depth)*1024;
        if(!broth.name().equals("broth"))
            broth=new Block("broth",broth.tile()==62?45:broth.tile(),0,0,0,1,1,1,broth.token());
        var sites=nearest(ware.basin(),16,16);
        for(int floor=3072;floor<limit;floor+=1024)for(int site:sites){
            int i=floor+(site&1023);
            if(cells[i]!=null)continue;
            cells[i]=broth;
            if(--remaining==0)return;
        }
        throw new IllegalArgumentException("器に汁が収まりません");
    }

    private static int[] nearest(BitSet basin,int cx,int cz){
        return basin.stream().map(c->{
            int dx=x(c)-cx,dz=z(c)-cz;
            return ((dx*dx+dz*dz)<<10)|c;
        }).sorted().toArray();
    }
}
