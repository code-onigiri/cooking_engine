package cooking.engine;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Read-only catalog of regional recipes plus script ingredient/fact extraction.
 * Contains no recipe matching or recognition logic. */
public final class Menu53 {
    public record Recipe(String name, String country, String family, String required,
                         String optional, String conditions, String script) {}

    private static final String[] FILES = {
        "asia432.csv", "med432.csv", "west432.csv",
        "japan433.csv", "china433.csv", "turkey433.csv", "spain433.csv",
        "italy433.csv", "france433.csv", "america433.csv",
        "japan42.csv", "china42.csv", "turkey42.csv", "spain42.csv",
        "italy42.csv", "france42.csv", "america42.csv",
        "japan46.csv", "china46.csv", "turkey46.csv", "spain46.csv",
        "italy46.csv", "france46.csv", "america46.csv", "mountain46.csv"
    };
    private static final String PAN = "pan iron 175 1.2 26 16 cells meal\nzones 3 .07 .78 auto\n";
    private static final Set<String> PREP_OPS = Set.of(
        "trim", "slice", "peel", "mince", "dice", "season", "grate",
        "julienne", "wedge", "roll", "soak");
    private static final Set<String> COOK_WET = Set.of("boil", "simmer", "reduce", "steam");
    private static final Map<String, String> LABELS = labels();

    private Menu53() {}

    private static Map<String, String> labels() {
        Map<String, String> m = new HashMap<>();
        m.put("egg", "卵"); m.put("rice", "ご飯"); m.put("grain", "米");
        m.put("beef", "牛肉"); m.put("pork", "豚肉"); m.put("chicken", "鶏肉");
        m.put("mince", "ひき肉"); m.put("potato", "じゃがいも"); m.put("milk", "牛乳");
        m.put("flour", "小麦粉"); m.put("fish", "魚"); m.put("tofu", "豆腐");
        m.put("noodle", "麺"); m.put("pasta", "パスタ"); m.put("onion", "玉ねぎ");
        m.put("carrot", "にんじん"); m.put("cabbage", "キャベツ"); m.put("tomato", "トマト");
        m.put("oil", "油"); m.put("butter", "バター"); m.put("water", "水");
        m.put("shiitake", "しいたけ"); m.put("kelp", "昆布"); m.put("jam", "ジャム");
        m.put("loaf", "パン"); m.put("cocoa", "ココア"); m.put("cream", "クリーム");
        m.put("cheese", "チーズ"); m.put("yogurt", "ヨーグルト"); m.put("papaya", "パパイア");
        m.put("leek", "ねぎ"); m.put("chive", "にら"); m.put("garlic", "にんにく");
        m.put("sweetPotato", "さつまいも"); m.put("soy", "しょうゆ"); m.put("sugar", "砂糖");
        m.put("salt", "塩"); m.put("miso", "みそ"); m.put("ginger", "しょうが");
        return Collections.unmodifiableMap(m);
    }

    private static final class Catalog {
        static final List<Recipe> ALL = load();
    }

    private static final class Names {
        static final Map<String, String> MAP = loadNames();
    }

    private static final class FoodRoles {
        static final Map<String, String> MAP = loadRoles();
    }

    private static final class Index {
        static final List<String> TEXTS = build();
        private static List<String> build() {
            List<Recipe> all = recipes();
            List<String> texts = new ArrayList<>(all.size());
            for (Recipe r : all) texts.add(searchText(r));
            return List.copyOf(texts);
        }
    }

    public static List<Recipe> recipes() {
        return Catalog.ALL;
    }

