package cooking.engine;

import static cooking.engine.Craft59.check;
import static java.lang.Math.*;

/** Dough handling and proofing on a plate. */
final class Strands511 {
    private Strands511() {}

    static void apply(Craft59 g) {
        String id=g.ids.getFirst();
        switch(g.op) {
            case "noodle" -> noodle(g,id);
            case "pizza" -> pizza(g,id);
            case "proof" -> proof(g,id);
            default -> throw new IllegalArgumentException(g.op);
        }
    }

    private static void noodle(Craft59 g,String id) {
        g.syntax(1,1,2,2);
        var s=g.shape(id);var p=g.part(id);
        check(Noodles529.noodle(p)||Material58.role(p,"flour")||Material58.role(p,"dough"),"Use noodles or dough");
        if(p.craft().blend()!=null&&(g.args[0].equals("width")||g.args[0].equals("cut"))){
            var blend=p.craft().blend();
            check(!blend.dry()&&!blend.sticky(),blend.dry()?"水分が足りません。水を加えてこねてください":"生地が柔らかすぎます。粉を足してこねてください");
        }
        if(g.args[0].equals("width")){
            int mm=g.number(1,1,12);
            // 32 cells represent a bundle, not individual strands below voxel resolution.
            boolean across=s.w()<=s.d();int span=min(s.w(),s.d());
            check(span>=3,"先に生地を伸ばしてください");
            int count=clamp((int)round(span/(1+mm*.42)),2,(span+1)/2);
            g.divide(count,across?"x":"z","julienne",mm);
            g.effect=mm+" mm幅に切った ・ "+count+"束";return;
        }
        if(g.args[0].equals("cut")){
            int n=g.number(1,2,26);g.divide(n,"x","julienne");g.effect="麺を"+n+"本に切り分けた";return;
        }
        if(g.args[0].equals("tangle")){Noodles529.tangle(g,g.number(1,1,8));return;}
        if(g.args[0].equals("strand")){
            int count=g.number(1,1,12);
            check(Material58.role(p,"dough")&&g.session.hydration(id)>=.32&&g.session.hydration(id)<=.70,"Hand-rolled strands require hydrated dough");
            int length=clamp((int)round(sqrt(p.massMg()/1000./count)*4),6,22);
            int spacing=count<=7?3:2;
            var strand=Noodles529.strand(id);g.clear(id);
            for(int j=0;j<count;j++){
                int row=s.cz()+j*spacing-(count-1)*spacing/2,previous=row;
                for(int a=0;a<length;a++){
                    int x=s.cx()+a-length/2,z=row+(int)round(.8*sin(a*.48));
                    for(int b=min(previous,z);b<=max(previous,z);b++)g.put(x,g.top(x,b),b,strand);
                    previous=z;
                }
            }
            g.effect="手で転がして"+count+"本の麺にした";return;
        }
        check(g.args[0].equals("stretch"),"noodle TOKEN strand COUNT|tangle|stretch|cut NUMBER");
        int length=g.number(1,1,28);
        check(length>s.w(),"Specify a longer strand");
        double strain=length/(double)s.w();
        var matter=Matter554.of(p);
        double cookedSoftness=clamp(p.coreSet(),0,1)*(1-Noodles529.profile(p).firmness());
        double limit=1.05+matter.tensile()*1.1+matter.plasticity()*.55
                +(g.dough==null?0:g.dough.strength()*.55)-cookedSoftness*.35-p.breakdown()*.5;
        boolean broken=strain>limit;
        int rows=clamp(s.d()/2,1,7);g.clear(id);
        for(int j=0;j<rows;j++){
            int z=s.cz()+2*j-rows+1;
            for(int a=0;a<length;a++){
                int x=s.cx()+a-length/2;
                if(broken&&a==length/2)continue;
                g.put(x,g.top(x,z),z,s.material());
            }
        }
        if(broken)g.divide(2,"x","slice");
        g.effect=broken?"伸びの限界を超えて麺が切れた":"麺を伸ばした";
    }

    private static void proof(Craft59 g,String id) {
        g.syntax(1,1,2,2);
        proof(g,id,g.number(0,1,3600),g.number(1,0,60));
    }

