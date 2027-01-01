package cooking.engine;

import java.util.*;
import static java.lang.Math.*;
import cooking.engine.CookingEngine.Part;

/** Evidence from the current serving. A name is not a quality score. */
public final class World514 {
    public record Candidate(String name,String country,double confidence,String reason) {
        public String family(){
            return switch(name){
                case "握り寿司","巻き寿司","丼","カレーライス","炒飯","パエリア","鮭の手まり寿司","親子丼","海老炒飯","海老のパエリア","きのこのリゾット" -> "米料理";
                case "ラーメン","中華麺","合わせ麺","うどん","そうめん","そば","手打ち麺","パスタ","ラザニア","ラビオリ","味噌ラーメン","担々麺","カルボナーラ","茄子のラザニア","ペペロンチーノ","マカロニチーズ" -> "麺料理";
                case "天ぷら","チュロス","海老天ぷら","パタタス・ブラバス","フライドチキン" -> "揚げ物";
                case "焼き鳥","ケバブ","シシケバブ" -> "串料理";
                case "餃子","春巻き","ドルマ","ギョズレメ","焼売","ピーマンのドルマ" -> "包み料理";
                case "トルティージャ","オムレツ","キッシュ","懐石の茶碗蒸し","メネメン","ほうれん草のトルティージャ" -> "卵料理";
                case "焼き鮭定食" -> "定食";
                case "みたらし団子","ティラミス","アロス・コン・レチェ","アップルパイ","メープルパンケーキ" -> "菓子";
                case "トマトと卵の中華炒め" -> "卵料理";
                case "葱油拌麺","アラビアータ" -> "麺料理";
                case "ジャジュク","メルジメッキ・チョルバス","オニオングラタンスープ" -> "スープ";
                case "きのこのアヒージョ","じゃがいものグラタン" -> "野菜料理";
                case "麻婆豆腐" -> "豆腐料理";
                case "クレープ","ピデ","ピザ","ひき肉のピデ","マルゲリータ" -> "生地料理";
                case "麻婆茄子","ラタトゥイユ","八宝菜","チョバンサラタス","カプレーゼ" -> "野菜料理";
                case "火鍋","水菜のはりはり鍋" -> "鍋料理";
                case "ガスパチョ","クレソンのポタージュ","クラムチャウダー" -> "スープ";
                case "大福","バクラヴァ","タルト・タタン" -> "菓子";
                case "海老のアヒージョ","鮎の塩焼き","タコのガリシア風","アクアパッツァ","ニジマスのムニエル" -> "魚介料理";
                case "ベシャメルソース" -> "ソース";
                case "牛肉の赤ワイン煮","BBQポーク","ビーフステーキ","青椒肉絲","キョフテ" -> "肉料理";
                default -> "パン料理";
            };
        }
    }
    public record Finish(int completion,String stage,List<String> hints) {}
    private World514() {}

    public static Finish finish(CookingEngine.Snapshot snap,Palate53.Result taste){
        if(snap.activeMg()==0)return new Finish(0,"空の皿",List.of());
        var hints=new LinkedHashSet<String>();
        double under=0;
        for(var p:snap.parts()){
            boolean raw=p.inputs().stream().anyMatch(Quality560::needsHeat);
            if(raw&&p.centerC()<65&&p.coreSet()<.75){
                under=max(under,clamp((65-p.centerC())/45,0.,1.));
                hints.add(Noodles529.noodle(p)?"生麺は中心まで茹でてください。":p.token()+" の中心温度が低めです。弱火で中まで加熱してください。");
            }
        }
        double burnt=taste.aroma().get("焦げ");
        if(burnt>.35)hints.add("焦げが強めです。加熱時間を短くするか、途中で返しましょう。");
        if(taste.taste().get("塩味")>.65)hints.add("塩味が強めです。味付けしていない具や水分を増やしましょう。");
        if(taste.texture().get("パサパサ")>.65)hints.add("乾き気味です。ソースを加えるか、加熱時間を短くしましょう。");
        if(taste.tempC()>75)hints.add("熱いので少し休ませてください。");
        int quality=(int)round(clamp(65+35*taste.taste().get("バランス")-48*under-50*burnt-12*max(0,taste.texture().get("パサパサ")-.5),0,100));
        String stage=taste.tempC()>75?"熱々":taste.tempC()>45?"温かい仕上がり":
            taste.tempC()<0?"凍結中":taste.tempC()<12?"冷製":"盛り付け済み";
        if(under>.2)stage+="・加熱途中";
        if(burnt>.35)stage+="・焦げ気味";
        return new Finish(quality,stage,List.copyOf(hints));
    }