    private static List<Recipe> load() {
        List<Recipe> out = new ArrayList<>();
        for (String file : FILES) {
            try (BufferedReader r = open(file)) {
                if (r == null) throw new IllegalStateException("missing classpath resource /cooking/" + file);
                String header = r.readLine();
                if (header == null) throw new IllegalStateException("empty recipe resource " + file);
                if (header.startsWith("\uFEFF")) header = header.substring(1);
                if (!header.startsWith("country,")) {
                    throw new IllegalStateException("bad header in " + file + ": " + header);
                }
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.isEmpty()) continue;
                    String[] p = line.split(",", -1);
                    if (p.length != 7) {
                        throw new IllegalStateException("bad row in " + file + ": " + line);
                    }
                    out.add(new Recipe(p[1], p[0], p[2], p[3], p[4], p[5], p[6].replace('+', '\n')));
                }
            } catch (IOException e) {
                throw new IllegalStateException("failed reading " + file, e);
            }
            if (file.equals("asia432.csv")) out.addAll(layered());
        }
        return List.copyOf(out);
    }

    private static List<Recipe> layered() {
        return List.of(
            stacked("カツ丼風", "日本",
                "add oil 20",
                "layer 2 20 jp01079 12 egg 8 flour 3",
                "layer 9 10 pork 110 prep trim season 0.5 600",
                "layer 2 20 jp01079 12 egg 8 flour 3",
                "fire 120 1150 0",
                "flip",
                "fire 120 950 0",
                "under 5 20 egg 55 water 32 soy 9 sugar 3 onion 20 prep peel slice 4",
                "fire 100 600 0",
                "under 15 65 rice 165"),
            stacked("オムライス風", "日本",
                "add butter 9",
                "layer 3 20 egg 95 milk 10",
                "fire 45 850 0",
                "layer 12 65 rice 150 ketchup 20 jp11288 35 onion 15 prep peel mince 3",
                "fire 45 600 0",
                "flip",
                "fire 20 300 0"),
            stacked("餃子風", "中華",
                "add oil 8",
                "layer 1.5 20 flour 18 water 10 salt 0.2",
                "layer 7 12 mince 70 soy 5 chive 13 prep mince 3",
                "layer 1.5 20 flour 18 water 10 salt 0.2",
                "fire 80 850 0",
                "add water 55 80",
                "fire 160 650 0",
                "fire 40 1000 0"));
    }

    private static Recipe stacked(String name, String country, String... ops) {
        return new Recipe(name, country, "積層料理", "existing", "", "",
            PAN + String.join("\n", ops) + "\nserve stack");
    }

    private static BufferedReader open(String name) throws IOException {
        InputStream in = Menu53.class.getResourceAsStream("/cooking/" + name);
        if (in == null) in = Menu53.class.getResourceAsStream("/" + name);
        return in == null ? null : new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    private static Map<String, String> loadNames() {
        Map<String, String> map = new LinkedHashMap<>();
        try (BufferedReader r = open("names.tsv")) {
            if (r == null) return Map.of();
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                if (line.startsWith("\uFEFF")) line = line.substring(1);
                int tab = line.indexOf('\t');
                if (tab > 0) map.put(line.substring(0, tab), line.substring(tab + 1));
            }
        } catch (IOException e) {
            throw new IllegalStateException("failed reading names.tsv", e);
        }
        return Collections.unmodifiableMap(map);
    }

    private static Map<String, String> loadRoles() {
        Map<String, String> map = new HashMap<>();
        try (BufferedReader r = open("foods.tsv")) {
            if (r == null) return Map.of();
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                String[] p = line.split("\t");
                if (p.length >= 3) map.put(p[0], p[2]);
            }
        } catch (IOException e) {
            throw new IllegalStateException("failed reading foods.tsv", e);
        }
        return Collections.unmodifiableMap(map);
    }

    /** Display name from /cooking/names.tsv, falling back to the id. */
    public static String nameOf(String id) {
        if (id == null) return "";
        return Names.MAP.getOrDefault(id, id);
    }

    /** Raw ingredient grams summed from add/coat/rub/layer/under in first-seen order. */
    public static Map<String, Double> ingredients(String script) {
        LinkedHashMap<String, Double> out = new LinkedHashMap<>();
        for (String raw : lines(script)) {
            String[] p = tokens(raw);
            if (p.length == 0) continue;
            switch (p[0].toLowerCase(Locale.ROOT)) {
                case "add" -> {
                    if (p.length > 2) addIngredient(out, p[1], number(p[2], 0));
                }
                case "coat" -> {
                    if (p.length > 2 && isNumber(p[1])) {
                        for (String[] pair : pairs(p, 3)) addIngredient(out, pair[0], number(pair[1], 0));
                    } else if (p.length > 2) {
                        addIngredient(out, p[1], number(p[2], 0));
                    }
                }
                case "rub" -> {
                    if (p.length > 1 && isNumber(p[1])) addIngredient(out, "salt", number(p[1], 0));
                    else if (p.length > 2) addIngredient(out, p[1], number(p[2], 0));
                }
                case "layer", "under" -> {
                    for (String[] pair : pairs(p, 3)) addIngredient(out, pair[0], number(pair[1], 0));
                }
                default -> {}
            }
        }
        return Collections.unmodifiableMap(out);
    }

    /** Normalized semantic facts; ordered operation tokens first, then deduplicated facts. */
    public static List<String> methods(String script) {
        List<String> events = new ArrayList<>();
        LinkedHashSet<String> facts = new LinkedHashSet<>();
        State st = new State();

        for (String raw : lines(script)) {
            String[] p = tokens(raw);
            if (p.length == 0) continue;
            String op = p[0].toLowerCase(Locale.ROOT);
            switch (op) {
                case "add" -> {
                    events.add("add");
                    if (p.length > 2) addIngredient(st.cur, p[1], number(p[2], 0));
                    prepFacts(p, events, facts, st);
                }
                case "coat" -> {
                    if (p.length > 2 && isNumber(p[1])) {
                        events.add("coat");
                        for (String[] pair : pairs(p, 3)) addIngredient(st.cur, pair[0], number(pair[1], 0));
                    } else {
                        events.add(p.length > 1 ? "coat:" + p[1] : "coat");
                        if (p.length > 2) addIngredient(st.cur, p[1], number(p[2], 0));
                    }
                    facts.add("衣");
                    prepFacts(p, events, facts, st);
                }
                case "coatfrom" -> {
                    events.add(p.length > 1 ? "coatfrom:" + p[1] : "coatfrom");
                    facts.add("衣");
                }
                case "rub" -> {
                    events.add("rub");
                    if (p.length > 1 && isNumber(p[1])) addIngredient(st.cur, "salt", number(p[1], 0));
                    else if (p.length > 2) addIngredient(st.cur, p[1], number(p[2], 0));
                    st.salt = true;
                    facts.add("塩");
                    facts.add("塩もみ");
                }
                case "layer", "under" -> {
                    events.add(op);
                    for (String[] pair : pairs(p, 3)) addIngredient(st.cur, pair[0], number(pair[1], 0));
                    st.layers = true;
                    facts.add("層");
                    prepFacts(p, events, facts, st);
                }
                case "pan" -> {
                    events.add("pan");
                    if (p.length > 2) {
                        double t = number(p[2], Double.NaN);
                        if (Double.isFinite(t)) {
                            st.panTemp = t;
                            st.maxTemp = Math.max(st.maxTemp, t);
                            if (t >= 125) st.high = true;
                        }
                    }
                }
                case "heat", "hold" -> {
                    events.add(op);
                    double temp = p.length > 2 ? number(p[2], Double.NaN) : Double.NaN;
                    double stir = p.length > 3 ? number(p[3], 0) : 0;
                    if (stir >= 0.3) st.stirred = true;
                    if (Double.isFinite(temp)) st.maxTemp = Math.max(st.maxTemp, temp);
                    if (Double.isFinite(temp) && temp >= 60) {
                        st.heated = true;
                        st.warm = true;
                        double total = sum(st.cur);
                        double water = water(st.cur);
                        double milk = st.cur.getOrDefault("milk", 0.0);
                        boolean wetNow = !st.dough && (water + milk > 0.12 * total
                            || (temp <= 120 && water > 0));
                        if (wetNow) st.wet = true;
                        else if (temp >= 125) st.dry = true;
                        if (temp >= 125) st.high = true;
                    }
                }
                case "fire" -> {
                    events.add("fire");
                    double watts = p.length > 2 ? number(p[2], 0) : 0;
                    double stir = p.length > 3 ? number(p[3], 0) : 0;
                    if (stir >= 0.3) st.stirred = true;
                    if (watts > 0 || (Double.isFinite(st.panTemp) && st.panTemp >= 60) || st.heated) {
                        st.heated = true;
                        st.warm = true;
                        double temp = Double.isFinite(st.panTemp) ? st.panTemp : 125;
                        st.maxTemp = Math.max(st.maxTemp, temp);
                        double total = sum(st.cur);
                        double water = water(st.cur);
                        double milk = st.cur.getOrDefault("milk", 0.0);
                        if (!st.dough && water + milk > 0.12 * total) st.wet = true;
                        else if (temp >= 125) st.dry = true;
                        if (temp >= 125) st.high = true;
                    }
                }
                case "cook", "burn" -> {
                    String method = p.length > 1 ? p[1].toLowerCase(Locale.ROOT) : "";
                    events.add(op + ":" + method);
                    double temp = op.equals("cook")
                        ? (p.length > 3 ? number(p[3], Double.NaN) : Double.NaN)
                        : (p.length > 2 ? number(p[2], Double.NaN) : Double.NaN);
                    double stir = op.equals("cook")
                        ? (p.length > 4 ? number(p[4], 0) : 0)
                        : (p.length > 3 ? number(p[3], 0) : 0);
                    if (stir >= 0.3 || method.equals("stir")) st.stirred = true;
                    if (Double.isFinite(temp)) st.maxTemp = Math.max(st.maxTemp, temp);
                    st.cookMethods.add(method);
                    boolean counts = !method.equals("rest") || (Double.isFinite(temp) && temp >= 60);
                    if (counts) {
                        st.heated = true;
                        st.warm = true;
                        double total = sum(st.cur);
                        double water = water(st.cur);
                        double milk = st.cur.getOrDefault("milk", 0.0);
                        boolean wetNow = COOK_WET.contains(method)
                            || (!st.dough && (water + milk > 0.12 * total
                                || (Double.isFinite(temp) && temp <= 120 && water > 0)));
                        if (wetNow) st.wet = true;
                        else if (Double.isFinite(temp) && temp >= 125) st.dry = true;
                        if (Double.isFinite(temp) && temp >= 125) st.high = true;
                    }
                }
                case "use" -> {
                    String device = p.length >= 3 ? p[p.length - 1] : (p.length >= 2 ? p[1] : "");
                    events.add("use:" + device);
                    if (p.length >= 3) facts.add("device:" + device.toLowerCase(Locale.ROOT));
                }
                case "shape" -> {
                    String form = p.length > 1 ? p[1].toLowerCase(Locale.ROOT) : "";
                    events.add("shape:" + form);
                    facts.add("shape:" + form);
                }
                case "serve" -> {
                    String ware = p.length > 1 ? p[1].toLowerCase(Locale.ROOT) : "";
                    events.add("serve:" + ware);
                    if (ware.equals("broth")) {
                        st.broth = true;
                        facts.add("だしを取り分ける");
                    } else {
                        facts.add("serve:" + ware);
                    }
                }
                case "cut" -> {
                    String key = p.length > 1 ? p[1] : "";
                    String face = p.length > 2 ? p[2].toLowerCase(Locale.ROOT) : "";
                    events.add(face.isEmpty() ? "cut:" + key : "cut:" + key + ":" + face);
                }
                case "knead" -> {
                    events.add("knead");
                    double work = p.length > 1 ? number(p[1], 0) : 0;
                    if (work > 0) st.dough = true;
                    facts.add("こね");
                }
                case "whip" -> {
                    events.add("whip");
                    facts.add("泡立て");
                }
                case "ferment" -> {
                    events.add("ferment");
                    facts.add("発酵");
                }
                case "age" -> {
                    events.add("age");
                    facts.add("熟成");
                }
                case "flip" -> {
                    events.add("flip");
                    facts.add("裏返し");
                }
                case "peel" -> {
                    events.add("peel");
                    facts.add("剥離操作");
                }
                case "restack" -> {
                    events.add("restack");
                    facts.add("積み直し");
                }
                case "fiber" -> events.add(p.length > 1 ? "fiber:" + p[1].toLowerCase(Locale.ROOT) : "fiber");
                case "process" -> events.add(p.length > 1 ? "process:" + p[1].toLowerCase(Locale.ROOT) : "process");
                case "assemble" -> events.add(p.length > 1 ? "assemble:" + p[1].toLowerCase(Locale.ROOT) : "assemble");
                case "store" -> events.add(p.length > 1 ? "store:" + p[1].toLowerCase(Locale.ROOT) : "store");
                case "lid" -> events.add(p.length > 1 ? "lid:" + p[1].toLowerCase(Locale.ROOT) : "lid");
                case "arrange" -> events.add(p.length > 1 ? "arrange:" + p[1].toLowerCase(Locale.ROOT) : "arrange");
                case "stock" -> {
                    events.add("stock");
                    double temp = p.length > 2 ? number(p[2], Double.NaN) : Double.NaN;
                    if (Double.isFinite(temp) && temp >= 60) {
                        st.heated = true;
                        st.warm = true;
                        st.wet = true;
                        st.maxTemp = Math.max(st.maxTemp, temp);
                    }
                }
                case "prep" -> prepFacts(p, events, facts, st);
                default -> events.add(op);
            }
        }

        double total = sum(st.cur);
        double water = water(st.cur);
        double solids = total - water;
        boolean liquid = !st.dough && water > 0 && (solids <= 0 || water >= 0.45 * solids);
        if (st.cur.getOrDefault("salt", 0.0) > 0) st.salt = true;

        if (st.heated) {
            facts.add("加熱");
            if (st.warm && st.wet) facts.add(liquid ? "煮る" : "湿式加熱");
            if (st.warm && st.dry && st.high) facts.add(st.stirred ? "炒める" : "焼く");
            facts.add("温かい");
            if (st.high) facts.add("高温");
            if (st.stirred) facts.add("攪拌");
            if (st.warm && !st.stirred) facts.add("静置加熱");
        } else {
            facts.add("非加熱");
            facts.add("冷製");
        }
        facts.add(liquid ? "汁気多" : "汁気少");
        if (st.broth) facts.add("だしを取り分ける");
        if (st.dough) facts.add("こね");
        if (st.salt) facts.add("塩");
        if (st.layers) facts.add("層");
        for (String m : st.cookMethods) {
            switch (m) {
                case "stir" -> facts.add("炒める");
                case "fry" -> facts.add("揚げる");
                case "bake", "sear", "grill" -> facts.add("焼く");
                case "steam" -> facts.add("蒸す");
                case "boil" -> facts.add("ゆでる");
                case "simmer" -> facts.add("煮込む");
                case "reduce" -> facts.add("煮詰める");
                default -> {}
            }
        }

        List<String> out = new ArrayList<>(events);
        Set<String> seen = new HashSet<>(events);
        for (String fact : facts) if (seen.add(fact)) out.add(fact);
        return List.copyOf(out);
    }

    /** Case/width/katakana-folded whitespace-AND search over names, countries, families,
     *  preparation cuts, and ingredient ids/names/role labels. */
    public static List<Recipe> search(String query) {
        String q = fold(query == null ? "" : query).trim();
        if (q.isEmpty()) return recipes();
        String[] terms = q.split("\\s+");
        List<Recipe> all = recipes();
        List<String> index = Index.TEXTS;
        List<Recipe> out = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            String text = index.get(i);
            boolean ok = true;
            for (String term : terms) {
                if (!text.contains(term)) {
                    ok = false;
                    break;
                }
            }
            if (ok) out.add(all.get(i));
        }
        return List.copyOf(out);
    }

    private static String searchText(Recipe r) {
        StringBuilder b = new StringBuilder();
        b.append(r.name()).append(' ').append(r.country()).append(' ').append(r.family());
        LinkedHashSet<String> keys = new LinkedHashSet<>();
        for (String raw : lines(r.script())) {
            String[] p = tokens(raw);
            if (p.length == 0) continue;
            String op = p[0].toLowerCase(Locale.ROOT);
            switch (op) {
                case "add" -> {
                    if (p.length > 1) keys.add(p[1]);
                    prepText(b, p);
                }
                case "layer", "under" -> {
                    for (String[] pair : pairs(p, 3)) keys.add(pair[0]);
                    prepText(b, p);
                }
                case "coat" -> {
                    if (p.length > 2 && isNumber(p[1])) {
                        for (String[] pair : pairs(p, 3)) keys.add(pair[0]);
                    } else if (p.length > 1) keys.add(p[1]);
                }
                case "rub" -> {
                    if (p.length > 1 && !isNumber(p[1])) keys.add(p[1]);
                }
                default -> {}
            }
        }
        for (String key : keys) {
            String role = FoodRoles.MAP.getOrDefault(key, "");
            String label = LABELS.getOrDefault(role, role);
            b.append(' ').append(key).append(' ').append(nameOf(key)).append(' ').append(label);
        }
        return fold(b.toString());
    }

    private static String fold(String text) {
        if (text == null) return "";
        String n = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        StringBuilder b = new StringBuilder(n.length());
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            b.append(c >= '\u30A1' && c <= '\u30F6' ? (char) (c - 96) : c);
        }
        return b.toString();
    }

    private static final class State {
        final LinkedHashMap<String, Double> cur = new LinkedHashMap<>();
        final LinkedHashSet<String> cookMethods = new LinkedHashSet<>();
        double panTemp = Double.NaN;
        double maxTemp = Double.NEGATIVE_INFINITY;
        boolean heated, warm, wet, dry, high, stirred, dough, salt, layers, broth;
    }

    private static String[] lines(String script) {
        return (script == null ? "" : script).replace('+', '\n').split("\n", -1);
    }

    private static String[] tokens(String line) {
        int hash = line.indexOf('#');
        if (hash >= 0) line = line.substring(0, hash);
        line = line.trim();
        return line.isEmpty() ? new String[0] : line.split("\\s+");
    }

    private static boolean isNumber(String s) {
        if (s == null || s.isEmpty()) return false;
        try {
            return Double.isFinite(Double.parseDouble(s));
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static double number(String s, double fallback) {
        return isNumber(s) ? Double.parseDouble(s) : fallback;
    }

    private static List<String[]> pairs(String[] p, int start) {
        List<String[]> out = new ArrayList<>();
        int i = start;
        while (i + 1 < p.length) {
            if (p[i].equals("prep")) break;
            if (!isNumber(p[i]) && isNumber(p[i + 1])) {
                out.add(new String[] {p[i], p[i + 1]});
                i += 2;
            } else {
                i++;
            }
        }
        return out;
    }

    private static void addIngredient(Map<String, Double> map, String key, double grams) {
        if (key == null || key.isEmpty() || !(grams > 0) || !Double.isFinite(grams)) return;
        map.merge(key, grams, Double::sum);
    }

    private static double sum(Map<String, Double> map) {
        double total = 0;
        for (double v : map.values()) total += v;
        return total;
    }

    private static double water(Map<String, Double> map) {
        return map.getOrDefault("water", 0.0) + map.getOrDefault("stock409", 0.0);
    }

    private static void prepText(StringBuilder b, String[] p) {
        for (int i = 0; i < p.length; i++) {
            if (!p[i].equals("prep")) continue;
            for (int j = i + 1; j < p.length; j++) {
                String t = p[j].toLowerCase(Locale.ROOT);
                if (PREP_OPS.contains(t)) b.append(' ').append(t);
            }
            return;
        }
    }

    private static void prepFacts(String[] p, List<String> events, Set<String> facts, State st) {
        for (int i = 0; i < p.length; i++) {
            if (!p[i].equals("prep")) continue;
            for (int j = i + 1; j < p.length; j++) {
                String t = p[j].toLowerCase(Locale.ROOT);
                if (!PREP_OPS.contains(t)) continue;
                events.add("prep:" + t);
                facts.add("cut:" + t);
                if (t.equals("season")) st.salt = true;
            }
            return;
        }
    }
}