    static void proof(Craft59 g,String id,int seconds,int celsius) {
        var p=g.part(id);
        g.check(Material58.role(p,"flour")||Material58.role(p,"dough")||Material58.role(p,"loaf"),"Proof requires flour, dough, or loaf");
        boolean hydratedDough=Material58.role(p,"flour")||Material58.role(p,"dough");
        double hydration=g.session.hydration(id),elasticity=g.session.elasticity(id);
        if(hydratedDough)g.check(hydration>=.32&&hydration<=.70,"Dough hydration must be 32–70% to proof");
        String plate=g.session.snapshot().station().name(),tray=g.temp("proof");
        g.session.move(plate,id);double before=g.session.fermentation();
        g.session.execute("proof "+seconds+" "+celsius);
        double rise=g.session.fermentation()-before;
        g.session.use(plate);g.session.move(tray,id);
        // Process435 already accounts for temperature, time, yeast and available substrate.
        var state=g.dough;
        if(state==null)state=new Dough585.State(hydratedDough?elasticity:.6,0,1);
        g.dough=state.proof(max(0,rise),hydratedDough?hydration:Material58.moisture(p));
        double growth=(g.dough.gas()-state.gas())/(1+state.gas());
        boolean lifted=expand(g,id,g.shape(id),growth,true);
        g.effect=(lifted?"発酵して膨らんだ":"発酵はほとんど進まなかった")+" · "+celsius+"℃ / 気泡"+round(g.dough.porosity()*100)+"%";
    }

    // Grow only exposed columns. Pores belong to crumb texture, not empty grid
    // cells that could admit a filling through a thin lamination.
    static boolean expand(Craft59 g,String id,Craft59.Shape s,double growth,boolean proof){
        if(growth<=0)return false;
        var block=Contact511.surface(s.material(),proof?60:16);
        boolean thin=!proof&&s.h()==2&&min(s.w(),s.d())>=10;
        boolean lifted=false;
        for(int x=s.x();x<s.x()+s.w();x++)for(int z=s.z();z<s.z()+s.d();z++){
            if(!g.ware.contains(x,z))continue;
            int y=g.top(x,z),i=Craft59.at(x,y-1,z);
            if(!g.is(i,id)||thin&&y==s.y()+1&&g.cells[i].tile()!=60)continue;
            int depth=1;
            while(g.is(i-1024*depth,id))depth++;
            double dx=(2*(x-s.x())+1-s.w())/(double)s.w(),dz=(2*(z-s.z())+1-s.d())/(double)s.d();
            double extra=depth*growth*(proof?max(.2,1.35-.55*(dx*dx+dz*dz)):1);
            int lift=min(32-y,(int)floor(extra+(floorMod(31*x+17*z,101)+.5)/101.));
            for(int j=0;j<lift;j++)g.put(x,y+j,z,block);
            lifted|=lift>0;
        }
        return lifted;
    }

    private static void pizza(Craft59 g,String id) {
        g.syntax(1,1,1,1);
        var s=g.shape(id);
        var p=g.part(id);check(Material58.role(p,"dough")||Material58.role(p,"loaf"),"練った生地を選んでください");
        int width=g.number(0,6,26);double radius=width*.5;
        // Stretching vents the centre; the rim retains the gas. Do not count proofed air as flour.
        int thickness=clamp((int)round(p.massMg()/(850.*PI*radius*radius)),1,3);
        var rimBlock=s.material();
        for(var b:g.cells)if(b!=null&&id.equals(b.token())&&b.tile()==60){rimBlock=b;break;}
        g.clear(id);
        for(int a=0;a<width;a++)for(int b=0;b<width;b++){
            double d=hypot(a+.5-radius,b+.5-radius);
            if(d>radius)continue;
            boolean rim=d>=radius-1.5;
            for(int y=0;y<thickness+(rim?1:0);y++)g.put(s.cx()+a-width/2,s.y()+y,s.cz()+b-width/2,y==thickness?rimBlock:s.material());
        }
        g.effect="生地を広げて縁を立てた";
    }

    static void crust(Craft59 g,String id) {
        var s=g.shape(id);
        for(int x=s.x()+1;x<s.x()+s.w()-1;x++){
            int z=s.cz()+(x-s.cx())/3+(int)round(sin(x*1.35));
            if(!g.ware.contains(x,z))continue;
            int i=Craft59.at(x,g.top(x,z)-1,z);
            if(g.is(i,id))g.cells[i]=new CurryModel.Block("split_crust",5,0,0,0,1,1,1,id);
        }
    }
}
