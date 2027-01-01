package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Keep thick pieces intact; fold finer ingredients into the spaces between them. */
final class Stir545 {
    static void apply(Craft59 g){
        g.syntax(2,24,0,1);
        int turns=g.args.length==0?3:g.number(0,1,12);
        fold(g,turns,turns*8);
        String wet=g.effect;
        g.effect="混ぜた · "+turns+"回"+(wet.isEmpty()?"":" · "+wet);
    }
    // Keep the silhouette and all unselected pieces fixed. Each ingredient occupies
    // one interval of spiral phase; a full turn of jitter erases the ribbons.
    static void blend(Craft59 g){
        g.syntax(2,24,1,1);
        int strength=g.number(0,1,100);
        var portions=new LinkedHashMap<String,List<Block>>();
        for(String id:g.ids)portions.put(id,new ArrayList<>());
        int n=0,sx=0,sz=0;
        for(int i=3072;i<g.cells.length;i++){
            Block b=g.cells[i];if(b==null)continue;
            var portion=portions.get(b.token());if(portion==null)continue;
            portion.add(b);n++;sx+=x(i);sz+=z(i);
        }
        for(var portion:portions.values())check(!portion.isEmpty(),"No food to blend");
        double cx=(double)sx/n,cz=(double)sz/n,mix=strength/100.;
        var random=new Random(g.session.variation());
        double offset=random.nextDouble();
        long[] order=new long[n];
        int j=0;
        for(int i=3072;i<g.cells.length;i++){
            Block b=g.cells[i];if(b==null||!portions.containsKey(b.token()))continue;
            double dx=x(i)-cx,dz=z(i)-cz;
            double phase=offset+atan2(dz,dx)/(2*PI)+hypot(dx,dz)*(.09+.15*mix)+y(i)*.06
                +mix*mix*random.nextDouble();
            long rank=(long)((phase-floor(phase))*Integer.MAX_VALUE);
            order[j++]=(rank<<32)|i;
        }
        Arrays.sort(order);
        j=0;
        for(var portion:portions.values())for(Block b:portion)g.cells[(int)order[j++]]=b;
        g.effect="混ぜ合わせた · 分散度 "+strength+"%";
    }
    static void fold(Craft59 g,int turns,int intensity){
        boolean loosen=turns==0;
        var random=new Random(g.session.variation()+turns);
        var selected=new LinkedHashMap<String,List<Block>>();
        for(String id:g.ids)selected.put(id,new ArrayList<>());
        int count=0,sx=0,sz=0;
        for(int i=3072;i<g.cells.length;i++){
            Block b=g.cells[i];if(b==null)continue;
            var cells=selected.get(b.token());if(cells==null)continue;
            cells.add(b);g.cells[i]=null;
            count++;sx+=x(i);sz+=z(i);
        }
        check(count>0,"No food to stir");
        int cx=round(sx/(float)count),cz=round(sz/(float)count);
        boolean sauced=g.ids.stream().anyMatch(id->Liquids511.liquid(g.part(id))&&!Material58.role(g.part(id),"egg"));
        boolean stirring=g.op.equals("stir");
        boolean powdered=stirring&&!g.legacy&&g.ids.stream().anyMatch(id->Powder5214.powder(g.part(id)));
        boolean wetting=powdered||stirring&&!g.legacy&&g.ids.stream().anyMatch(id->Hydrate558.slurrySource(g.part(id)));
        int radius=clamp((int)ceil(sqrt(count/(PI*(2.5-.08*turns)))),4,12);
        var chunks=new BitSet(1024);
        var fine=new ArrayList<Grain550.Packet>();
        for(var entry:selected.entrySet()){
            var p=g.part(entry.getKey());var cells=entry.getValue();
            // Stirring exposes the interior beneath the simmered or wilted surface.
            if(!loosen&&!Liquids511.liquid(p)&&!cells.isEmpty()&&(cells.getFirst().tile()==59||cells.getFirst().tile()==57)){
                var inside=Contact511.surface(cells.getFirst(),Plating.layerTile(p));
                Collections.fill(cells,inside);
            }
            // Newly plated portions use a 1 mm contact layer, not the full thickness of an uncut solid.
            double thickness=p.cut().equals("none")&&!p.inputs().isEmpty()?CookingEngine.defaultMM(p.inputs().getFirst()):p.mm();
            var kind=Grain550.kind(p,loosen||thickness<=6,wetting,g.legacy);
            int side=Liquids511.liquid(p)||kind!=Grain550.Kind.OTHER?1:clamp((int)round(thickness/5.)-turns/6,1,4);
            int volume=side*side*side;
            if(side>=3){
                // Leave channels for sauce between neighbouring pieces.
                int pitch=side+1;
                var sites=new ArrayList<Integer>();
                for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++){
                    if(dx%pitch!=0||dz%pitch!=0||hypot(dx,dz)+side*.5>radius)continue;
                    int x=cx+dx-side/2,z=cz+dz-side/2;
                    if(x>=0&&z>=0&&x+side<=32&&z+side<=32)sites.add(at(x,0,z));
                }
                Collections.shuffle(sites,random);
                site:for(int i:sites){
                    if(cells.size()<volume)break;
                    for(int a=0;a<side;a++)for(int b=0;b<side;b++){
                        int x=x(i)+a,z=z(i)+b;
                        if(!g.ware.contains(x,z)||g.top(x,z)!=3)continue site;
                    }
                    for(int j=0;j<volume;j++)g.put(x(i)+j%side,3+j/(side*side),z(i)+j/side%side,cells.removeLast());
                    for(int row=0;row<side;row++)chunks.set(i+row*32,i+row*32+side);
                }
            }
            Grain550.split(fine,cells,kind,p,intensity,random,powdered,wetting,g.legacy);
        }
        // The first two folds exchange only a fraction of the packets between layers.
        if(turns==1||turns==2){
            int[] moving=new int[fine.size()];
            int n=0;
            for(int i=0;i<fine.size();i++)if(random.nextInt(3)<turns)moving[n++]=i;
            for(int i=n-1;i>0;i--)Collections.swap(fine,moving[i],moving[random.nextInt(i+1)]);
        }else Collections.shuffle(fine,random);
        // Refill from the lowest free surface; distance gives a shallow mound rather than a flat layer.
        double slope=loosen?12./(1+intensity*.065):sauced?2.8:6.;
        Grain550.deposit(g,fine,chunks,cx,cz,slope/(radius*radius),loosen?.5+intensity*.025:.85,random);
    }
}
