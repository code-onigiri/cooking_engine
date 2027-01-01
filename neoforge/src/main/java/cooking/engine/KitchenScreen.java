package cooking.engine;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Optional working notes on the spread facing the table. */
final class KitchenScreen extends BookPage {
    // Label, editable example ($ = ordered selection), optional argument guide.
    private static final String PRESETS = """
        #基本
        手から置く harvest 16 16 |手に持った食材を1個・X Z
        量って重ねる portion layer 30 16 16 |主手から g X Z・Alt+1〜9で持ち替え
        よそう portion scoop 80 16 16 |主手から g X Z
        注ぐ portion pour 60 16 16 |主手から g X Z
        状態を見る inspect
        料理名を判定 identify
        味を見る taste
        混ぜる mix 16 16 3 |X Z 半径
        一口食べる bite 16 16 3 |X Z 半径
        選んで食べる eat $ 10 |食材1つ・g
        器を洗う washware plate |水を持ち、使用済みの器を指定
        #コンロ
        鍋に入れる station pot add 100 |主手の食材・g（省略で1個）
        フライパンに置く station pan add |主手の食材・g
        鍋を火にかける station pot burn simmer 96 0.3 |℃ 攪拌・ゲーム内時間で進む
        焼き始める station pan burn sear 180 0 |℃ 攪拌
        鍋の火を消す station pot off
        焼くのを止める station pan off
        鍋から盛る station serve pot |別の器の中身は取り分け可能
        焼いたものを盛る station serve pan
        取り分けの準備 station serve plate |空の皿へ・各器から取り分け
        器を追加 station use pot2 pot |器の名前 種類
        別の器から移す station pot move pan all |移動先 move 移動元 食材
        まな板に置く station board add
        分ける station board portion p0 pot 0.5 |食材 移動先 割合
        ふた station pot lid on |on/off
        #下ごしらえ
        洗う prep $ wash
        皮むき prep $ peel
        骨抜き prep $ debone
        三枚おろし prep $ fillet
        筋切り prep $ score
        殻割り prep $ crack
        種抜き prep $ depit
        種取り prep $ deseed
        取り分け prep $ aside
        皿に戻す take layer $ 10 16 16 |別器の食材を選択・g X Z
        滑らせて移す transfer slide $ 10 16 16 6 0 |別器から・g X Z 高さ 角度
        注ぎ移す transfer pour $ 10 16 16 6 0 |別器から・g X Z 高さ 角度
        素材の形 natural $ auto
        内部を分ける anatomy $
        個体番号 lot $ 42
        まな板へ board $ 9 16 |X Z
        包丁 knife $ cut 2 chef 80 x |切る数 刃 力 軸(x/z)
        刻む knife $ chop 4
        押し切り knife $ presscut 2 chef 80 z
        叩く knife $ pound 3
        輪切り carve $ round 0 3 |round/roll/julienne/flower 角度 厚さ
        千切り carve $ julienne 0 2
        分割 divide $ 2 x |個数 x/z/radial
        重ね切り section $ x 16 4 |軸 位置 間隔
        繊維の向き grain $ across |along/across
        すりおろす grate $ 8
        すり潰す grind $ 70
        つぶす mash $ 55
        裂く tear $ 3
        繊維をほぐす shred $ 65
        #加工
        製粉 process $ mill 30
        精米 process $ polish 30
        搾油 process $ oil 60
        搾汁 process $ juice 60
        製塩 process $ salt 180
        クリーム process $ cream 60
        バター process $ butter 120
        チーズ process $ cheese 120
        大豆の浸水 process $ soak 180 |大豆→水 秒
        煮豆 process $ boil 180
        納豆 process $ natto 240
        豆乳 process $ grind 60
        湯葉 process $ yuba 120
        豆腐 process $ tofu 120
        油揚げ process $ aburaage 90
        厚揚げ process $ atsuage 90
        米麹 process $ koji 240
        味噌 process $ miso 300 |煮大豆→米麹→塩 秒
        醤油 process $ shoyu 300 |煮大豆→小麦→米麹→塩 秒
        #加熱
        フライパン pan $ sear 90 165 |秒 ℃
        裏返す flip $
        鍋を振る pan $ toss 60
        オーブン bake $ 180 180 |秒 ℃
        煮る simmer $ 180 95 |煮汁→具 秒 ℃
        茹でる boil $ 120 100 |水→具 秒 ℃
        蒸す steam $ 180 100 |秒 ℃
        揚げる fry $ 90 170 |油→具 秒 ℃
        香味油 bloom $ 60 160 |油→香辛料 秒 ℃
        鍋の材質 vessel $ iron 5 open 90 220 |材質 厚さ 蓋 秒 ℃
        煮詰める reduce $ 180 125 |秒 ℃
        乾燥 dry $ 300 130 |秒 ℃
        余熱 residual $ 120 |秒
        温め直す reheat $ 180 120 |秒 ℃
        溶かす melt $ 90 95 |秒 ℃
        #味付け・液体
        塩もみ season $ rub 300 |食材→塩 秒
        漬け込み season $ marinate 1800 |食材→たれ 秒
        香りを移す season $ steep 300 |水分→香辛料 秒
        油に香り season $ bloom 120
        合わせ調味料 season $ blend 60
        吸水 hydrate $ 120 |水→具 秒
        浸す soak $ 60
        汁になじます bath $ 10 |汁→具 秒
        衣を付ける batter $ 70 |衣→具 力
        衣を落とす shed $ 85
        混ぜ合わせる blend $ 50
        かき混ぜる stir $ 3
        泡立てる whisk $ foam 60
        乳化 whisk $ emulsify 60
        静置 rest $ 120
        油水分離 phase $ separate 600
        沈殿 phase $ settle 120
        とろみ phase $ thicken 240
        お玉 ladle $ surface 10 9 16 |surface/bottom g X Z
        こす sieve $ drain |drain/filter/strain
        流す flow $ 30
        流しかける cascade $ 30 15 |秒 角度
        液面を広げる pool $ 30
        垂らす trickle $ 18 0 |秒 方向°
        滴下 drip $ 4 9 16 |g X Z
        膜を破る breach $ 15
        #生地・成形
        練る knead $ 60 |粉→水 強さ
        こねる dough $ work 65
        折り込む dough $ fold 2
        生地の発酵 dough $ rise 1800
        生地を引く dough $ stretch 40
        発酵 proof $ 1800 32 |秒 ℃
        麺を延ばす noodle $ strand 5
        麺棒 rollingpin $ 1
        ピザ生地 pizza $ 18
        伸ばす stretch $ 14 12 |幅 奥行
        平らにする flatten $ 1
        丸める ball $
        握る grip $ oval |oval/triangle/barrel
        彫る sculpt $ ball 6 |ball/tube/rough サイズ
        くり抜く hollow $ 1
        穴を開ける hole $ 1
        包む wrap $ |外側→中身
        巻く roll $
        折る fold $
        詰める stuff $
        二つ折り foldover $
        開く unwrap $
        包み直す rewrap $
        閉じる close $
        つまんで閉じる pinch $
        ひだを寄せる crimp $ pleat
        三日月形 crescent $
        切り込みに挟む slot $
        ひだ包み pleat $ pocket
        型に詰める mould $ cup 12 12 |形 幅 奥行
        #盛り付け
        移動 move $ 16 16 |X Z
        回転 turn $ 1 |90度単位
        大きさ size $ 8 8 3 |幅 奥行 高さ
        まとめて置く work $ place 16 16 0 |X Z 回転
        滑らせる work $ slide 22 16
        傾ける work $ tilt 30 left
        並べる layout $ row |row/fan/scatter/flat/overlap/cluster
        散らす top $ scatter 0 |具→土台 左右の偏り
        山盛り heap $ 7 0 |高さ 偏り
        なじませる arrange $
        串に刺す skewer $
        塗る spread $ 1 |ソース→土台 厚さ
        粉を振る dust $ 1
        絞る pipe $ 1
        線を描く piping $ 2 8,16 24,16 |幅 X,Z X,Z …
        葉をかぶせる drape $ leaf 18
        落とす drop $ 16 16 8 |X Z 高さ
        落ち着かせる settle
        #力・接触
        重ねて押す press $ 70
        斜めに押す lean $ 70 0
        積層押し stackpress $ 85 0
        押し潰す compress $ 70
        圧力を伝える squeeze $ 80
        重みをかける load $
        曲げる flex $ z 5
        引っ張る pull $ 14
        バランス balance $ 25 x
        休ませる relax $ 60
        衝撃 impact $ 70
        接触 contact $ 60
        密着 adhere $ 45
        接着 bond $ 60
        剥がす detach $ 80
        こそげる peel $ 80
        ほぐす loosen $ 65
        #器具・保存
        空の器を変更 ware auto |auto/plate/bowl/pot/pan/glass/tray
        移し替え replate auto |auto/plate/bowl/pot/pan/glass/tray
        器具の表示 equip knife |knife/board/ladle/tongs/oven/whisk
        トング tongs $ grip
        トングを離す tongs held release
        フライ返し spatula $ flip
        道具で持つ handle $ sticks 35 6 |sticks/tongs/spatula 力 高さ
        冷蔵 store chill 3600 |chill/freeze/thaw/warm/room 秒
        冷凍 store freeze 3600
        解凍 store thaw 600
        保温 store warm 600
        常温 store room 600
        形の種 variant 42
        #食事
        箸でつまむ pluck 16 16 2 |X Z 半径
        スプーン spoon 16 16 3 |X Z 半径
        フォーク pierce 16 16 2 |X Z 半径
        飲み込む swallow
        皿に戻す return
        かじる gnaw 16 16 3 |X Z 半径
        麺を持ち上げる lift $ 12
        フォークに巻く twirl $ 2 12 |回数 高さ
        すする slurp $ 15 |g
        """;

