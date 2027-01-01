package cooking.engine;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

final class RecipeScreen extends BookPage {
    private record Dish(String title, String technique, String script, int example, String keywords) {}
    private record Row(String text, String detail, Runnable click) {}
    private static final Map<String, String> TERMS = terms();
    private static net.minecraft.locale.Language language;
    private static List<Dish> book;
    private static List<Dish> recipes(){
        var current=net.minecraft.locale.Language.getInstance();
        if(current!=language){book=catalog();language=current;}
        return book;
    }

    private static Map<String, String> terms() {
        var words = new HashMap<String, String>();
        for (String pair : """
            add:加える prep:下処理 trim:切り落とす peel:皮むき slice:薄切り mince:みじん切り dice:角切り
            season:味付け grate:すりおろす julienne:千切り wedge:くし切り soak:浸す roll:巻く
            heat:加熱 hold:温度を保つ fire:火にかける serve:盛り付け pan:フライパン use:器具選択
            fiber:繊維の向き coat:衣を付ける cook:調理 under:下に重ねる zones:加熱域 flip:裏返す
            scoop:盛る layer:重ねる pour:注ぐ harvest:収穫 washware:器を洗う ware:器を選ぶ replate:移し替える
            grip:握る size:大きさ drape:かぶせる batter:衣を付ける fry:揚げる sieve:こす skewer:串焼き
            bake:焼く simmer:煮る stuff:詰める pinch:閉じる stir:かき混ぜる mould:型に詰める fold:折る
            piping:絞り描き dust:粉を振る knead:練る proof:発酵 pizza:ピザ生地 wrap:包む pleat:ひだ包み
            crescent:三日月形 slot:挟む ball:丸める settle:落ち着かせる steam:蒸す bath:汁になじませる
            cascade:流しかける mash:つぶす spread:塗る whisk:泡立てる whip:泡立てる arrange:なじませる
            phase:分離・とろみ dough:生地 section:断面切り residual:余熱 store:保存 rest:休ませる
            reduce:煮詰める eat:食べる hydrate:吸水 detach:剥がす heap:山盛り variant:形の種 bite:一口食べる
            lift:持ち上げる slurp:すする pool:液面を広げる work:配置 top:散らす pluck:箸でつまむ
            pierce:フォーク spoon:スプーン swallow:飲み込む vessel:鍋の材質 equip:道具を持つ knife:包丁
            spatula:フライ返し boil:茹でる melt:溶かす carve:飾り切り layout:並べる anatomy:部位分け
            natural:素材の形 divide:分割 move:移動 process:加工 lot:個体番号 noodle:製麺 reheat:温め直す
            balance:バランス relax:休ませる impact:衝撃 pull:引っ張る compress:押し潰す stackpress:積層押し
            unwrap:開く rewrap:包み直す gnaw:かじる plate:盛り付け transfer:移す grain:繊維の向き
            shred:ほぐす trickle:垂らす handle:持ち上げる drop:落とす lean:斜めに押す breach:膜を破る
            press:押す blend:混ぜ合わせる bond:接着 dry:乾燥 squeeze:圧縮 stretch:伸ばす adhere:密着
            loosen:ほぐす tongs:トング contact:接触 shed:衣を落とす flex:曲げる tear:裂く load:重みをかける
            twirl:巻き取る crimp:ひだを寄せる sculpt:成形 rollingpin:麺棒 drip:滴下 flow:流す take:取り分ける
            sear:焼く toss:振る wash:洗う mill:製粉 emulsify:乳化 rise:発酵
            """.strip().split("\\s+")) {
            int colon = pair.indexOf(':');
            words.put(pair.substring(0, colon), pair.substring(colon + 1));
        }
        return words;
    }

    private static String fold(String text) {
        String lower = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        var result = new StringBuilder(lower.length());
        lower.chars().forEach(c -> result.append((char) (c >= 'ァ' && c <= 'ヶ' ? c - 96 : c)));
        return result.toString();
    }

    private static List<Dish> catalog() {
        var dishes = new ArrayList<Dish>();
        for (var r : Menu53.recipes())
            dishes.add(dish(SupplyGuide.local(r.country()) + " ・ " + SupplyGuide.local(r.name()), SupplyGuide.local(r.family()) + " " + r.conditions(), r.script(), -1));
        int index = 0;
        for (var e : KitchenExamples.all())
            dishes.add(dish("3D ・ " + SupplyGuide.local(e.name()), SupplyGuide.local("立体調理例"), e.script().replace(';', '\n'), index++));
        return List.copyOf(dishes);
    }

