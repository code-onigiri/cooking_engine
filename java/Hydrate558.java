package cooking.engine;

import cooking.engine.CurryModel.Block;
import java.util.BitSet;

import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

final class Hydrate558 {
    private Hydrate558() {}


    // A pore can only be fed through a shared face. Rays stop at air or another ingredient.
    record Contact(BitSet pores,BitSet supply,int sourceVolume,int targetVolume){
        double available(){
            return supply.cardinality()/(double)sourceVolume;
        }
        double accessible(){
            return pores.cardinality()/(double)targetVolume;
        }
        void wet(Block[] cells){
            for(int i=pores.nextSetBit(0);i>=0;i=pores.nextSetBit(i+1))
                if(cells[i].tile()!=59)cells[i]=Contact511.surface(cells[i],59);
        }
        void drain(Block[] cells,String id,double fraction){
            int count=min(sourceVolume-1,(int)round(sourceVolume*fraction));
            for(int i=supply.nextSetBit(0);i>=0&&count>0;i=supply.nextSetBit(i+1)){
                int j=i;
                while(matches(cells,j+1024,id))j+=1024;
                if(j+1024<cells.length&&cells[j+1024]!=null)continue;
                while(j>=i&&count>0&&matches(cells,j,id)){
                    cells[j]=null;j-=1024;count--;
                }
            }
        }
    }

    private static boolean matches(Block[] cells,int i,String id){
        return i>=3072&&i<cells.length&&cells[i]!=null&&id.equals(cells[i].token());
    }

    static Contact contact(Block[] cells,String src,String dst,int depth){
        var pores=new BitSet();var supply=new BitSet();
        int sourceVolume=0,targetVolume=0;
        for(int i=3072;i<cells.length;i++){
            if(matches(cells,i,dst))targetVolume++;
            if(!matches(cells,i,src))continue;
            sourceVolume++;
            for(int step:Coat549.FACES){
                int j=i;
                for(int n=0;n<depth;n++){
                    if(Coat549.edge(j,step))break;
                    j+=step;
                    if(!matches(cells,j,dst))break;
                    supply.set(i);pores.set(j);
                }
            }
        }
        return new Contact(pores,supply,sourceVolume,targetVolume);
    }

    private static boolean paste(cooking.engine.CookingEngine.Part p){
        return p.product().equals("batter")||p.product().equals("dough")||p.product().equals("wrapper")
            ||Liquids511.liquid(p)&&(Material58.role(p,"batter")||Flow517.viscosity(p)>=.45);
    }
    private static boolean aqueous(cooking.engine.CookingEngine.Part p){
        return p.waterMg()>=5&&!Liquids511.oil(p)&&(Liquids511.liquid(p)||paste(p));
    }
    static boolean slurrySource(cooking.engine.CookingEngine.Part p){
        return aqueous(p)&&p.waterMg()>.45*p.massMg()
            &&!Material58.role(p,"egg")&&!Material58.role(p,"white")&&!Material58.role(p,"yolk");
    }
    private static boolean absorbent(cooking.engine.CookingEngine.Part p){
        if(p.inputs().isEmpty()||p.tempC()<0)return false;
        if(Powder5214.powder(p)||paste(p))return true;
        return switch(CookingEngine.role(p.inputs().getFirst())){
            case "rice","grain","crumb","loaf","bun" -> true;
            default -> false;
        };
    }
    private static double capacity(cooking.engine.CookingEngine.Part p){
        long dry=p.massMg()-p.waterMg();
        if(Powder5214.powder(p))return max(0,.72*dry-p.waterMg());
        if(paste(p))return max(0,.62*p.massMg()-p.waterMg());
        return max(0,.82*p.massMg()-p.waterMg());
    }

    /** Mechanical stirring wets only the faces actually touching after redistribution. */
    static void stirWet(Craft59 g,int turns){
        var sources=new java.util.ArrayList<String>();var targets=new java.util.ArrayList<String>();
        for(String id:g.ids){
            var p=g.part(id);
            if(aqueous(p))sources.add(id);
            if(absorbent(p))targets.add(id);
        }
        if(sources.isEmpty()||targets.isEmpty())return;
        long movedTotal=0;int clumps=0;
        for(String target:targets)for(String source:sources){
            if(source.equals(target))continue;
            var src=g.part(source);var dst=g.part(target);
            if(src.massMg()<20||src.waterMg()<5)continue;
            boolean powder=Powder5214.powder(dst);
            if(!powder&&!slurrySource(src))continue;
            var matter=Matter554.of(dst);
            var contact=contact(g.cells,source,target,powder?2:1+(int)round(matter.absorption()));
            if(contact.supply().isEmpty()||contact.targetVolume()==0)continue;
            double capacity=capacity(dst);
            if(capacity<5)continue;
            double viscosity=g.phase.viscosity(src);
            double bound=paste(src)?.45:1;
            double shear=min(.45,(.055+.025*matter.absorption())*turns*(1-.55*viscosity)*bound);
            double cellMg=dst.massMg()/(double)contact.targetVolume();
            double capillary=contact.pores().cardinality()*cellMg*(.14+.22*matter.absorption())*Flow517.wetting(src);
            double uptake=min(capacity,min(src.massMg()*shear,capillary));
            if(uptake<5)continue;
            long before=src.massMg(),targetBefore=dst.massMg();
            g.session.execute("infuse "+source+" "+target+" "+min(.9,uptake/before));
            long after=g.part(source).massMg(),moved=before-after;
            if(moved<=0)continue;
            contact.wet(g.cells);
            contact.drain(g.cells,source,moved/(double)before);
            long dry=max(1,dst.massMg()-dst.waterMg());
            if(powder)
                clumps+=Powder5214.consolidate(g.grid,target,contact.pores(),moved/(double)dry,g.session.variation()+turns,viscosity);
            else if(!paste(dst))swell(g,target,targetBefore);
            movedTotal+=moved;
        }
        if(movedTotal>0)g.effect="吸水 "+movedTotal+" mg"+(clumps>0?" · ダマ "+clumps+"か所":"");
    }