    private record Action(String group, String name, String line, String hint) {}
    private record Food(String token, String label, String detail) {}
    private static final List<Action> ACTIONS = actions();
    private static final List<String> GROUPS = ACTIONS.stream().map(Action::group).distinct().toList();

    private static List<Action> actions() {
        var allowed = new LinkedHashSet<>(KitchenActions.verbs());
        allowed.addAll(List.of("harvest", "portion", "station", "washware", "inspect", "taste", "identify"));
        var result = new ArrayList<Action>();
        String group = "";
        for (String row : PRESETS.lines().toList()) {
            if (row.startsWith("#")) {
                group = row.substring(1);
                continue;
            }
            String[] fields = row.split(" \\|", 2);
            int space = fields[0].indexOf(' ');
            String line = fields[0].substring(space + 1);
            if (allowed.contains(line.split(" ", 2)[0]))
                result.add(new Action(group, row.substring(0, space), line, fields.length == 2 ? fields[1] : ""));
        }
        return result;
    }

    private static final int OVERVIEW = 0, FOODS_PANEL = 1, ACTIONS_PANEL = 2, BURNERS_PANEL = 3;

    private final BlockPos pos;
    private final Set<String> selected = new LinkedHashSet<>();
    private final List<Food> foods = new ArrayList<>();
    private final Button[] tabs = new Button[4];
    private final Button[] quick = new Button[3];
    private List<Action> choices = List.of();
    private KitchenEntity table;
    private long version;
    private String status = "", effect = "";
    private int foodPage, actionPage, group, mode;
    private int vesselOffset;
    private Button[] rows = new Button[0];
    private Button category, clear, pageBack, pageNext, execute;
    private EditBox search, step;
    private Action action = ACTIONS.getFirst();