    private static Dish dish(String title, String technique, String script, int example) {
        var text = new StringBuilder(title).append(' ').append(technique).append(' ').append(script);
        ingredients(script, example).forEach((id, amount) -> text.append(' ').append(SupplyGuide.food(id))
            .append(' ').append(CookingEngine.role(id)).append(' ').append(Menu53.nameOf(id)).append(' ').append(grams(amount)));
        script.lines().forEach(line -> {
            String[] p = line.strip().split(" +");
            text.append(' ').append(SupplyGuide.local(TERMS.getOrDefault(p[0], p[0])));
            boolean prep = false;
            for (int i = 1; i < p.length; i++) {
                if (p[i].equals("prep")) prep = true;
                if (prep || example >= 0 && i >= 2 || p[0].equals("cook")) {
                    String term = TERMS.get(p[i]);
                    if (term != null) text.append(' ').append(SupplyGuide.local(term));
                }
            }
        });
        return new Dish(title, technique, script, example, fold(text.toString()));
    }

    static String grams(double amount) {
        return BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString() + "g";
    }

    static Map<String, Double> ingredients(String script, int example) {
        if (example < 0) return Menu53.ingredients(script);
        var amounts = new LinkedHashMap<String, Double>();
        for (String step : script.lines().toList()) {
            String[] p = step.strip().split(" +", 4);
            switch (p[0]) {
                case "layer", "scoop", "pour", "harvest", "add" -> amounts.merge(p[1], Double.parseDouble(p[2]), Double::sum);
            }
        }
        return amounts;
    }

    private static String command(String line, String[] p) {
        return switch (p[0]) {
            case "layer", "pour", "scoop" -> "portion " + p[0] + " " + p[2] + " "
                + (p.length == 5 ? p[3] + " " + p[4] : "16 16") + " " + p[1];
            case "harvest", "add", "use", "plate", "cook", "slice" -> null;
            default -> KitchenActions.verbs().contains(p[0]) ? line : null;
        };
    }

    private static String addition(String[] p) {
        var food = new StringBuilder(SupplyGuide.food(p[1])).append(' ').append(p[2]).append("g");
        int i = 3;
        if (i < p.length && !p[i].equals("prep")) food.append(" ").append(p[i++]).append("℃");
        if (i < p.length && !p[i].equals("prep")) food.append(" ").append(p[i++]).append("mm");
        for (i++; i < p.length; i++) {
            String op = p[i];
            food.append(" → ").append(switch (op) {
                case "roll" -> SupplyGuide.local("乱切り");
                case "season" -> SupplyGuide.local("塩");
                case "soak" -> SupplyGuide.local("水にさらす");
                default -> SupplyGuide.local(TERMS.getOrDefault(op, op));
            });
            if (i+1 < p.length && Character.isDigit(p[i+1].charAt(0))) {
                food.append(p[++i]).append(op.equals("season") ? "g" : op.equals("soak") ? SupplyGuide.local("秒") : "mm");
                if (op.equals("season") && i+1 < p.length && Character.isDigit(p[i+1].charAt(0)))
                    food.append(SupplyGuide.local("で")).append(p[++i]).append(SupplyGuide.local("秒置く"));
            }
        }
        return food.append(SupplyGuide.local(" → 加える")).toString();
    }

    static String describe(String[] p, boolean example) {
        if(example){
            switch(p[0]){
                case "fry","simmer","steam","bake","proof" -> {
                    if(p.length==4)return SupplyGuide.local(TERMS.get(p[0]))+" "+p[3]+"℃・"+p[2]+SupplyGuide.local("秒");
                }
                case "pan" -> {
                    if(p.length==5&&p[2].equals("sear"))return SupplyGuide.local("焼く ")+p[4]+"℃・"+p[3]+SupplyGuide.local("秒");
                    if(p.length==3&&p[2].equals("flip"))return SupplyGuide.local("裏返す");
                }
            }
        }
        String action = SupplyGuide.local(TERMS.getOrDefault(p[0], p[0]));
        if (!example) {
            switch (p[0]) {
                case "add" -> { return addition(p); }
                case "heat", "hold", "fire" -> {
                    return action + " " + p[1] + SupplyGuide.local("秒 ") + p[2] + (p[0].equals("fire") ? "W" : "℃") + SupplyGuide.local(" 撹拌 ") + p[3];
                }
                case "pan" -> { return action + " " + p[1] + " " + p[2] + "℃"; }
            }
        }
        int start = 1;
        var text = new StringBuilder(action);
        switch (p[0]) {
            case "add", "coat", "harvest", "layer", "pour", "scoop" -> {
                if (example || !p[0].equals("layer")) {
                    text.append(' ').append(SupplyGuide.food(p[1])).append(' ').append(p[2]).append('g');
                    start = 3;
                }
            }
        }
        boolean layers = !example && (p[0].equals("layer") || p[0].equals("under"));
        for (int i = start; i < p.length; i++) {
            if (p[i].equals("prep")) layers = false;
            if (layers && i >= 3) {
                text.append(' ').append(SupplyGuide.food(p[i])).append(' ').append(p[++i]).append('g');
            } else text.append(' ').append(SupplyGuide.local(TERMS.getOrDefault(p[i], p[i])));
        }
        return text.toString();
    }