    private static final class Evidence {
        final Map<String,Set<String>> tags=new HashMap<>();
        final Map<String,Double> share=new HashMap<>();
        final Map<String,Set<String>> above=new HashMap<>();
        final Map<String,Map<String,Integer>> ops=new HashMap<>();
        final Map<String,String> forms;
        final List<Candidate> out=new ArrayList<>();
        double heat;
        Evidence(CookingEngine.Snapshot snap,List<CurryModel.Block> blocks,Map<String,String> forms,List<String> actions){
            this.forms=forms;
            for(Part p:snap.parts()){
                var keys=new HashSet<String>();
                for(String key:p.inputs()){
                    if(p.product().equals("dough")&&CookingEngine.role(key).equals("water"))continue;
                    keys.add(key);keys.add(CookingEngine.role(key));keys.add(CookingEngine.family(key));
                    String label=Menu53.nameOf(key);
                    if(label.contains("ソーセージ"))keys.add("sausage");
                    if(label.contains("［中華めん類］"))keys.add("ramen");
                    if(label.contains("（えび類）"))keys.add("shrimp");
                    if(label.startsWith("＜魚類＞"))keys.add("finfish");
                    if(label.startsWith("＜魚類＞ あゆ ")&&!label.contains("内臓")&&!label.contains("うるか"))keys.add("ayu");
                    if(label.contains(" にじます "))keys.add("trout");
                    if(label.contains("（たこ類）"))keys.add("octopus");
                    if(label.contains(" あさり ")||label.contains("（はまぐり類）"))keys.add("clam");
                    if(label.contains("（レタス類）"))keys.add("lettuce");
                    if(label.contains("［ベーコン類］"))keys.add("bacon");
                    if(label.startsWith("みずな "))keys.add("mizuna");
                    if(label.startsWith("たけのこ "))keys.add("bamboo");
                    if(label.contains("（さけ・ます類）")&&!label.contains("イクラ")&&!label.contains("すじこ"))keys.add("salmon");
                    if(label.contains("（ピーマン類）"))keys.add("bell");
                    if(label.contains("（なす類）"))keys.add("aubergine");
                    if(label.startsWith("ほうれんそう "))keys.add("spinach");
                    if(label.startsWith("あずき あん "))keys.add("anko");
                    if(label.startsWith("ごま "))keys.add("sesame");
                    if(label.startsWith("りんご 皮"))keys.add("apple");
                }
                if(keys.contains("wheat")&&p.product().equals("dough"))keys.add("flour");
                if(keys.contains("mince")||keys.contains("beef")||keys.contains("tofu")&&Set.of("ball","press").contains(forms.getOrDefault(p.token(),"")))keys.add("patty");
                if("noodle".equals(forms.get(p.token()))||Noodles529.noodle(p))keys.add("noodle");
                if(p.craft()!=null&&p.craft().blend()!=null&&Noodles529.noodle(p)){
                    keys.remove("water");
                    if(Noodles529.profile(p).type().equals("パスタ"))keys.add("pasta");
                }
                tags.put(p.token(),keys);
                for(String key:keys)share.merge(key,p.massMg()/(double)snap.activeMg(),Double::sum);
            }
            String[] grid=new String[32768];
            for(var b:blocks)if(b.token()!=null)for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)
                Arrays.fill(grid,1024*y+32*z+b.x(),1024*y+32*z+b.x()+b.w(),b.token());
            for(int i=1024;i<grid.length;i++)if(grid[i]!=null&&grid[i-1024]!=null&&!grid[i].equals(grid[i-1024]))
                above.computeIfAbsent(grid[i-1024],k->new HashSet<>()).add(grid[i]);
            int step=0;
            for(String action:actions){
                step++;
                String[] w=action.split("\\s+");if(w.length<2)continue;
                String op=w[0];if(Plate512.tool(op)&&w.length>=3)op=w[2];
                if(op.equals("vessel")&&w.length==7)op=w[6].equals("20")?"residual":"sear";
                if(op.equals("reheat"))op="bake";
                if((op.equals("mould")||op.equals("phase"))&&w.length>=3)op=w[2];
                if(op.equals("dough")&&w.length==4)op=switch(w[2]){case "work"->"knead";case "rise"->"proof";default->w[2];};
                for(String id:w[1].split(","))if(tags.containsKey(id)){
                    ops.computeIfAbsent(id,k->new HashMap<>()).putIfAbsent(op,step);
                    if((op.equals("press")||op.equals("ball"))&&(matches(id,"meat")||matches(id,"tofu")))tags.get(id).add("patty");
                    if(Set.of("bake","sear","bloom","simmer","fry","boil","steam","melt").contains(op)){
                        double seconds=Double.parseDouble(w[w.length-2]),temp=Double.parseDouble(w[w.length-1]);
                        heat=max(heat,min(1,seconds*max(0,temp-40)/4800));
                    }
                }
            }
        }
        boolean has(String... roles){return amount(roles)>.003;}
        double amount(String... roles){double n=0;for(String role:roles)n=max(n,share.getOrDefault(role,0.));return n;}
        boolean matches(String id,String role){return tags.getOrDefault(id,Set.of()).contains(role);}
        boolean did(String role,String... verbs){
            for(var e:tags.entrySet())if(e.getValue().contains(role))for(String v:verbs)
                if(v.equals(forms.get(e.getKey()))||ops.getOrDefault(e.getKey(),Map.of()).containsKey(v))return true;
            return false;
        }
        // Both operations must belong to the same surviving piece.
        boolean before(String role,String first,String last){
            for(var e:ops.entrySet())if(matches(e.getKey(),role)
                    &&e.getValue().getOrDefault(first,Integer.MAX_VALUE)<e.getValue().getOrDefault(last,0))return true;
            return false;
        }
        boolean longLoaf(List<CurryModel.Block> blocks){
            int x0=32,x1=0,z0=32,z1=0;
            for(var b:blocks)if(matches(b.token(),"flour")){
                x0=min(x0,b.x());x1=max(x1,b.x()+b.w());
                z0=min(z0,b.z());z1=max(z1,b.z()+b.d());
            }
            return x1>x0&&max(x1-x0,z1-z0)>=2*min(x1-x0,z1-z0);
        }
        boolean on(String bottom,String top){
            for(var e:above.entrySet())if(matches(e.getKey(),bottom))for(String id:e.getValue())if(!matches(id,bottom)&&(top==null||matches(id,top)))return true;
            return false;
        }
        boolean sandwich(String role){
            return sandwich(role,null,null);
        }
        // Only count fillings on a continuous contact path between two distinct slices.
        boolean sandwich(String role,String filling,String second){
            for(String bottom:tags.keySet())if(matches(bottom,role)){
                if(enclosed(bottom,bottom,role,filling,second,new HashSet<>()))return true;
            }
            return false;
        }
        private record Layer(String token,String first,String second) {}
        private boolean enclosed(String bottom,String current,String role,String first,String second,Set<Layer> seen){
            if(!seen.add(new Layer(current,first,second)))return false;
            for(String next:above.getOrDefault(current,Set.of())){
                if(matches(next,role)){
                    if(!current.equals(bottom)&&!next.equals(bottom)&&first==null&&second==null)return true;
                }else if(enclosed(bottom,next,role,first!=null&&matches(next,first)?null:first,
                        second!=null&&matches(next,second)?null:second,seen))return true;
            }
            return false;
        }
        void add(String name,String country,String reason,double strength,String... base){
            double n=amount(base);
            if(n<.04)return;
            double score=strength-.23*max(0,1-n/.24)+.05*heat;
            if(score>=.50)out.add(new Candidate(name,country,round(min(.99,score)*100)/100.,reason));
        }
    }
    // Specific variants compete with their broader families, never with preset names.
    private static void variants(Evidence e,List<CurryModel.Block> blocks){
        boolean chili=e.has("jp06171","jp06172","jp17004","jp17006","jp17072","jp17073");
        boolean shrimp=e.amount("shrimp")>.035, egg=e.has("egg"), tomato=e.has("tomato"), garlic=e.has("garlic");
        boolean broth=e.amount("stock409","broth","soup")>.10;
        boolean mince=e.has("mince")||e.did("meat","grind");
        if(e.amount("rice")>.22&&e.amount("salmon")>.16&&e.did("salmon","sear","bake")&&e.has("vegetable")
                &&!e.on("rice","salmon")&&!e.on("salmon","rice")&&!e.did("rice","simmer","sear","stir"))
            e.add("焼き鮭定食","日本","飯と焼き鮭を分け、野菜を添えた一膳",.95,"rice","salmon");
        if(e.has("soy")&&e.has("sugar","honey")&&(e.did("jp01117","skewer")||e.did("riceFlour","skewer"))
                &&(e.did("jp01117","ball")||e.did("riceFlour","ball")))
            e.add("みたらし団子","日本","丸めた米の生地を串に刺し、甘い醤油だれを添える",.96,"jp01117","riceFlour");
        if(e.amount("tomato")>.20&&e.amount("egg")>.18&&e.did("egg","sear")&&e.did("tomato","sear")
                &&e.did("egg","stir","toss")&&!e.has("bell","rice","pasta","cheese","flour"))
            e.add("トマトと卵の中華炒め","中国","卵とトマトを炒め合わせる",.94,"tomato","egg");
        if((e.has("ramen")||e.has("noodle")&&!e.has("pasta"))&&e.has("soy")&&e.did("leek","sear","bloom")
                &&e.did("oil","sear","bloom")&&e.did("noodle","stir","toss")&&!broth)
            e.add("葱油拌麺","中国","ねぎを熱した油と醤油を汁なし麺に絡める",.96,"noodle");
        if(e.amount("yogurt")>.25&&e.amount("jp06065")>.1&&garlic&&e.did("yogurt","stir","blend")&&!e.did("yogurt","simmer","bake","sear"))
            e.add("ジャジュク","トルコ","きゅうりとにんにくをヨーグルトで和える",.95,"yogurt");
        if(e.has("onion")&&e.has("cumin_powder","jp07156")&&(e.before("jp04094","simmer","blend")||e.before("jp04073","simmer","blend")))
            e.add("メルジメッキ・チョルバス","トルコ","玉ねぎとレンズ豆を煮てすり混ぜ、香辛料やレモンで調える",.96,"jp04094","jp04073");
        if(garlic&&e.amount("oil")>.12&&e.did("mushroom","fry","simmer")&&!shrimp&&!e.has("flour","meat","pasta"))
            e.add("きのこのアヒージョ","スペイン","きのこをにんにくの香る油で煮る",.94,"mushroom");
        if(e.has("cinnamon")&&e.has("sugar","honey")&&e.did("rice","simmer")&&e.did("milk","simmer"))
            e.add("アロス・コン・レチェ","スペイン","乳と砂糖で米を煮てシナモンで仕上げる",.95,"rice","milk");
        if(e.has("jp16045","jp16046")&&e.has("cocoa")&&e.has("jp13055","jp13035")&&e.on("sponge","cheese")&&!e.did("cheese","bake"))
            e.add("ティラミス","イタリア","コーヒーを含むスポンジにクリームチーズとココアを重ねる",.96,"sponge","cheese");
        if(chili&&garlic&&e.did("tomato","simmer")&&e.did("pasta","stir","toss")&&!mince)
            e.add("アラビアータ","イタリア","にんにくと唐辛子のトマトソースをパスタに絡める",.96,"pasta");
        if(garlic&&e.has("cream","milk")&&e.before("potato","simmer","bake")&&!egg&&!e.has("meat","pasta"))
            e.add("じゃがいものグラタン","フランス","乳とにんにくで煮たじゃがいもをオーブンで焼く",.95,"potato");
        if(broth&&e.before("onion","sear","simmer")&&e.on("loaf","cheese")&&e.did("cheese","bake"))
            e.add("オニオングラタンスープ","フランス","炒めた玉ねぎのスープにパンとチーズをのせて焼く",.96,"onion","stock409");
        if(e.has("sugar","honey")&&e.did("apple","bake")&&e.did("flour","bake")&&e.sandwich("flour","apple",null))
            e.add("アップルパイ","アメリカ","りんごを上下の生地で包み焼きにする",.97,"apple","flour");
        if(e.has("jp03023")&&egg&&e.has("milk")&&e.before("flour","sear","flip")&&e.did("flour","stir","blend"))
            e.add("メープルパンケーキ","アメリカ","乳と卵を混ぜた生地を返して焼き、メープルを添える",.97,"flour");
        if(e.amount("ayu")>.45&&e.has("salt")&&e.did("ayu","sear","bake")&&!e.did("ayu","simmer","fry"))
            e.add("鮎の塩焼き","日本","鮎を主役に塩をあしらって焼く",e.before("ayu","sear","flip")?.96:.88,"ayu");
        if(broth&&e.amount("mizuna")>.08&&e.did("mizuna","simmer")&&e.did("meat","simmer")&&!e.has("noodle","rice"))
            e.add("水菜のはりはり鍋","日本","だしで肉とたっぷりの水菜を煮る",.96,"stock409","meat","mizuna");
        if(e.did("vegetable","sear")&&(e.did("starch","thicken")||e.before("starch","stir","simmer"))
                &&(e.did("meat","sear")||e.did("shrimp","sear"))&&e.has("jp06233","jp06160","jp06237")&&e.has("bamboo","mushroom","jp12002"))
            e.add("八宝菜","中国","白菜や青菜と多彩な具を炒め、でん粉であんをつける",.96,"vegetable","meat","shrimp");
        if(e.amount("bell")>.12&&e.did("bell","sear")&&e.did("meat","sear")&&e.has("soy")&&!mince&&!e.did("meat","skewer"))
            e.add("青椒肉絲","中国","肉とピーマンを醤油味で炒める",e.did("bamboo","sear")?.96:.85,"bell","meat");
        if(mince&&e.has("onion")&&e.has("jp06239","jp17055")&&(e.before("meat","ball","sear")||e.before("meat","press","sear"))&&!e.has("loaf"))
            e.add("キョフテ","トルコ","香草や香辛料と玉ねぎを加えたひき肉を成形して焼く",.95,"meat");
        if(tomato&&e.has("oil")&&!e.did("tomato","sear","bake","simmer")){
            if(e.has("jp06065")&&e.has("bell")){
                if(garlic&&e.did("tomato","blend","grind")&&e.did("jp06065","blend","grind"))
                    e.add("ガスパチョ","スペイン","生のトマトときゅうり、ピーマン、にんにくを油とすり混ぜる",.95,"tomato","jp06065");
                if(e.has("jp07156","vinegar")&&e.has("onion","jp06156")&&e.did("tomato","stir","toss")&&!e.did("tomato","blend","grind"))
                    e.add("チョバンサラタス","トルコ","トマトときゅうり、ピーマン、玉ねぎを油と酸味で和える",.95,"tomato","jp06065");
            }
            if(e.has("basil")&&(e.on("tomato","cheese")||e.on("cheese","tomato"))&&!e.has("loaf","flour","pasta"))
                e.add("カプレーゼ","イタリア","生トマトとチーズを重ねてバジルと油を添える",.95,"tomato","cheese");
        }
        if(e.has("oil")&&e.has("jp17079")&&e.on("potato","octopus")&&(e.has("jp10362","jp10472")||e.did("octopus","steam","simmer","boil")))
            e.add("タコのガリシア風","スペイン","じゃがいもの上に火を通したタコとパプリカ粉、油",.96,"octopus","potato");
        if(garlic&&e.has("oil")&&e.did("tomato","simmer")&&e.did("finfish","simmer")&&e.has("water","clam")&&!e.has("rice","pasta"))
            e.add("アクアパッツァ","イタリア","魚をトマト、にんにく、油と水分で煮る",e.before("finfish","sear","simmer")?.96:.86,"finfish");
        if(e.did("trout","sear")&&e.before("flour","dust","sear")&&e.did("butter","sear"))
            e.add("ニジマスのムニエル","フランス","粉を薄くまぶしたニジマスをバターで焼く",.95,"trout");
        if(e.before("jp06077","simmer","blend")&&e.did("potato","simmer")&&e.has("cream","milk"))
            e.add("クレソンのポタージュ","フランス","煮たクレソンとじゃがいもをすり混ぜ乳で仕上げる",.96,"jp06077","potato","stock409");
        if(e.did("clam","simmer")&&e.did("potato","simmer")&&e.has("milk","cream")&&e.has("onion","bacon"))
            e.add("クラムチャウダー","アメリカ","貝とじゃがいもを煮て乳を合わせたスープ",.96,"clam","potato","milk");
        if(e.has("rice")){
            if(e.did("rice","ball")&&e.on("rice","salmon"))
                e.add("鮭の手まり寿司","日本","丸く握った米に鮭を重ねた形",e.has("vinegar")?.97:.85,"rice");
            if(e.did("chicken","simmer")&&e.did("egg","simmer")&&e.on("rice",null)&&!e.did("rice","simmer"))
                e.add("親子丼","日本","鶏と卵を煮てご飯に重ねた構成",.96,"rice");
            if(shrimp&&e.did("rice","sear","toss")&&!e.did("rice","simmer")&&(egg||e.has("leek","onion")))
                e.add("海老炒飯","中国","海老と香味野菜または卵を合わせた炒め米",.96,"rice");
            if(shrimp&&e.did("rice","simmer")&&e.did("shrimp","simmer")&&(tomato||e.has("bell")))
                e.add("海老のパエリア","スペイン","海老と野菜の煮汁を米に吸わせる",.97,"rice");
            if(broth&&e.did("rice","simmer")&&e.did("rice","stir")&&e.has("mushroom")&&e.has("butter","cheese"))
                e.add("きのこのリゾット","イタリア","きのこと乳製品を合わせ、だしで煮た米を混ぜる",.95,"rice");
            if(e.did("bell","stuff","wrap")&&e.did("bell","simmer","bake","steam"))
                e.add("ピーマンのドルマ","トルコ","ピーマンに米を詰めて加熱",.97,"rice","bell");
        }
        if(e.has("ramen")&&broth){
            if(chili&&e.has("sesame")&&(mince||e.has("tofu")))
                e.add("担々麺","中国","ごま、辛味調味料と肉味噌または豆腐の汁麺",.97,"noodle","stock409");
            if(e.has("miso")&&e.did("noodle","simmer","boil"))
                e.add("味噌ラーメン","日本","味噌を溶いたスープと加熱した麺",.95,"noodle","stock409");
        }
        if(egg&&broth&&e.did("egg","steam")&&(e.did("stock409","steam")||e.did("broth","steam")||e.did("soup","steam"))&&(shrimp||e.has("mushroom","chicken")))
            e.add("懐石の茶碗蒸し","日本","だしで伸ばした卵と具を蒸す",.94,"egg","stock409");
        if(e.has("anko")&&e.did("jp01117","wrap","stuff"))
            e.add("大福","日本","餅で小豆あんを包む",.96,"jp01117");
        if(chili&&e.did("aubergine","simmer","sear")&&(mince||e.has("soy","tofu")))
            e.add("麻婆茄子","中国","辛味調味料とひき肉や醤油で茄子を加熱",e.before("aubergine","sear","simmer")?.97:.86,"aubergine");
        if(e.did("flour","cup")&&e.before("flour","stuff","steam")&&(mince||shrimp))
            e.add("焼売","中国","具を詰めた皮の上を開けたまま蒸す",.97,"flour");
        if(chili&&e.amount("stock409")>.3&&e.did("stock409","simmer")&&e.amount("vegetable")>.05&&e.has("tofu","meat","fish")&&!e.has("noodle","rice"))
            e.add("火鍋","中国","辛いだしをたっぷり使い野菜と具を煮る",.96,"stock409");

        if(e.before("meat","skewer","sear")&&e.did("bell","skewer"))
            e.add("シシケバブ","トルコ","肉とピーマンを串に通してから焼く",.96,"meat");
        if(mince&&e.before("flour","stuff","bake")&&e.did("flour","boat","pinch"))
            e.add("ひき肉のピデ","トルコ","ひき肉を詰めて縁を立てた生地を焼く",.97,"flour");
        if(e.has("butter")&&e.has("jp05014","jp05026")&&e.has("honey","sugar")&&e.did("flour","bake")&&e.sandwich("flour"))
            e.add("バクラヴァ","トルコ","木の実を挟んだバター生地の焼き重ねに甘味",.96,"flour");
        if(tomato&&e.did("bell","sear")&&e.did("egg","sear")&&e.did("egg","stir","blend")&&!e.has("potato"))
            e.add("メネメン","トルコ","ピーマンとトマトの炒め物に卵を混ぜる",.96,"egg","tomato");
        if(tomato&&garlic&&e.has("oil")&&e.did("loaf","sear","bake")&&e.did("tomato","mash","grind")&&!e.has("cheese"))
            e.add("パン・コン・トマテ","スペイン","焼いたパンと潰したトマト、油とにんにく",.95,"loaf");
        if(shrimp&&garlic&&e.amount("oil")>.1&&e.did("shrimp","fry","simmer")&&!e.has("flour"))
            e.add("海老のアヒージョ","スペイン","海老をにんにく入りの油で煮る",.96,"shrimp");
        if(e.has("spinach")&&e.has("potato")&&e.did("egg","sear","bake"))
            e.add("ほうれん草のトルティージャ","スペイン","じゃがいもとほうれん草を卵で焼き固める",.97,"egg","potato");
        if(e.did("potato","fry")&&tomato&&(chili||e.has("jp17079")))
            e.add("パタタス・ブラバス","スペイン","揚げたじゃがいもに辛いトマトソース",.95,"potato");

        if(e.has("pasta")){
            if(egg&&e.has("cheese")&&e.has("bacon","pork","ham")&&e.did("pasta","stir","blend","toss"))
                e.add("カルボナーラ","イタリア","豚肉の脂と卵、チーズを麺に絡める",.95,"pasta");
            if(e.has("aubergine")&&tomato&&e.did("pasta","bake")&&e.sandwich("pasta"))
                e.add("茄子のラザニア","イタリア","茄子とトマトをパスタの層に挟んで焼く",.97,"pasta");
            if(garlic&&chili&&e.did("oil","sear","bloom")&&!tomato&&!e.has("cheese"))
                e.add("ペペロンチーノ","イタリア","にんにくと唐辛子を熱した油に移したパスタ",.95,"pasta");
            if(e.has("cheese")&&e.has("milk","cream")&&e.did("pasta","bake","stir")&&!tomato&&!egg)
                e.add("マカロニチーズ","アメリカ","乳とチーズのソースをパスタに絡める",.96,"pasta","milk");
        }
        if(tomato&&e.has("basil")&&e.has("cheese")&&e.before("flour","pizza","bake")&&e.on("flour",null))
            e.add("マルゲリータ","イタリア","縁のある生地にトマトとチーズを焼き、バジルを添える",.97,"flour");
        if(e.has("butter")&&e.before("flour","sear","simmer")&&e.did("milk","simmer")&&!e.has("pasta"))
            e.add("ベシャメルソース","フランス","バターと小麦粉を炒め、牛乳で煮のばす",.95,"milk");
        if(e.did("beef","simmer")&&e.did("jp16011","simmer"))
            e.add("牛肉の赤ワイン煮","フランス","赤ワインと牛肉を煮込む",e.before("beef","sear","simmer")?.97:.84,"beef");
        if(e.amount("flour")>.8&&e.before("flour","proof","bake")&&e.longLoaf(blocks))
            e.add("バゲット","フランス","発酵させた細長い小麦生地を焼成",.95,"flour");
        if(e.has("butter")&&e.has("sugar")&&e.before("apple","sear","bake")&&e.did("flour","bake"))
            e.add("タルト・タタン","フランス","りんごを砂糖とバターで焼いてから生地と焼成",.96,"apple","flour");
        if(tomato&&e.has("bell","jp06116")&&e.did("aubergine","simmer")&&!e.has("meat"))
            e.add("ラタトゥイユ","フランス","茄子や夏野菜をトマトで煮込む",.95,"tomato","aubergine");
        if(e.has("ketchup")&&e.has("sugar","honey")&&e.did("pork","bake","sear"))
            e.add("BBQポーク","アメリカ","甘いトマトだれを合わせた豚肉の焼き物",.95,"pork");
        if(e.amount("beef")>.5&&e.did("beef","sear")&&!e.did("beef","skewer","grind","simmer","ball")&&!e.has("loaf","rice")&&(e.did("beef","flip","rest")||garlic&&e.has("butter")))
            e.add("ビーフステーキ","アメリカ","牛肉を主役に表面を焼き付けた構成",.93,"beef");
        if(e.before("flour","batter","fry")){
            if(shrimp&&e.did("shrimp","fry"))e.add("海老天ぷら","日本","海老と衣を油で揚げた構成",.96,"shrimp");
            if(e.did("chicken","fry"))e.add("フライドチキン","アメリカ","鶏肉を粉の衣とともに揚げる",.96,"chicken");
        }
    }
    public static List<Candidate> rank(CookingEngine.Snapshot snap,List<CurryModel.Block> blocks,Map<String,String> placements,Map<String,String> forms,List<String> actions){
        if(snap.parts().isEmpty())return List.of();
        String handmade=null;
        for(var p:snap.parts()){
            if(Craft59.plainWater(p))continue;
            if(p.craft()==null||p.craft().blend()==null||!Noodles529.noodle(p)){handmade=null;break;}
            String type=Noodles529.profile(p).type();
            handmade=handmade==null||handmade.equals(type)?type:"合わせ麺";
        }
        if(handmade!=null){
            String country=switch(handmade){case "うどん","そうめん"->"日本";case "パスタ"->"イタリア";case "中華麺"->"中国";default->"不明";};
            return List.of(new Candidate(handmade,country,.96,"粉の配合、加水率、塩・卵・かんすいと切り幅から判定しました"));
        }
        var e=new Evidence(snap,blocks,forms,actions);
        variants(e,blocks);
        boolean egg=e.has("egg"),meat=e.has("meat"),fish=e.has("fish","shellfish","shrimp"),veg=e.has("vegetable","mushroom"),cheese=e.has("cheese"),tomato=e.has("tomato","ketchup"),oil=e.has("oil","butter");
        boolean flour=e.has("flour","wheat","dough"),pasta=e.has("pasta"),bread=e.has("loaf"),rice=e.has("rice"),stock=e.has("stock409","water","broth","soup");
        boolean rolled=e.did("flour","roll")||e.did("loaf","roll"),sealed=e.did("flour","pinch","close","wrap","stuff")||e.did("pasta","pinch","wrap","stuff");
        boolean baked=e.did("flour","bake")||e.did("loaf","bake"),folded=e.did("flour","fold","foldover");
        if(rice){
            if(e.has("curryRoux")&&e.on("rice","curryRoux"))e.add("カレーライス","日本","ご飯の上にカレールウを含むソース",.96,"rice");
            if(e.did("rice","oval")&&e.on("rice","fish"))e.add("握り寿司","日本","楕円に握った米の上に魚介",.96,"rice");
            if(e.did("seaweed","roll")&&e.on("seaweed","rice")&&e.on("rice","seaweed"))e.add("巻き寿司","日本","海苔の内側に巻いた米",.97,"rice");
            if((e.on("rice","meat")||e.on("rice","fish")||e.on("rice","egg")||e.on("rice","vegetable")||e.on("rice","mushroom")||e.on("rice","tofu"))&&!e.did("rice","triangle","barrel")){
                boolean bowl=snap.parts().stream().anyMatch(p->e.matches(p.token(),"rice")&&"scoop".equals(placements.get(p.token())));
                e.add("丼","日本","米の上に具を重ねた構成",bowl?.82:.61,"rice");
            }
            if(e.did("rice","sear","toss")&&(egg||veg||meat))e.add("炒飯","中国","米と具をフライパンで加熱",.86,"rice");
            if(veg&&e.did("vegetable","stuff","wrap")&&e.on("vegetable","rice"))e.add("ドルマ","トルコ","野菜に詰めた米",.91,"rice");
            if((fish||e.has("chicken"))&&e.did("rice","simmer")&&(tomato||veg||fish&&meat))e.add("パエリア","スペイン","魚介や鶏と野菜の煮込み米",.91,"rice");
        }
        // Draining parks the oil, not the frying history of the food.
        boolean fried=snap.parts().stream().anyMatch(p->p.frySeconds()>0);
        if(flour&&(fish||veg)&&e.did("flour","dust","spread","batter")&&(fried||oil&&e.did("oil","fry")))e.add("天ぷら","日本","粉をまとわせて油で加熱",.88,"fish","vegetable","shrimp");
        if(e.did("meat","skewer")&&e.did("meat","bake","sear")){
            if(e.did("chicken","skewer"))e.add("焼き鳥","日本","鶏肉を串に刺した構成",.90,"chicken");
            e.add("ケバブ","トルコ","肉を串に刺した構成",.81,"meat");
        }
        if(e.has("noodle")&&stock&&e.amount("stock409","broth","soup")>.12){
            String type=snap.parts().stream().filter(Noodles529::noodle).max(Comparator.comparingLong(Part::massMg))
                    .map(p->Noodles529.profile(p).type()).orElse("手打ち麺");
            e.add(type.equals("中華麺")?"ラーメン":type,"日本","麺の種類とだし・具の組み合わせ",meat||veg?.87:.68,"noodle");
        }
        if(sealed&&(meat||veg))e.add("餃子","中国","具を皮で包んで口を閉じる",e.did("flour","pinch")?.93:.79,"flour","wheat");
        if(e.has("tofu")&&e.has("soy","jp17073","pepper","jp17072")&&(meat||e.has("jp17073","jp17072"))&&e.did("tofu","sear","simmer"))e.add("麻婆豆腐","中国","豆腐と香味調味料を加熱",.89,"tofu");
        if(rolled&&(veg||meat)&&!rice)e.add("春巻き","中国","具を薄い皮に巻いた形",.88,"loaf","flour");
        if(flour&&baked&&(cheese||meat)&&e.did("flour","pinch","stuff"))e.add("ピデ","トルコ","具をのせた生地の縁を閉じて焼く",.95,"flour");
        if(folded&&(cheese||veg||meat)&&e.did("flour","sear"))e.add("ギョズレメ","トルコ","具入りの平たい生地を折って鉄板焼き",.91,"flour");
        if(egg&&e.has("potato")&&e.did("egg","sear","bake"))e.add("トルティージャ","スペイン","じゃがいもを卵で焼き固めた構成",.93,"egg","potato");
        if(flour&&(oil||fried)&&e.did("flour","piping","pipe")&&e.has("sugar"))e.add("チュロス","スペイン","絞り出した生地に油と砂糖",.91,"flour");
        if((bread||flour)&&cheese&&tomato&&(baked||e.did("loaf","divide"))&&(e.on("loaf",null)||e.on("flour",null)))e.add("ピザ","イタリア","生地の上にトマトとチーズ",.84,"loaf","flour");
        if(pasta||e.did("flour","noodle")&&!stock)e.add("パスタ","イタリア","小麦の麺とソース",tomato||cheese||oil?.81:.62,"pasta","flour");
        if((pasta||flour)&&cheese&&e.sandwich(pasta?"pasta":"flour")&&(tomato||meat))e.add("ラザニア","イタリア","シートとソースの繰り返し層",.94,"pasta","flour");
        if(sealed&&(cheese||pasta)&&!baked)e.add("ラビオリ","イタリア","パスタ生地で具を封入",.91,"pasta","flour");
        if(egg&&e.did("egg","sear","foldover","fold")&&e.amount("egg")>.27)e.add("オムレツ","フランス","卵が主体の平焼き",e.did("egg","foldover","fold")?.91:.76,"egg");
        if(flour&&egg&&e.has("milk")&&e.did("flour","sear"))e.add("クレープ","フランス","乳と卵を合わせた生地の薄焼き",.89,"flour");
        if((flour||bread)&&egg&&e.has("cream","milk")&&baked)e.add("キッシュ","フランス","生地に卵と乳を重ねて焼いた構成",.92,"flour","loaf");
        if(flour&&folded&&baked&&e.has("butter"))e.add("クロワッサン","フランス","バターと折り込み生地を焼成",.92,"flour");
        if(bread){
            if(e.sandwich("loaf")){
                e.add("サンドイッチ","アメリカ","上下のパンに挟まれた具",.84,"loaf");
                if(e.has("lettuce")&&e.has("tomato")&&(e.did("bacon","sear","bake")||e.has("jp11315","jp11316"))
                        &&e.sandwich("loaf","lettuce","tomato")&&e.sandwich("loaf","bacon",null))
                    e.add("BLTサンド","アメリカ","焼いたベーコンとレタス、トマトをパンで挟む",.97,"loaf");
                if(e.sandwich("loaf","patty",null)){
                    if(cheese&&e.amount("cheese")>.02&&e.sandwich("loaf","patty","cheese"))e.add("チーズバーガー","アメリカ","パンでチーズとパティを挟んだ構成",.97,"loaf");
                    e.add("ハンバーガー","アメリカ","パンの間に肉または成形パティ",.93,"loaf");
                }
            }
            if(e.on("loaf","sausage"))e.add("ホットドッグ","アメリカ","パンに接するソーセージ",.93,"loaf");
        }
        return e.out.stream().sorted(Comparator.comparingDouble(Candidate::confidence).reversed()).limit(4).toList();
    }
}