    private final RecipeScreen book;
    private final String initial;

    KitchenScreen(BlockPos pos, RecipeScreen book, String initial) {
        this.pos = pos.immutable();
        this.book = book;
        this.initial = initial;
        if (initial != null) mode = ACTIONS_PANEL;
    }

    @Override protected void init() {
        super.init();
        for (int i=0;i<tabs.length;i++) {
            int target=i;
            tabs[i]=button(20+i%2*63,65+i/2*16,62,new String[]{SupplyGuide.local("概要"),SupplyGuide.local("食材"),SupplyGuide.local("操作"),SupplyGuide.local("コンロ")}[i],()->showPanel(target));
        }
        button(20,186,119,SupplyGuide.local("< 手帖に戻る"),()->minecraft.setScreen(book));
        quick[0] = button(174, 47, 120, SupplyGuide.local("状態を調べる"), () -> inspect("inspect"));
        quick[1] = button(174, 67, 120, SupplyGuide.local("料理名を判定"), () -> inspect("identify"));
        quick[2] = button(174, 87, 120, SupplyGuide.local("味見をする"), () -> inspect("taste"));
        quick[0].setTooltip(Tooltip.create(Component.literal(SupplyGuide.local("食材の状態をチャットへ詳しく表示します"))));
        quick[1].setTooltip(Tooltip.create(Component.literal(SupplyGuide.local("いまの料理名と段階を判定します"))));
        quick[2].setTooltip(Tooltip.create(Component.literal(SupplyGuide.local("味と食感をチャットへ表示します"))));

        clear = button(174, 39, 120, SupplyGuide.local("選択を解除"), () -> { selected.clear(); selectionChanged(); });
        category = button(174, 39, 125, "", () -> {
            group = Math.floorMod(group + (hasShiftDown() ? -1 : 1), GROUPS.size());
            search.setValue("");
            filter();
        });
        category.setTooltip(Tooltip.create(Component.literal(SupplyGuide.local("次の分類へ・Shiftで戻る"))));
        search = field(176, 57, 121, SupplyGuide.local("全操作を検索"), search == null ? "" : search.getValue(), 60);
        search.setResponder(value -> filter());
        rows = new Button[7];
        for (int i = 0; i < rows.length; i++) {
            int row = i;
            rows[i] = button(174, 74+15*i, 126, "", () -> activateRow(row));
        }
        pageBack = button(174, 186, 36, SupplyGuide.local("< 前"), () -> page(-1));
        pageNext = button(269, 186, 34, SupplyGuide.local("次 >"), () -> page(1));
        step = field(22, 146, 121, SupplyGuide.local("調理の一手"), step != null ? step.getValue() : initial == null ? action.line() : initial, 512);
        execute = button(20, 164, 120, SupplyGuide.local("この一手を実行"), this::send);
        step.setResponder(value -> enable());
        updateMode();
        filter();
        tick();
        enable();
    }

