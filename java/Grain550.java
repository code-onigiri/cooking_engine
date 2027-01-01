package cooking.engine;

import java.util.*;
import cooking.engine.CookingEngine.Part;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** A packet follows the free surface until it meets a step or another packet. */
final class Grain550 {
    enum Kind { OTHER, RICE, MINCE, SHRED, NOODLE }
    static Kind kind(Part p,boolean loosen){return kind(p,loosen,false,false);}
    static Kind kind(Part p,boolean loosen,boolean wetting){return kind(p,loosen,wetting,false);}
    static Kind kind(Part p,boolean loosen,boolean wetting,boolean legacy){
        if(Noodles529.noodle(p))return Kind.NOODLE;
        if(Material58.role(p,"rice")||!legacy&&Material58.role(p,"grain")&&(wetting||wet(p)))return Kind.RICE;
        if(Material58.role(p,"mince")||p.cut().equals("mince")&&p.inputs().stream().anyMatch(CookingEngine::meat))return Kind.MINCE;
        if((loosen||p.cut().equals("julienne")||p.cut().equals("grate"))&&
            p.inputs().stream().anyMatch(k->CookingEngine.family(k).equals("vegetable")))return Kind.SHRED;
        return Kind.OTHER;
    }
    static void apply(Craft59 g){
        g.syntax(1,1,1,1);
        int intensity=g.number(0,1,100);
        var p=g.part(g.ids.getFirst());
        check(kind(p,true)!=Kind.OTHER,"ご飯・ひき肉・野菜・麺を選んでください");
        Stir545.fold(g,0,intensity);
        g.effect="ほぐした · 強さ "+intensity;
    }

    // Finish absorption only when the remaining bath fits in the hydrated grain.
    static void finish(Craft59 g,String bath){
        long mass=0;
        var grains=new ArrayList<Part>();
        for(var p:g.session.snapshot().parts()){
            if(p.inputs().isEmpty()||!p.inputs().getFirst().equals("grain")
                    ||p.inputs().stream().anyMatch(k->!k.equals("grain")&&!k.equals("water")))continue;
            if(p.tempC()<70||Material58.moisture(p)<.48)return;
            grains.add(p);
            mass+=p.massMg();
        }
        if(grains.isEmpty()||g.part(bath).massMg()>mass*.12)return;
        g.clear(bath);
        for(var p:grains){
            String id=p.token();
            if(p==grains.getLast())g.session.execute("combine "+id+" "+bath);
            else{
                double f=p.massMg()/(double)mass;
                if(g.part(bath).massMg()*f>=5)g.session.execute("infuse "+bath+" "+id+" "+f);
            }
            mass-=p.massMg();
            g.session.execute("convert "+id+" rice");
            Hydrate558.swell(g,id,p.massMg());
        }
        g.pooled=new ArrayList<>(g.pooled);
        g.pooled.add(bath);
        g.ids.remove(bath);
        g.effect+=" · 炊き上がり";
    }

    private static boolean wet(Part p){
        return p.brothMg()>0||p.inputs().stream().anyMatch(k->switch(CookingEngine.role(k)){
            case "water","broth","soup","stock409","milk" -> true;
            default -> false;
        });
    }

    record Packet(List<Block> cells,int start,int end,double bend){}
    static void split(List<Packet> packets,List<Block> cells,Kind kind,Part p,int intensity,Random rng,boolean powdered,boolean wetting,boolean legacy){
        double bend=kind==Kind.NOODLE?.13+.44*Noodles529.profile(p).curl():kind==Kind.MINCE?.85:0;
        for(int i=0;i<cells.size();){
            int size=switch(kind){
                case RICE -> {
                    if(legacy||!wet(p)&&!wetting)yield rng.nextInt(1,4);
                    double moisture=clamp((Material58.moisture(p)-.18)*2.4,0,1);
                    double cooked=clamp(max(p.coreSet(),(p.tempC()-45)/35),0,1);
                    yield rng.nextInt(1,4+(int)round(4*moisture*(.35+.65*cooked)));
                }
                case MINCE -> rng.nextInt(2,8-intensity/20);
                case SHRED -> rng.nextInt(4,10);
                case NOODLE -> rng.nextInt(14,32);
                default -> {
                    if(!legacy&&Powder5214.powder(p)){
                        double wet=clamp((Material58.moisture(p)-.18)*2.5,0,1);
                        yield wet==0?1:rng.nextInt(1,3+(int)round(3*wet));
                    }
                    yield !legacy&&powdered&&paste(p)?rng.nextInt(4,11):1;
                }
            };
            int end=min(i+size,cells.size());
            packets.add(new Packet(cells,i,end,bend));i=end;
        }
    }

    private static boolean paste(Part p){
        return Liquids511.liquid(p)&&(Material58.role(p,"batter")||Flow517.viscosity(p)>=.38);
    }

    private record Site(int i,double head){}
    private static final int[] STEP={1,32,-1,-32};
    static void deposit(Craft59 g,List<Packet> packets,BitSet chunks,int cx,int cz,double slope,double scatter,Random rng){
        var queue=new PriorityQueue<Site>(Comparator.comparingDouble(Site::head));
        var surface=new Site[1024];
        for(int z=0;z<32;z++)for(int x=0;x<32;x++)if(g.ware.contains(x,z)){
            int y=g.top(x,z);if(y>=32)continue;
            int col=x+32*z,distance=(x-cx)*(x-cx)+(z-cz)*(z-cz);
            double head=y+slope*distance+(chunks.get(col)?2:0)+rng.nextDouble()*scatter;
            queue.add(surface[col]=new Site(at(x,y,z),head));
        }
        for(var packet:packets){
            int dir=rng.nextInt(4);Site next=null;
            for(int j=packet.start;j<packet.end;j++){
                if(next==null)do{
                    check(!queue.isEmpty(),"器に空きがありません");
                    next=queue.remove();
                }while(surface[next.i%1024]!=next); // Already used by a neighbouring path.
                int i=next.i,col=i%1024;
                g.put(x(i),y(i),z(i),packet.cells.get(j));
                surface[col]=null;
                if(y(i)<31)queue.add(surface[col]=new Site(i+1024,next.head+1));
                next=null;
                if(j+1==packet.end)break;
                int turn=rng.nextBoolean()?1:-1;
                if(rng.nextDouble()<packet.bend)dir=(dir+turn)&3;
                for(int k=0;k<(packet.bend>0?3:1);k++){
                    int d=(dir+(k==0?0:k==1?turn:-turn))&3;
                    int q=col+STEP[d];
                    if(q<0||q>=1024||abs(x(q)-x(i))>1)continue;
                    var site=surface[q];
                    if(site!=null&&y(site.i)==y(i)){next=site;dir=d;break;}
                }
            }
        }
        if(g.op.equals("stir")&&!g.legacy)Hydrate558.stirWet(g,g.args.length==0?3:Integer.parseInt(g.args[0]));
    }
}