    static String instruction(String[] words){
        if(SupplyGuide.english())switch(words[0]){
            case "layer","pour","scoop" -> {return switch(words[0]){case "pour" -> "Pour ";case "scoop" -> "Scoop ";default -> "Place ";}+words[2]+" g "+SupplyGuide.name(words[1]);}
            case "size" -> {return "Shape to "+String.join(" × ",java.util.Arrays.copyOfRange(words,2,words.length));}
            case "ware","replate" -> {return "Use a "+words[1];}
            case "move" -> {return "Lift and place at "+words[2]+", "+words[3];}
        }
        return switch(words[0]){
            case "layer","pour","scoop" -> SupplyGuide.name(words[1])+" "+words[2]+SupplyGuide.local("g を")+
                switch(words[0]){case "pour" -> SupplyGuide.local("注ぐ");case "scoop" -> SupplyGuide.local("盛る");default -> SupplyGuide.local("のせる");};
            case "ware","replate" -> switch(words[1]){case "bowl" -> SupplyGuide.local("丼を用意する");case "pot" -> SupplyGuide.local("鍋を用意する");default -> SupplyGuide.local("小鉢を用意する");};
            case "grip" -> words[2].equals("oval")?SupplyGuide.local("楕円形に握る"):SupplyGuide.local("俵形に握る");
            case "drape" -> SupplyGuide.local("薄切りにしてかぶせる");
            case "sieve" -> SupplyGuide.local("ざるで油や水を切る");
            case "season" -> SupplyGuide.local("味をなじませる ・ ")+words[3]+SupplyGuide.local("秒");
            case "dough" -> words[2].equals("fold")?SupplyGuide.local("生地を折り込む"):SupplyGuide.local("生地をこねる");
            case "store" -> SupplyGuide.local("冷蔵庫で冷やす ・ ")+words[2]+SupplyGuide.local("秒");
            case "whisk" -> SupplyGuide.local("泡立て器で乳化する");
            case "phase" -> (words[2].equals("reduce")?SupplyGuide.local("煮詰める"):SupplyGuide.local("とろみを付ける"))+" ・ "+words[3]+SupplyGuide.local("秒");
            case "ball" -> SupplyGuide.local("手のひらで丸める");
            case "move" -> SupplyGuide.local("具を持ち上げて置き直す（")+words[2]+", "+words[3]+"）";
            case "size" -> SupplyGuide.local("幅")+words[2]+SupplyGuide.local(" × 奥行")+words[3]+(words.length>4?SupplyGuide.local(" × 厚さ")+words[4]:"")+SupplyGuide.local(" に整える");
            case "mould" -> switch(words[2]){
                case "boat" -> SupplyGuide.local("両端をつまみ舟形にする");
                case "cup" -> SupplyGuide.local("中央をくぼませて器の形にする");
                case "sealed" -> SupplyGuide.local("具を包み、口を閉じる");
                default -> SupplyGuide.local("縁を立ててタルト型にする");
            };
            case "pinch" -> SupplyGuide.local("指で縁をつまんで閉じる");
            case "skewer" -> SupplyGuide.local("具の中心に串を通す");
            case "pleat" -> words[2].equals("fan")?SupplyGuide.local("扇形に折る"):SupplyGuide.local("具を包むように折る");
            case "slot" -> SupplyGuide.local("切り込みに具を挟む");
            case "dust" -> SupplyGuide.local("表面に薄くまぶす");
            case "batter" -> SupplyGuide.local("衣を全体にまとわせる");
            case "knead" -> SupplyGuide.local("水分をなじませてこねる");
            case "spread" -> SupplyGuide.local("へらで薄く塗り広げる");
            case "pool" -> SupplyGuide.local("器を傾けて汁を広げる");
            case "natural" -> SupplyGuide.local("魚の形を整える");
            case "wrap" -> SupplyGuide.local("外側の生地や葉で具を包む");
            case "arrange","settle" -> SupplyGuide.local("盛り付けを整える");
            case "press" -> SupplyGuide.local("押し固める");
            case "blend" -> SupplyGuide.local("なめらかに混ぜる");
            case "pizza" -> SupplyGuide.local("生地を丸く伸ばす");
            case "stir" -> SupplyGuide.local("かき混ぜる")+(words.length==3?" ・ "+words[2]+SupplyGuide.local("回"):"");
            case "simmer","fry","bake","steam","pan","proof" -> describe(words,true);
            default -> SupplyGuide.local(TERMS.getOrDefault(words[0],words[0]));
        };
    }