    private void showPanel(int next) {
        mode = next;
        if (mode != ACTIONS_PANEL && (search.isFocused() || step.isFocused())) setFocused(null);
        updateMode();
    }

    private void updateMode() {
        boolean food = mode == FOODS_PANEL, actions = mode == ACTIONS_PANEL, overview = mode == OVERVIEW;
        for (int i = 0; i < tabs.length; i++) tabs[i].active = i != mode;
        clear.visible = food;
        category.visible = actions;
        search.visible = actions;
        step.visible = execute.visible = !overview;
        for (Button b : quick) b.visible = overview;
        showRows();
    }

    private void inspect(String command) {
        if (table != null) KitchenNetwork.send(pos, version, table.stationVersion(), command);
    }

    private void filter() {
        String query = search.getValue().strip().toLowerCase(Locale.ROOT);
        category.setMessage(Component.literal(query.isEmpty() ? SupplyGuide.local(GROUPS.get(group)) + " >" : SupplyGuide.local("全分類")));
        choices = ACTIONS.stream().filter(a -> query.isEmpty() ? a.group().equals(GROUPS.get(group))
            : (SupplyGuide.local(a.name()) + a.line() + a.group() + SupplyGuide.local(a.hint())).contains(query)).toList();
        actionPage = 0;
        showRows();
    }

    private void activateRow(int row) {
        if (mode == FOODS_PANEL) {
            int index = foodPage*rows.length + row;
            if (index < foods.size()) toggle(foods.get(index).token());
        } else if (mode == ACTIONS_PANEL) {
            int index = actionPage*rows.length + row;
            if (index < choices.size()) choose(choices.get(index));
        }
    }

    private void page(int delta) {
        if (mode == FOODS_PANEL) {
            foodPage = Math.clamp(foodPage + delta, 0, pages(foods) - 1);
            showRows();
        } else if (mode == ACTIONS_PANEL) {
            actionPage = Math.clamp(actionPage + delta, 0, pages(choices) - 1);
            showRows();
        }
    }

    private int pages(List<?> items) { return Math.max(1, Math.ceilDiv(items.size(), Math.max(1, rows.length))); }

    private void row(Button b, String label, String tooltip) {
        b.setMessage(Component.literal(font.plainSubstrByWidth(label, b.getWidth() - 8)));
        b.setTooltip(Tooltip.create(Component.literal(tooltip)));
    }


