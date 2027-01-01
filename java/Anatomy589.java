package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Tissue labels travel with the existing cells through cuts; no extra edible mass. */
final class Anatomy589 {
    static String seedOp(String key){
        if(CookingEngine.hasRole(key,"tomato"))return "deseed";
        return switch(key){
            case "jp07006","jp07007","jp07019","jp07070","jp07071","jp07080","jp07081","jp07132",
                 "jp07136","jp07184","jp07140","jp07141","jp07144" -> "depit";
            case "jp06032","jp06046","jp06048","jp06051","jp06065","jp06093","jp06406","jp06106",
                 "jp06116","jp06171","jp06173","jp06191","jp06193","jp06205","jp06245","jp06247","jp06393",
                 "jp06249","jp06251","jp06265","jp07077","jp07171","jp07088","jp07090","jp07091","jp07109",
                 "jp07110","jp07130","jp07173","jp07134","jp07135","jp07174","jp07148","jp07176" -> "deseed";
            default -> "";
        };
    }

    static void apply(Craft59 g){
        g.syntax(1,1,0,0);
        String id=g.ids.getFirst();
        var done=new HashSet<>(g.preparations.getOrDefault(id,Set.of()));
        check(done.add("anatomy"),"内部構造は設定済みです");
        build(g,id,done);
        g.preparations.put(id,Set.copyOf(done));
    }

    private static Block tissue(String id,String name,int tile){return new Block(name,tile,0,0,0,1,1,1,id);}

    static void build(Craft59 g,String id,Set<String> done){
        var p=g.part(id);
        check(!p.main()&&!p.inputs().isEmpty()&&p.cut().equals("none")&&!p.product().equals("fat")&&Collections.disjoint(done,Set.of("skin","bone","seed","rinse")),"切る前の食材を選んでください");
        String key=p.inputs().getFirst(),family=CookingEngine.family(key),op=seedOp(key);
        boolean fish=family.equals("fish"),muscle=fish||family.equals("meat");
        boolean egg=Egg5229.whole(p)&&!done.contains("crack");
        check(egg||(muscle&&!CookingEngine.hasRole(key,"mince"))||family.equals("fruit")||family.equals("vegetable")||family.equals("tuber"),"肉・魚・野菜・果物・全卵を選んでください");
        var s=g.shape(id);
        check(s.volume()>=3,"内部を分ける大きさが必要です");
        if(egg){g.effect=Egg5229.anatomy(g,id,s);return;}
        boolean alongX=s.w()>=s.d(),pit=op.equals("depit"),seeded=!op.isEmpty()&&!done.contains(op);
        boolean spine=muscle&&!done.contains("debone")&&!done.contains("fillet")&&(fish||Set.of("ribs","chicken","thigh").contains(key));
        boolean peel=!done.contains("peel")&&!key.equals("jp07148")&&(!muscle||fish||CookingEngine.hasRole(key,"chicken"));
        double fat=muscle?Matter554.fat(key):0;
        var flesh=tissue(id,muscle?"fiber":"pulp",s.material().tile());
        var skin=tissue(id,"skin",fish?37:muscle?56:flesh.tile()==20?25:20);
        var bone=tissue(id,"bone",23);
        var seed=tissue(id,"seed",pit?40:24);
        var marbling=tissue(id,"fat",41);
        int cy=s.y()+s.h()/2,cores=0,fats=0,skins=0;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            int dx=x(i)-s.cx(),dy=y(i)-cy,dz=z(i)-s.cz(),cross=alongX?dz:dx;
            Block cell=flesh;
            if(spine&&cross==0&&dy==0){cell=bone;cores++;}
            else if(seeded&&4.*dx*dx/(s.w()*s.w())+4.*dy*dy/(s.h()*s.h())+4.*dz*dz/(s.d()*s.d())<=(pit?.32:.17)){
                cell=seed;cores++;
            }else if(peel&&(muscle?s.h()>1&&!g.is(i+1024,id):
                    (dx!=0||dz!=0)&&(!g.is(i-1,id)||!g.is(i+1,id)||!g.is(i-32,id)||!g.is(i+32,id)))){
                cell=skin;skins++;
            }else if(muscle){
                // Belly has alternating sheets; other cuts have streaks parallel to the grain.
                double band=key.equals("belly")?((y(i)-s.y())%3+.5)/3.:floorMod(37*cross+17*dy+3*(alongX?dx:dz),100)/100.;
                if(band<fat){cell=marbling;fats++;}
            }
            g.cells[i]=cell;
        }
        check(cores+skins<s.volume()&&(!seeded||cores>0),"内部を分ける大きさが必要です");
        var m=Matter554.of(p);
        g.effect=String.format(Locale.ROOT,"%s %d · 皮 %d · %s %d · 脂 %d · 硬さ %.2f / 粘度 %.2f",
            muscle?"繊維 "+(alongX?"X":"Z"):"果肉",s.volume()-cores-skins-fats,skins,muscle?"骨":"種",cores,fats,Body525.of(p).hardness(),m.viscosity());
    }
}
