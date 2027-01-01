package cooking.engine;

import static cooking.engine.Craft59.check;
import static java.lang.Math.*;

/** Pressure, grinding, tearing, and hydration-aware dough work. */
final class Deform516 {
    private Deform516() {}

    static void apply(Craft59 g) {
        String id=g.ids.getFirst();
        switch(g.op) {
            case "mash" -> mash(g,id);
            case "grind" -> grind(g,id);
            case "knead" -> knead(g);
            case "melt" -> melt(g,id);
            default -> throw new IllegalArgumentException(g.op);
        }
    }

    private static void mash(Craft59 g,String id) {
        g.syntax(1,1,1,1);int force=g.number(0,1,100);
        var s=g.shape(id);var p=g.part(id);double moisture=Material58.moisture(p);
        double damage=force/100.;g.session.execute("thin "+id+" "+max(.55,1-damage*.45)+" "+damage);
        int h=max(1,(int)round(s.h()*(1-force*(.25+.55*moisture)/100.)));
        int w=min(27,max(s.w(),(int)ceil(s.w()*sqrt(s.h()/(double)h))));
        int d=min(25,max(s.d(),(int)ceil(s.d()*sqrt(s.h()/(double)h))));
        g.clear(id);
        for(int x=0;x<w;x++)for(int z=0;z<d;z++){
            double r=pow((2*x+1-w)/(double)w,2)+pow((2*z+1-d)/(double)d,2);
            if(r>1.08)continue;
            int xx=s.cx()-w/2+x,zz=s.cz()-d/2+z;
            if(!Plating.inner(xx,zz))continue;
            int floor=g.top(xx,zz);
            if(floor>s.y())continue;
            for(int y=0;y<max(1,h-(r>.8?1:0));y++)g.put(xx,floor+y,zz,s.material());
        }
        g.effect="圧力で潰した · "+force;
    }

    private static void grind(Craft59 g,String id) {
        g.syntax(1,1,1,1);int force=g.number(0,1,100);var s=g.shape(id);
        double damage=force/100.;double ratio=max(.35,1-damage*.55);
        g.session.execute("thin "+id+" "+ratio+" "+damage);
        int w=max(1,(int)round(s.w()*sqrt(ratio))),d=max(1,(int)round(s.d()*sqrt(ratio)));
        int count=s.volume();
        g.clear(id);
        int placed=0;
        for(;placed<count;placed++){
            int x=s.cx()-w/2+placed%w,z=s.cz()-d/2+placed/w%d,y=s.y()+placed/(w*d);
            if(y>=32||!g.ware.contains(x,z)||g.cells[Craft59.at(x,y,z)]!=null)break;
            g.put(x,y,z,s.material());
        }
        if(placed<count){
            // A neighbouring ingredient can cover the hopper. Spill onto the free surface.
            var packet=new Grain550.Packet(java.util.Collections.nCopies(count,s.material()),placed,count,0);
            Grain550.deposit(g,java.util.List.of(packet),new java.util.BitSet(),s.cx(),s.cz(),.12,.28,
                new java.util.Random(g.session.variation()));
        }
        g.effect=damage>.7?"細かく挽いた":"粗く砕いた";
    }

    private static void knead(Craft59 g) {
        g.syntax(2,32,1,1);
        int work=g.number(0,1,100);
        var parts=g.session.snapshot().parts();
        var flour=parts.stream().filter(p->g.ids.contains(p.token())&&(Material58.role(p,"flour")||Material58.role(p,"wheat")))
            .max(java.util.Comparator.comparingLong(CookingEngine.Part::massMg)).orElseThrow(()->new IllegalArgumentException("粉が必要です"));
        String id=flour.token();
        g.pooled=g.ids.stream().filter(t->!t.equals(id)).toList();
        var s=g.shape(id);
        var result=g.session.execute("hydrate "+String.join(",",g.pooled)+" "+id+" "+work);
        var dough=result.parts().stream().filter(p->p.token().equals(id)).findFirst().orElseThrow();
        var blend=dough.craft().blend();
        for(String token:g.ids)g.clear(token);
        g.ids=java.util.List.of(id);
        double strength=g.session.elasticity(id);
        g.dough=new Dough585.State(strength,0,1);
        int radius=min(12,max(3,(int)round(cbrt(dough.massMg()/1000.)*(blend.sticky()?2:1.4))));
        int cx=s.cx(),cz=s.cz();
        if(g.ware!=Ware526.PLATE){cx=16;cz=16;}
        int height=clamp((int)ceil(dough.massMg()/(1000.*radius*radius)),2,12);
        int floor=3;
        if(result.parts().size()>1)for(int x=cx-radius;x<=cx+radius;x++)for(int z=cz-radius;z<=cz+radius;z++)
            if(g.ware.contains(x,z)&&(x-cx)*(x-cx)+(z-cz)*(z-cz)<=radius*radius)floor=max(floor,g.top(x,z));
        Powder5214.knead(g,id,s,cx,cz,radius,height,blend.hydration(),work,floor);
        g.effect=(work==1?"混ぜた":"こねた")+" ・ 加水"+round(blend.hydration()*100)+"% ・ "+blend.texture();
    }

    private static void melt(Craft59 g,String id) {
        g.syntax(1,1,2,2);
        var p=g.part(id);
        check(Material58.role(p,"cheese")||Material58.role(p,"butter"),"チーズかバターを選んでください");
        new Material58(g).bake();
        check(g.part(id).tempC()>=45,"溶ける温度まで加熱してください");
    }
}