    private void showRows() {
        boolean food = mode == FOODS_PANEL, actions = mode == ACTIONS_PANEL;
        if (food) foodPage = Math.min(foodPage, pages(foods) - 1);
        if (actions) actionPage = Math.min(actionPage, pages(choices) - 1);
        int page = food ? foodPage : actionPage;
        int size = food ? foods.size() : actions ? choices.size() : 0;
        for (int i = 0; i < rows.length; i++) {
            int index = page*rows.length + i;
            rows[i].visible = (food || actions) && index < size;
            if (!rows[i].visible) continue;
            if (food) {
                Food f = foods.get(index);
                row(rows[i], (selected.contains(f.token()) ? "+ " : "") + f.label(), f.detail());
            } else {
                Action a = choices.get(index);
                row(rows[i], SupplyGuide.local(a.name()), SupplyGuide.local(a.name()) + "\n" + a.line().replace("$", SupplyGuide.local("選択順"))
                    + (SupplyGuide.local(a.hint()).isEmpty() ? "" : "\n" + SupplyGuide.local(a.hint())) + SupplyGuide.local("\nクリックで下の欄へ入力"));
            }
        }
        if (pageBack != null) {
            pageBack.visible = pageNext.visible = food || actions;
            pageBack.active = page > 0;
            pageNext.active = page + 1 < pages(food ? foods : choices);
        }
    }

    private void toggle(String token) {
        if (!selected.remove(token)) {
            if (token.contains(" ")) {
                selected.clear();
                if (!action.line().startsWith("transfer ") && !action.line().startsWith("take "))
                    action = ACTIONS.stream().filter(a -> a.line().startsWith("take ")).findFirst().orElseThrow();
            } else selected.removeIf(id -> id.contains(" "));
            selected.add(token);
        }
        selectionChanged();
    }

    private void selectionChanged() {
        showRows();
        if (action.line().contains("$")) choose(action);
    }

    private void choose(Action next) {
        action = next;
        step.setValue(next.line().replace("$", selected.isEmpty() ? "$" : String.join(",", selected)));
        setFocused(step);
        enable();
    }

    private void enable() {
        execute.active = table != null && !step.getValue().isBlank() && !step.getValue().contains("$");
    }

    static String ingredient(CookingEngine.Part p) {
        if (!p.inputs().isEmpty()) return String.join("+", p.inputs().stream().distinct().map(SupplyGuide::food).toList());
        return switch (p.product()) {
            case "juice" -> SupplyGuide.local("搾り汁");
            case "puree" -> SupplyGuide.local("ピュレ");
            case "" -> SupplyGuide.local("しみ出した汁");
            default -> SupplyGuide.food(p.product());
        };
    }

    private void send() {
        if (execute.active) KitchenNetwork.send(pos, version, table.stationVersion(), step.getValue().strip());
    }