    private final BlockPos pos;
    private final ItemStack cover = CookingMod.BOOK.get().getDefaultInstance();
    private final List<Row> rows = new ArrayList<>();
    private final List<ItemStack> icons = new ArrayList<>();
    private final Button[] lines = new Button[8];
    private Button prev, next;
    private Dish selected;
    private String query = "";
    private int category, tab, page, listPage;

    RecipeScreen(BlockPos pos) { this.pos = pos; }

    private void edit(String command) {
        minecraft.setScreen(new KitchenScreen(pos, this, command));
    }

    @Override public void onClose() {
        if (selected == null) super.onClose();
        else {
            selected = null;
            page = listPage;
            rebuildWidgets();
        }
    }

    @Override protected void init() {
        super.init();
        if (selected == null) {
            var search = field(24, 54, 118, SupplyGuide.local("料理・材料・技法・道具"), query, 100);
            search.setResponder(s -> { query = s; page = 0; populate(); });
            setInitialFocus(search);
        }
        String[] tabs = selected == null ? new String[]{SupplyGuide.local("すべて"), SupplyGuide.local("世界"), SupplyGuide.local("立体"), SupplyGuide.local("道具"),SupplyGuide.local("食材"),SupplyGuide.local("生地")}
            : new String[]{SupplyGuide.local("材料・分量"), SupplyGuide.local("入手と加工"), SupplyGuide.local("作り方")};
        for (int i = 0; i < tabs.length; i++) {
            int target = i;
            boolean current = i == (selected == null ? category : tab);
            boolean index = selected == null;
            button(index ? 21+(i%2)*62 : 21, index ? 70+(i/2)*15 : 70+i*15, index ? 60 : 122, (current ? "◆ " : "  ")+tabs[i], () -> {
                if (selected == null) category = target;
                else tab = target;
                page = 0;
                rebuildWidgets();
            }).active = !current;
        }
        if (pos != null) {
            button(21, 168, 123, SupplyGuide.local("調理メモを開く >"), () -> edit(null));
            if (selected != null && selected.example >= 0 && minecraft.player.isCreative())
                button(21, 118, 123, SupplyGuide.local("見本をメモに写す"), () -> edit("example "+selected.example));
        }
        button(21, 186, 113, selected == null ? SupplyGuide.local("× 閉じる") : SupplyGuide.local("< 目次に戻る"), this::onClose);
        for (int i = 0; i < lines.length; i++) {
            int row = i;
            lines[i] = button(174, 42+i*18, 126, "", () -> {
                Runnable click = rows.get(page * lines.length + row).click;
                if (click != null) click.run();
            });
        }
        prev = button(174, 186, 35, SupplyGuide.local("< 前"), () -> page(-1));
        next = button(268, 186, 33, SupplyGuide.local("次 >"), () -> page(1));
        populate();
    }

