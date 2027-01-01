package cooking.engine;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Standalone dish recognizer, automatic Japanese naming and cooking advice.
 * Catalog index is built once from Menu53.recipes() signatures, ingredients and methods. */
public final class Dish53 {
    public record Result(String name, String country, String family, String kind, String stage,
                         double score, List<String> advice) {
        public Result {
            advice = advice == null ? List.of() : List.copyOf(advice);
        }
    }

    private Dish53() {}

    // ---- food metadata and Japanese labels ------------------------------------------------

    private record Food(String family, String role) {}

    private static final class Foods {
        static final Map<String, Food> MAP = load();
        private static Map<String, Food> load() {
            Map<String, Food> map = new HashMap<>();
            try (BufferedReader r = open("foods.tsv")) {
                if (r == null) return map;
                String line;
                while ((line = r.readLine()) != null) {
                    if (line.isEmpty()) continue;
                    if (line.startsWith("\uFEFF")) line = line.substring(1);
                    String[] p = line.split("\t");
                    if (p.length >= 3) map.put(p[0], new Food(p[1], p[2]));
                }
            } catch (IOException e) {
                throw new IllegalStateException("failed reading foods.tsv", e);
            }
            return Collections.unmodifiableMap(map);
        }
    }

    private static BufferedReader open(String name) throws IOException {
        InputStream in = Dish53.class.getResourceAsStream("/cooking/" + name);
        if (in == null) in = Dish53.class.getResourceAsStream("/" + name);
        return in == null ? null : new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    private static String roleOf(String key) {
        Food f = Foods.MAP.get(key);
        return f == null ? key : f.role();
    }

    private static String familyOf(String key) {
        Food f = Foods.MAP.get(key);
        return f == null ? "" : f.family();
    }

    private static final Map<String, String> LABELS = labels();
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
        m.put("sweetpotato", "さつまいも"); m.put("soy", "しょうゆ"); m.put("sugar", "砂糖");
        m.put("salt", "塩"); m.put("miso", "みそ"); m.put("ginger", "しょうが");
        m.put("crumb", "パン粉"); m.put("panko", "パン粉"); m.put("riceflour", "米粉");
        m.put("wheat", "小麦粉"); m.put("starch", "でんぷん"); m.put("yolk", "卵黄");
        m.put("white", "卵白"); m.put("sour", "酢"); m.put("vinegar", "酢");
        m.put("ketchup", "ケチャップ"); m.put("curryroux", "カレールウ");
        m.put("msg", "うま味調味料"); m.put("ham", "ハム"); m.put("bacon", "ベーコン");
        m.put("sausage", "ソーセージ"); m.put("shrimp", "えび"); m.put("squid", "いか");
        m.put("corn", "とうもろこし"); m.put("mushroom", "きのこ"); m.put("spinach", "ほうれん草");
        m.put("daikon", "大根"); m.put("stock409", "だし"); m.put("pepper", "こしょう");
        return Collections.unmodifiableMap(m);
    }

    private static final Set<String> STOP = Set.of(
        "生", "ゆで", "蒸し", "乾燥", "塊茎", "皮なし", "根", "葉", "軟白", "赤肉", "脂身つき",
        "ロース", "もも", "むね", "ヒレ", "輸入牛肉", "国産", "主品目", "若どり", "大型種肉",
        "水稲めし", "精白米", "うるち米", "その他", "調味料類", "畜肉類", "鳥肉類", "魚介類",
        "野菜類", "いも類", "穀類", "加工品", "全卵");

    static String label(String key) {
        String role = roleOf(key);
        String lr = role.toLowerCase(Locale.ROOT);
        String lk = key.toLowerCase(Locale.ROOT);
        String lab = LABELS.get(role);
        if (lab == null) lab = LABELS.get(lr);
        if (lab == null) lab = LABELS.get(key);
        if (lab == null) lab = LABELS.get(lk);
        if (lab != null) return lab;
        String raw = Menu53.nameOf(key);
        if (raw == null || raw.isEmpty()) raw = key;
        String cleaned = raw.replaceAll("[＜（［][^＞）］]*[＞）］]", " ").trim();
        for (String token : cleaned.split("\\s+")) {
            if (!token.isEmpty() && !STOP.contains(token)) return token;
        }
        return cleaned.isEmpty() ? (role.isEmpty() ? key : role) : cleaned;
    }

    private static final Set<String> GENERIC = Set.of(
        "water", "stock409", "salt", "oil", "sugar", "soy", "msg", "pepper");

