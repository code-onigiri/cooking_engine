package cooking.engine;

import java.util.*;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Primary processing. Yields are gameplay fractions, not extra ingredients. */
final class Process590 {
    private static final Set<String> RESIDUES=Set.of("bran","meal","pulp","whey","buttermilk","lees","brine");
    private static final Set<String> BEANS=Set.of("jp04023","jp04025","jp04026","jp04027","jp04077","jp04104");
    private static final Set<String> COOKED=Set.of("jp04024","jp04028","jp04081","jp04105","jp04106");
    private static final Set<String> WHEAT=Set.of("jp01012","jp01013","jp01014");
    private static final Set<String> SALT=Set.of("salt","jp17012","jp17013","jp17014");

    // Compressed game clock; Studio uses the same defaults when budgeting a script.
    static int duration(String method){
        return switch(method){
            case "mill","polish","sift" -> 30;
            case "oil","juice","cream","grind" -> 60;
            case "aburaage","atsuage" -> 90;
            case "butter","cheese","tofu","yuba","curd","mayo" -> 120;
            case "salt","soak","boil","ham" -> 180;
            case "natto","koji" -> 240;
            case "miso","shoyu" -> 300;
            default -> throw new IllegalArgumentException("未知の一次加工: "+method);
        };
    }

    // Primary food, nominal recovery, retained side stream and component to concentrate.
    private record Output(String food,double yield,String side,String component){
        Output(String food){this(food,1,"","");}
    }
    private static Output route(String method,String[] in){
        String k=in[0];int n=in.length;
        Output out=switch(method){
            case "mill" -> switch(k){
                case "jp01012","jp01013","jp01014" -> new Output(k.equals("jp01014")?"wheat":"flour",.76,"bran","starch");
                case "grain","jp01083","jp01105" -> new Output("jp01158");
                case "jp01080","jp01102" -> new Output("jp01157");
                case "jp01126" -> new Output("jp01122");
                case "barley_grain" -> new Output("jp01006",.84,"bran","starch");
                case "oat_grain" -> new Output("jp01004",.80,"bran","starch");
                case "rye_grain" -> new Output("jp01143",.78,"bran","starch");
                case "peppercorn" -> new Output("jp17063");
                case "thyme_sprig" -> new Output("jp17071");
                case "sage_leaf" -> new Output("jp17070");
                case "sansho_berry" -> new Output("jp17066");
                case "turmeric_root" -> new Output("turmeric_powder");
                case "cumin_seed" -> new Output("cumin_powder");
                case "jp01131" -> new Output("jp01134");
                case "jp01162" -> new Output("jp01165");
                case "jp04078" -> new Output("jp04029");
                default -> null;
            };
            case "sift" -> switch(k){
                case "flour","wheat","jp01015","jp01016","jp01018","jp01019","semolina" -> new Output(k,.92,"bran","starch");
                default -> null;
            };
            case "polish" -> switch(k){
                case "jp01080","jp01102","jp01153","jp01181","jp01182" -> new Output("grain",.90,"jp01161","starch");
                case "jp01081","jp01103" -> new Output("grain",.95,"jp01161","starch");
                case "jp01082","jp01104" -> new Output("grain",.97,"jp01161","starch");
                default -> null;
            };
            case "oil" -> BEANS.contains(k)?new Output("jp14005",.16,"meal","fat"):switch(k){
                case "jp05017","jp05018" -> new Output("jp14002",.42,"meal","fat");
                case "jp05004" -> new Output("jp14024",.36,"meal","fat");
                default -> null;
            };
            case "juice" -> switch(k){
                case "jp07148","jp07176" -> new Output("jp07149",.67,"pulp","water");
                case "jp07040","jp07041","jp07161" -> new Output("jp07042",.72,"pulp","water");
                case "jp07116","jp07178","jp07187" -> new Output("jp07118",.74,"pulp","water");
                case "jp07155" -> new Output("jp07156",.38,"pulp","water");
                case "tomato","jp06182","jp06183","jp06391" -> new Output("jp06340",.80,"pulp","water");
                default -> null;
            };
            case "salt" -> k.equals("water")&&SALT.contains(in[1])?new Output("salt",.85,"brine","salt"):null;
            case "cream" -> CookingEngine.hasRole(k,"milk")?new Output("cream",.10,"skim","fat"):null;
            case "butter" -> CookingEngine.hasRole(k,"cream")?(n==1?new Output("jp14018",.43,"buttermilk","fat"):
                SALT.contains(in[1])?new Output("butter",.43,"buttermilk","fat"):null):null;
            case "curd" -> CookingEngine.hasRole(k,"milk")&&(CookingEngine.hasRole(in[1],"vinegar")||in[1].equals("jp07156"))?
                new Output("jp13033",.16,"whey","protein"):null;
            case "cheese" -> k.equals("jp13033")?new Output("cheese"):
                CookingEngine.hasRole(k,"milk")?new Output("cheese",.12,"whey","protein"):null;
            case "mayo" -> (CookingEngine.hasRole(k,"egg")||CookingEngine.hasRole(k,"yolk"))&&CookingEngine.hasRole(in[1],"oil")
                &&(CookingEngine.hasRole(in[2],"vinegar")||in[2].equals("jp07156"))?
                new Output(k.equals("yolk")||k.equals("jp12011")?"jp17043":"jp17042"):null;
            case "ham" -> SALT.contains(in[1])?switch(k){
                case "pork","jp11123","jp11127" -> new Output("jp11176");
                case "ham","jp11154" -> new Output("jp11175");
                case "belly" -> new Output("jp11183");
                default -> null;
            }:null;
            case "soak" -> BEANS.contains(k)&&in[1].equals("water")?new Output("soaked"):null;
            case "boil" -> (n==1?k.equals("soaked"):BEANS.contains(k)&&in[1].equals("water"))?new Output("jp04024"):null;
            case "natto" -> COOKED.contains(k)?new Output("jp04046"):null;
            case "grind" -> k.equals("soaked")&&(n==1||in[1].equals("water"))?new Output("jp04052",.78,"jp04051","water"):null;
            case "yuba" -> k.equals("jp04052")?new Output("jp04059",.12,"jp04052","protein"):null;
            case "tofu" -> k.equals("jp04052")?new Output("tofu",.46,"whey","protein"):null;
            case "aburaage","atsuage" -> CookingEngine.hasRole(k,"tofu")&&CookingEngine.hasRole(in[1],"oil")?
                new Output(method.equals("aburaage")?"jp04040":"jp04039"):null;
            case "koji" -> CookingEngine.hasRole(k,"grain")||CookingEngine.hasRole(k,"rice")?new Output("jp01116"):null;
            case "miso" -> COOKED.contains(k)&&in[1].equals("jp01116")&&SALT.contains(in[2])?new Output("jp17045"):null;
            case "shoyu" -> COOKED.contains(k)&&(WHEAT.contains(in[1])||CookingEngine.hasRole(in[1],"wheat"))
                &&in[2].equals("jp01116")&&SALT.contains(in[3])?new Output("soy",.60,"lees","water"):null;
            default -> null;
        };
        check(out!=null,"加工に合う材料と順番を選んでください: "+method);
        return out;
    }