    private void populate() {
        rows.clear();
        icons.clear();
        if (selected == null) {
            String[] words = fold(query).strip().split("\\s+");
            if(category==5){
                search: for(var formula:SupplyGuide.DOUGHS){
                    String detail=formula.guide()
                        +SupplyGuide.local("\n麺棒は空中右クリックで次の作業、Shift+空中右クリックで前の作業")
                        +SupplyGuide.local("\n羊毛か羊毛カーペットを使うと休ませ始める。Shift＋右なら4℃。発酵は麺棒「発酵」で32℃、Shiftなら28℃。残り時間は器に照準を合わせて確認。");
                    String folded=fold(detail);
                    for(String word:words)if(!folded.contains(word))continue search;
                    rows.add(new Row(SupplyGuide.local(formula.title()),detail,null));
                    var ingredients=formula.ingredients();
                    int split=(ingredients.size()+1)/2;
                    for(int start:new int[]{0,split}){
                        var label=new java.util.StringJoiner("・");
                        for(var m:ingredients.subList(start,Math.min(start+split,ingredients.size())))
                            label.add(SupplyGuide.name(m.id())+grams(m.grams()));
                        rows.add(new Row(label.toString(),detail,null));
                    }
                    int number=1;
                    for(String step:formula.steps())rows.add(new Row((number++)+". "+SupplyGuide.local(step),detail,null));
                }
                page(0);
                return;
            }
            if(category==4){
                search: for(String id:Supply594.ids()){
                    var batch=SupplyGuide.batches.get(id);
                    String station=batch!=null&&batch.station()!=null?SupplyGuide.local(batch.station().label):"";
                    String name=SupplyGuide.name(id);
                    String terms=fold(name+" "+id+" "+station+" "+SupplyGuide.food(id)+" "+Menu53.nameOf(id));
                    for(String word:words)if(!terms.contains(word))continue search;
                    var vanilla=Ingredients.vanilla(id);
                    icons.add(vanilla==null?Ingredients.sample(id):vanilla.getDefaultInstance());
                    rows.add(new Row(name,name+"\n"+SupplyGuide.describe(id),null));
                }
                page(0);
                return;
            }
            if (category == 3) {
                java.util.function.Consumer<net.minecraft.world.level.ItemLike> entry=item -> {
                    var tool = item.asItem();
                    String name = tool.getDescription().getString();
                    String tasks = SupplyGuide.toolGuide(tool);
                    String terms = fold(name+" "+tasks+" "+tool.getDescriptionId());
                    for (String word : words) if (!terms.contains(word)) return;
                    icons.add(tool.getDefaultInstance());
                    rows.add(new Row(name, name+"\n"+tasks, null));
                };
                CookingMod.tools(entry);
                Worktops.items(entry);
                page(0);
                return;
            }
            search: for (Dish dish : recipes()) {
                if (category == 1 && dish.example >= 0 || category == 2 && dish.example < 0) continue;
                for (String word : words) if (!dish.keywords.contains(word)) continue search;
                rows.add(new Row(dish.title, dish.title + "\n" + dish.technique, () -> {
                    listPage = page;
                    selected = dish;
                    page = tab = 0;
                    rebuildWidgets();
                }));
            }
        } else if (tab == 2) steps();
        else {
            var routes = new LinkedHashSet<String>();
            ingredients(selected.script, selected.example).forEach((id, amount) -> {
                if (tab == 0) {
                    icons.add(Ingredients.sample(id));
                    String label = grams(amount) + "  " + SupplyGuide.food(id);
                    rows.add(new Row(label, label + "\n" + Menu53.nameOf(id)+" ("+id+")", null));
                } else SupplyGuide.plan(id,routes);
            });
            for (var id : routes) {
                String label=SupplyGuide.name(id)+" ・ "+SupplyGuide.describe(id);
                for(var part:font.getSplitter().splitLines(label,120,net.minecraft.network.chat.Style.EMPTY))
                    rows.add(new Row(part.getString(),label,null));
            }
        }
        page(0);
    }

    private void steps() {
        boolean example = selected.example >= 0;
        int number = 0;
        for (String raw : selected.script.lines().toList()) {
            String line = raw.strip();
            String[] p = line.split(" +");
            String cmd = example && pos != null ? command(line, p) : null;
            boolean guided = example && selected.example < KitchenExamples.MEALS.size();
            String label = (++number) + ". " + (guided ? instruction(p) : describe(p, example));
            Runnable copy = cmd == null ? null : () -> edit(cmd);
            for (var part : font.getSplitter().splitLines(label, 120, net.minecraft.network.chat.Style.EMPTY))
                rows.add(new Row(part.getString(), cmd == null ? (guided ? describe(p,true) : "") : SupplyGuide.local("調理メモに写す：") + cmd, copy));
        }
    }

    private int pages() { return Math.max(1, Math.ceilDiv(rows.size(), lines.length)); }

