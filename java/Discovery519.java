package cooking.engine;

import java.util.*;

/** Conservative names and cuisine ancestry from a plated meal's observable evidence. */
public final class Discovery519 {
    public record Reading(String name,String parent,String region,List<String> techniques,List<String> reasons,double confidence) {
        public Reading { techniques=List.copyOf(techniques); reasons=List.copyOf(reasons); }
    }
    private Discovery519() {}

    public static Reading read(CookingEngine.Snapshot frame,List<CurryModel.Block> blocks,
            Map<String,String> placements,Map<String,String> forms,List<String> actions,
            Dish53.Result dish,List<World514.Candidate> ranked) {
        Objects.requireNonNull(frame); Objects.requireNonNull(dish);
        Map<String,String> fs=forms==null?Map.of():forms;
        var techniques=new LinkedHashSet<String>();
        var ingredientIds=new LinkedHashSet<String>();
        var ingredientRoles=new LinkedHashSet<String>();
        var labels=new LinkedHashMap<String,String>();
        var portions=new HashMap<String,Double>();
        var live=new HashSet<String>();
        for(var p:frame.parts()) {
            live.add(p.token());
            for(String key:p.inputs()) {
                String role=CookingEngine.role(key);
                ingredientIds.add(key); ingredientRoles.add(role);
                labels.putIfAbsent(role,key);
                portions.merge(role,(double)p.massMg()/p.inputs().size(),Double::sum);
            }
            if(p.product()!=null&&!p.product().isBlank()) addForm(techniques,p.product());
            if(p.cut()!=null&&!p.cut().isBlank()) addForm(techniques,p.cut());
        }
        if(actions!=null)for(String line:actions) {
            if(line==null)continue;
            String[] w=line.toLowerCase(Locale.ROOT).split("\\s+");
            if(w.length<2)continue;
            String op=w[0]; if(Plate512.tool(op)&&w.length>=3)op=w[2];
            if(op.equals("store")&&w[1].equals("chill")){addForm(techniques,"chill");continue;}
            String ids=w[1];
            boolean current=false;
            for(String id:ids.split(","))if(live.contains(id)){current=true;break;}
            if(current)addForm(techniques,op);
        }
        for(var p:frame.parts())addForm(techniques,fs.get(p.token()));
        if(frame.station()!=null&&frame.station().burner()!=null)addForm(techniques,frame.station().burner().method());
        List<String> names=labels.entrySet().stream()
                .filter(e->!Set.of("water","oil","salt","sugar","stock409","pepper").contains(e.getKey()))
                .filter(e->portions.get(e.getKey())>=frame.activeMg()*.03)
                .sorted(Comparator.comparingDouble(e -> -portions.get(e.getKey())))
                .map(Map.Entry::getValue).map(Dish53::label).filter(s->!s.isBlank()).distinct().limit(2).toList();
        String methodName=style(techniques);
        String fallback=names.isEmpty()||methodName.isEmpty()?dish.name():String.join("と",names)+"の"+methodName;
        if(methodName.isEmpty()&&names.size()==2){
            boolean mixed=techniques.contains("混ぜ合わせる");
            boolean sauce=placements!=null&&placements.containsValue("pour");
            fallback=String.join("と",names)+(mixed?"の和え物":sauce?"のソースがけ":"の盛り合わせ");
        }
        if(!names.isEmpty()&&techniques.contains("冷やす")&&frame.parts().stream().allMatch(p->p.tempC()<12))fallback="冷製"+fallback;
        boolean preserve=dish.name()!=null&&!dish.name().isBlank()&&!dish.kind().equals("unknown");
        String name=preserve?dish.name():fallback;
        String parent="";
        double confidence=preserve?Math.max(.55,Math.min(.99,dish.score())):.42;
        var reasons=new ArrayList<String>();
        if(!names.isEmpty())reasons.add("主な材料: "+String.join("・",names));
        if(!techniques.isEmpty())reasons.add("確認できた工程: "+String.join("・",techniques));

        World514.Candidate candidate=ranked==null?null:ranked.stream()
                .filter(c->c.confidence()>=.60&&!c.name().isBlank()).findFirst().orElse(null);
        if(dish.kind().equals("variant"))parent=dish.name().replaceFirst("のアレンジ$","");
        else if(candidate!=null&&(!preserve||candidate.name().equals(dish.name())))parent=candidate.name();
        if(!parent.isEmpty()) {
            var extras=new ArrayList<String>();
            Set<String> standard=standardIngredients(parent);
            for(var p:frame.parts())if(p.massMg()>=Math.max(1000,frame.activeMg()/10))
                for(String key:p.inputs())if(!standard.isEmpty()&&!standard.contains(CookingEngine.role(key))&&!standard.contains(CookingEngine.family(key))) {
                    String label=Dish53.label(key);
                    if(!label.isBlank()&&!extras.contains(label))extras.add(label);
                }
            String method=techniques.stream().filter(Discovery519::distinguishing).findFirst().orElse("");
            if(!extras.isEmpty()&&!method.isEmpty())extras.add(method);
            if(!extras.isEmpty())name=parent+"（"+String.join("・",extras)+"）";
            else if(preserve)parent="";
        }
        if(candidate!=null&&candidate.confidence()>=.75) {
            confidence=Math.max(confidence,candidate.confidence());
            reasons.add("料理候補「"+candidate.name()+"」: "+candidate.reason());
        }
        String region="不明";
        if(candidate!=null&&candidate.confidence()>=.75&&!candidate.country().isBlank()&&!candidate.country().equals("不明"))
            region=candidate.country();
        else {
            String inferred=inferRegion(ingredientIds,ingredientRoles,techniques);
            if(!inferred.isEmpty()){region=inferred;confidence=Math.max(confidence,.62);reasons.add("材料の組み合わせと調理法が地域の特徴に合致");}
        }
        return new Reading(name,parent,region,List.copyOf(techniques),List.copyOf(reasons),confidence);
    }
    private static Set<String> standardIngredients(String name){
        return switch(name){
            case "カレーライス","丼","炒飯","パエリア","親子丼","海老炒飯","海老のパエリア" -> Set.of("rice","grain","vegetable","fish","meat","egg","stock409","water","curryRoux","tomato","soy");
            case "ピザ" -> Set.of("loaf","flour","tomato","cheese","oil");
            case "パスタ","ラザニア","ラビオリ" -> Set.of("pasta","flour","tomato","cheese","meat","egg","water");
            case "オムレツ","トルティージャ" -> Set.of("egg","potato","cheese","onion","oil");
            case "ハンバーガー","チーズバーガー","サンドイッチ" -> Set.of("loaf","mince","beef","cheese","vegetable","tomato","ham");
            case "ビーフステーキ" -> Set.of("beef","butter","garlic","oil","salt","pepper");
            case "餃子","春巻き","ピデ","ギョズレメ" -> Set.of("flour","wheat","meat","vegetable","cheese","oil");
            default -> Set.of();
        };
    }
    private static void addForm(Set<String> out,String raw) {
        if(raw==null)return;
        String s=raw.toLowerCase(Locale.ROOT);
        String label=switch(s){
            case "chill" -> "冷やす";
            case "sculpt" -> "成形"; case "crimp" -> "口を折る"; case "lift" -> "麺を上げる"; case "pull" -> "引き伸ばす";
            case "mash" -> "つぶす"; case "tear" -> "ちぎる"; case "grind" -> "挽く";
            case "proof" -> "発酵"; case "stretch" -> "伸ばす"; case "noodle" -> "製麺";
            case "reduce" -> "煮詰める"; case "contact" -> "なじませる"; case "pizza" -> "縁を立てる";
            case "cascade" -> "絡める"; case "balance" -> "傾ける";
            case "stir" -> "混ぜ合わせる"; case "drape" -> "具に沿わせる";
            case "crescent" -> "三日月に巻く"; case "slot" -> "切り込みに挟む";
            case "pleat" -> "薄焼きを折る"; case "mould" -> "型に詰める";
            case "relax" -> "自重でなじませる"; case "adhere" -> "密着させる"; case "loosen" -> "ほぐす";
            case "impact" -> "衝撃を加える"; case "detach" -> "剥がす"; case "hydrate" -> "吸水させる";
            case "dry" -> "乾燥させる"; case "squeeze" -> "上から押し込む";
            case "breach" -> "膜を破る"; case "pool" -> "液面を広げる"; case "residual" -> "余熱で休ませる";
            case "blend" -> "混ぜ合わせる"; case "bond" -> "接触面をなじませる";
            case "shred" -> "繊維をほぐす"; case "trickle" -> "垂らす"; case "handle" -> "器具で持ち上げる";
            case "drop" -> "落とす"; case "lean" -> "斜めに押す"; case "transfer" -> "器から移す";
            case "bath" -> "汁になじませる"; case "stackpress" -> "重ねて押す";
            case "heap" -> "山盛りにする"; case "section" -> "重ねたまま切り分ける";
            case "season" -> "調味"; case "process" -> "一次加工";
            case "natural" -> "素材の形を整える"; case "carve" -> "切り分ける"; case "arrange","layout" -> "盛り付ける";
            case "prep" -> "下処理"; case "vessel" -> "焼き付ける"; case "reheat" -> "温め直す";
            case "top" -> "トッピングを載せる"; case "work" -> "作業台で動かす"; case "harvest" -> "収穫する"; case "washware" -> "器を洗う";
            case "dough" -> "生地を加工"; case "phase" -> "液体を調整";
            case "unwrap" -> "包みを開く"; case "rewrap" -> "包み直す"; case "replate" -> "器を移し替える";
            case "knife" -> "切る"; case "fold" -> "折る"; case "stuff" -> "詰める";
            case "skewer" -> "串に刺す"; case "bloom" -> "香りを移す"; case "toss" -> "振り炒め";
            case "knead" -> "こねる"; case "melt" -> "溶かす"; case "flow","drip" -> "流す";
            case "batter" -> "衣を作る"; case "steam" -> "蒸す"; case "boil" -> "ゆでる";
            case "board" -> "まな板で成形"; case "rollingpin" -> "麺棒で伸ばす";
            case "wrap" -> "包む"; case "fry" -> "揚げる"; case "slice" -> "切る";
            case "dice" -> "角切り"; case "simmer" -> "煮込む"; case "bake" -> "焼く";
            case "sear" -> "焼き付ける"; case "roll" -> "巻く"; case "foldover" -> "折りたたむ";
            default -> "";
        };
        if(!label.isEmpty()){
            out.remove(label);
            out.add(label);
        }
    }
    private static boolean distinguishing(String s){return Set.of("つぶす","ちぎる","挽く","こねる","溶かす","流す","衣を作る","蒸す","ゆでる","揚げる","煮込む","焼く","包む","巻く","麺棒で伸ばす").contains(s);}
    private static String style(Set<String> t){
        String finish="";
        for(String op:t)finish=switch(op){
            case "揚げる" -> "揚げ物";
            case "蒸す" -> "蒸し物";
            case "ゆでる" -> "茹でもの";
            case "煮込む" -> "煮物";
            case "焼く","焼き付ける" -> "焼き物";
            case "振り炒め" -> "炒め物";
            default -> finish;
        };
        if(!finish.isEmpty())return finish;
        if(t.contains("包む")||t.contains("巻く"))return "包み料理";
        if(t.contains("つぶす"))return "マッシュ";
        if(t.contains("挽く"))return "すり潰し";
        if(t.contains("こねる"))return "生地";
        return "";
    }
    private static String inferRegion(Set<String> ids,Set<String> roles,Set<String> t){
        boolean wet=t.contains("煮込む")||t.contains("蒸す")||t.contains("ゆでる");
        if(roles.contains("miso")&&roles.contains("kelp")&&wet)return "日本";
        if(roles.contains("soy")&&roles.contains("ginger")&&ids.contains("jp06223")&&(t.contains("揚げる")||wet))return "中国";
        if(roles.contains("yogurt")&&roles.contains("garlic")&&(roles.contains("mince")||roles.contains("beef"))&&
            (t.contains("焼き付ける")||t.contains("焼く")||t.contains("包む")))return "トルコ";
        if(roles.contains("tomato")&&roles.contains("potato")&&roles.contains("egg")&&(t.contains("焼く")||wet))return "スペイン";
        if(roles.contains("tomato")&&ids.contains("jp06223")&&ids.contains("jp14001")&&(t.contains("煮込む")||t.contains("焼く")))return "イタリア";
        if(roles.contains("butter")&&roles.contains("flour")&&roles.contains("egg")&&(t.contains("焼く")||t.contains("麺棒で伸ばす")))return "フランス";
        if(roles.contains("loaf")&&roles.contains("mince")&&roles.contains("cheese")&&(t.contains("焼く")||t.contains("揚げる")))return "アメリカ";
        return "";
    }
}
