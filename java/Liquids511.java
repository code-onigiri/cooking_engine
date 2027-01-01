package cooking.engine;

import java.util.*;
import cooking.engine.CookingEngine.Part;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

final class Liquids511 {
    private Liquids511(){}
    static boolean oil(Part p){return Material58.role(p,"oil")||Material58.role(p,"butter");}
    static boolean needsSpoon(Part p,List<Block> blocks){
        if(p.tempC()<0)return false;
        if(liquid(p))return true;
        return p.product().equals("juice")||p.inputs().isEmpty()&&blocks.stream()
            .anyMatch(b->p.token().equals(b.token())&&(b.name().equals("juices")||b.name().equals("condensate")));
    }
    static boolean liquid(Part p){
        if(Set.of("dough","bone","shell","skin","seed","bran","meal","pulp","lees","soaked").contains(p.product())||p.tempC()<0)return false;
        if(Egg5229.eggPortion(p))return !Egg5229.whiteSet(p)&&!Egg5229.yolkSet(p);
        if(Set.of("whey","buttermilk","brine","soyMilk","skim","jp07149","jp07042","jp07118","jp07156","jp06340").contains(p.product()))return true;
        // Absorbed broth is appended to the solid's inputs; it does not turn noodles into soup.
        return p.main()||p.product().equals("batter")||!p.inputs().isEmpty()&&switch(CookingEngine.role(p.inputs().getFirst())){
            case "oil","butter","syrup" -> true;
            case "water","broth","soup","milk","cream","juice","sauce","stock409","egg","white","yolk","ketchup","soy","vinegar","honey","jam","mayonnaise","batter" -> true;
            default -> false;
        };
    }
    static void apply(Craft59 g){
        switch(g.op){
            case "ladle" -> ladle(g);
            case "sieve" -> sieve(g);
            case "whisk","rest" -> agitate(g);
            case "reduce" -> reduce(g);
            default -> throw new IllegalArgumentException(g.op);
        }
    }
    private static void ladle(Craft59 g){
        g.syntax(1,24,4,4);boolean top=g.args[0].equals("surface");
        check(top||g.args[0].equals("bottom"),"ladle TOKENS surface|bottom GRAMS X Z");
        int grams=g.number(1,1,10000),cx=g.number(2,2,29),cz=g.number(3,3,28);
        String id=g.ids.stream().min(Comparator.comparingInt(key->{var s=g.shape(key);return top?-s.y()-s.h():s.y();})).orElseThrow();
        var p=g.part(id);var s=g.shape(id);long mg=grams*1000L;
        check(mg<=p.massMg(),"Not enough food in this layer");
        check(g.ware.contains(cx,cz),"Point outside plate");
        String child=id;int count=s.volume();
        if(mg<p.massMg()){
            String vessel=g.session.snapshot().station().name(),tray=g.temp("ladle");
            g.session.use(vessel);g.session.portion(id,tray,mg/(double)p.massMg());
            child=g.session.use(tray).parts().getFirst().token();g.session.use(vessel);g.session.move(tray,child);
            g.children.put(child,id);count=clamp(round(s.volume()*mg/(double)p.massMg()),1,max(1,s.volume()-1));
            int remove=min(s.volume()-1,count);
            for(int i=top?32767:3072;remove>0;i+=top?-1:1)if(g.is(i,id)){g.cells[i]=null;remove--;}
        }else g.clear(id);
        Block material=pixel(s.material(),child);int w=clamp((int)ceil(sqrt(count)),1,9);
        for(int i=0;count>0;i++){
            int x=cx+i%w-w/2,z=cz+i/w%w-w/2;
            if(!g.ware.contains(x,z))continue;
            g.put(x,g.top(x,z),z,material);count--;
        }
        g.effect=(top?"表面":"底")+"からすくった: "+child;
    }
    private static void sieve(Craft59 g){
        g.syntax(2,24,1,1);String mode=g.args[0];
        check(Set.of("drain","filter","strain").contains(mode),"sieve TOKENS drain|filter|strain");
        var pass=new ArrayList<String>();
        for(String id:g.ids){var p=g.part(id);if(liquid(p)||mode.equals("filter")&&p.cut().equals("grate")&&p.mm()<=.5)pass.add(id);}
        check(!pass.isEmpty()&&pass.size()<g.ids.size(),"Sieve needs both retained and passing material");
        String vessel=g.session.snapshot().station().name(),tray=g.temp("sieve");
        for(String id:pass){g.session.move(vessel,id);g.clear(id);}
        g.session.use(vessel);
        if(mode.equals("strain"))g.session.waitSeconds(15);
        g.effect=switch(mode){case "drain"->"水切り";case "filter"->"濾過";default->"湯切り";}+" → "+tray+" "+String.join(",",pass);
    }
    // A burner advances in short pulses. Carry fractional cells and pan exposure across those pulses.
    record Reduction(double fraction,double scorch) {}
    private static void reduce(Craft59 g){
        g.syntax(1,1,2,2);
        var p=g.part(g.ids.getFirst());
        check(liquid(p),"Reduce requires a liquid ingredient");
        int seconds=g.number(0,1,600),temp=g.number(1,90,200);
        check(!oil(p)&&p.waterMg()>0,"水分のあるソースや汁を選んでください");
        long vapor=g.session.snapshot().vaporMg();
        String id=p.token(),plate=g.session.snapshot().station().name(),vessel=g.temp("pot");
        g.session.move(plate,id);
        Boil5136.capacity(g);
        g.session.execute("steep "+id+" reduce "+seconds+" "+temp);
        String spill=Boil5136.message(g,vessel);
        g.session.use(plate);g.session.move(vessel,"all");
        var after=g.part(id);var s=g.shape(id);
        double volume=(s.volume()+(g.reduction==null?0:g.reduction.fraction))*after.massMg()/p.massMg();
        int remaining=Math.clamp(round(volume),1,s.volume()),lost=s.volume()-remaining;
        // Lower the free surface first, keeping a coating on the hot base.
        for(int i=g.cells.length-1;i>=3072&&lost>0;i--)if(g.is(i,id)&&!g.is(i+1024,id)){
            if(g.is(i-1024,id)||floorMod(i*43,7)==0){g.cells[i]=null;lost--;}
        }
        for(int i=g.cells.length-1;i>=3072&&lost>0;i--)if(g.is(i,id)){g.cells[i]=null;lost--;}
        double solids=1-Material58.moisture(after);
        double dose=(g.reduction==null?0:g.reduction.scorch)+max(0,temp-105)*seconds*solids/18000.;
        g.reduction=new Reduction(volume-remaining,min(1,dose));
        int stuck=0;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)&&!g.is(i-1024,id)){
            if((floorMod(i*47,101)+1)/101. < min(.85,dose)){
                g.cells[i]=new Block("fond",dose>.7?6:5,0,0,0,1,1,1,id);stuck++;
            }
        }
        bubbles(g,id);
        g.effect="煮詰め · "+(g.session.snapshot().vaporMg()-vapor)/1000.+" g 蒸発"+(stuck>0?" · 鍋底に焦げ付き":"")+spill;
    }

    static void bubbles(Craft59 g,String id){
        var p=g.part(id);if(p.surfaceC()<82)return;
        var s=g.shape(id);var bubble=new Block("bubble",62,0,0,0,1,1,1,id);
        int density=clamp((int)round((p.surfaceC()-80)*1.2),2,27);
        for(int x=s.x();x<s.x()+s.w();x++)for(int z=s.z();z<s.z()+s.d();z++){
            if(!g.ware.contains(x,z))continue;
            int i=at(x,g.top(x,z)-1,z);
            if(!g.is(i,id)||g.cells[i].name().equals("fond"))continue;
            int hash=floorMod(x*37+z*53+x*z*11,101);
            if(hash<density)g.cells[i]=bubble;
        }
    }

    private static void agitate(Craft59 g){
        boolean rest=g.op.equals("rest"),foam=!rest&&g.args.length>0&&g.args[0].equals("foam");
        g.syntax(1,2,rest?1:2,rest?1:2);
        int seconds=g.number(rest?0:1,1,rest?86400:3600);
        var a=g.part(g.ids.getFirst());var b=g.part(g.ids.getLast());
        check(liquid(a)&&liquid(b),"Whisk requires liquid ingredients");
        if(!rest&&!foam)check(g.args[0].equals("emulsify")&&g.ids.size()==2,"Emulsion requires water and fat phases");
        if(foam)check(g.ids.size()==1&&!oil(a),"Choose one aqueous liquid");
        if(g.ids.size()==2){
            check(oil(a)!=oil(b),"Select both the water and oil phase");
            Phase586.apply(g);return;
        }
        g.session.waitSeconds(seconds);
        if(foam){
            var s=g.shape(a.token());var foamCell=Contact511.surface(s.material(),62);
            boolean stable=Material58.role(a,"egg")||Material58.role(a,"cream")||Material58.role(a,"white");
            int rise=clamp(1+seconds/(stable?20:70),1,stable?6:2);
            for(int x=s.x();x<s.x()+s.w();x++)for(int z=s.z();z<s.z()+s.d();z++){
                int y=g.top(x,z);if(!g.is(at(x,y-1,z),a.token()))continue;
                for(int j=0;j<rise;j++)g.put(x,y+j,z,foamCell);
            }
            Contact511.set(g,a.token(),62,false);g.effect="泡立て";return;
        }
        var sa=g.shape(a.token());
        check(sa.material().tile()==62,"Select both the water and oil phase");
        int h=max(1,sa.h()-max(1,seconds/20));
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,a.token())&&y(i)>=sa.y()+h)g.cells[i]=null;
        if(h==1)Contact511.set(g,a.token(),Plating.layerTile(a),false);
        g.effect="消泡";
    }
}
