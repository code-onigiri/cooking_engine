package cooking.engine;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Standalone self-check for Menu53; run with main. */
public final class TestMenu53 {
    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    private static Menu53.Recipe named(List<Menu53.Recipe> all, String name) {
        for (Menu53.Recipe r : all) if (r.name().equals(name)) return r;
        throw new AssertionError("missing recipe " + name);
    }

    public static void main(String[] args) {
        List<Menu53.Recipe> all = Menu53.recipes();
        check(Menu53.search("ニジマス ムニエル").stream().anyMatch(r -> Menu53.ingredients(r.script()).containsKey("jp10148")),
            "freshwater fish expansion");

        Set<String> names = new HashSet<>();
        Set<String> scripts = new HashSet<>();
        for (Menu53.Recipe r : all) {
            check(names.add(r.name()), "duplicate name " + r.name());
            check(scripts.add(r.script()), "duplicate script " + r.name());
            check(!r.script().contains("+"), "script still has +: " + r.name());
            check(!r.script().isEmpty() && !r.script().startsWith("\n"), "empty script " + r.name());
            for (String line : r.script().split("\n", -1)) {
                check(!line.isBlank(), "blank script line in " + r.name());
            }
            check(r.script().contains("\nserve "), "missing serve in " + r.name());
            check(!Menu53.ingredients(r.script()).isEmpty(), "no ingredients in " + r.name());
            check(!Menu53.methods(r.script()).isEmpty(), "no methods in " + r.name());
        }

        // Exact world432.CATALOG order: asia432 rows, then 3 dishes407 layers, then med432.
        check(all.get(0).country().equals("日本") && all.get(0).name().equals("ご飯"), "first recipe");
        check(all.get(0).script().equals("add grain 100\nadd water 170 80\nheat 900 103 0\nserve bowl"),
            "first script normalized to newlines");
        check(all.get(31).country().equals("中華") && all.get(31).name().equals("担々麺"), "last asia432");
        check(all.get(32).name().equals("カツ丼風") && all.get(32).country().equals("日本"), "katsu position");
        check(all.get(33).name().equals("オムライス風") && all.get(33).country().equals("日本"), "omurice position");
        check(all.get(34).name().equals("餃子風") && all.get(34).country().equals("中華"), "gyoza position");
        check(all.get(35).country().equals("トルコ") && all.get(35).name().equals("メネメン"), "first med432");
        check(all.get(1007).country().equals("アメリカ") && all.get(1007).name().equals("ツナメルト"), "original index preserved");
        for (int i = 32; i <= 34; i++) {
            check(all.get(i).family().equals("積層料理"), "layer family");
            check(all.get(i).required().equals("existing") && all.get(i).optional().isEmpty()
                && all.get(i).conditions().isEmpty(), "layer fields");
            check(all.get(i).script().startsWith(
                "pan iron 175 1.2 26 16 cells meal\nzones 3 .07 .78 auto\n"), "layer pan");
        }
        check(all.get(32).script().equals(
            "pan iron 175 1.2 26 16 cells meal\nzones 3 .07 .78 auto\n"
            + "add oil 20\n"
            + "layer 2 20 jp01079 12 egg 8 flour 3\n"
            + "layer 9 10 pork 110 prep trim season 0.5 600\n"
            + "layer 2 20 jp01079 12 egg 8 flour 3\n"
            + "fire 120 1150 0\n"
            + "flip\n"
            + "fire 120 950 0\n"
            + "under 5 20 egg 55 water 32 soy 9 sugar 3 onion 20 prep peel slice 4\n"
            + "fire 100 600 0\n"
            + "under 15 65 rice 165\n"
            + "serve stack"), "katsu script exact");

        // names.tsv lookup.
        check(Menu53.nameOf("beef").equals("＜畜肉類＞ うし ［輸入牛肉］ ヒレ 赤肉 生"), "nameOf beef");
        check(Menu53.nameOf("jp01079").equals("こむぎ ［その他］ パン粉 乾燥"), "nameOf jp01079");
        check(Menu53.nameOf("missing-id").equals("missing-id"), "nameOf fallback");

        // ingredients: raw add/coat/rub/layer/under, including prep exclusion.
        Map<String, Double> katsu = Menu53.ingredients(all.get(32).script());
        check(katsu.equals(Map.ofEntries(
            Map.entry("oil", 20.0), Map.entry("jp01079", 24.0), Map.entry("egg", 71.0),
            Map.entry("flour", 6.0), Map.entry("pork", 110.0), Map.entry("water", 32.0),
            Map.entry("soy", 9.0), Map.entry("sugar", 3.0), Map.entry("onion", 20.0),
            Map.entry("rice", 165.0))), "katsu ingredients " + katsu);
        Menu53.Recipe tonkatsu = named(all, "とんかつ");
        Map<String, Double> coat = Menu53.ingredients(tonkatsu.script());
        check(coat.equals(Map.of("pork", 150.0, "jp01015", 18.0, "egg", 25.0,
            "jp01079", 30.0, "oil", 150.0)), "coat ingredients " + coat);
        Map<String, Double> mixed = Menu53.ingredients(
            "add water 55 80+rub 2 600+coat 2 20 jp01079 12 egg 8 flour 3"
            + "+layer 7 12 mince 70 soy 5 prep mince 3+under 5 20 rice 165");
        check(mixed.equals(Map.of("water", 55.0, "salt", 2.0, "jp01079", 12.0, "egg", 8.0,
            "flour", 3.0, "mince", 70.0, "soy", 5.0, "rice", 165.0)), "mixed ingredients " + mixed);
        check(Menu53.ingredients("add oil 8+add water 10+add oil 2").get("oil") == 10.0, "sum repeats");

        // methods: semantic facts and ordered operation tokens.
        List<String> km = Menu53.methods(all.get(32).script());
        for (String fact : List.of("加熱", "焼く", "高温", "静置加熱", "層", "塩", "汁気少",
                "serve:stack", "layer", "under", "flip", "fire", "cut:trim", "cut:season",
                "cut:peel", "cut:slice")) {
            check(km.contains(fact), "katsu methods missing " + fact + ": " + km);
        }
        check(km.indexOf("layer") < km.indexOf("fire"), "layer before fire");
        check(km.indexOf("fire") < km.indexOf("flip"), "fire before flip");
        check(km.indexOf("flip") < km.indexOf("under"), "flip before under");
        check(km.indexOf("under") < km.indexOf("serve:stack"), "under before serve");

        List<String> gm = Menu53.methods(all.get(34).script());
        for (String fact : List.of("加熱", "煮る", "高温", "層", "汁気多", "serve:stack")) {
            check(gm.contains(fact), "gyoza methods missing " + fact + ": " + gm);
        }
        List<String> tm = Menu53.methods(tonkatsu.script());
        for (String fact : List.of("加熱", "揚げる", "高温", "衣", "device:board", "device:fryer",
                "device:plate", "cook:fry", "fiber:across", "cut:slice", "serve:plate")) {
            check(tm.contains(fact), "tonkatsu methods missing " + fact + ": " + tm);
        }
        List<String> onigiri = Menu53.methods(named(all, "おにぎり").script());
        for (String fact : List.of("非加熱", "冷製", "汁気少", "塩", "cut:julienne", "serve:plate")) {
            check(onigiri.contains(fact), "onigiri methods missing " + fact + ": " + onigiri);
        }
        List<String> mousse = Menu53.methods(named(all, "ムース・オ・ショコラ").script());
        check(mousse.contains("泡立て") && mousse.contains("冷製") && mousse.contains("非加熱"),
            "mousse methods " + mousse);
        List<String> layered = Menu53.methods(all.get(33).script());
        check(layered.contains("層") && layered.contains("裏返し") && layered.contains("焼く"),
            "omurice methods " + layered);
        check(Menu53.methods("add water 300+add salt 1+add stock409 100+cook boil 60 100 0.1+serve broth")
            .containsAll(List.of("加熱", "煮る", "ゆでる", "汁気多", "だしを取り分ける")), "broth facts");

        // search: folding, AND terms, ingredients, cuts, names.
        check(Menu53.search("").equals(all), "empty search returns all");
        check(Menu53.search("豚肉不存在").isEmpty(), "missing term returns none");
        check(Menu53.search("豚肉 JP01079").stream().anyMatch(r -> r.name().equals("カツ丼風")),
            "search pork+jp01079 finds katsu");
        check(Menu53.search("JP01079").stream().anyMatch(r -> r.name().equals("とんかつ")),
            "search jp01079 finds tonkatsu");
        check(Menu53.search("カツ丼風").size() == 1 && Menu53.search("カツ丼風").get(0).name().equals("カツ丼風"),
            "search folded katakana");
        check(Menu53.search("ｶﾂ丼風").stream().anyMatch(r -> r.name().equals("カツ丼風")), "NFKC search");
        check(Menu53.search("中華 担々麺").stream().anyMatch(r -> r.name().equals("担々麺")), "country+name search");
        check(Menu53.search("積層料理").size() == 3, "layer family search");

        System.out.println("TestMenu53 OK: " + all.size() + " recipes, "
            + Menu53.search("豚肉 JP01079").size() + " match 豚肉 JP01079");
    }
}
