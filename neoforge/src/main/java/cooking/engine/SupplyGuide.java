package cooking.engine;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Minecraft routes, not the simulation's suggested agricultural methods. */
final class SupplyGuide {
    // Display names never enter saved command strings or recipe matching.
    static net.minecraft.network.chat.MutableComponent translated(String label){
        return net.minecraft.network.chat.Component.translatableWithFallback("cooking_engine.text."+label,label);
    }
    static String local(String label){
        return net.minecraft.locale.Language.getInstance().getOrDefault("cooking_engine.text."+label,label);
    }
    static boolean english(){
        return net.minecraft.locale.Language.getInstance().getOrDefault("cooking_engine.language","ja_jp").equals("en_us");
    }
    static String food(String id){
        return english()?net.minecraft.locale.Language.getInstance().getOrDefault("item.cooking_engine.food_"+id.toLowerCase(Locale.ROOT),local(Dish53.label(id))):Dish53.label(id);
    }
    enum Station {
        MILL("石臼",3), PRESS("圧搾機",5), FERMENTER("発酵樽",60), BATCH_KETTLE("加工釜",12), SMOKE_OVEN("燻製焼成炉",18);
        final String label;
        final int seconds;
        Station(String label,int seconds){this.label=label;this.seconds=seconds;}
        String key(){return name().toLowerCase(Locale.ROOT);}
    }

    record Batch(String output,int count,List<String> inputs,Station station){
        String bonus(){return switch(output){case "grain" -> "jp01161";case "cream" -> "skim";case "jp04052" -> "jp04051";default -> null;};}
        String result(){return name(output)+(count>1?"×"+count:"")+(bonus()==null?"":" ＋ "+name(bonus()));}
    }

    record Measure(String id,double grams){}
    record DoughFormula(String title,String output,int widthMm,List<Measure> ingredients,List<String> steps){
        String ingredientText(){
            var text=new StringJoiner("・");
            for(var ingredient:ingredients)text.add(name(ingredient.id())+CookingEngine.fmt(ingredient.grams())+"g");
            return text.toString();
        }
        String guide(){
            return ingredientText()+" → "+local(title)+"\n"+String.join("\n",steps.stream().map(SupplyGuide::local).toList())+local("\n作業台レシピではなく、器やまな板の上で実際に混ぜて作る");
        }
    }
    private static Measure m(String id,double grams){return new Measure(id,grams);}
    private static final String REST="羊毛で45秒待つ（20℃）";
    private static final String ROLL="まな板で1mmに伸ばす";
    private static final String WRAP="紙で包むか、鍋に移す";
    static final List<DoughFormula> DOUGHS=List.of(
        new DoughFormula("合わせ粉の手打ちうどん","jp01038",3,
            List.of(m("flour",70),m("wheat",30),m("water",45),m("salt",5)),
            List.of("麺棒で混ぜ、こねる",REST,"まな板で伸ばし、折る","包丁で3mm幅に切る",WRAP)),
        new DoughFormula("かんすい入り中華麺","jp01047",2,
            List.of(m("wheat",100),m("water",35),m("salt",1),m("kansui",1)),
            List.of("麺棒で全体をこねる",REST,ROLL,"包丁で2mm幅に切る",WRAP)),
        new DoughFormula("セモリナ粉の卵パスタ","jp01149",6,
            List.of(m("semolina",100),m("egg",50)),
            List.of("麺棒で全体をこねる",REST,ROLL,"包丁で6mm幅に切る",WRAP))
    );
    static DoughFormula dough(String output){
        for(var formula:DOUGHS)if(formula.output().equals(output))return formula;
        return null;
    }

