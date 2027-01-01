package cooking.engine;

import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Project the station's spill ledger and the solids shed into frying oil onto a serving. */
final class Boil5136 {
    static void capacity(Craft59 g){
        var station=g.session.snapshot().station();
        g.spilledBefore=station.spilledMg();
        if(station.capacityMl()!=g.ware.capacityMl)g.session.capacity(g.ware.capacityMl);
    }
    static String message(Craft59 g,String vessel){
        long loss=g.session.spilledMg(vessel)-g.spilledBefore;
        return loss==0?"":" · 吹きこぼれ "+loss/1000.+" g";
    }
    /** Diffusion through the measured strand cross-section; the portion ledger remains authoritative. */
    static void absorb(Craft59 g,String id,String bathId,int seconds,int temp){
        var noodle=g.part(id);
        if(!Noodles529.noodle(noodle))return;
        var bath=g.part(bathId);
        // Keep a rounding margin so the bath always remains strictly above 10 mg of water.
        long available=bath.waterMg()-20;
        if(available<5)return;
        var matter=Matter554.of(noodle);
        var profile=Noodles529.profile(noodle);
        var blend=noodle.craft()==null?null:noodle.craft().blend();
        double retention=matter.retention()*(blend==null?1:1-.12*blend.strength());
        double solids=max(1,noodle.massMg()-noodle.waterMg());
        // Cooked wheat strands equilibrate near two parts water to one part solids.
        double capacity=max(0,solids*(.25+1.8*retention)-noodle.waterMg());
        if(capacity<5)return;
        double heat=clamp((min(temp,noodle.tempC())-45)/45.,0,1);
        double agitation=g.op.equals("boil")?1:.72;
        double mobility=matter.absorption()*(1-.65*g.phase.viscosity(bath));
        double width=max(.35,profile.thickness());
        double progress=-expm1(-seconds*heat*agitation*mobility/(58*width*width));
        long uptake=min(available,(long)floor(capacity*progress));
        if(uptake<5)return;
        double fraction=uptake/(double)bath.waterMg();
        if(fraction*bath.massMg()<5)return;
        g.session.execute("infuse "+bathId+" "+id+" "+fraction);
    }
    static boolean shedding(CookingEngine.CraftInfo film){
        return film.shedMg()>=100&&film.shedMg()>.05*film.coatMg();
    }
    static void crumbs(Craft59 g){
        String oil=g.ids.getFirst();
        for(String id:g.ids.subList(1,g.ids.size())){
            var film=g.part(id).craft();
            if(!shedding(film))continue;
            int loose=0,already=0;
            String name="crumb_"+id;
            for(int i=3072;i<g.cells.length;i++){
                if(g.is(i,id)&&g.cells[i].tile()==63)loose++;
                if(g.is(i,oil)&&g.cells[i].name().equals(name))already++;
            }
            int n=(int)round(loose*film.shedMg()/(double)max(1,film.coatMg()))-already;
            var crumb=new CurryModel.Block(name,63,0,0,0,1,1,1,oil);
            int site=0;
            for(int i=g.cells.length-1;i>=4096&&n>0;i--){
                if(!g.is(i,id)||g.cells[i].tile()!=63||!g.is(i-1024,id)||i+1024<g.cells.length&&g.cells[i+1024]!=null)continue;
                while(site<1024){
                    int column=site++*317%1024,x=x(column),z=z(column);
                    if(!g.ware.contains(x,z))continue;
                    int y=g.top(x,z);
                    if(y>=32||!g.is(at(x,y-1,z),oil))continue;
                    g.put(x,y,z,crumb);g.cells[i]=null;n--;break;
                }
                if(site==1024)break;
            }
            g.effect+=" · 衣の脱落 累計 "+film.shedMg()/1000.+" g";
        }
    }
}
