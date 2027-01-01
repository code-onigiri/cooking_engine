package cooking.engine;

import java.util.*;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Local film retention and capillary uptake on the plated grid. */
final class Coat549 {
    private Coat549(){}
    static final int[] FACES={-1024,1,-1,32,-32,1024};

    static boolean edge(int i,int step){
        return step==1&&x(i)==31||step==-1&&x(i)==0||step==32&&z(i)==31||step==-32&&z(i)==0;
    }

    static void bond(Craft59 g){apply(g,true);}

    // A patch belongs to the substrate after fusion, including its share of the film mass.
    static long fuse(Craft59 g,String id,String base,BitSet supply,int seconds){
        var src=g.part(id);
        int volume=g.cellsFor(id),area=supply.cardinality();
        double rate=Bond556.tack(src)*(.5+Material58.adhesion(g.part(base)));
        int limit=min(volume-1,(int)round(area*.55*-expm1(-seconds*rate/30.)));
        if(limit<=0||src.massMg()/(double)volume*min(limit,volume-limit)<5)return 0;
        g.session.execute("infuse "+id+" "+base+" "+limit/(double)volume);
        int credit=area/2;
        for(int i=supply.nextSetBit(0);i>=0;i=supply.nextSetBit(i+1)){
            credit+=limit;
            if(credit<area)continue;
            credit-=area;
            g.cells[i]=pixel(g.cells[i],base);
        }
        return src.massMg()-g.part(id).massMg();
    }

    private static void blister(Craft59 g,String id,String base,BitSet supply,int seconds){
        var food=g.part(base);var film=g.part(id);
        double heat=max(food.tempC(),film.tempC());
        check(heat>=60,"具か衣を加熱してから浮かせてください");
        // A set film traps steam into blisters; one welded tight to the substrate cannot lift.
        double seal=.5+.5*Matter554.cooked(film);
        double weld=Bond556.strength(Bond556.surface(film),Bond556.surface(food))/1100.;
        double steam=clamp((heat-55)/45.,.1,1.)*Material58.moisture(food)*seal*clamp(1-weld,.3,1);
        int limit=max(1,(int)(supply.cardinality()*.55*-expm1(-seconds*steam/20.)));
        int lifted=0;
        for(int i=supply.nextSetBit(0);i>=0;i=supply.nextSetBit(i+1)){
            if(!g.is(i-1024,base))continue;
            int top=i;
            while(g.is(top+1024,id))top+=1024;
            if(top+1024>=g.cells.length||g.cells[top+1024]!=null)continue;
            // Keep anchored seams around pockets and leave covered columns in place.
            boolean lift=lifted<limit&&x(i)%3!=0&&z(i)%3!=0;
            for(int j=top;j>=i;j-=1024)
                g.cells[lift?j+1024:j]=Contact511.surface(g.cells[j],63);
            if(lift){g.cells[i]=null;lifted++;}
            else if(top==i&&x(i)%3==0&&z(i)%3!=0){
                // Fold a neighbouring edge up as a rib; a diagonal-only blister falls back under gravity.
                int donor=i+32;
                if(supply.get(donor)&&g.is(donor,id)&&!g.is(donor+1024,id)&&z(donor)%3==0){
                    g.cells[i+1024]=Contact511.surface(g.cells[donor],63);
                    g.cells[donor]=null;supply.clear(donor);
                }
            }
        }
        check(lifted>0,"具の上に衣を広げ、上に空きを作ってください");
        g.effect="蒸気で衣が浮いた · "+lifted+" 面";
    }

    static void apply(Craft59 g){apply(g,false);}