    private void page(int delta) {
        page = Math.clamp(page + delta, 0, pages() - 1);
        prev.active = page > 0;
        next.active = page + 1 < pages();
        for (int i = 0; i < lines.length; i++) {
            int index = page * lines.length + i;
            Button b = lines[i];
            b.visible = index < rows.size();
            if (!b.visible) continue;
            Row row = rows.get(index);
            b.active = row.click != null;
            int offset = icons.isEmpty() ? 0 : 18;
            b.setX(left+174+offset);
            b.setWidth(126-offset);
            String label = row.text;
            if (font.width(label) > b.getWidth()-3) label = font.plainSubstrByWidth(label,b.getWidth()-13)+"…";
            b.setMessage(Component.literal(label));
            b.setTooltip(row.detail.isEmpty() ? null : Tooltip.create(Component.literal(row.detail)));
        }
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical == 0) return false;
        page(vertical > 0 ? -1 : 1);
        return true;
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN) {
            page(key == GLFW.GLFW_KEY_PAGE_UP ? -1 : 1);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override void drawPages(GuiGraphics g) {
        g.renderItem(cover,left+21,top+17);
        text(g,SupplyGuide.local("料理手帖"),45,22,95,RED);
        if (selected == null) {
            text(g,SupplyGuide.local("料理・材料・技法・道具で検索"),22,40,127,INK);
            g.fill(left+22,top+64,left+145,top+65,0xFFAB8050);
        } else {
            int y=40;
            for (var line:font.split(Component.literal(selected.title),124)) {
                if(y>60)break;
                g.drawString(font,line,left+22,top+y,INK,false);
                y+=10;
            }
        }
        if(selected==null&&category==4){
            text(g,SupplyGuide.local("設備に右で投入、手帖で切替"),22,135,126,RED);
            text(g,SupplyGuide.local("空手の右で開始・回収"),22,146,126,INK);
            text(g,SupplyGuide.local("空手のShift＋右で1個戻す"),22,157,126,INK);
        }else if(selected==null&&category==5){
            text(g,SupplyGuide.local("材料は主手、計量器は副手"),22,135,126,RED);
            text(g,SupplyGuide.local("計量器は空中右で量を選ぶ"),22,146,126,INK);
            text(g,SupplyGuide.local("麺棒は空中右で作業切替"),22,157,126,INK);
        }else if(selected==null&&(category==0||category==1)){
            text(g,SupplyGuide.local("料理を選び材料と作り方を確認"),22,135,126,RED);
            text(g,SupplyGuide.local("手順に沿って調理台で作る"),22,146,126,INK);
            text(g,SupplyGuide.local(pos==null?"メモは調理台で手帖を開く":"調理メモで工程を入力できる"),22,157,126,INK);
        }else if(selected==null?category==2:selected.example>=0&&tab==2){
            text(g,SupplyGuide.local(pos==null?"調理台に手帖を使うとメモへ":"立体例を選び「作り方」へ"),22,135,126,RED);
            text(g,SupplyGuide.local("押せる工程はメモに写せる"),22,146,126,INK);
            text(g,SupplyGuide.local("メモの操作から工程を実行"),22,157,126,INK);
        }else{
            text(g,SupplyGuide.local("道具は空中で右クリック"),22,135,126,RED);
            text(g,SupplyGuide.local("作業を選び、食材に使う"),22,146,126,INK);
            text(g,SupplyGuide.local("下のコンロで点火・消火"),22,157,126,INK);
        }
        String heading=selected==null ? (category==5?SupplyGuide.local("手作り生地"):category==4?SupplyGuide.local("食材と設備"):category==3?SupplyGuide.local("道具図鑑"):SupplyGuide.local("料理索引")) : new String[]{SupplyGuide.local("材料と分量"),SupplyGuide.local("食材の入手"),SupplyGuide.local("作り方")}[tab];
        int count=selected==null&&category==5?rows.size()/lines.length:rows.size();
        text(g,selected!=null && tab==2 ? heading : heading+"  ・  "+count+SupplyGuide.local("件"),176,22,122,RED);
        if(rows.isEmpty())text(g,SupplyGuide.local("該当なし"),176,45,120,INK);
        for(int i=0;i<lines.length;i++){
            int index=page*lines.length+i;
            if(index<icons.size())g.renderItem(icons.get(index),left+174,top+41+i*18);
        }
        text(g,(page+1)+" / "+pages(),214,189,52,INK);
    }
}