    @Override public void tick() {
        if (minecraft.level == null || minecraft.player == null || !minecraft.player.canInteractWithBlock(pos, 0)) {
            onClose();
            return;
        }
        var entity=KitchenEntity.at(minecraft.level,pos,minecraft.player);
        if(entity==null){onClose();return;}
        tabs[BURNERS_PANEL].active = mode != BURNERS_PANEL && !entity.getBlockState().is(CookingMod.PLACED_DISH.get()) && Worktops.vessel(entity.getBlockState()) == Ware526.PLATE;
        if (table == entity && version == entity.version()) return;
        table = entity;
        version = entity.version();
        var meal = entity.meal();
        foods.clear();
        status = entity.getBlockState().getBlock().getName().getString() + SupplyGuide.local(" ・ 空の器");
        effect = "";
        if (meal != null) {
            for (var p : meal.snapshot().parts()) {
                String label = p.token() + " " + ingredient(p);
                foods.add(new Food(p.token(), label, label + "\n" + String.join("+", p.inputs()) + "\n"
                    + p.massMg()/1000.0 + " g ・ " + Math.round(p.tempC()) + "℃"));
            }
            if (!foods.isEmpty()) {
                var taste = meal.palate();
                var quality = Quality560.evaluate(meal, Audit553.inspect(meal));
                status = SupplyGuide.local(meal.dish().name()) + SupplyGuide.local(" ・ 品質 ") + quality.score() + SupplyGuide.local(" ・ 鮮度 ")
                    + Math.round(100*taste.freshness()) + SupplyGuide.local("% ・ おいしさ ") + taste.deliciousness();
            }
            for (var p : meal.sources()) {
                String id = p.vessel() + " " + p.token();
                String label = p.vessel() + " " + p.token() + " " + ingredient(p);
                foods.add(new Food(id, label, label + "\n" + id + " ・ " + p.massMg()/1000.0 + " g"));
            }
            effect = meal.ware().name().toLowerCase(Locale.ROOT) + "  " + meal.effect();
            if (!meal.dirtyWare().isEmpty()) effect += SupplyGuide.local("  要洗浄 ") + meal.dirtyWare().toString().toLowerCase(Locale.ROOT);
        }
        if (selected.removeIf(id -> foods.stream().noneMatch(f -> f.token().equals(id)))) selectionChanged();
        else showRows();
        enable();
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical == 0) return false;
        if (mode == BURNERS_PANEL && table != null) {
            vesselOffset = Math.clamp(vesselOffset + (vertical > 0 ? -1 : 1), 0, Math.max(0, table.vessels().size()-1));
            return true;
        }
        if (mode == FOODS_PANEL || mode == ACTIONS_PANEL) {
            page(vertical > 0 ? -1 : 1);
            return true;
        }
        return false;
    }

    @Override public boolean charTyped(char c, int modifiers) {
        // GLFW also delivers the printable key after a shortcut changes focus.
        if ((modifiers & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_ALT)) == GLFW.GLFW_MOD_CONTROL
                || (modifiers & GLFW.GLFW_MOD_ALT) != 0 && c >= '1' && c <= '9') return true;
        return super.charTyped(c, modifiers);
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (hasAltDown() && key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) {
            int slot = key - GLFW.GLFW_KEY_1;
            minecraft.player.getInventory().selected = slot;
            minecraft.player.connection.send(new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(slot));
            return true;
        }
        if (key == GLFW.GLFW_KEY_F && hasControlDown()) {
            showPanel(ACTIONS_PANEL);
            setFocused(search);
            search.moveCursorToEnd(false);
            search.setHighlightPos(0);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (search.isFocused()) {
                int index = actionPage*rows.length;
                if (index < choices.size()) choose(choices.get(index));
                return true;
            }
            if (step.visible && (step.isFocused() || hasControlDown())) {
                send();
                return true;
            }
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override void drawPages(GuiGraphics g) {
        text(g,SupplyGuide.local("調理メモ"),22,22,122,RED);
        text(g,status,22,40,124,INK);
        text(g,effect,22,52,124,INK);
        var hand = minecraft.player.getMainHandItem();
        String held = Ingredients.id(hand);
        text(g,held == null ? SupplyGuide.local("Alt+1〜9 持ち替え") : SupplyGuide.food(held)+" "+Ingredients.available(hand)*hand.getCount()+" g",22,101,125,GREEN);
        if (mode != OVERVIEW) {
            text(g,selected.isEmpty()?SupplyGuide.local("食材：未選択"):String.join(",",selected),22,116,125,INK);
            text(g,SupplyGuide.local(action.name())+" "+SupplyGuide.local(action.hint()),22,129,125,RED);
            g.fill(left+22,top+157,left+144,top+158,0xFFAB8050);
        }
        text(g,tabs[mode].getMessage().getString(),176,22,120,RED);
        if (mode==BURNERS_PANEL && table!=null) {
            var items=table.vessels();
            int y=43;
            vesselOffset=Math.min(vesselOffset,Math.max(0,items.size()-1));
            for(int i=vesselOffset;i<items.size() && y<175;i++) {
                for(var line:font.split(Component.literal(items.get(i)),123)) {
                    if(y>=175) break;
                    g.drawString(font,line,left+176,top+y,INK,false);
                    y+=11;
                }
            }
            text(g,SupplyGuide.local("スクロールで移動"),176,189,125,GREEN);
        } else if(mode==ACTIONS_PANEL || mode==FOODS_PANEL) {
            boolean food=mode==FOODS_PANEL;
            if(!food){
                if(search.getValue().isEmpty()&&!search.isFocused())text(g,SupplyGuide.local("Ctrl+F で検索"),176,57,123,GREEN);
                g.fill(left+176,top+68,left+298,top+69,0xFFAB8050);
            }
            List<?> items=food?foods:choices;
            if(items.isEmpty())text(g,food?SupplyGuide.local("食材なし"):SupplyGuide.local("該当なし"),176,78,122,INK);
            text(g,((food?foodPage:actionPage)+1)+"/"+pages(items),218,189,47,INK);
        }
    }
}