    static void apply(Craft59 g){
        g.syntax(1,4,1,2);
        String method=g.args[0],id=g.ids.getFirst();
        int base=duration(method),seconds=g.args.length==1?base:g.number(1,base/2,2*base);
        int n=g.ids.size();
        boolean fry=method.equals("aburaage")||method.equals("atsuage");
        check(switch(method){
            case "salt","soak","aburaage","atsuage","curd","ham" -> n==2;
            case "butter" -> n<=2;
            case "mayo" -> n==3;
            case "boil","grind" -> n<=2;
            case "miso" -> n==3;
            case "shoyu" -> n==4;
            default -> n==1;
        },"材料数が違います: "+method);
        var keys=new String[n];long[] mass=new long[n];
        for(int i=0;i<n;i++){
            var p=g.part(g.ids.get(i));
            check(!p.main()&&p.tempC()>=0&&p.massMg()>=100&&!RESIDUES.contains(p.product()),"加工できる材料を選んでください");
            boolean soaked=p.product().equals("soaked");
            check(soaked||p.inputs().size()==1,"混合前の食材を選んでください");
            keys[i]=soaked?"soaked":p.inputs().getFirst();mass[i]=p.massMg();
        }
        double ratio=mass[n-1]/(double)mass[0];
        var out=route(method,keys);
        if(n>1)check(switch(method){
            case "salt" -> ratio>=.01&&ratio<=.35;
            case "soak","boil" -> ratio>=.8&&ratio<=2;
            case "grind" -> ratio>=.5&&ratio<=4;
            case "miso","shoyu" -> ratio>=.05&&ratio<=.4&&mass[1]>=mass[0]*.1&&mass[1]<=mass[0]*2
                &&(n==3||mass[2]>=mass[0]*.02&&mass[2]<=mass[0]);
            case "curd" -> ratio>=.02&&ratio<=.25;
            case "butter" -> n==1||ratio>=.005&&ratio<=.05;
            case "mayo" -> mass[1]>=mass[0]&&mass[1]<=mass[0]*8&&ratio>=.03&&ratio<=.35;
            case "ham" -> ratio>=.02&&ratio<=.2;
            default -> ratio>=.05&&ratio<=.5;
        },"材料の割合を調整してください: "+method);

        var session=g.session;
        String plate=session.snapshot().station().name();
        if(fry){
            String pan=g.temp("pan");
            for(String token:g.ids)session.move(plate,token);
            session.execute("steep "+g.ids.getLast()+" fry "+seconds+(method.equals("aburaage")?" 180":" 165"));
            session.use(plate);session.move(pan,"all");
        }
        for(String token:g.ids){
            if(!token.equals(id))session.execute("combine "+id+" "+token);
            g.clear(token);
        }
        if(method.equals("boil")||method.equals("grind")||method.equals("yuba")){
            String pot=g.temp("pot");session.move(plate,id);
            session.execute("steep "+id+(method.equals("boil")?" boil ":" simmer ")+seconds+(method.equals("yuba")?" 85":" 100"));
            session.use(plate);session.move(pot,"all");
        }else if(!fry)session.waitSeconds(seconds);

        String child=null;
        if(!out.side.isEmpty()){
            // Longer extraction recovers more of the primary stream, never more than the input.
            double recovery=out.yield*(.9+.1*min(1.,seconds/(double)base));
            if(method.equals("salt"))recovery*=session.saltMg(id)/(double)g.part(id).massMg();
            String tray=g.temp("split");session.use(plate);
            session.portion(id,tray,1-recovery);
            child=session.use(tray).parts().getFirst().token();
            session.use(plate);session.move(tray,child);g.children.put(child,id);
            // Juice retains dissolved solids; taking a skin must not exhaust the milk.
            String enrich="enrich "+id+" "+child+" ";
            String fraction=switch(method){
                case "juice" -> " 0.06";
                case "grind" -> " 0.04";
                case "yuba" -> " 0.40";
                case "tofu","cheese","curd" -> " 0.80";
                case "shoyu" -> " 0.75";
                case "mill","polish","sift" -> " 0.35";
                default -> "";
            };
            session.execute(enrich+out.component+fraction);
            if(method.equals("cheese")||method.equals("tofu"))session.execute(enrich+"fat 0.75");
            if(method.equals("shoyu"))session.execute(enrich+"salt 0.65");
        }
        g.effect=method+" · "+seconds+"秒 · "+finish(g,id,out.food);
        if(child!=null)g.effect+=" + "+finish(g,child,out.side);
    }