    private static void apply(Craft59 g,boolean bond){
        String id=g.ids.getFirst();var src=g.part(id);
        if(g.op.equals("batter")){
            Flow517.apply(g);
            coverage(g,src.massMg()-g.part(id).massMg());
            return;
        }
        boolean soak=g.op.equals("soak");
        g.syntax(2,soak||bond?2:24,1,1);int seconds=g.number(0,1,bond?600:3600);
        boolean cheese=Bond556.primary(src).equals("cheese");
        boolean powder=Material58.role(src,"flour")||Material58.role(src,"crumb");
        boolean coating=powder||Material58.role(src,"batter");
        boolean film=coating||Material58.role(src,"oil");
        check(cheese?src.tempC()>=43:powder||Liquids511.liquid(src),"衣・液体・溶けたチーズを先に選んでください");
        check(!soak||!cheese&&src.waterMg()>0,"染み込ませる液体を選んでください");
        var contacts=new LinkedHashMap<String,BitSet>();
        for(String base:g.ids.subList(1,g.ids.size()))contacts.put(base,new BitSet());
        var supply=new BitSet();
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id))for(int step:FACES){
            int j=i+step;
            if(edge(i,step)||j<3072||j>=g.cells.length||g.cells[j]==null)continue;
            var hit=contacts.get(g.cells[j].token());
            if(hit!=null){hit.set(j);supply.set(i);}
        }
        for(var hit:contacts.values())check(!hit.isEmpty(),"選んだ食材すべてに衣や液体を触れさせてください");
        if(bond){
            String base=g.ids.getLast();
            var bread=g.part(base);
            boolean wick=Material58.role(bread,"loaf")||Material58.role(bread,"bun")||Material58.role(bread,"crumb");
            if(coating){
                blister(g,id,base,supply,seconds);
                g.session.waitSeconds(seconds);
                return;
            }
            if(cheese||Material58.role(src,"egg")||Material58.role(src,"white")||Material58.role(src,"yolk")
                    ||!wick&&Bond556.tack(src)>0){
                long taken=fuse(g,id,base,supply,seconds);
                check(taken>0,"接触面を広げるか、付着時間を延ばしてください");
                g.session.waitSeconds(seconds);
                g.effect=(cheese?"チーズが溶着":"付着")+" · "+taken+" mg ／ 接触面 "+supply.cardinality();
                return;
            }
            check(src.waterMg()>0&&wick,"水分のあるソースとパンを選んでください");
            soak=true;
        }
        var shape=g.shape(id);
        if(cheese){
            Contact511.melt(g,id,shape);g.session.waitSeconds(seconds);
            g.effect="溶けたチーズが表面に沿って垂れた";return;
        }
        double mobility=1-.8*g.phase.viscosity(src);
        double progress=-expm1(-seconds*mobility/30.);
        double available=src.massMg()*min(.9,2.*supply.cardinality()/shape.volume())*progress;
        int area=contacts.values().stream().mapToInt(BitSet::cardinality).sum();
        long remaining=src.massMg();
        for(var e:contacts.entrySet()){
            String base=e.getKey();var dst=g.part(base);var hit=e.getValue();
            boolean dip=!film&&src.waterMg()>0&&Moisture5132.fried(g,dst);
            boolean porous=dip||Material58.role(dst,"loaf")||Material58.role(dst,"bun")||Material58.role(dst,"crumb")
                    ||Material58.role(dst,"flour")||Material58.role(dst,"rice")||Bond556.seaweed(dst);
            check(!soak||porous,"パンやご飯など水分を吸う食材を選んでください");
            boolean absorb=porous&&(!film||soak);
            // A film wets and grips a moist surface; a dry or frying-hot one sheds it.
            double damp=clamp(Material58.moisture(dst)*1.6,.2,1);
            double repel=1-clamp((dst.tempC()-95)/75.,0,.65);
            double capacity=dip?hit.cardinality()*90.:absorb?max(0,.82*dst.massMg()-dst.waterMg()):
                    hit.cardinality()*(45+130*Material58.adhesion(dst)+100*g.phase.viscosity(src))*damp*repel;
            double uptake=min(capacity*progress,available*hit.cardinality()/area);
            check(uptake>=5,"液量が少なすぎるか、これ以上染み込みません");
            g.session.execute("infuse "+id+" "+base+" "+uptake/remaining);
            remaining=g.part(id).massMg();
            if(dip){
                Moisture5132.dip(g,dst,hit);
                continue;
            }
            int depth=absorb?(int)(3*progress):0;
            int soakedTile=Bond556.seaweed(dst)?25:59;
            if(bond){
                // Advance from the existing wet front. Commit all rays together so they cannot feed each other.
                var wet=new BitSet();
                int reach=max(1,(int)sqrt(seconds*mobility/4));
                for(int i=hit.nextSetBit(0);i>=0;i=hit.nextSetBit(i+1))for(int step:FACES)if(g.is(i+step,id)){
                    int j=i;
                    while(g.is(j,base)&&g.cells[j].tile()==59)j-=step;
                    for(int n=0;n<reach&&g.is(j,base);n++,j-=step)wet.set(j);
                }
                for(int j=wet.nextSetBit(0);j>=0;j=wet.nextSetBit(j+1))
                    g.cells[j]=Contact511.surface(g.cells[j],59);
                continue;
            }
            for(int i=hit.nextSetBit(0);i>=0;i=hit.nextSetBit(i+1)){
                g.cells[i]=Contact511.surface(g.cells[i],film&&!soak?63:soakedTile);
                if(depth>0)for(int step:FACES)if(g.is(i+step,id)){
                    for(int n=1;n<=depth&&g.is(i-step*n,base);n++){
                        int j=i-step*n;g.cells[j]=Contact511.surface(g.cells[j],soakedTile);
                    }
                }
            }
        }
        // Drain each contacting column from its free surface, never from under another food.
        long taken=src.massMg()-remaining;
        int drain=min(shape.volume()-1,(int)round(shape.volume()*(taken/(double)src.massMg())));
        for(int i=supply.nextSetBit(0);i>=0&&drain>0;i=supply.nextSetBit(i+1)){
            int j=i;while(g.is(j+1024,id))j+=1024;
            if(j+1024<g.cells.length&&g.cells[j+1024]!=null)continue;
            while(j>=i&&drain>0&&g.is(j,id)){g.cells[j]=null;j-=1024;drain--;}
        }
        g.session.execute("store room "+seconds);
        g.effect=(film&&!soak?"衣が付着: ":"染み込み: ")+taken+" mg ／ 接触面 "+area;
    }

    private static void coverage(Craft59 g,long attached){
        String base=g.ids.get(1);int force=g.number(0,1,100);
        int bound=0;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,base)&&g.cells[i].tile()==63)bound++;
        // The mass per visible patch falls as pressing spreads the film thinner.
        double cover=min(1.,attached/(max(1,bound)*(120.-force)));
        int kept=bound;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,base)&&g.cells[i].tile()==63
                &&(i+1024>=g.cells.length||g.cells[i+1024]==null)&&floorMod(i*47,101)>=cover*101){
            g.cells[i]=null;kept--;
        }
        g.effect+=" ／ 密着面 "+kept;
    }
}