    private static List<String> mainLabels(Parsed p, int limit) {
        List<Map.Entry<String, Double>> rows = new ArrayList<>(p.amounts.entrySet());
        rows.sort((a, b) -> {
            int c = Double.compare(b.getValue(), a.getValue());
            return c != 0 ? c : a.getKey().compareTo(b.getKey());
        });
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Double> row : rows) {
            String key = row.getKey();
            String role = roleOf(key);
            if (GENERIC.contains(key) || GENERIC.contains(role)) continue;
            String lab = label(key);
            if (!lab.isEmpty() && !out.contains(lab)) out.add(lab);
            if (out.size() >= limit) break;
        }
        if (out.isEmpty()) out.add("材料");
        return out;
    }

    private static final Map<String, String> DEVICE_LABELS = Map.of(
        "pan", "フライパン", "wok", "中華鍋", "clay", "土鍋", "pressure", "圧力鍋",
        "oven", "オーブン", "steamer", "蒸し器", "fryer", "揚げ鍋", "pot", "鍋",
        "board", "まな板", "plate", "皿");
    private static final Map<String, String> SHAPE_LABELS = Map.of(
        "loaf", "パン", "pizza", "ピザ", "noodle", "麺");

    // ---- script parsing and timeline ------------------------------------------------------

    private static final Set<String> PREP_OPS = Set.of(
        "trim", "slice", "peel", "mince", "dice", "season", "grate",
        "julienne", "wedge", "roll", "soak");
    private static final Set<String> COOK_WET = Set.of("boil", "simmer", "reduce", "steam");

    private static final class Parsed {
        final Map<String, Double> amounts = new LinkedHashMap<>();
        final Map<String, Double> present = new LinkedHashMap<>();
        final Map<String, Double> hot = new HashMap<>();
        final Map<String, Double> stirred = new HashMap<>();
        final Map<String, Double> wet = new HashMap<>();
        final Map<String, Double> dry = new HashMap<>();
        final List<String> cuts = new ArrayList<>();
        List<String> methods = List.of();
        Set<String> methodSet = Set.of();
        Map<String, Double> idVec = Map.of();
        Map<String, Double> roleVec = Map.of();
        Map<String, Double> rawIdVec = Map.of();
        Map<String, Double> rawRoleVec = Map.of();
        double total, water, solids, liquidShare;
        double panTemp = Double.NaN, maxTemp = Double.NEGATIVE_INFINITY;
        boolean heated, seenHeat, addedAfter, high, stirAny, boil, fried, baked, steamed;
        boolean knead, whip, pretoast, roux, served, liquid, dough;
        String shape = "", serve = "", device = "", assembly = "";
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

    private static void add(Map<String, Double> map, String key, double g) {
        if (key == null || key.isEmpty() || !(g > 0) || !Double.isFinite(g)) return;
        map.merge(key, g, Double::sum);
    }

    private static double sum(Map<String, Double> map) {
        double total = 0;
        for (double v : map.values()) total += v;
        return total;
    }

    private static double amountOf(Parsed p, String role) {
        double g = 0;
        for (Map.Entry<String, Double> e : p.amounts.entrySet()) {
            if (role.equals(roleOf(e.getKey()))) g += e.getValue();
        }
        return g;
    }

    private static double amountKeyOrRole(Parsed p, String keyOrRole) {
        double g = p.amounts.getOrDefault(keyOrRole, 0.0);
        if (g > 0) return g;
        return amountOf(p, keyOrRole);
    }

    private static Parsed parse(String script) {
        Parsed p = new Parsed();
        String norm = script == null ? "" : script.replace('+', '\n');
        Map<String, Double> base = Menu53.ingredients(norm);
        List<String> methods = Menu53.methods(norm);
        p.methods = methods;
        p.methodSet = new LinkedHashSet<>(methods);

        for (String raw : norm.split("\n", -1)) {
            int hash = raw.indexOf('#');
            if (hash >= 0) raw = raw.substring(0, hash);
            raw = raw.trim();
            if (raw.isEmpty()) continue;
            String[] t = raw.split("\\s+");
            String op = t[0].toLowerCase(Locale.ROOT);
            switch (op) {
                case "add" -> {
                    if (t.length < 3) break;
                    double g = number(t[2], Double.NaN);
                    if (!Double.isFinite(g) || g <= 0) break;
                    String key = t[1];
                    double factor = 1.0, salt = 0.0;
                    int prep = indexOf(t, "prep");
                    if (prep >= 0) {
                        double[] pr = prepAdjust(key, t, prep + 1);
                        factor = pr[0];
                        salt = pr[1];
                        collectCuts(p, t, prep + 1);
                    }
                    double g2 = g * factor;
                    add(p.amounts, key, g2);
                    add(p.present, key, g2);
                    if (salt > 0) {
                        add(p.amounts, "salt", salt);
                        add(p.present, "salt", salt);
                    }
                    if (p.seenHeat && !key.equals("water") && !key.equals("salt") && !key.equals("oil")) {
                        p.addedAfter = true;
                    }
                }
                case "layer", "under" -> {
                    int prep = indexOf(t, "prep");
                    int end = prep >= 0 ? prep : t.length;
                    String lastKey = null;
                    double lastG = 0;
                    int i = 3;
                    while (i + 1 < end) {
                        if (!isNumber(t[i]) && isNumber(t[i + 1])) {
                            String key = t[i];
                            double g = number(t[i + 1], 0);
                            add(p.amounts, key, g);
                            add(p.present, key, g);
                            lastKey = key;
                            lastG = g;
                            i += 2;
                        } else {
                            i++;
                        }
                    }
                    if (prep >= 0) {
                        collectCuts(p, t, prep + 1);
                        if (lastKey != null && lastG > 0) {
                            double[] pr = prepAdjust(lastKey, t, prep + 1);
                            if (pr[0] != 1.0) {
                                double delta = lastG * (pr[0] - 1.0);
                                add(p.amounts, lastKey, delta);
                                add(p.present, lastKey, delta);
                            }
                            if (pr[1] > 0) {
                                add(p.amounts, "salt", pr[1]);
                                add(p.present, "salt", pr[1]);
                            }
                        }
                    }
                }
                case "coat" -> {
                    int prep = indexOf(t, "prep");
                    int end = prep >= 0 ? prep : t.length;
                    if (t.length > 2 && isNumber(t[1])) {
                        int i = 3;
                        while (i + 1 < end) {
                            if (!isNumber(t[i]) && isNumber(t[i + 1])) {
                                double g = number(t[i + 1], 0);
                                add(p.amounts, t[i], g);
                                add(p.present, t[i], g);
                                i += 2;
                            } else {
                                i++;
                            }
                        }
                    } else if (t.length > 2) {
                        double g = number(t[2], 0);
                        add(p.amounts, t[1], g);
                        add(p.present, t[1], g);
                    }
                    if (prep >= 0) collectCuts(p, t, prep + 1);
                }
                case "rub" -> {
                    if (t.length > 1 && isNumber(t[1])) {
                        double g = number(t[1], 0);
                        add(p.amounts, "salt", g);
                        add(p.present, "salt", g);
                    } else if (t.length > 2) {
                        double g = number(t[2], 0);
                        add(p.amounts, t[1], g);
                        add(p.present, t[1], g);
                    }
                }
                case "pan" -> {
                    if (t.length > 2) {
                        double temp = number(t[2], Double.NaN);
                        if (Double.isFinite(temp)) {
                            p.panTemp = temp;
                            p.maxTemp = Math.max(p.maxTemp, temp);
                            if (temp >= 125) p.high = true;
                        }
                    }
                }
                case "heat", "hold" -> {
                    double sec = t.length > 1 ? number(t[1], 0) : 0;
                    double temp = t.length > 2 ? number(t[2], Double.NaN) : Double.NaN;
                    double stir = t.length > 3 ? number(t[3], 0) : 0;
                    if (stir >= 0.3) p.stirAny = true;
                    if (Double.isFinite(temp)) p.maxTemp = Math.max(p.maxTemp, temp);
                    boolean counts = Double.isFinite(temp) && temp >= 60 && (sec > 0 || op.equals("heat"));
                    if (op.equals("hold")) counts = sec > 0 && Double.isFinite(temp) && temp >= 60;
                    if (counts) {
                        p.heated = true;
                        p.seenHeat = true;
                        boolean wetNow = !p.dough && wetNow(p, temp, false);
                        if (temp >= 125) p.high = true;
                        expose(p, wetNow, temp >= 125 && !wetNow, stir >= 0.3, op.equals("fire"), temp);
                    } else if (stir >= 0.3) {
                        markStirred(p);
                    }
                }
                case "fire" -> {
                    double watts = t.length > 2 ? number(t[2], 0) : 0;
                    double stir = t.length > 3 ? number(t[3], 0) : 0;
                    if (stir >= 0.3) p.stirAny = true;
                    if (watts > 0 || (Double.isFinite(p.panTemp) && p.panTemp >= 60) || p.heated) {
                        p.heated = true;
                        p.seenHeat = true;
                        double temp = Double.isFinite(p.panTemp) ? p.panTemp : 125;
                        p.maxTemp = Math.max(p.maxTemp, temp);
                        if (temp >= 125 || watts >= 800) p.high = true;
                        boolean wetNow = !p.dough && wetNow(p, temp, true);
                        expose(p, wetNow, !wetNow && temp >= 125, stir >= 0.3, true, temp);
                    } else if (stir >= 0.3) {
                        markStirred(p);
                    }
                }
                case "cook", "burn" -> {
                    String method = t.length > 1 ? t[1].toLowerCase(Locale.ROOT) : "";
                    double sec = op.equals("cook") ? (t.length > 2 ? number(t[2], 0) : 0)
                                                   : (t.length > 2 ? number(t[2], 0) : 0);
                    double temp = op.equals("cook") ? (t.length > 3 ? number(t[3], Double.NaN) : Double.NaN)
                                                    : (t.length > 2 ? number(t[2], Double.NaN) : Double.NaN);
                    double stir = op.equals("cook") ? (t.length > 4 ? number(t[4], 0) : 0)
                                                    : (t.length > 3 ? number(t[3], 0) : 0);
                    if (op.equals("burn")) sec = 1;
                    if (stir >= 0.3 || method.equals("stir")) p.stirAny = true;
                    if (Double.isFinite(temp)) p.maxTemp = Math.max(p.maxTemp, temp);
                    boolean counts = !method.equals("rest") || (Double.isFinite(temp) && temp >= 60);
                    if (method.equals("fry")) p.fried = true;
                    if (method.equals("steam")) p.steamed = true;
                    if (method.equals("bake") || method.equals("sear") || method.equals("grill")) p.baked = true;
                    if (method.equals("boil") || method.equals("simmer") || method.equals("reduce")) p.boil = true;
                    if (counts && (sec > 0 || op.equals("burn"))) {
                        p.heated = true;
                        p.seenHeat = true;
                        if (Double.isFinite(temp) && temp >= 125) p.high = true;
                        boolean wetNow = COOK_WET.contains(method)
                            || (!p.dough && Double.isFinite(temp) && wetNow(p, temp, false));
                        boolean dryNow = !wetNow && Double.isFinite(temp) && temp >= 125;
                        expose(p, wetNow, dryNow, stir >= 0.3 || method.equals("stir"), false, temp);
                    } else if (stir >= 0.3) {
                        markStirred(p);
                    }
                }
                case "stock" -> {
                    double temp = t.length > 2 ? number(t[2], Double.NaN) : Double.NaN;
                    if (Double.isFinite(temp) && temp >= 60) {
                        p.heated = true;
                        p.seenHeat = true;
                        p.maxTemp = Math.max(p.maxTemp, temp);
                        expose(p, true, false, false, false, temp);
                    }
                }
                case "knead" -> {
                    double work = t.length > 1 ? number(t[1], 0) : 0;
                    if (work > 0) {
                        p.knead = true;
                        p.dough = true;
                    }
                }
                case "whip" -> p.whip = true;
                case "shape" -> {
                    if (t.length > 1) p.shape = t[1].toLowerCase(Locale.ROOT);
                }
                case "serve" -> {
                    if (t.length > 1) {
                        p.serve = t[1].toLowerCase(Locale.ROOT);
                        p.served = true;
                    }
                }
                case "use" -> {
                    if (t.length >= 3) p.device = t[t.length - 1].toLowerCase(Locale.ROOT);
                }
                case "cut" -> {
                    if (t.length > 2) p.cuts.add(t[2].toLowerCase(Locale.ROOT));
                }
                case "slice" -> {
                    if (t.length > 2) p.cuts.add(t[2].toLowerCase(Locale.ROOT));
                }
                case "assemble" -> {
                    if (t.length > 1) p.assembly = t[1].toLowerCase(Locale.ROOT);
                }
                case "process" -> {
                    if (t.length > 1 && (t[1].equals("wrapper") || t[1].equals("batter"))) p.dough = true;
                }
                default -> {
                    if (indexOf(t, "prep") >= 0) collectCuts(p, t, indexOf(t, "prep") + 1);
                }
            }
        }
        // Menu53.ingredients is the contract base; keep any key our timeline did not add.
        for (Map.Entry<String, Double> e : base.entrySet()) {
            if (!p.amounts.containsKey(e.getKey())) p.amounts.put(e.getKey(), e.getValue());
        }
        finalizeDerived(p);
        // Numeric signature uses raw Menu53.ingredients amounts, matching live session inputs.
        double rawTotal = sum(base);
        if (rawTotal > 0) {
            Map<String, Double> rid = new HashMap<>();
            Map<String, Double> rrole = new HashMap<>();
            for (Map.Entry<String, Double> e : base.entrySet()) {
                double v = e.getValue() / rawTotal;
                if (v <= 0 || !Double.isFinite(v)) continue;
                rid.put(e.getKey(), v);
                rrole.merge(roleOf(e.getKey()), v, Double::sum);
            }
            p.rawIdVec = rid;
            p.rawRoleVec = rrole;
        } else {
            p.rawIdVec = p.idVec;
            p.rawRoleVec = p.roleVec;
        }
        return p;
    }

    private static int indexOf(String[] t, String word) {
        for (int i = 0; i < t.length; i++) if (t[i].equals(word)) return i;
        return -1;
    }

    private static boolean wetNow(Parsed p, double temp, boolean fire) {
        double total = sum(p.present);
        if (total <= 0) return false;
        double water = p.present.getOrDefault("water", 0.0) + p.present.getOrDefault("stock409", 0.0);
        double milk = p.present.getOrDefault("milk", 0.0);
        if (fire) return water + milk > 0.12 * total;
        return water + milk > 0.12 * total || (temp <= 120 && water > 0);
    }

    private static void markStirred(Parsed p) {
        for (Map.Entry<String, Double> e : p.present.entrySet()) {
            p.stirred.merge(e.getKey(), e.getValue(), Math::max);
        }
    }

    private static void expose(Parsed p, boolean wetNow, boolean dryNow, boolean mix, boolean fire, double temp) {
        if (mix) p.stirAny = true;
        for (Map.Entry<String, Double> e : p.present.entrySet()) {
            String k = e.getKey();
            double g = e.getValue();
            if (g <= 0) continue;
            p.hot.merge(k, g, Math::max);
            if (mix) p.stirred.merge(k, g, Math::max);
            if (wetNow) p.wet.merge(k, g, Math::max);
            else if (dryNow) p.dry.merge(k, g, Math::max);
        }
        if (dryNow) {
            double grain = p.present.getOrDefault("grain", 0.0);
            double oil = p.present.getOrDefault("oil", 0.0) + p.present.getOrDefault("butter", 0.0);
            if (mix && grain > 0 && oil > 0 && (fire || temp >= 145)) p.pretoast = true;
            double flour = p.present.getOrDefault("flour", 0.0);
            if (mix && flour > 0 && oil > 0 && p.present.getOrDefault("milk", 0.0) == 0) p.roux = true;
        }
    }

    private static void collectCuts(Parsed p, String[] t, int from) {
        for (int i = from; i < t.length; i++) {
            String x = t[i].toLowerCase(Locale.ROOT);
            if (PREP_OPS.contains(x)) p.cuts.add(x);
        }
    }

    private static double[] prepAdjust(String key, String[] t, int from) {
        boolean peel = false, trim = false;
        double salt = 0.0;
        for (int i = from; i < t.length; i++) {
            String x = t[i].toLowerCase(Locale.ROOT);
            if (x.equals("peel")) peel = true;
            if (x.equals("trim")) trim = true;
            if (x.equals("season") && i + 1 < t.length) {
                double s = number(t[i + 1], 0);
                if (s > 0 && Double.isFinite(s)) salt += s;
            }
        }
        double f = 1.0;
        if (peel) {
            String role = roleOf(key);
            double rate = switch (role) {
                case "onion", "garlic" -> 0.10;
                case "potato", "daikon" -> 0.12;
                case "carrot" -> 0.08;
                default -> 0.06;
            };
            f *= 1.0 - rate;
        }
        if (trim) {
            String fam = familyOf(key);
            double rate = switch (fam) {
                case "meat" -> 0.08;
                case "fish" -> 0.10;
                case "seaweed" -> 0.01;
                default -> 0.05;
            };
            f *= 1.0 - rate;
        }
        return new double[] {f, salt};
    }

    private static void finalizeDerived(Parsed p) {
        p.total = sum(p.amounts);
        p.water = p.amounts.getOrDefault("water", 0.0) + p.amounts.getOrDefault("stock409", 0.0);
        p.solids = p.total - p.water;
        double liquidMass = p.water + amountOf(p, "milk") + amountOf(p, "cream");
        p.liquidShare = p.total > 0 ? liquidMass / p.total : 0.0;
        p.liquid = !p.dough && p.water > 0 && (p.solids <= 0 || p.water >= 0.45 * p.solids);
        Map<String, Double> id = new HashMap<>();
        Map<String, Double> roles = new HashMap<>();
        if (p.total > 0) {
            for (Map.Entry<String, Double> e : p.amounts.entrySet()) {
                double v = e.getValue() / p.total;
                if (v <= 0 || !Double.isFinite(v)) continue;
                id.put(e.getKey(), v);
                roles.merge(roleOf(e.getKey()), v, Double::sum);
            }
        }
        p.idVec = id;
        p.roleVec = roles;
    }

    // ---- catalog index -------------------------------------------------------------------

    private static final class Entry {
        final int index;
        final Menu53.Recipe recipe;
        final Parsed sig;
        final Set<String> methodSet;
        final Set<String> core;
        final boolean existing;
        final List<String> conditions;
        final String required;
        final Set<String> optional;
        Entry(int index, Menu53.Recipe recipe) {
            this.index = index;
            this.recipe = recipe;
            this.sig = parse(recipe.script());
            this.methodSet = this.sig.methodSet;
            this.core = coreFacts(this.sig);
            this.existing = "existing".equals(recipe.required().trim());
            this.conditions = recipe.conditions() == null ? List.of()
                : List.of(recipe.conditions().trim().split("\\s+")).stream()
                    .filter(s -> !s.isEmpty()).toList();
            this.required = recipe.required() == null ? "" : recipe.required().trim();
            Set<String> opt = new HashSet<>();
            String o = recipe.optional() == null ? "" : recipe.optional().replace('|', ' ').trim();
            if (!o.isEmpty()) Collections.addAll(opt, o.split("\\s+"));
            opt.add("oil");
            opt.add("salt");
            this.optional = opt;
        }
    }

    private static final class Catalog {
        static final List<Entry> ENTRIES = build();
        static final Map<String, Menu53.Recipe> BY_NAME = byName(ENTRIES);
        private static List<Entry> build() {
            List<Menu53.Recipe> all = Menu53.recipes();
            List<Entry> out = new ArrayList<>(all.size());
            for (int i = 0; i < all.size(); i++) out.add(new Entry(i, all.get(i)));
            return List.copyOf(out);
        }
        private static Map<String, Menu53.Recipe> byName(List<Entry> entries) {
            Map<String, Menu53.Recipe> m = new HashMap<>();
            for (Entry e : entries) m.put(e.recipe.name(), e.recipe);
            return Collections.unmodifiableMap(m);
        }
    }

    // ---- similarity and condition checks -------------------------------------------------

    private static double cosine(Map<String, Double> a, Map<String, Double> b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        double dot = 0, na = 0, nb = 0;
        for (Map.Entry<String, Double> e : a.entrySet()) {
            double x = e.getValue();
            na += x * x;
            Double y = b.get(e.getKey());
            if (y != null) dot += x * y;
        }
        for (double y : b.values()) nb += y * y;
        if (na <= 0 || nb <= 0) return 0.0;
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    private static double brayCurtis(Map<String, Double> a, Map<String, Double> b) {
        if (a.isEmpty() && b.isEmpty()) return 1.0;
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        double min = 0, max = 0;
        Set<String> keys = new HashSet<>(a.keySet());
        keys.addAll(b.keySet());
        for (String k : keys) {
            double x = a.getOrDefault(k, 0.0), y = b.getOrDefault(k, 0.0);
            min += Math.min(x, y);
            max += Math.max(x, y);
        }
        return max > 0 ? min / max : 1.0;
    }

    private static double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() && b.isEmpty()) return 1.0;
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        int inter = 0;
        for (String x : a) if (b.contains(x)) inter++;
        int union = a.size() + b.size() - inter;
        return union > 0 ? (double) inter / union : 1.0;
    }

    private static boolean ratioMatch(Map<String, Double> q, Map<String, Double> r) {
        if (q.isEmpty() || r.isEmpty()) return q.isEmpty() && r.isEmpty();
        if (!q.keySet().equals(r.keySet())) return false;
        for (Map.Entry<String, Double> e : q.entrySet()) {
            double a = e.getValue(), b = r.get(e.getKey());
            double tol = Math.max(1e-4, 0.02 * Math.max(a, b));
            if (Math.abs(a - b) > tol) return false;
        }
        return true;
    }

    private static boolean assessTokenIgnored(String token) {
        return token.startsWith("prep:") || token.startsWith("cut:") || token.startsWith("use:")
            || token.startsWith("device:") || token.startsWith("serve:")
            || token.equals("pan") || token.equals("zones") || token.equals("slice")
            || token.equals("place") || token.equals("portion") || token.equals("capacity")
            || token.equals("tick");
    }

    private static Set<String> assessMethodSet(Set<String> tokens) {
        Set<String> out = new HashSet<>();
        for (String x : tokens) {
            if (assessTokenIgnored(x)) continue;
            out.add(x.equals("wait") ? "hold" : x);
        }
        return out;
    }

    private static boolean methodsMatch(Parsed q, Set<String> recipe, boolean assessMode) {
        if (!assessMode) return q.methodSet.equals(recipe);
        return assessMethodSet(q.methodSet).equals(assessMethodSet(recipe));
    }

    private static boolean fits(String key, Set<String> choices) {
        String role = roleOf(key), fam = familyOf(key);
        return choices.contains(role) || choices.contains(key)
            || choices.contains("=" + key) || choices.contains("@" + fam);
    }

    private static final class ReqFit {
        boolean ok;
        double coverage;
        double frac;
    }

    private static ReqFit requiredFit(Parsed q, Entry e) {
        ReqFit out = new ReqFit();
        if (e.existing) {
            out.ok = true;
            out.coverage = 1.0;
            out.frac = 1.0;
            return out;
        }
        String[] tokens = e.required.isEmpty() ? new String[0] : e.required.split("\\s+");
        if (tokens.length == 0) {
            out.ok = true;
            out.coverage = 1.0;
            out.frac = 1.0;
            return out;
        }
        boolean cold = e.conditions.contains("冷製");
        boolean after = e.conditions.contains("加熱後追加");
        Set<String> accepted = new HashSet<>();
        int okTokens = 0;
        boolean all = true;
        for (String token : tokens) {
            String[] parts = token.split(":", 2);
            Set<String> choices = new HashSet<>();
            for (String c : parts[0].split("\\|")) if (!c.isEmpty()) choices.add(c);
            double minimum = 4.0;
            if (parts.length > 1) {
                try { minimum = Double.parseDouble(parts[1]); } catch (NumberFormatException ignored) {}
            }
            List<String> ids = new ArrayList<>();
            double mass = 0;
            for (Map.Entry<String, Double> en : q.amounts.entrySet()) {
                String k = en.getKey();
                if (!accepted.contains(k) && fits(k, choices)) {
                    ids.add(k);
                    mass += en.getValue();
                }
            }
            double threshold = Math.max(0, q.solids) * minimum / 100.0 * 0.95;
            boolean ok = mass > 0 && mass >= threshold;
            if (ok && !cold && !after) {
                double hotMass = 0;
                for (String k : ids) hotMass += q.hot.getOrDefault(k, 0.0);
                if (hotMass < 0.8 * mass) ok = false;
            }
            if (!ok) {
                all = false;
                break;
            }
            accepted.addAll(ids);
            okTokens++;
        }
        double coverage = 0;
        if (q.solids > 0) {
            double covered = 0;
            for (Map.Entry<String, Double> en : q.amounts.entrySet()) {
                String k = en.getKey();
                String role = roleOf(k);
                if (role.equals("water") || role.equals("stock409")) continue;
                if (accepted.contains(k) || fits(k, e.optional)) covered += en.getValue();
            }
            coverage = Math.min(1.0, covered / q.solids);
        }
        out.ok = all;
        out.coverage = coverage;
        out.frac = tokens.length == 0 ? 1.0 : (double) okTokens / tokens.length;
        return out;
    }

    private static boolean exposed(Parsed p, String role, Map<String, Double> stage) {
        for (Map.Entry<String, Double> e : p.amounts.entrySet()) {
            String k = e.getKey();
            if (!role.equals(roleOf(k))) continue;
            double g = e.getValue();
            if (g > 0 && stage.getOrDefault(k, 0.0) >= 0.8 * g) return true;
        }
        return false;
    }

    private static boolean exposedKey(Parsed p, String key, Map<String, Double> stage) {
        double g = p.amounts.getOrDefault(key, 0.0);
        return g > 0 && stage.getOrDefault(key, 0.0) >= 0.8 * g;
    }

    private static boolean anyExposed(Parsed p, Map<String, Double> stage) {
        for (Map.Entry<String, Double> e : p.amounts.entrySet()) {
            double g = e.getValue();
            if (g > 0 && stage.getOrDefault(e.getKey(), 0.0) >= 0.8 * g) return true;
        }
        return false;
    }

    private static boolean exposedRoles(Parsed p, Set<String> roles, Map<String, Double> stage) {
        for (Map.Entry<String, Double> e : p.amounts.entrySet()) {
            String k = e.getKey();
            if (!roles.contains(roleOf(k))) continue;
            double g = e.getValue();
            if (g > 0 && stage.getOrDefault(k, 0.0) >= 0.8 * g) return true;
        }
        return false;
    }

    private static double roleExposedAmount(Parsed p, String role, Map<String, Double> stage) {
        double out = 0;
        for (Map.Entry<String, Double> e : p.amounts.entrySet()) {
            String k = e.getKey();
            if (!role.equals(roleOf(k))) continue;
            double g = e.getValue();
            if (stage.getOrDefault(k, 0.0) >= 0.8 * g) out += g;
        }
        return out;
    }

    private static boolean checkCondition(Parsed p, String token) {
        boolean heated = p.heated || p.methodSet.contains("加熱");
        boolean high = p.high || p.methodSet.contains("高温");
        boolean warm = heated && (p.maxTemp >= 60 || p.methodSet.contains("温かい"));
        boolean liquid = p.liquid || p.methodSet.contains("汁気多");
        boolean stir = p.stirAny || p.methodSet.contains("攪拌") || p.methodSet.contains("炒める");
        boolean fat = amountOf(p, "oil") + amountOf(p, "butter") > 0;
        if (!fat && p.total > 0) {
            Set<String> fatty = Set.of("pork", "beef", "chicken", "egg", "cheese", "cream", "mince",
                "sausage", "bacon", "ham", "loaf");
            for (Map.Entry<String, Double> e : p.amounts.entrySet()) {
                if (fatty.contains(roleOf(e.getKey())) && e.getValue() > 0.02 * p.total) {
                    fat = true;
                    break;
                }
            }
        }
        double milk = amountOf(p, "milk");
        double stock = p.amounts.getOrDefault("stock409", 0.0);
        double egg = amountOf(p, "egg");
        double grain = amountOf(p, "grain");
        double rice = amountOf(p, "rice");
        double noodle = amountOf(p, "noodle") + amountOf(p, "pasta");
        double flour = amountOf(p, "flour");
        double starch = amountOf(p, "starch");
        double seasoned = amountOf(p, "soy") + stock + amountOf(p, "miso");
        double liq = p.water + milk;
        boolean wetExposed = anyExposed(p, p.wet);
        switch (token) {
            case "高温": return warm && high;
            case "温かい": return warm;
            case "冷製": return !heated;
            case "汁気少": return !liquid;
            case "汁気多": return liquid;
            case "混合", "攪拌": return stir;
            case "焼き色": return false;
            case "加熱後追加": return p.addedAfter;
            case "米の糊化": {
                if (rice > 0) return true;
                return warm && grain > 0 && exposed(p, "grain", p.hot)
                    && (exposed(p, "grain", p.wet) || liq >= 0.7 * grain || p.boil || wetExposed);
            }
            case "麺の糊化": {
                return warm && exposedRoles(p, Set.of("noodle", "pasta"), p.hot)
                    && (liq > 0 || exposedRoles(p, Set.of("noodle", "pasta"), p.wet) || p.boil || heated);
            }
            case "生地の糊化": {
                if (flour <= 0) return false;
                return warm && (exposed(p, "flour", p.wet)
                    || (p.knead && exposed(p, "flour", p.hot))
                    || (liq >= 0.7 * flour && exposed(p, "flour", p.hot)));
            }
            case "焼き": return warm && high && anyExposed(p, p.dry) && !liquid;
            case "焼き生地": return warm && high && !liquid && exposed(p, "flour", p.hot);
            case "煮込み": return warm && wetExposed && p.water > 0;
            case "汁煮": return warm && liquid && wetExposed;
            case "乳煮": return warm && exposed(p, "milk", p.wet);
            case "温乳": return p.maxTemp >= 60 && exposed(p, "milk", p.hot);
            case "少水分": return !liquid && milk < 0.4 * p.solids;
            case "卵の凝固": return warm && exposed(p, "egg", p.hot);
            case "静置加熱": return warm && !stir;
            case "煮とじ": return warm && !liquid && exposed(p, "egg", p.wet) && !exposed(p, "egg", p.stirred);
            case "炒め飯": return warm && exposedRoles(p, Set.of("grain", "rice"), p.dry)
                && exposedRoles(p, Set.of("grain", "rice"), p.stirred) && fat
                && !exposedRoles(p, Set.of("grain", "rice"), p.wet) && p.water < 0.75 * p.total;
            case "炒めて炊飯": return p.pretoast && exposed(p, "grain", p.wet) && warm;
            case "炊き込み": return exposedRoles(p, Set.of("shiitake", "mushroom"), p.wet)
                && exposed(p, "grain", p.wet) && warm;
            case "炊飯": return exposed(p, "grain", p.wet) && warm && !p.pretoast;
            case "ケチャップの加熱": return exposed(p, "ketchup", p.hot);
            case "たれの加熱": return exposed(p, "soy", p.hot) && exposed(p, "sugar", p.hot);
            case "油脂": return fat;
            case "煮た具": return warm && !liquid && wetExposed && exposed(p, "soy", p.wet);
            case "みそ仕立て": return warm && liquid && wetExposed && exposed(p, "miso", p.wet);
            case "肉の煮込み": return exposed(p, "pork", p.wet);
            case "だしで希釈": return egg > 0 && 1.5 * egg <= stock && stock <= 4 * egg;
            case "カレー煮": return warm && exposed(p, "curryRoux", p.wet)
                && p.water >= 2 * amountOf(p, "curryRoux");
            case "カレー粉の加熱": return exposed(p, "jp17061", p.hot) && warm;
            case "ゆでる": return exposedRoles(p, Set.of("noodle", "pasta"), p.wet)
                && liquid && seasoned <= 0.005 * p.total;
            case "つゆ": return exposedRoles(p, Set.of("noodle", "pasta"), p.wet)
                && liquid && seasoned > 0.005 * p.total;
            case "炒め麺": return high && exposedRoles(p, Set.of("noodle", "pasta"), p.stirred)
                && exposedRoles(p, Set.of("noodle", "pasta"), p.dry) && fat && !liquid;
            case "ソースと加熱": return exposed(p, "tomato", p.hot) && p.water < p.solids;
            case "とろみ": return warm && ((starch > 0 && exposed(p, "starch", p.wet))
                || (flour > 0 && exposed(p, "flour", p.wet))
                || ((starch > 0 || flour > 0) && liq > 0 && exposedRoles(p, Set.of("starch", "flour"), p.hot)));
            case "先に粉を炒める": return p.roux;
            case "乳化": return (amountOf(p, "oil") + amountOf(p, "butter") > 0)
                && (amountOf(p, "vinegar") + amountOf(p, "sour") > 0) && stir;
            case "卵黄なし": return amountOf(p, "yolk") == 0;
            case "酸凝固": return false;
            case "起泡": return p.whip || p.methodSet.contains("泡立て");
            case "こね生地": return p.knead && (exposed(p, "flour", p.hot) || p.methodSet.contains("こね"));
            case "浸透": return p.amounts.getOrDefault("salt", 0.0) > 0;
            case "抽出", "グルタミン酸の移行", "グアニル酸の移行": return false;
            default: return false;
        }
    }

    private static double conditionScore(Parsed p, List<String> conditions) {
        if (conditions.isEmpty()) return 1.0;
        int ok = 0;
        for (String c : conditions) if (checkCondition(p, c)) ok++;
        return (double) ok / conditions.size();
    }

    private static Set<String> coreFacts(Parsed p) {
        Set<String> s = new HashSet<>();
        if (p.heated || p.methodSet.contains("加熱")) s.add("加熱");
        if (p.high || p.methodSet.contains("高温")) s.add("高温");
        if (p.liquid || p.methodSet.contains("汁気多")) s.add("汁気多"); else s.add("汁気少");
        if (p.fried || p.methodSet.contains("揚げる")) s.add("揚げる");
        if (p.steamed || p.methodSet.contains("蒸す")) s.add("蒸す");
        if (p.baked || p.methodSet.contains("焼く")) s.add("焼く");
        if (p.stirAny || p.methodSet.contains("攪拌") || p.methodSet.contains("炒める")) s.add("攪拌");
        if (p.boil || p.methodSet.contains("煮る") || p.methodSet.contains("湿式加熱")
            || p.methodSet.contains("ゆでる") || p.methodSet.contains("煮込む")) s.add("煮る");
        if (p.knead || p.methodSet.contains("こね")) s.add("こね");
        if (p.whip || p.methodSet.contains("泡立て")) s.add("泡立て");
        if (!p.shape.isEmpty()) s.add("shape:" + p.shape);
        if (!p.device.isEmpty()) s.add("device:" + p.device);
        return s;
    }

    private static boolean coreCompatible(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return true;
        return jaccard(a, b) >= 0.7;
    }

    // ---- candidate evaluation ------------------------------------------------------------

    private static final class Candidate {
        final Entry entry;
        final double score;
        final boolean numExact, methExact, reqOk, exact;
        final double coverage, condScore, numSim, methSim, reqScore;
        Candidate(Entry entry, double score, boolean numExact, boolean methExact, boolean reqOk,
                  double coverage, double condScore, double numSim, double methSim,
                  double reqScore, boolean exact) {
            this.entry = entry;
            this.score = score;
            this.numExact = numExact;
            this.methExact = methExact;
            this.reqOk = reqOk;
            this.coverage = coverage;
            this.condScore = condScore;
            this.numSim = numSim;
            this.methSim = methSim;
            this.reqScore = reqScore;
            this.exact = exact;
        }
    }

    private static Candidate evaluate(Parsed q, Entry e, boolean assessMode) {
        double cosId = cosine(q.rawIdVec, e.sig.rawIdVec);
        double bcId = brayCurtis(q.rawIdVec, e.sig.rawIdVec);
        double cosRole = cosine(q.rawRoleVec, e.sig.rawRoleVec);
        double numSim = 0.50 * cosId + 0.30 * bcId + 0.20 * cosRole;
        boolean numExact = ratioMatch(q.rawIdVec, e.sig.rawIdVec);
        boolean methExact = methodsMatch(q, e.methodSet, assessMode);
        double methSim = assessMode
            ? jaccard(assessMethodSet(q.methodSet), assessMethodSet(e.methodSet))
            : jaccard(q.methodSet, e.methodSet);
        ReqFit rf = e.existing ? existingFit(numSim) : requiredFit(q, e);
        double cond = conditionScore(q, e.conditions);
        double reqScore;
        if (e.existing) reqScore = numSim;
        else reqScore = rf.ok ? (0.70 + 0.30 * Math.min(1.0, rf.coverage))
                              : (0.35 * rf.frac + 0.15 * cond);
        boolean exact = numExact && (methExact || (assessMode && coreCompatible(coreFacts(q), e.core)))
            && (e.existing || rf.ok || assessMode);
        double score;
        if (exact) {
            score = 1.0;
        } else {
            score = clamp(0.40 * numSim + 0.20 * methSim + 0.25 * reqScore + 0.15 * cond);
        }
        return new Candidate(e, score, numExact, methExact, rf.ok, rf.coverage, cond, numSim, methSim,
            reqScore, exact);
    }

    private static ReqFit existingFit(double numSim) {
        ReqFit rf = new ReqFit();
        rf.ok = true;
        rf.coverage = 1.0;
        rf.frac = 1.0;
        return rf;
    }

    private static double clamp(double x) {
        if (!Double.isFinite(x)) return 0.0;
        return Math.max(0.0, Math.min(1.0, x));
    }

    private static final class Classified {
        String name, country, family, kind;
        double score;
        boolean ambiguous, exactKnown;
        Candidate best;
        Candidate second;
    }

    // A heat token alone does not cook ingredients added afterwards. Compare
    // fractions so split additions and changes in serving size remain valid.
    private static boolean heatCompatible(Parsed q, Parsed recipe) {
        for (var entry : recipe.hot.entrySet()) {
            String key = entry.getKey();
            Double grams = q.amounts.get(key);
            if (grams == null) continue;
            double fraction = entry.getValue() / recipe.amounts.get(key);
            if (q.hot.getOrDefault(key, 0.0) < grams * fraction * .8) return false;
        }
        return true;
    }

    private static Classified classify(Parsed q, boolean assessMode) {
        // Fast path: exact script (or uniformly scaled script) matches ingredients and methods.
        Candidate exactCand = null;
        int exactCount = 0;
        Set<String> qCore = coreFacts(q);
        for (Entry e : Catalog.ENTRIES) {
            if (!ratioMatch(q.rawIdVec, e.sig.rawIdVec)) continue;
            if (!assessMode && !heatCompatible(q, e.sig)) continue;
            boolean methOk = methodsMatch(q, e.methodSet, assessMode)
                || (assessMode && coreCompatible(qCore, e.core));
            if (!methOk) continue;
            boolean reqOk = e.existing || assessMode || requiredFit(q, e).ok;
            if (!reqOk) continue;
            exactCount++;
            if (exactCand == null) {
                exactCand = new Candidate(e, 1.0, true, true, true, 1.0, 1.0, 1.0, 1.0, 1.0, true);
            }
        }
        Classified out = new Classified();
        if (exactCount == 1 && exactCand != null) {
            Menu53.Recipe r = exactCand.entry.recipe;
            out.kind = "known";
            out.name = r.name();
            out.country = r.country();
            out.family = r.family();
            out.score = 1.0;
            out.exactKnown = true;
            return out;
        }
        if (exactCount > 1) {
            out.kind = "unknown";
            out.ambiguous = true;
            out.score = 0.5;
            return out;
        }
        Candidate best = null, second = null;
        for (Entry e : Catalog.ENTRIES) {
            if (!assessMode && !heatCompatible(q, e.sig)) continue;
            Candidate c = evaluate(q, e, assessMode);
            if (c.exact) {
                exactCount++;
                if (exactCand == null) exactCand = c;
            }
            if (best == null || c.score > best.score
                || (c.score == best.score && c.entry.index < best.entry.index)) {
                second = best;
                best = c;
            } else if (second == null || c.score > second.score
                || (c.score == second.score && c.entry.index < second.entry.index)) {
                second = c;
            }
        }
        if (exactCount == 1 && exactCand != null) {
            Menu53.Recipe r = exactCand.entry.recipe;
            out.kind = "known";
            out.name = r.name();
            out.country = r.country();
            out.family = r.family();
            out.score = 1.0;
            out.exactKnown = true;
            return out;
        }
        if (exactCount > 1) {
            out.kind = "unknown";
            out.ambiguous = true;
            out.score = 0.5;
            return out;
        }
        out.best = best;
        out.second = second;
        double margin = best == null ? 0 : best.score - (second == null ? 0 : second.score);
        if (best != null && second != null && margin < 0.02
            && !best.entry.recipe.name().equals(second.entry.recipe.name())) {
            out.ambiguous = true;
        }
        if (!out.ambiguous && best != null && best.reqOk
            && (!best.entry.existing || best.numSim >= 0.85)
            && best.numSim >= 0.72 && best.methSim >= 0.75 && best.score >= 0.62) {
            Menu53.Recipe r = best.entry.recipe;
            out.kind = "variant";
            out.name = r.name() + "のアレンジ";
            out.country = r.country();
            out.family = r.family();
            out.score = Math.max(0.60, Math.min(0.95, best.score));
            return out;
        }
        out.kind = "unknown";
        out.score = best == null ? 0.0 : Math.min(0.55, Math.max(0.0, best.score * 0.60));
        return out;
    }

    // ---- unknown naming, region, family, stage, advice -----------------------------------

    private static String autoName(Parsed p, String stage, Physical ph) {
        String main = String.join("と", mainLabels(p, 2));
        String shapeLabel = SHAPE_LABELS.getOrDefault(p.shape, "");
        boolean liquid = p.liquid || p.methodSet.contains("汁気多");
        String base;
        if (!shapeLabel.isEmpty()) {
            base = main + "の" + shapeLabel;
        } else if (stage.equals("生")) {
            base = main + "の下準備";
        } else {
            String style;
            if (p.fried || p.methodSet.contains("揚げる")) style = "揚げ物";
            else if (p.steamed || p.methodSet.contains("蒸す")) style = "蒸し物";
            else if (p.baked || p.methodSet.contains("焼く")) style = "焼き物";
            else if (p.stirAny || p.methodSet.contains("攪拌") || p.methodSet.contains("炒める")) style = "炒め物";
            else if (p.heated && liquid) style = p.liquidShare >= 0.65 ? "汁物" : "煮物";
            else if (p.heated) style = "煮物";
            else if (liquid) style = "冷製スープ";
            else if (mainLabels(p, 3).size() > 1) style = "和え物";
            else style = "料理";
            base = main + "の" + style;
            String dev = DEVICE_LABELS.getOrDefault(p.device, "");
            if (!dev.isEmpty() && !p.device.equals("plate") && !p.device.equals("board")) {
                base = dev + "で作った" + base;
            }
        }
        String suffix = "";
        if (stage.equals("生") && !base.contains("生") && !base.contains("（")) {
            suffix = "（生）";
        } else if (stage.equals("調理途中") && !base.contains("調理途中") && !base.contains("（")) {
            suffix = "（調理途中）";
        } else if (stage.equals("失敗") && !base.contains("（")) {
            String lab = ph != null && (ph.maxChar >= 60 || ph.maxBurn >= 0.6) ? "焦げ過ぎ" : "失敗";
            if (!base.contains(lab)) suffix = "（" + lab + "）";
        }
        return base + suffix;
    }

    private static String inferFamily(Parsed p, String stage) {
        if (!p.shape.isEmpty()) {
            if (p.shape.equals("loaf") || p.shape.equals("pizza")) return "小麦生地";
            if (p.shape.equals("noodle")) return "麺料理";
        }
        if (stage.equals("生")) return "下準備";
        if (p.fried || p.methodSet.contains("揚げる")) return "揚げ物";
        if (p.steamed || p.methodSet.contains("蒸す")) return "蒸し物";
        if (p.baked || p.stirAny || p.methodSet.contains("焼く") || p.methodSet.contains("炒める")) return "焼き物・炒め物";
        boolean liquid = p.liquid || p.methodSet.contains("汁気多");
        if (p.heated && liquid) return p.liquidShare >= 0.65 ? "汁物" : "煮物";
        if (p.heated) return "煮物";
        if (liquid) return "冷菜";
        return mainLabels(p, 3).size() > 1 ? "和え物" : "創作料理";
    }

    private static String inferCountry(Parsed p, Classified c, boolean assessMode) {
        // Region is ancestry evidence only: unknown creations must not guess a country from ingredients.
        return "不明";
    }

    // ---- physical state ------------------------------------------------------------------

    private static final class Physical {
        boolean present, hasMass;
        double maxTemp = Double.NEGATIVE_INFINITY, temp = Double.NaN;
        double minDen = Double.NaN, minGel = Double.NaN, maxChar, maxBurn, maxBrown, maxSoft;
        double hotSeconds, frySeconds;
        String device = "";
        final Set<String> products = new HashSet<>();
    }

    private static Physical inspect(Forge24.Engine e) {
        Physical ph = new Physical();
        if (e == null) return ph;
        ph.present = true;
        try {
            if (e.all != null) {
                for (Forge24.Body b : e.all.values()) {
                    if (b == null || b.mass() <= 0) continue;
                    ph.hasMass = true;
                    Forge24.Cell sh = b.shell, co = b.core;
                    ph.maxTemp = Math.max(ph.maxTemp, Math.max(sh.t, Math.max(co.t, b.patch)));
                    long mass = b.mass();
                    boolean solid = b.mm > 0 && co.mass() > 0;
                    if (b.q(Forge24.P) >= 0.06 * mass) {
                        double d = solid ? Math.min(sh.den, co.den) : sh.den;
                        ph.minDen = Double.isNaN(ph.minDen) ? d : Math.min(ph.minDen, d);
                    }
                    if (b.q(Forge24.S) >= 0.06 * mass) {
                        double g;
                        if (solid && sh.q[Forge24.S] > 0 && co.q[Forge24.S] > 0) g = Math.min(sh.gel, co.gel);
                        else if (solid && co.q[Forge24.S] > 0 && sh.q[Forge24.S] == 0) g = co.gel;
                        else g = sh.gel;
                        ph.minGel = Double.isNaN(ph.minGel) ? g : Math.min(ph.minGel, g);
                    }
                    ph.maxChar = Math.max(ph.maxChar, b.charred);
                    ph.maxBurn = Math.max(ph.maxBurn, Math.max(sh.burn, co.burn));
                    ph.maxBrown = Math.max(ph.maxBrown, Math.max(sh.brown, co.brown));
                    ph.maxSoft = Math.max(ph.maxSoft, Math.max(sh.soft, co.soft));
                    ph.hotSeconds = Math.max(ph.hotSeconds, b.hotSeconds);
                    ph.frySeconds = Math.max(ph.frySeconds, b.frySeconds);
                    if (b.product != null && !b.product.isEmpty()) ph.products.add(b.product);
                }
            }
            if (e.device != null) {
                ph.temp = e.device.temp;
                ph.maxTemp = Math.max(ph.maxTemp, e.device.temp);
            }
            if (e.station != null) ph.device = e.station.device == null ? "" : e.station.device;
        } catch (RuntimeException ignored) {
            // Defensive only: engine is package-private and stable; keep script evidence on failure.
        }
        return ph;
    }

    private static void applyGrams(Parsed p, Map<String, Double> grams) {
        if (grams == null || grams.isEmpty()) return;
        Map<String, Double> next = new LinkedHashMap<>();
        for (Map.Entry<String, Double> e : grams.entrySet()) {
            String k = e.getKey();
            double g = e.getValue() == null ? 0 : e.getValue();
            if (k != null && !k.isEmpty() && g > 0 && Double.isFinite(g)) next.put(k, g);
        }
        if (next.isEmpty()) return;
        for (Map.Entry<String, Double> e : next.entrySet()) {
            String k = e.getKey();
            double old = p.amounts.getOrDefault(k, 0.0);
            double g = e.getValue();
            if (old > 0) {
                double factor = g / old;
                if (p.hot.containsKey(k)) p.hot.put(k, p.hot.get(k) * factor);
                if (p.stirred.containsKey(k)) p.stirred.put(k, p.stirred.get(k) * factor);
                if (p.wet.containsKey(k)) p.wet.put(k, p.wet.get(k) * factor);
                if (p.dry.containsKey(k)) p.dry.put(k, p.dry.get(k) * factor);
            } else {
                if (p.heated) p.hot.put(k, g);
                if (p.stirAny) p.stirred.put(k, g);
                if (anyExposed(p, p.wet)) p.wet.put(k, g);
                if (anyExposed(p, p.dry)) p.dry.put(k, g);
            }
        }
        p.amounts.clear();
        p.amounts.putAll(next);
        finalizeDerived(p);
        p.rawIdVec = p.idVec;
        p.rawRoleVec = p.roleVec;
    }

    private static void enrichFromPhysical(Parsed p, Physical ph) {
        if (!ph.present) return;
        if (ph.maxTemp >= 60 || ph.hotSeconds > 0) {
            p.heated = true;
            p.seenHeat = true;
            p.maxTemp = Math.max(p.maxTemp, ph.maxTemp);
        }
        if (ph.maxTemp >= 125) p.high = true;
        if (ph.device.equals("fryer") || ph.frySeconds > 0) p.fried = true;
        if (ph.device.equals("steamer")) p.steamed = true;
        if (ph.device.equals("oven")) p.baked = true;
        if (ph.maxBrown > 0) p.baked = true;
        if (!ph.device.isEmpty() && p.device.isEmpty()) p.device = ph.device;
        if (p.heated) {
            for (Map.Entry<String, Double> e : p.amounts.entrySet()) {
                String k = e.getKey();
                double g = e.getValue();
                if (p.hot.getOrDefault(k, 0.0) <= 0) p.hot.put(k, g);
            }
        }
    }

    private static boolean hasRawRisk(Parsed p) {
        for (String k : p.amounts.keySet()) {
            String role = roleOf(k);
            if (role.equals("beef") || role.equals("pork") || role.equals("chicken")
                || role.equals("fish") || role.equals("mince") || role.equals("egg")
                || role.equals("grain") || role.equals("flour") || role.equals("noodle")
                || role.equals("pasta")) return true;
        }
        return false;
    }

    private static String stageFor(Parsed p, Physical ph, Classified c, boolean assessMode) {
        boolean heated = p.heated || p.methodSet.contains("加熱");
        boolean raw = false;
        if (ph != null && ph.present && ph.hasMass) {
            boolean protein = amountOf(p, "beef") + amountOf(p, "pork") + amountOf(p, "chicken")
                + amountOf(p, "fish") + amountOf(p, "mince") + amountOf(p, "egg") > 0;
            boolean starch = amountOf(p, "grain") + amountOf(p, "noodle") + amountOf(p, "pasta")
                + amountOf(p, "flour") > 0;
            if (protein && !Double.isNaN(ph.minDen) && ph.minDen < 0.5) raw = true;
            if (!raw && protein && !heated && ph.hotSeconds <= 0 && ph.maxTemp < 60) raw = true;
            if (!raw && !protein && starch && !Double.isNaN(ph.minGel) && ph.minGel < 0.5
                && !(heated && (amountOf(p, "grain") + amountOf(p, "rice") > 0))) raw = true;
            if (!raw && !protein && starch && !heated && ph.hotSeconds <= 0
                && (Double.isNaN(ph.minGel) || ph.minGel < 0.5)) raw = true;
            if (raw) return "生";
            if (ph.maxChar >= 60 || ph.maxBurn >= 0.6) return "失敗";
            if (c.kind.equals("known") || c.kind.equals("variant")) {
                if (p.served) return "完成";
                return "調理途中";
            }
            if (!p.served && assessMode) return "調理途中";
            return "完成";
        }
        if (c.kind.equals("known") || c.kind.equals("variant")) {
            if (!p.served) return "調理途中";
            return "完成";
        }
        if (!heated && hasRawRisk(p)) return "生";
        if (!p.served) return "調理途中";
        return "完成";
    }

    private static List<String> adviceFor(Parsed p, Physical ph, Classified c, String stage) {
        List<String> out = new ArrayList<>();
        java.util.function.Consumer<String> note = s -> {
            if (s != null && !s.isEmpty() && !out.contains(s)) out.add(s);
        };
        boolean starch = amountOf(p, "grain") + amountOf(p, "noodle") + amountOf(p, "pasta")
            + amountOf(p, "flour") + amountOf(p, "rice") > 0;
        boolean protein = amountOf(p, "beef") + amountOf(p, "pork") + amountOf(p, "chicken")
            + amountOf(p, "fish") + amountOf(p, "mince") + amountOf(p, "egg") > 0;
        if (stage.equals("生")) {
            if (starch && !protein) {
                note.accept("米・麺・生地は十分に吸水させ、たっぷりの湯で中心まで糊化させてください。");
            } else {
                note.accept("中心まで火が通っていません。加熱時間を延ばすか、食材を薄く切ってください。");
            }
        }
        if (ph != null && ph.present && (ph.maxChar >= 60 || ph.maxBurn >= 0.6)) {
            note.accept("焦げを防ぐため、火力を下げて加熱時間を短くしてください。");
        }
        if (c.ambiguous) {
            note.accept("複数の料理に近い仕上がりです。具材や調味料を絞ると料理名が定まりやすくなります。");
        }
        if (stage.equals("調理途中")) {
            note.accept("加熱や混ぜる工程を最後まで進め、中心まで火が通るように仕上げてください。");
        }
        if (c.kind.equals("unknown") && !c.ambiguous) {
            note.accept("材料の比率や工程が既存の料理型と完全には一致しません。味付けや加熱方法を変えると料理名が定まりやすくなります。");
        }
        if (c.kind.equals("variant")) {
            note.accept("代用した材料でも風味が近づくよう、だしや香辛料で味を補ってください。");
        }
        if (out.isEmpty()) {
            note.accept("盛り付けを整えて提供してください。");
        }
        return out;
    }

    // ---- product recognition for live sessions -------------------------------------------

    private static boolean hasKeyOrRole(Parsed p, String keyOrRole) {
        return amountKeyOrRole(p, keyOrRole) > 0;
    }

    private static boolean hasProduct(Parsed p, Physical ph, String product) {
        if (ph != null && ph.products.contains(product)) return true;
        return p.methodSet.contains("process:" + product) || p.methodSet.contains(product);
    }

    private static Classified productRule(Parsed p, Physical ph) {
        boolean fried = p.fried || p.methodSet.contains("揚げる") || (ph != null && (ph.frySeconds > 0 || ph.device.equals("fryer")));
        boolean wet = p.heated && (p.liquid || p.boil || anyExposed(p, p.wet) || p.methodSet.contains("煮る") || p.methodSet.contains("煮込む"));
        boolean crumb = hasKeyOrRole(p, "crumb") || p.methodSet.contains("coat:jp01079") || p.methodSet.contains("coat:crumb");
        boolean batter = p.methodSet.contains("coatfrom:batter") || hasProduct(p, ph, "batter") || p.methodSet.contains("process:batter");
        boolean wrapper = hasProduct(p, ph, "wrapper") || p.methodSet.contains("process:wrapper") || p.methodSet.contains("coatfrom:wrapper");
        boolean pork = hasKeyOrRole(p, "pork");
        boolean rice = hasKeyOrRole(p, "rice") || hasKeyOrRole(p, "grain");
        boolean curry = hasKeyOrRole(p, "curryRoux") || hasKeyOrRole(p, "jp17051");
        boolean noodle = hasKeyOrRole(p, "noodle") || hasKeyOrRole(p, "pasta");
        Classified out = new Classified();
        if (crumb && pork && fried) {
            if (rice && curry && wet) {
                out.name = "カツカレー";
                out.country = "日本";
                out.family = "カレー";
            } else if (rice && hasKeyOrRole(p, "soy") && hasKeyOrRole(p, "onion")
                && hasKeyOrRole(p, "egg") && wet) {
                out.name = "カツ丼";
                out.country = "日本";
                out.family = "丼物";
            } else {
                out.name = "とんかつ";
                out.country = "日本";
                out.family = "揚げ物";
            }
            out.kind = "known";
            out.score = 0.95;
            return out;
        }
        if (batter && fried) {
            out.name = "天ぷら";
            out.country = "日本";
            out.family = "揚げ物";
            out.kind = "known";
            out.score = 0.95;
            return out;
        }
        if (curry && wet) {
            if (rice) {
                out.name = "カレーライス";
                out.country = "日本";
                out.family = "米料理";
            } else if (noodle) {
                out.name = "カレーうどん";
                out.country = "日本";
                out.family = "麺料理";
            } else {
                out.name = "カレー";
                out.country = "日本";
                out.family = "カレー";
            }
            out.kind = "known";
            out.score = 0.95;
            return out;
        }
        if (wrapper && hasKeyOrRole(p, "mince") && (p.boil || wet || fried)) {
            out.name = fried ? "焼き餃子" : "水餃子";
            out.country = "中華";
            out.family = "点心";
            out.kind = "known";
            out.score = 0.95;
            return out;
        }
        if (p.assembly.equals("patty") && hasKeyOrRole(p, "mince") && hasKeyOrRole(p, "onion")
            && (p.baked || p.fried || p.stirAny)) {
            out.name = "ハンバーグ";
            out.country = "日本";
            out.family = "焼き物・炒め物";
            out.kind = "known";
            out.score = 0.95;
            return out;
        }
        return null;
    }

    // ---- public API ----------------------------------------------------------------------

    public static Result identify(String script) {
        if(script!=null&&script.lines().anyMatch(s->s.split("#",2)[0].strip().equals("plate"))){
            try{return CurryModel.script(script.lines().toList(),false).dish();}
            catch(RuntimeException e){throw e;}
            catch(Exception e){throw new IllegalArgumentException("Invalid plate script",e);}
        }
        Parsed q = parse(script);
        Classified c = classify(q, false);
        String stage = stageFor(q, null, c, false);
        if (c.kind.equals("unknown")) {
            c.name = autoName(q, stage, null);
            c.family = inferFamily(q, stage);
            c.country = inferCountry(q, c, false);
        }
        List<String> advice = adviceFor(q, null, c, stage);
        return new Result(c.name, c.country, c.family, c.kind, stage, c.score, advice);
    }

    public static Result assess(Forge24.Engine e, Map<String, Double> grams, List<String> events) {
        String joined = events == null ? "" : String.join("\n", events);
        Parsed q = parse(joined);
        applyGrams(q, grams);
        Physical ph = inspect(e);
        enrichFromPhysical(q, ph);
        Classified c = classify(q, true);
        Classified product = productRule(q, ph);
        if (product != null && !c.exactKnown) {
            c = product;
        }
        String stage = stageFor(q, ph, c, true);
        if (c.kind.equals("unknown")) {
            c.name = autoName(q, stage, ph);
            c.family = inferFamily(q, stage);
            c.country = inferCountry(q, c, true);
        }
        List<String> advice = adviceFor(q, ph, c, stage);
        return new Result(c.name, c.country, c.family, c.kind, stage, c.score, advice);
    }
}