    static void apply(Craft59 g){
        if(g.op.equals("dry")){
            dry(g);
            return;
        }
        g.syntax(2,2,1,1);
        int seconds=g.number(0,1,3600);
        var src=g.part(g.ids.getFirst());var dst=g.part(g.ids.getLast());
        check(Liquids511.liquid(src)&&!src.main()&&Material58.moisture(src)>.45,"水や煮汁を先に選んでください");
        check(!Liquids511.liquid(dst)&&dst.tempC()>=0,"凍っていない固形の食材を選んでください");
        var matter=Matter554.of(dst);
        double exposure=seconds*matter.absorption()*(1-.8*g.phase.viscosity(src));
        boolean dip=Moisture5132.fried(g,dst);
        var contact=contact(g.cells,src.token(),dst.token(),dip?1:1+(int)sqrt(exposure/6));
        check(!contact.supply().isEmpty(),"水分と食材が触れるように置いてください");
        // Water capacity is relative to the solids, not the growing wet mass.
        double capacity=(dst.massMg()-dst.waterMg())*(1+4*matter.retention())-dst.waterMg();
        double progress=-expm1(-exposure/90.);
        double accessible=dip?contact.pores().cardinality()*90.:capacity*contact.accessible();
        double fraction=min(min(.90,2*contact.available()),accessible/src.massMg())*progress;
        check(fraction*src.waterMg()>=5,"水分が少ないか、これ以上吸水できません");
        g.session.execute("infuse "+src.token()+" "+dst.token()+" "+fraction);
        g.session.execute("store room "+seconds);
        if(dip)Moisture5132.dip(g,dst,contact.pores());
        else contact.wet(g.cells);
        contact.drain(g.cells,src.token(),1-g.part(src.token()).massMg()/(double)src.massMg());
        if(!dip)swell(g,dst.token(),dst.massMg());
        g.effect="吸水 · "+(g.part(dst.token()).waterMg()-dst.waterMg())+" mg ／ "+seconds+"秒";
    }

    static void swell(Craft59 g,String id,long initialMassMg){
        var p=g.part(id);
        if(p.massMg()<=initialMassMg||Liquids511.liquid(p))return;
        double expansion=Matter554.of(p).expansion();
        if(expansion<=0)return;
        int add=(int)round(g.cellsFor(id)*expansion*((p.massMg()-initialMassMg)/(double)initialMassMg));
        if(Noodles529.noodle(p)){
            var fresh=new java.util.BitSet();
            for(int i=3072;i<g.cells.length&&add>0;i++)if(g.is(i,id)&&!fresh.get(i)){
                int j=i+((x(i)+z(i))%2==0?1:32);
                if(g.cells[j]==null&&g.ware.contains(x(j),z(j))){
                    g.cells[j]=g.cells[i];fresh.set(j);add--;
                }
            }
        }
        // Grow from the existing surface, one layer at a time; never displace a topping.
        for(int i=3072;i<g.cells.length-1024&&add>0;i++){
            if(!g.is(i,id)||g.cells[i+1024]!=null||!g.ware.contains(x(i),z(i)))continue;
            g.cells[i+1024]=g.cells[i];add--;
        }
    }

    private static void shrink(Craft59 g,String id,long before,long after){
        if(after>=before)return;
        int volume=g.cellsFor(id);
        int remove=min(volume-1,(int)ceil(volume*((before-after)/(double)before)));
        for(int i=g.cells.length-1;i>=3072&&remove>0;i--){
            if(!g.is(i,id)||i+1024<g.cells.length&&g.cells[i+1024]!=null)continue;
            g.cells[i]=null;remove--;
        }
    }

    private static void dry(Craft59 g){
        g.syntax(1,1,2,2);
        int seconds=g.number(0,1,3600),temp=g.number(1,40,250);
        String id=g.ids.getFirst();var p=g.part(id);
        check(!Liquids511.liquid(p)&&p.waterMg()>0,"水分を含む固形の食材を選んでください");
        var session=g.session;var before=session.snapshot();
        String plate=before.station().name(),oven=g.temp("oven");
        session.move(plate,id);
        var cooked=session.cook("bake",seconds,temp,0);
        session.use(plate);session.move(oven,"all");
        var after=g.part(id);
        shrink(g,id,p.massMg(),after.massMg());
        g.effect="乾燥 · "+(cooked.vaporMg()-before.vaporMg())+" mg 蒸発"+(after.massMg()<p.massMg()?" · 収縮":"");
    }
}