    static final Map<String,Batch> batches=load();
    private static Map<String,Batch> load(){
        var result=new LinkedHashMap<String,Batch>();
        try(var in=new BufferedReader(new InputStreamReader(Objects.requireNonNull(SupplyGuide.class.getResourceAsStream("/cooking/batches.tsv")),StandardCharsets.UTF_8))){
            for(String line;(line=in.readLine())!=null;){
                var f=line.split("\t",-1);
                result.put(f[0],new Batch(f[0],Integer.parseInt(f[1]),List.of(f[2].split(",")),station(f[3])));
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        return Collections.unmodifiableMap(result);
    }
    private static Station station(String key){
        for(var station:Station.values())if(station.key().equals(key))return station;
        return null;
    }
    static String name(String id){
        if(english())return food(id);
        return switch(id){
            case "nigari" -> "にがり";case "brine" -> "濃縮海水";
            case "water" -> "水";case "egg" -> "卵";case "salt" -> "塩";case "semolina" -> "セモリナ粉";case "kansui" -> "かんすい";
            case "grain" -> "精白米";case "rice" -> "ご飯";case "wheat" -> "強力粉";case "flour" -> "薄力粉";case "jp01018" -> "中力粉";
            case "soy" -> "醤油";case "butter" -> "有塩バター";case "cream" -> "クリーム";case "skim" -> "脱脂乳";
            case "jp17045" -> "淡色味噌";case "jp17044" -> "甘味噌";case "jp17046" -> "赤味噌";
            case "jp17082" -> "パン酵母";case "jp01014" -> "硬質小麦";case "loaf" -> "食パン";case "jp01213" -> "バンズ";
            case "jp01038" -> "生うどん";case "jp01039" -> "ゆでうどん";case "jp01047" -> "生中華麺";case "jp01048" -> "ゆで中華麺";case "jp01149" -> "生パスタ";
            case "jp17073" -> "一味唐辛子";case "jp17079" -> "パプリカ粉";case "jp17068" -> "生姜粉";case "jp17075" -> "ガーリック粉";
            case "jp06052" -> "カラシナ";case "jp07156" -> "レモン汁";case "jp11176" -> "ロースハム";case "jp11183" -> "ベーコン";
            case "jp01012" -> "小麦";case "jp01080" -> "玄米";case "jp04023" -> "大豆";case "jp04024" -> "煮大豆";
            case "jp05017" -> "ゴマ";case "jp04052" -> "豆乳";case "jp04051" -> "おから";case "jp01161" -> "米ぬか";
            case "jp04032" -> "木綿豆腐";case "jp04033" -> "絹ごし豆腐";case "jp14018" -> "無塩バター";
            case "jp17061" -> "カレー粉";case "jp17051" -> "カレールウ";case "jp01116" -> "米麹";
            default -> id.startsWith("jp")?Menu53.nameOf(id):Dish53.label(id);
        };
    }
    static String direct(String id){
        var item=Ingredients.vanilla(id);
        if(item!=null)return "バニラの"+item.getDescription().getString()+"をそのまま使う";
        String source=Farm.source(id);
        if(source==null)source=Orchard.source(id);
        if(source==null)source=Fishery.source(id);
        if(source==null)source=Husbandry.source(id);
        if(source==null&&Ingredients.traded(id))source=SupplyGuide.local("農民の交易（品目はランダム）。エメラルド1個で4個");
        return source;
    }
    static String toolGuide(net.minecraft.world.item.Item item){
        if(item instanceof net.minecraft.world.item.BlockItem block&&block.getBlock() instanceof KitchenBlock){
            String id=Worktops.id(block.getBlock().defaultBlockState());
            String page=Worktops.pan(id)?"pan":Worktops.burner(id)&&!id.equals("steamer")?"pot":id;
            String text=net.minecraft.network.chat.Component.translatable("guide.cooking_engine."+page).getString();
            return Worktops.unloadable(id)?text+"\n"+net.minecraft.network.chat.Component.translatable("guide.cooking_engine.unload").getString():text;
        }
        if(item==HandWork.item())return SupplyGuide.local("空中右で切替。移動は食材→置きたい位置の順に右クリック。生地は押すと広がる。端を狙うほど強く引けるが、弱い生地はちぎれる。折るときは返す側を狙う。皮と具を重ね、餃子や肉まんは2回押して閉じる。平らに密封ならラビオリ、生地と油脂を三日月に巻けばクロワッサン。");
        if(!(item instanceof KitchenTools tool)){
            String measure=SupplyGuide.local("主手で空中を右クリックして量を選択。Shift併用で逆順。副手に移し、主手の食材で器を右クリック。");
            if(item==MeasureTools.item("measuring_cup"))return measure+SupplyGuide.local("主手が器なら、下を向くほど速く注げる。選択量が上限。調理台へはShift＋右。入りきらない分はこぼれる。");
            return measure+(item==MeasureTools.item("kitchen_scale")?
                SupplyGuide.local("主手で器を右クリックしてゼロ合わせ。副手で使うと長押しで目標まで少しずつ入ります。"):
                SupplyGuide.local("選んだ分量だけを一度に入れます。残りは小分けで戻ります。"));
        }
        String use=String.join("・",tool.tasks.stream().map(SupplyGuide::local).toList())+SupplyGuide.local("\n空中で右クリックして作業を選び、食材に使う。道具が一つならShiftで逆順。両手に調理道具を持つと、右は主手、Shift＋右は副手。");
        return use+switch(KitchenTools.id(tool.getDefaultInstance())){
            case "deba" -> SupplyGuide.local("\n丸魚の身・骨・皮を見分けてから三枚におろす。中骨と左右の身が別々に残り、皮を引ける。");
            case "cleaver" -> SupplyGuide.local("\n切る前の肉の筋・脂・骨を確かめる。脂身や骨を外し、別々に取り分ける。脂身のない肉はそのまま切る。");
            case "rolling_pin" -> SupplyGuide.local("\n粉に水か卵を加えてこねる。副手に羊毛を持ち、20℃かShiftで4℃で休ませる。発酵は32℃かShiftで28℃。器を狙うと残り時間が見える。");
            case "chopsticks_cook" -> SupplyGuide.local("\n茹でている麺を狙ってShift＋右クリックすると、絡んだ束をほぐせる。");
            case "santoku","chef_knife" -> SupplyGuide.local("\n向きで角度を決め、右長押しで連続切り。刃に直角に照準を動かし、間隔で厚さを変える。伸ばした生地は幅を選び麺に切る。紙で包むか、まな板ごと鍋に移す。");
            case "spoon","ramen_spoon" -> SupplyGuide.local("\n副手に持つと主手の粉・調味料・水・卵などを右で1g、Shift＋右で10gずつ量れる。");
            case "mortar","pestle" -> SupplyGuide.local("\n小麦を挽く。玄米を精米する。大豆40gに水60gを加えて浸し、水180gを足して挽くと豆乳に。");
            case "strainer" -> SupplyGuide.local("\n麺をすくって別の器へ。流し台の隣で鍋にShift＋右なら湯だけ捨てる。粉をふるい、凝乳を水切りし、副手ににがりで豆乳を固める。");
            case "small_ladle","ladle","large_ladle" -> SupplyGuide.local("\n牛乳からクリームを分ける。すくったものは移し先に右クリック。空中で一杯・半量を切り替える。");
            case "wooden_spatula" -> SupplyGuide.local("\n衣と具を並べて「衣を付ける」で具を右クリック。近くの粉や卵が付く。煮詰めたソースは「焦げ付きをこそげる」で剥がせる。");
            case "whisk" -> SupplyGuide.local("\n卵を持ち、副手を空にしてボウルをShift＋右で割る。「割った卵を黄身と白身に分ける」で中身を狙う。\n水と油を乳化した後、静置を選ぶと約30秒で油が浮く。クリームでバター、牛乳100gと酢5gで凝乳、卵55gと油100gと酢5gでマヨネーズ。煮大豆100g、小麦30g、麹20g、塩20gで醤油。");
            case "rubber_spatula" -> SupplyGuide.local("\n副手に持って注ぐと、底の油やソースもこそげ取れる。豚肉150gに塩8gでハム、豚バラ肉ならベーコン。煮大豆100g・米麹20g・塩10gを入れ、煮大豆を狙うと味噌。");
            default -> "";
        };
    }
    static String quantities(Collection<String> inputs){
        var amounts=new LinkedHashMap<String,Integer>();
        for(String id:inputs)amounts.merge(id,1,Integer::sum);
        var text=new StringJoiner("、");
        amounts.forEach((id,n)->text.add(name(id)+(n==1?"":"×"+n)));
        return text.toString();
    }
    private static String method(String id){
        var plan=Supply594.plan(id);
        return plan.isEmpty()?"":local(plan.getLast().method());
    }
    static String describe(String id){
        if(id.equals("salt"))
            return SupplyGuide.local("海でガラス瓶に汲んだ海水をかまどで濃縮し、濃縮海水を加工釜で分ける（副産物：にがり）。作業台レシピはなし");
        if(id.equals("nigari"))return SupplyGuide.local("濃縮海水を加工釜で塩に分けたときの副産物。作業台レシピはなし");
        var formula=dough(id);
        if(formula!=null)return formula.guide();
        var b=batches.get(id);
        if(b==null)return Objects.requireNonNull(direct(id),id);
        String method=method(id);
        String station=b.station==null?"":local(b.station.label)+SupplyGuide.local("で")+b.station.seconds+SupplyGuide.local("秒。材料を1個ずつ右クリックで投入し、空手で開始・回収。手帖で仕上がり切替、空手Shift+右クリックで1個戻す")
            +(b.bonus()==null?"":SupplyGuide.local("（副産物：")+name(b.bonus())+"）");
        String work=b.station==null?(method.isEmpty()?SupplyGuide.local("器・まな板・鍋・道具で実際に加工"):method)+SupplyGuide.local("。作業台レシピはなし")
            :(method.isEmpty()?SupplyGuide.local("加工"):method)+"。"+station;
        return quantities(b.inputs)+" → "+work+(b.count>1?"（"+b.count+SupplyGuide.local("個）"):"")
                +(Ingredients.traded(id)?SupplyGuide.local("。農民の交易にも出現"):"");
    }
    static void plan(String id,Set<String> result){
        if(result.contains(id))return;
        var b=batches.get(id);
        if(b!=null)for(String input:b.inputs)plan(input,result);
        result.add(id);
    }
}