    private static String finish(Craft59 g,String id,String key){
        g.session.execute((RESIDUES.contains(key)||key.equals("soaked")?"byproduct ":"convert ")+id+" "+key);
        var part=g.part(id);
        int tile=switch(key){
            case "bran","meal","lees","jp01161","jp04046" -> 32;
            case "brine","whey" -> 45;
            case "buttermilk","jp04052" -> 42;
            case "jp06340" -> 43;
            case "salt","jp04051" -> 47;
            case "jp04039","jp04040" -> 51;
            default -> Plating.layerTile(part);
        };
        int volume=max(1,(int)round(part.massMg()/1000.));
        int height=switch(key){
            case "jp04040","jp04059" -> 1;
            case "tofu","jp04039","cheese","butter" -> 4;
            default -> 2;
        };
        int w=min(10,(int)ceil(sqrt(volume/(double)height))),d=min(10,(volume+w*height-1)/(w*height));
        int[] pos=g.space(w,d);
        var block=new CurryModel.Block(key,tile,0,0,0,1,1,1,id);
        for(int i=0;i<volume;i++)g.put(pos[0]+i%w,3+i/(w*d),pos[1]+i/w%d,block);
        String label=switch(key){
            case "bran" -> "ふすま";
            case "meal" -> "脱脂かす";
            case "pulp" -> "搾りかす";
            case "whey" -> "ホエイ";
            case "buttermilk" -> "バターミルク";
            case "brine" -> "残りの塩水";
            case "lees" -> "醤油かす";
            case "soaked" -> "浸水大豆";
            case "jp04039" -> "厚揚げ";
            case "jp04040" -> "油揚げ";
            case "jp04046" -> "納豆";
            case "jp04051" -> "おから";
            case "jp04052" -> "豆乳";
            case "jp04059" -> "湯葉";
            case "jp04024" -> "煮豆";
            case "jp01116" -> "米こうじ";
            case "jp01161" -> "米ぬか";
            default -> Dish53.label(key);
        };
        return id+" "+label+" "+round(part.massMg()/100.)/10.+"g";
    }
}
