package cooking.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Taste, aroma, texture, nutrition and player-liking assessment from the live Forge24 state.
 * Only active serving bodies are read; parked vessels are excluded. */
public final class Palate53 {
    public static final List<String> TASTE_KEYS = List.of(
        "甘味", "塩味", "酸味", "苦味", "うま味", "香辛料", "隠し味", "バランス");
    public static final List<String> AROMA_KEYS = List.of(
        "香り", "香辛料", "油の香り", "だし", "焦げ", "香ばしさ",
        "熟成", "発酵", "煮詰め", "玉ねぎ", "臭み消し");
    public static final List<String> TEXTURE_KEYS = List.of(
        "サクサク", "もちもち", "ホロホロ", "パサパサ",
        "やわらか", "歯ごたえ", "しっとり", "なめらか");
    private static final List<String> MAIN_TASTES = List.of("塩味", "酸味", "甘味", "うま味");
    private static final List<String> TASTE_ORDER = List.of(
        "塩味", "酸味", "甘味", "うま味", "苦味", "香辛料", "隠し味");
    private static final List<String> AROMA_CHEM_LABELS = List.of(
        "香味油", "飴色玉ねぎ", "臭み消し", "煮詰め", "発酵");
    private static final Map<String, String> PREF_ALIASES = prefAliases();
    private static final Set<String> HIDDEN_ROLES = Set.of(
        "cocoa", "cocoabutter", "vanilla", "caffeine", "cheese", "butter",
        "cream", "yogurt", "jam", "miso", "soy", "ketchup",
        "mayonnaise", "curryroux", "msg", "stock409");
    private static final List<String> HIDDEN_WORDS = List.of(
        "ココア", "チョコ", "カカオ", "バニラ", "コーヒー", "珈琲", "抹茶",
        "味噌", "みそ", "チーズ", "バター", "クリーム", "ジャム", "はちみつ",
        "蜂蜜", "ケチャップ", "ルウ", "だし", "ナッツ", "アーモンド", "ゴマ", "ごま");
    private static final List<String> SPICE_WORDS = List.of(
        "香辛料", "こしょう", "胡椒", "シナモン", "クローブ", "バジル", "チリ",
        "カレー粉", "スパイス", "しょうが", "生姜", "にんにく", "大蒜", "わさび",
        "山椒", "ナツメグ", "オールスパイス", "ローリエ", "タイム", "ローズマリー",
        "オレガノ", "クミン", "ターメリック", "パプリカ", "サフラン");
    private static final Set<String> SPICE_IDS = Set.of(
        "jp17063", "jp17062", "jp17067", "jp17077", "jp06238");
    private static final Map<String, String> FAILURE_LABEL = Map.of(
        "raw", "生焼け", "char", "焦げ過ぎ", "split", "分離",
        "collapse", "煮崩れ", "hydration", "吸水不足", "oily", "油っぽい");
    private static final Map<String, String[]> FOOD_META = new HashMap<>();
    private static final Map<String, String> NAMES = new HashMap<>();
    private static final Set<String> KNOWN_FOOD_KEYS = new HashSet<>();

    static {
        try {
            Forge24.initialize();
            for (String line : Forge24.data("foods.tsv")) {
                String[] p = line.split("\t", -1);
                if (p.length >= 4) {
                    FOOD_META.put(p[0], new String[]{p[1], p[2]});
                    KNOWN_FOOD_KEYS.add(p[0]);
                }
            }
            for (String line : Forge24.data("names.tsv")) {
                int tab = line.indexOf('\t');
                if (tab > 0) {
                    NAMES.put(line.substring(0, tab), line.substring(tab + 1));
                    KNOWN_FOOD_KEYS.add(line.substring(0, tab));
                }
            }
        } catch (Exception ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    private Palate53() {}

    /** Normalized 0..1 values and game estimates. Maps always contain TASTE_KEYS/AROMA_KEYS/TEXTURE_KEYS.
     * liking is 0..1 (0.5 neutral). tasteMatch is 0..1, or -1 when no taste-intensity preferences were given. */
    public record Result(
        Map<String, Double> taste,
        Map<String, Double> aroma,
        Map<String, Double> texture,
        Map<String, Double> matches,
        double kcal,
        double proteinG,
        double fatG,
        double carbsG,
        double satiety,
        double digestionMin,
        double liking,
        double tasteMatch,
        double quality,
        double freshness,
        double appearance,
        double plating,
        int deliciousness,
        double tempC,
        double massG,
        List<String> likes,
        List<String> dislikes,
        List<String> notes,
        List<String> reasons,
        List<String> warnings,
        String description
    ) {}

    private static final class Row {
        final String id, name, role, family;
        final double amountMg;
        double share;
        final double[] lib;
        final double[] tb;
        final double[] led;
        Row(String id, String name, String role, String family, double amountMg,
            double[] lib, double[] tb, double[] led) {
            this.id = id;
            this.name = name;
            this.role = role;
            this.family = family;
            this.amountMg = amountMg;
            this.lib = lib;
            this.tb = tb;
            this.led = led;
        }
        double comp(int k) {
            return lib != null && k < 7 && k < lib.length ? lib[k] : 0.0;
        }
    }

    private static final class Prefs {
        final Map<String, Double> taste = new LinkedHashMap<>();
        final Map<String, Double> palate = new LinkedHashMap<>();
    }

    private static final class Match {
        final double value;
        final Row row;
        Match(double value, Row row) {
            this.value = value;
            this.row = row;
        }
    }

    private static final class Contrib {
        final double value;
        final Row row;
        Contrib(double value, Row row) {
            this.value = value;
            this.row = row;
        }
    }

    private static Map<String, String> prefAliases() {
        Map<String, String> m = new HashMap<>();
        for (String k : List.of("sweet", "salty", "sour", "bitter", "umami", "crisp", "aroma"))
            m.put(k, k);
        m.put("甘味", "sweet");
        m.put("塩味", "salty");
        m.put("酸味", "sour");
        m.put("苦味", "bitter");
        m.put("うま味", "umami");
        m.put("うまみ", "umami");
        m.put("歯切れ", "crisp");
        m.put("香り", "aroma");
        return Collections.unmodifiableMap(m);
    }

    static void validatePreferences(Map<String,Double> values){parsePrefs(values);}
    private static Prefs parsePrefs(Map<String, Double> preferences) {
        Prefs out = new Prefs();
        if (preferences == null || preferences.isEmpty()) return out;
        for (Map.Entry<String, Double> en : preferences.entrySet()) {
            String key = en.getKey();
            Double val = en.getValue();
            if (key == null || val == null) continue;
            double v = val;
            if (!Double.isFinite(v)) throw new IllegalArgumentException("preference must be finite: " + key);
            String alias = PREF_ALIASES.get(key);
            // Food ids win when a taste label collides with an ingredient id (e.g. "sour").
            if (alias != null && !KNOWN_FOOD_KEYS.contains(key)) {
                if (v < 0 || v > 1)
                    throw new IllegalArgumentException("taste preference must be 0..1: " + key);
                out.taste.put(alias, v);
            } else {
                out.palate.put(key, Math.max(-1.0, Math.min(1.0, v)));
            }
        }
        return out;
    }

    /** Assess the active serving in {@code e}. {@code grams} is raw provenance by food id;
     * an engine origin ledger, when present, is preferred. */
    public static Result assess(Forge24.Engine e, Map<String, Double> grams, Map<String, Double> preferences) {
        return plated(e,grams,preferences,null,Map.of());
    }
    static Result plated(Forge24.Engine e,Map<String,Double> grams,Map<String,Double> preferences,Plate512.Sensory changes,Map<String,Double> portions){
        Prefs prefs = parsePrefs(preferences);
        if (e == null) return empty(prefs, "エンジンが指定されていません。");
        List<Forge24.Body> bodies = new ArrayList<>();
        if (e.all != null) {
            for (var entry : e.all.entrySet())
                if (entry.getValue()!=null && entry.getValue().mass()>0 && (portions.isEmpty()||portions.containsKey(entry.getKey())))
                    bodies.add(entry.getValue());
        }
        if (bodies.isEmpty()) return empty(prefs, "提供できる食材がありません。");

        Map<Forge24.Body,Double> weights=new IdentityHashMap<>();
        portions.forEach((token,fraction)->weights.put(e.all.get(token),fraction));
        double totalMg = 0, freshMg = 0;
        double[] comp = new double[7];
        double[] tasteSum = new double[8];
        double[] trSum = new double[5];
        double acidSum = 0, gelMass = 0, denMass = 0, softMass = 0, brownMass = 0, burnMass = 0;
        double capSum = 0, heatSum = 0;
        double maxAroma = 0, maxCharred = 0, maxToast = 0, maxHot = 0, maxFry = 0, maxBurn = 0;
        double crispW = 0, endCrispW = 0, resW = 0, springW = 0, porosityW = 0, breakdownW = 0;
        double softW = 0, lumpW = 0;
        boolean anyStructure = e.structure != null;
        for (Forge24.Body b : bodies) {
            double fraction=weights.getOrDefault(b,1.);
            double bm = b.mass()*fraction;
            totalMg += bm;
            freshMg += bm*b.freshness;
            double bodyStarch = 0, bodyGel = 0;
            for (Forge24.Cell c : new Forge24.Cell[]{b.shell, b.core}) {
                if (c == null || c.mass() == 0) continue;
                double cm = c.mass()*fraction;
                for (int k = 0; k < 7; k++) comp[k] += c.q[k]*fraction;
                for (int j = 0; j < 8; j++) tasteSum[j] += c.taste[j]*fraction;
                for (int j = 0; j < 5; j++) trSum[j] += c.tr[j]*fraction;
                acidSum += c.acid*fraction;
                bodyStarch += c.q[Forge24.S];
                bodyGel += c.q[Forge24.S] * c.gel;
                gelMass += c.q[Forge24.S] * c.gel*fraction;
                denMass += c.q[Forge24.P] * c.den*fraction;
                softMass += c.soft * cm;
                brownMass += c.brown * cm;
                burnMass += c.burn * cm;
                capSum += c.cap()*fraction;
                heatSum += c.cap() * c.t*fraction;
                maxBurn = Math.max(maxBurn, c.burn);
            }
            maxAroma = Math.max(maxAroma, b.aroma);
            maxCharred = Math.max(maxCharred, b.charred);
            maxToast = Math.max(maxToast, b.toast);
            maxHot = Math.max(maxHot, b.hotSeconds);
            maxFry = Math.max(maxFry, b.frySeconds);

            double crisp = anyStructure ? e.structure.bodyCrisp(b) : b.crisp();
            double soft = anyStructure ? Structure50.softOf(b) : bodySoft(b);
            double hard = clamp01(b.hardness());
            double tough = clamp01(b.toughness());
            double net = clamp01(b.net);
            double solidity = clamp01(b.solids());
            double bodyWater = b.q(Forge24.W) / (double)b.mass();
            double bodyWet = clamp01(bodyWater * 0.5);
            double structure = clamp01(0.5 * hard + 0.5 * tough + 0.35 * net + 0.25 * solidity);
            double res = clamp01((1 - 0.65 * soft) * (0.55 + 0.45 * structure)
                * Math.exp(-0.4 * bodyWet));
            double starchGel = bodyStarch > 0 ? bodyGel / bodyStarch : 0;
            double spring = clamp01((0.65 * starchGel + 0.35 * net) * (0.5 + 0.5 * res));
            double porosity = 0;
            double g = b.mass() * 0.001;
            double pores = b.pores();
            if (pores + g / 1.14 > 0) porosity = clamp01(pores / (pores + g / 1.14));
            double breakdown = 0;
            if (anyStructure) {
                Structure50.Part p = e.structure.parts.get(b);
                if (p != null) breakdown = clamp01(p.breakdown);
            }
            crispW += crisp * bm;
            endCrispW += crisp * (1 - 0.6 * clamp01(b.damage22)) * bm;
            resW += res * bm;
            springW += spring * bm;
            porosityW += porosity * bm;
            breakdownW += breakdown * bm;
            softW += soft * bm;
            lumpW += clamp01(b.clumps) * bm;
        }
        if (totalMg <= 0) return empty(prefs, "提供できる食材がありません。");

        double totalG = totalMg / 1000.0;
        double massG = totalG;
        double waterFrac = comp[Forge24.W] / (double) totalMg;
        double fatFrac = comp[Forge24.F] / (double) totalMg;
        double proteinFrac = comp[Forge24.P] / (double) totalMg;
        double soft = softW / totalMg;
        List<Row> rows = collectRows(bodies, grams, weights);
        boolean hasRoux = false;
        for (Row r : rows) {
            if (r.role.equalsIgnoreCase("curryroux") || r.name.contains("ルウ") || r.name.contains("カレー")) {
                hasRoux = true;
                break;
            }
        }
        double lumps = hasRoux ? lumpW / totalMg : 0.0;
        double crisp = crispW / totalMg;
        double endCrisp = endCrispW / totalMg;
        double resistance = resW / totalMg;
        double spring = springW / totalMg;
        double porosity = porosityW / totalMg;
        double breakdown = breakdownW / totalMg;
        double gelFrac = comp[Forge24.S] > 0 ? gelMass / comp[Forge24.S] : 0;
        double denFrac = comp[Forge24.P] > 0 ? denMass / comp[Forge24.P] : 0;
        double brownRaw = brownMass / totalMg;
        double burnRaw = burnMass / totalMg;
        double meanTemp = capSum > 0 ? heatSum / capSum : 20;
        double mouthTemp = Math.min(50.0, meanTemp);

        // ---- Station chemistry, oil, dashi and gear ------------------------------------
        double onion = 0, odor = 0, aromaticOil = 0, reduction = 0;
        double fermentation = 0, aging = 0, network = 0, separation = 0;
        if (e.process != null && e.station != null && e.station.name != null) {
            Process435.State st = e.process.states.get(e.station.name);
            if (st != null) {
                onion = Process435.ratio(st.onionE, st.onionM);
                odor = Process435.ratio(st.odorE, st.meatM);
                aromaticOil = Process435.ratio(st.aromE, st.oilM);
                reduction = Forge24.clamp01(st.reduction);
                fermentation = Process435.ratio(st.fermE, st.fermM);
                aging = Process435.ratio(st.ageE, st.ageM);
                network = Process435.ratio(st.netE, st.flourM);
                separation = Forge24.clamp01(st.separation);
            }
        }
        for (Forge24.Body b : bodies)
            if (b.q(Forge24.S) > 0 || network > 0) network = Math.max(network, clamp01(b.net));

        double oilOx = 0, oilAroma = 0, stockUmami = 0, carriedAroma = 0;
        if (e.extract != null) {
            if(portions.isEmpty()||portions.containsKey("main")){
                oilOx = e.extract.oxidation();
                oilAroma = e.extract.aroma();
                stockUmami = e.extract.umami()*portions.getOrDefault("main",1.);
            }
            for (Forge24.Body b : bodies) {
                Extract43.State s = e.extract.states.get(b);
                if (s != null && s.ar > carriedAroma) carriedAroma = s.ar;
            }
        }
        String gearMaterial = "";
        double gearMm = Double.NaN, sticking = 0;
        Boolean gearLid = null;
        String burner = "";
        if (e.device != null) {
            if (e.device.gear != null) {
                Device435.Gear g = e.device.gear;
                gearMaterial = g.material == null ? "" : g.material;
                gearMm = g.mm;
                gearLid = g.lid;
                sticking = clamp01(g.sticking);
            }
            if (e.station != null && e.station.name != null) {
                Device435.Burner br = e.device.burners.get(e.station.name);
                if (br != null && br.method() != null) burner = br.method();
            }
        }
        String device = e.station == null || e.station.device == null ? "" : e.station.device;
        String shape = "";
        if (e.process != null && e.station != null && e.station.name != null) {
            Process435.State st = e.process.states.get(e.station.name);
            if (st != null && st.shape != null) shape = st.shape;
        }

        boolean craftPresent = false;
        double adhesionSum = 0, adhesionWeight = 0, shedMg = 0, oilMg = 0, exudedMg = 0;
        List<String> fibers = new ArrayList<>();
        if (e.craft != null) {
            for (Forge24.Body b : bodies) {
                Craft43.State cs = e.craft.states.get(b);
                if (cs == null) continue;
                boolean meaningful = !cs.layers.isEmpty() || cs.adhesion > 0 || cs.shedMg > 0
                    || cs.oilMg > 0 || cs.exudedMg > 0 || cs.saltRubMg > 0
                    || (cs.fiber != null && !cs.fiber.isEmpty() && !cs.fiber.equals("none"));
                for (long x : cs.coatQ) meaningful |= x > 0;
                if (!meaningful) continue;
                craftPresent = true;
                String f = cs.fiber == null ? "" : cs.fiber.toLowerCase(Locale.ROOT);
                String dir = f.equals("across") ? "繊維を断つ" : f.equals("along") ? "繊維に沿う" : null;
                if (dir != null && !fibers.contains(dir)) fibers.add(dir);
                double fraction=weights.getOrDefault(b,1.);
                double w = b.mass()*fraction;
                adhesionWeight += w;
                adhesionSum += clamp01(cs.adhesion) * w;
                shedMg += Math.max(0, cs.shedMg)*fraction;
                oilMg += Math.max(0, cs.oilMg)*fraction;
                exudedMg += Math.max(0, cs.exudedMg)*fraction;
            }
        }
        Double adhesion = adhesionWeight > 0 ? adhesionSum / adhesionWeight : null;

        Set<String> roleFamily = new HashSet<>();
        for (Row r : rows) {
            if (!r.role.isEmpty()) roleFamily.add(r.role.toLowerCase(Locale.ROOT));
            if (!r.family.isEmpty()) roleFamily.add(r.family.toLowerCase(Locale.ROOT));
        }
        boolean starchFlag = !Collections.disjoint(roleFamily, Set.of(
            "grain", "rice", "noodle", "pasta", "flour", "wheat",
            "riceflour", "starch", "potato")) || gelFrac > .3;
        boolean proteinFlag = !Collections.disjoint(roleFamily, Set.of(
            "beef", "pork", "chicken", "fish", "mince", "egg", "yolk",
            "white", "tofu", "cheese", "milk", "yogurt", "cream")) || denFrac > .25;
        boolean fried = maxFry > 0 || device.equals("fryer") || burner.equals("fry");
        boolean baked = device.equals("oven") || burner.equals("bake") || burner.equals("sear")
            || burner.equals("grill") || maxToast > 0;
        boolean steamed = device.equals("steamer") || burner.equals("steam");
        boolean wet = burner.equals("boil") || burner.equals("simmer") || burner.equals("reduce")
            || burner.equals("steam") || waterFrac > .55;
        double dryHeat = (fried || baked) ? 1.0 : 0.0;

        // ---- Taste --------------------------------------------------------------------
        double saltPct = comp[Forge24.N] * 100.0 / totalMg;
        double maltoseMg100 = tasteSum[5] * 100000.0 / totalMg;
        double sucrosePct = trSum[1] * 100.0 / totalMg;
        double glucoseMg100 = tasteSum[3] * 100000.0 / totalMg;
        double fructoseMg100 = tasteSum[4] * 100000.0 / totalMg;
        double gluMg100 = tasteSum[0] * 100000.0 / totalMg;
        double impMg100 = tasteSum[1] * 100000.0 / totalMg;
        double gmpMg100 = tasteSum[2] * 100000.0 / totalMg;
        double eucG100 = gluMg100 / 1000.0 * (1.0 + 1.218 * (impMg100 + 2.3 * gmpMg100));
        double addedMsgG100 = trSum[0] * 100.0 / totalMg;
        double saltRaw = saltPct / 1.17;
        double sweetRaw = .35 * maltoseMg100 / 6846.0
            + (1000.0 * sucrosePct + .7 * glucoseMg100 + 1.2 * fructoseMg100) / 6846.0;
        double umamiRaw = (eucG100 + addedMsgG100) / .112;
        double lactic = acidSum * 100000.0 / totalMg * .97;
        double citricMg100 = trSum[3] * 100000.0 / totalMg;
        double malicMg100 = tasteSum[7] * 100000.0 / totalMg;
        double succinicMg100 = tasteSum[6] * 100000.0 / totalMg;
        double sourRaw = (citricMg100 + malicMg100 + .5 * succinicMg100 + lactic) / 57.6;
        double burnSignal = clamp01(Math.max(Math.max(maxCharred / 60.0, burnRaw), maxBurn));
        double caffeineMg100 = trSum[4] * 100000.0 / totalMg;
        double bitterRaw = caffeineMg100 / 38.8 + 0.5 * burnSignal;

        sweetRaw *= 1 - .35 * Math.min(1, Math.max(0, (30 - mouthTemp) / 25.0));
        if(changes!=null){
            double warmth=clamp01((mouthTemp-5)/35);
            umamiRaw*=.70+.30*warmth;
            bitterRaw*=1.10-.10*warmth;
            saltRaw*=1.08-.08*warmth;
        }
        double s = sweetRaw / (1 + sweetRaw);
        double n = saltRaw / (1 + saltRaw);
        double a = sourRaw / (1 + sourRaw);
        double bt = bitterRaw / (1 + bitterRaw);
        double u = umamiRaw / (1 + umamiRaw);
        double lSweet = s / (1 + .3 * a + .2 * bt);
        double lSalty = n / (1 + .2 * s);
        double lSour = a / (1 + .4 * s);
        double lBitter = bt / (1 + .4 * s + .2 * n);
        double lUmami = u + .2 * n * u * (1 - u);
        if(changes!=null){
            lSweet=clamp01(lSweet+.24*changes.ripe());
            lSalty=clamp01(lSalty*(1+.25*changes.penetration()));
            lUmami=clamp01(lUmami+.10*changes.compound());
            lSour=clamp01(lSour-.13*changes.ripe());
            lBitter=clamp01(lBitter+changes.burnt()*.65+.24*changes.oxidation());
            aging=Math.max(aging,changes.mature());
            lUmami=clamp01(lUmami+.14*changes.roasted()+.07*changes.soaked()+.15*changes.mature());
        }

        // ---- Spice, hidden, aroma, balance ---------------------------------------------
        double spiceRaw = 0, hiddenRaw = 0;
        for (Row r : rows) {
            double sp = spiceStrength(r);
            if (sp > 0 && r.share > 0) spiceRaw += sp * r.share / (r.share + .01);
            double hd = hiddenStrength(r);
            if (hd > 0 && r.share > 0) hiddenRaw += hd * r.share / (r.share + .02);
        }
        if (rows.isEmpty()) {
            double notesG = 0;
            for (Forge24.Body b : bodies)
                for (int j = 3; j <= 6; j++) notesG += Math.max(0, b.notes[j]);
            double sh = notesG / Math.max(.001, totalG);
            if (sh > 0) spiceRaw = Math.min(1, sh * 5.0);
        }
        double oilAromaMix = Math.max(oilAroma, carriedAroma);
        double spiceBase = clamp01(spiceRaw + .25 * aromaticOil);
        double dashi = stockUmami > 0 ? stockUmami / (stockUmami + 200.0) : 0;
        double toast = clamp01(Math.max(maxToast / 60.0, brownRaw / 20.0));
        if(changes!=null)toast=Math.max(toast,changes.roasted());
        double aromaOverall = clamp01(.40 * maxAroma + .25 * spiceBase + .20 * oilAromaMix
            + .10 * aromaticOil + .15 * dashi + .15 * aging + .10 * fermentation
            + .10 * reduction + .10 * onion + .20 * burnSignal + .10 * toast);
        if(changes!=null){
            aromaOverall=clamp01(aromaOverall*(1-.55*changes.volatility())+.62*changes.aroma());
            aromaOverall*=.65+.35*clamp01((meanTemp-5)/50);
            spiceBase=clamp01(spiceBase+.6*changes.pungency());
        }
        double spice = clamp01(spiceBase + ((spiceRaw > 0 || aromaticOil > 0) ? .15 * aromaOverall : 0));
        double hidden = clamp01(hiddenRaw + .15 * aging + .08 * fermentation
            + .06 * reduction + .04 * onion);
        double balance = balance(lSalty, lSour, lSweet, lUmami, lBitter, lumps, separation);

        Map<String, Double> taste = new LinkedHashMap<>();
        taste.put("甘味", r3(lSweet));
        taste.put("塩味", r3(lSalty));
        taste.put("酸味", r3(lSour));
        taste.put("苦味", r3(lBitter));
        taste.put("うま味", r3(lUmami));
        taste.put("香辛料", r3(spice));
        taste.put("隠し味", r3(hidden));
        taste.put("バランス", r3(balance));

        Map<String, Double> aroma = new LinkedHashMap<>();
        aroma.put("香り", r3(aromaOverall));
        aroma.put("香辛料", r3(spice));
        aroma.put("油の香り", r3(Math.max(oilAromaMix, aromaticOil)));
        aroma.put("だし", r3(dashi));
        aroma.put("焦げ", r3(changes==null?burnSignal:Math.max(burnSignal,changes.burnt())));
        aroma.put("香ばしさ", r3(toast));
        aroma.put("熟成", r3(aging));
        aroma.put("発酵", r3(fermentation));
        aroma.put("煮詰め", r3(reduction));
        aroma.put("玉ねぎ", r3(onion));
        aroma.put("臭み消し", r3(odor));

        // ---- Texture ------------------------------------------------------------------
        double dry = clamp01((.45 - waterFrac) / .35);
        double moist = clamp01((waterFrac - .25) / .45);
        double juiceG = 6.2 * clamp01(waterFrac);
        double juiceSat = clamp01(juiceG / (juiceG + .4));
        double solidFactor = 1.0;
        double crispy = clamp01(.8 * crisp + .15 * Math.max(0, crisp - endCrisp)
            + .05 * Math.min(1, (brownRaw / 20.0 + dryHeat) / 2.0)) * solidFactor;
        double chewy = (starchFlag || spring > .08 || network > .05)
            ? clamp01((.5 * spring + .25 * resistance + .25 * network) * (.5 + .5 * gelFrac)
                + .15 * Math.min(spring, gelFrac)) * solidFactor
            : 0;
        double flaky = clamp01(.55 * soft + .25 * denFrac
            + .2 * (1 - spring) * Math.max(0, 1 - resistance) + .15 * aging)
            * (.5 + .5 * (proteinFlag ? 1.0 : 0.0)) * solidFactor;
        double drySignal = Math.max(dry, dryHeat * clamp01((.55 - waterFrac) / .55));
        double dryish = clamp01(.4 * drySignal + .25 * (1 - juiceSat) * Math.max(drySignal, .3)
            + .2 * Math.max(0, resistance - .5) + .15 * dryHeat - .2 * aging)
            * (.5 + .5 * solidFactor);
        double tender = clamp01(soft > 0 ? soft : .5 * (1 - resistance)) * solidFactor;
        double bite = clamp01(.5 * resistance + .3 * spring + .2 * crisp) * solidFactor;
        double juicy = clamp01(.45 * moist + .35 * juiceSat + .2 * fatFrac) * solidFactor;
        double smooth = clamp01((.6 * (1 - resistance) + .2 * (1 - spring) + .2 * (1 - porosity))
            * (1 - .8 * lumps) * (1 - .4 * separation)) * solidFactor;

        if(changes!=null){
            crispy=clamp01(crispy+.26*changes.roasted()-.35*changes.soaked()-.15*changes.loose());
            juicy=clamp01(juicy+.25*changes.soaked()+.30*changes.fat()-.55*changes.dry());
            dryish=clamp01(dryish+.6*changes.dry());
            smooth=clamp01(smooth+.34*changes.smooth());
            tender=clamp01(tender+.35*changes.soft()+.15*changes.across()+.18*changes.marinade());
            bite=clamp01(bite+.27*changes.set()-.18*changes.soft()-.15*changes.across());
            chewy=clamp01(chewy+.25*changes.strands()+.36*changes.gluten());
        }
        Map<String, Double> texture = new LinkedHashMap<>();
        texture.put("サクサク", r3(crispy));
        texture.put("もちもち", r3(chewy));
        texture.put("ホロホロ", r3(flaky));
        texture.put("パサパサ", r3(dryish));
        texture.put("やわらか", r3(tender));
        texture.put("歯ごたえ", r3(bite));
        texture.put("しっとり", r3(juicy));
        texture.put("なめらか", r3(smooth));

        // ---- Nutrition ----------------------------------------------------------------
        double proteinG = comp[Forge24.P] / 1000.0;
        double fatG = comp[Forge24.F] / 1000.0;
        double carbsG = (comp[Forge24.S] + comp[Forge24.U]) / 1000.0;
        double kcal = 4 * proteinG + 9 * fatG + 4 * carbsG;
        double satiety = clamp01(.30 * clamp01(totalG / 350.0) + .18 * clamp01(proteinG / 25.0)
            + .16 * clamp01(fatG / 20.0) + .16 * clamp01(carbsG / 60.0)
            + .10 * clamp01(1 - waterFrac) + .10 * soft);
        double digestion = clamp((45.0 + 1.2 * carbsG + 1.8 * proteinG + 4.2 * fatG + .25 * totalG)
            * (1.12 - .22 * soft), 20.0, 720.0);

        // ---- Player palate and taste-intensity preferences -----------------------------
        double prefAvg = 0;
        boolean palateMatched = false;
        List<Match> matched = new ArrayList<>();
        for (Row r : rows) {
            Double v = prefs.palate.get(r.id);
            if (v == null) v = prefs.palate.get(r.name);
            if (v != null) matched.add(new Match(Math.max(-1.0, Math.min(1.0, v)), r));
        }
        if (!matched.isEmpty()) {
            palateMatched = true;
            double totalW = 0;
            for (Match m : matched) totalW += m.row.amountMg;
            if (totalW > 0) {
                for (Match m : matched) prefAvg += m.value * m.row.amountMg / totalW;
            } else {
                for (Match m : matched) prefAvg += m.value / matched.size();
            }
            prefAvg = Math.max(-1.0, Math.min(1.0, prefAvg));
        }
        double liking = palateMatched ? r3(.5 + .5 * prefAvg) : .5;
        List<String> likes = new ArrayList<>(), dislikes = new ArrayList<>();
        if (palateMatched) {
            List<Match> byLike = new ArrayList<>(matched);
            byLike.sort(Comparator.comparingDouble((Match m) -> -m.value).thenComparing(m -> m.row.id));
            for (Match m : byLike) if (m.value >= .15) likes.add(m.row.name);
            List<Match> byDislike = new ArrayList<>(matched);
            byDislike.sort(Comparator.comparingDouble((Match m) -> m.value).thenComparing(m -> m.row.id));
            for (Match m : byDislike) if (m.value <= -.15) dislikes.add(m.row.name);
        }

        Map<String, Double> levels = new LinkedHashMap<>();
        levels.put("sweet", lSweet);
        levels.put("salty", lSalty);
        levels.put("sour", lSour);
        levels.put("bitter", lBitter);
        levels.put("umami", lUmami);
        levels.put("crisp", crisp);
        levels.put("aroma", aromaOverall);
        Map<String, Double> matches = new LinkedHashMap<>();
        for (Map.Entry<String, Double> en : prefs.taste.entrySet()) {
            Double lv = levels.get(en.getKey());
            if (lv != null) matches.put(en.getKey(), r3(1 - Math.abs(lv - en.getValue())));
        }
        double tasteMatch = -1.0;
        if (!matches.isEmpty()) {
            double sum = 0;
            for (double v : matches.values()) sum += v;
            tasteMatch = r3(sum / matches.size());
        }

        // ---- Failures, quality, appearance and score -----------------------------------
        Map<String, String> failures = new LinkedHashMap<>();
        if (proteinFrac > .10 && denFrac < .15 && (maxHot > 0 || meanTemp > 60)) failures.put("raw", FAILURE_LABEL.get("raw"));
        if (maxCharred >= 60 || maxBurn >= 1.0 || burnRaw >= 1.0) failures.put("char", FAILURE_LABEL.get("char"));
        if (separation >= .35) failures.put("split", FAILURE_LABEL.get("split"));
        if (breakdown >= .65 && soft >= .65) failures.put("collapse", FAILURE_LABEL.get("collapse"));
        if (waterFrac < .08 && (starchFlag || proteinFlag) && dryish > .35) failures.put("hydration", FAILURE_LABEL.get("hydration"));
        double oilFrac = craftPresent ? oilMg / Math.max(1.0, totalMg) : 0;
        if (oilFrac > .05) failures.put("oily", FAILURE_LABEL.get("oily"));

        double quality = .5;
        double freshness = clamp01(freshMg/totalMg);
        if(changes!=null)freshness*=1-changes.stale();
        double plating = device.equals("plate") ? .62 : .5;
        double appearance = appearance(brownRaw / 20.0, maxCharred, separation, sticking, oilOx,
            oilAroma, adhesion, shedMg, exudedMg, oilMg, totalMg, shape, failures, plating);

        double[] mainVals = {lSalty, lSour, lSweet, lUmami};
        double peak = Math.max(Math.max(Math.max(lSalty, lSour), Math.max(lSweet, lUmami)), lBitter);
        double tasteMod = clamp01(1 - 1.1 * Math.abs(peak - .45)
            - .8 * Math.max(0, lSalty - .55) - .6 * Math.max(0, lSour - .55)
            - .6 * Math.max(0, lBitter - .35));
        double texAppeal = clamp01(.35 * Math.max(crispy, bite)
            + .25 * Math.max(Math.max(chewy, flaky), tender)
            + .2 * juicy + .2 * smooth - .35 * dryish - .3 * lumps - .2 * separation);
        double complexity = clamp01(.35 * spice + .35 * hidden
            + .15 * Math.min(1, rows.size() / 5.0) + .15 * aromaOverall);
        double score = 100.0 * clamp01(.45 * balance + .25 * tasteMod + .2 * texAppeal + .1 * complexity);
        double delta = 0;
        delta -= (1-freshness)*28;
        if (palateMatched) delta += prefAvg * 18;
        if(changes!=null&&tasteMatch>=0)delta+=20*(tasteMatch-.5);
        if (oilOx > 0) delta -= 10 * oilOx;
        if (oilAroma > 0) delta += 5 * oilAroma;
        if (stockUmami > 0) delta += Math.min(6, 3 * Math.log1p(stockUmami / 100.0));
        if (sticking > 0) delta -= 8 * sticking;
        if (adhesion != null) delta += 4 * (adhesion - .5);
        if (craftPresent && totalMg > 0) {
            double shed = shedMg / totalMg, exuded = exudedMg / totalMg;
            if (shed > 0) delta -= Math.min(5, 100 * shed);
            if (exuded > 0) delta -= Math.min(4, 40 * exuded);
            if (oilFrac > .05) delta -= Math.min(4, (oilFrac - .05) * 40);
        }
        score = clamp(score + delta, 0, 100);
        if (!failures.isEmpty()) score = Math.min(score, Math.max(0, 70 - 10 * failures.size()));
        int deliciousness = (int) Math.round(score);

        // ---- Text output --------------------------------------------------------------
        List<String> notes = new ArrayList<>();
        List<String> reasons = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if(changes!=null&&rows.size()>1){
            if(eucG100-gluMg100/1000>.025)reasons.add("グルタミン酸と核酸の組み合わせでうま味が増しています。");
            if(a>.25&&s>.20)reasons.add("甘味が酸味の角を和らげています。");
            if(n>.12&&u>.15)reasons.add("塩味がうま味を引き立てています。");
        }
        if (rows.isEmpty()) warnings.add("食材の由来が不明なため、栄養と好みは現在の成分から推定しました。");

        // contributions for notes
        Map<String, List<Contrib>> contributions = new LinkedHashMap<>();
        for (String k : TASTE_KEYS) contributions.put(k, new ArrayList<>());
        for (Row r : rows) {
            double salt = r.amountMg * r.comp(Forge24.N) / 100.0;
            double sugar = r.amountMg * r.comp(Forge24.U) / 100.0;
            double acid = acidContribution(r);
            double umami = umamiContribution(r);
            double bitter = r.id.equals("caffeine") ? r.amountMg : 0;
            addContribution(contributions, "塩味", salt, r);
            addContribution(contributions, "酸味", acid, r);
            addContribution(contributions, "甘味", sugar, r);
            addContribution(contributions, "うま味", umami, r);
            addContribution(contributions, "苦味", bitter, r);
            double sp = spiceStrength(r);
            if (sp > 0 && r.share > 0) addContribution(contributions, "香辛料", sp * r.share / (r.share + .01), r);
            double hd = hiddenStrength(r);
            if (hd > 0 && r.share > 0) addContribution(contributions, "隠し味", hd * r.share / (r.share + .02), r);
        }
        addContributions(notes, contributions, totalMg);
        if (!anyMainTaste(lSalty, lSour, lSweet, lUmami)) {
            notes.add("塩味・酸味・甘味・うま味はほとんど検出されず、味付けは薄めです。");
        }
        String dominant = dominantMain(lSalty, lSour, lSweet, lUmami);
        if (balance < .35) notes.add("味のバランスは" + pct(balance) + "で、" + dominant + "が強めに出ています。");
        else if (tasteValue(dominant, lSalty, lSour, lSweet, lUmami) > .05)
            notes.add("味のバランスは" + pct(balance) + "で、" + dominant + "を中心にまとまっています。");
        else notes.add("味のバランスは" + pct(balance) + "です。");
        addTextureNote(notes, texture);
        if (lumps > .05) notes.add("ルウのダマが" + pct(lumps) + "残っており、なめらかさと評価を下げています。");
        if (aging > .05) notes.add("熟成" + pct(aging) + "がうま味とやわらかさに寄与しています。");
        List<String> aromatics = new ArrayList<>();
        double[] chemVals = {aromaticOil, onion, odor, reduction, fermentation};
        for (int i = 0; i < chemVals.length; i++)
            if (chemVals[i] >= .1) aromatics.add(AROMA_CHEM_LABELS.get(i) + " " + pct(chemVals[i]));
        if (!aromatics.isEmpty()) notes.add("香り・熟成の変化：" + String.join("・", aromatics) + "。");
        if (aromaOverall > .05) notes.add("口内での香りのピークは" + String.format(Locale.ROOT, "%.2f", aromaOverall) + "です。");
        if (!failures.isEmpty()) notes.add("失敗（" + String.join("・", failures.values())
            + "）を反映し、評価の上限を超えないようにしています。");
        if (kcal > 0 || proteinG > 0 || fatG > 0 || carbsG > 0)
            notes.add("成分組成からの推定で約" + String.format(Locale.ROOT, "%.1f", kcal)
                + " kcal、たんぱく質" + String.format(Locale.ROOT, "%.1f", proteinG)
                + " g、脂質" + String.format(Locale.ROOT, "%.1f", fatG)
                + " g、炭水化物" + String.format(Locale.ROOT, "%.1f", carbsG) + " gです。");
        notes.add("満腹感の目安は" + String.format(Locale.ROOT, "%.2f", r3(satiety))
            + "、消化時間の目安は" + String.format(Locale.ROOT, "%.1f", round(digestion, 1)) + "分です（ゲーム用の推定）。");
        if (palateMatched) {
            if (!likes.isEmpty()) notes.add("好みの食材：" + String.join("・", likes.subList(0, Math.min(3, likes.size()))) + "。");
            if (!dislikes.isEmpty()) notes.add("苦手な食材：" + String.join("・", dislikes.subList(0, Math.min(3, dislikes.size()))) + "。");
            if (likes.isEmpty() && dislikes.isEmpty())
                notes.add("好みとの一致度は" + String.format(Locale.ROOT, "%.2f", liking) + "です。");
        } else if (!prefs.palate.isEmpty()) {
            notes.add("指定された好みに一致する提供食材はありませんでした。");
        }
        if (freshness < .5) warnings.add("保存で鮮度が低下しました。次は早めに冷やしましょう。");
        if (freshness < .999)
            notes.add("品質の平均は" + String.format(Locale.ROOT, "%.2f", quality)
                + "、保存後の鮮度は" + String.format(Locale.ROOT, "%.2f", freshness) + "です。");
        addAppearanceNotes(notes, brownRaw / 20.0, maxCharred, separation, sticking, oilOx, oilAroma,
            adhesion, craftPresent, shedMg, exudedMg, oilMg, fibers, gearMaterial, gearMm, gearLid, stockUmami);

        reasons.add("相対値が最大の味は" + strongestLabel(lSweet, lSalty, lSour, lBitter, lUmami)
            + "（" + String.format(Locale.ROOT, "%.2f", strongestValue(lSweet, lSalty, lSour, lBitter, lUmami)) + "）です。");
        if (tasteMatch >= 0) reasons.add("好みとの一致度は" + pct(tasteMatch) + "です。");
        if (palateMatched) reasons.add("プレイヤーの好みを反映しました。");
        reasons.add("提供温度は" + String.format(Locale.ROOT, "%.1f", round(meanTemp, 1)) + "℃です。");

        String description = description(rows, taste, texture, lumps, aging, spice,
            Math.max(oilAromaMix, aromaticOil), failures);
        return new Result(unmodifiable(taste), unmodifiable(aroma), unmodifiable(texture),
            unmodifiable(matches), round(kcal, 1), round(proteinG, 1), round(fatG, 1),
            round(carbsG, 1), r3(satiety), round(digestion, 1), liking, tasteMatch,
            r3(quality), r3(freshness), r3(appearance), r3(plating), deliciousness,
            round(meanTemp, 1), round(massG, 3), List.copyOf(likes), List.copyOf(dislikes),
            List.copyOf(notes), List.copyOf(reasons), List.copyOf(warnings), description);
    }

    private static List<Row> collectRows(List<Forge24.Body> bodies, Map<String, Double> grams,Map<Forge24.Body,Double> weights) {
        Map<String, double[]> ledger = new LinkedHashMap<>();
        for (Forge24.Body b : bodies) {
            for (Forge24.Cell c : new Forge24.Cell[]{b.shell, b.core}) {
                if (c == null || c.origin == null || c.origin.rows == null) continue;
                for (Map.Entry<String, double[]> en : c.origin.rows.entrySet()) {
                    String key = en.getKey();
                    int at = key == null ? -1 : key.lastIndexOf('@');
                    String id = at >= 0 && at + 1 < key.length() ? key.substring(at + 1) : key;
                    if (id == null || id.isEmpty()) continue;
                    double[] a = en.getValue();
                    double[] dst = ledger.computeIfAbsent(id, k -> new double[10]);
                    double fraction=weights.getOrDefault(b,1.);
                    for (int k = 0; k < 10 && k < a.length; k++) dst[k] += a[k]*fraction;
                }
            }
        }
        Map<String, Double> amounts = new LinkedHashMap<>();
        if (!ledger.isEmpty()) {
            for (Map.Entry<String, double[]> en : ledger.entrySet()) {
                double sum = 0;
                for (int k = 0; k < 7; k++) sum += Math.max(0, en.getValue()[k]);
                if (sum > 0) amounts.put(en.getKey(), sum);
            }
        }
        if (amounts.isEmpty() && grams != null) {
            for (Map.Entry<String, Double> en : grams.entrySet()) {
                if (en.getKey() == null || en.getValue() == null) continue;
                double g = en.getValue();
                if (Double.isFinite(g) && g > 0) amounts.merge(en.getKey(), g * 1000.0, Double::sum);
            }
        }
        List<Row> rows = new ArrayList<>();
        double total = 0;
        for (Map.Entry<String, Double> en : amounts.entrySet()) {
            String id = en.getKey();
            String[] meta = FOOD_META.getOrDefault(id, new String[]{"", ""});
            String name = NAMES.getOrDefault(id, id);
            double[] lib = Forge24.library.get(id);
            double[] tb = Forge24.tasteDB.get(id);
            double[] led = ledger.get(id);
            Row r = new Row(id, name, meta[1], meta[0], en.getValue(), lib, tb, led);
            rows.add(r);
            total += r.amountMg;
        }
        rows.sort(Comparator.comparingDouble((Row r) -> -r.amountMg).thenComparing(r -> r.id));
        for (Row r : rows) r.share = total > 0 ? r.amountMg / total : 0;
        return rows;
    }

    private static double bodySoft(Forge24.Body b) {
        long m = b.mass();
        if (m <= 0) return 0;
        return (b.shell.soft * b.shell.mass() + b.core.soft * b.core.mass()) / m;
    }

    private static double spiceStrength(Row r) {
        if (SPICE_IDS.contains(r.id)) return 1.0;
        String text = r.name + " " + r.id;
        for (String w : SPICE_WORDS) if (text.contains(w)) return .8;
        return 0;
    }

    private static double hiddenStrength(Row r) {
        String role = r.role.toLowerCase(Locale.ROOT);
        String family = r.family.toLowerCase(Locale.ROOT);
        if (HIDDEN_ROLES.contains(role) || r.id.equals("vanilla"))
            return role.equals("cocoa") || role.equals("cocoabutter") || role.equals("vanilla")
                || role.equals("caffeine") ? 1.0 : .75;
        if (family.equals("confectionery") || family.equals("beverage")) return .8;
        String text = r.name + " " + r.id;
        for (String w : HIDDEN_WORDS) if (text.contains(w)) return .7;
        return 0;
    }

    private static double acidContribution(Row r) {
        double other = r.comp(Forge24.R);
        double lactic = r.lib != null && r.lib.length > 11 ? r.lib[11] * other * 1000.0 : 0;
        double citric = r.lib != null && r.lib.length > 14 ? r.lib[14] * other * 1000.0 : 0;
        double malic = r.tb != null && r.tb.length > 7 ? r.tb[7] * 100000.0 : 0;
        double succinic = r.tb != null && r.tb.length > 6 ? r.tb[6] * 100000.0 : 0;
        return r.amountMg * (lactic + citric + malic + succinic) / 100000.0;
    }

    private static double umamiContribution(Row r) {
        double umami = 0;
        if (r.led != null) {
            umami += Math.max(0, r.led[7]) + Math.max(0, r.led[8]) + Math.max(0, r.led[9]);
        } else if (r.tb != null) {
            double g = r.tb.length > 0 ? r.tb[0] : 0;
            double i = r.tb.length > 1 ? r.tb[1] : 0;
            double m = r.tb.length > 2 ? r.tb[2] : 0;
            umami += r.amountMg * (g + i + m);
        }
        if (r.id.equals("msg")) umami += r.amountMg;
        return umami;
    }

    private static void addContribution(Map<String, List<Contrib>> map, String label, double value, Row row) {
        if (value > 0) {
            List<Contrib> list = map.get(label);
            if (list != null) list.add(new Contrib(value, row));
        }
    }

    private static void addContributions(List<String> notes, Map<String, List<Contrib>> contributions,
                                         double totalMg) {
        for (String label : TASTE_ORDER) {
            List<Contrib> list = contributions.get(label);
            if (list == null || list.isEmpty()) continue;
            list.sort((x, y) -> {
                int c = Double.compare(y.value, x.value);
                return c != 0 ? c : x.row.id.compareTo(y.row.id);
            });
            double threshold = label.equals("香辛料") || label.equals("隠し味") ? .01 : 0.0;
            if (list.get(0).value <= threshold) continue;
            Row top = list.get(0).row;
            double share = totalMg > 0 ? top.amountMg / totalMg : 0;
            StringBuilder sb = new StringBuilder();
            sb.append(label).append("は").append(top.name).append("（").append(fmtAmount(top.amountMg))
                .append("、全体の").append(pct1(share)).append("）が主な由来です。");
            if (list.size() > 1 && list.get(1).value >= list.get(0).value * .25) {
                Row second = list.get(1).row;
                sb.append("ほかに").append(second.name).append("（").append(fmtAmount(second.amountMg))
                    .append("）も寄与しています。");
            }
            notes.add(sb.toString());
        }
    }

    private static boolean anyMainTaste(double salty, double sour, double sweet, double umami) {
        return salty > .05 || sour > .05 || sweet > .05 || umami > .05;
    }

    private static String dominantMain(double salty, double sour, double sweet, double umami) {
        String best = "塩味";
        double v = salty;
        if (sour > v) { v = sour; best = "酸味"; }
        if (sweet > v) { v = sweet; best = "甘味"; }
        if (umami > v) { v = umami; best = "うま味"; }
        return best;
    }

    private static double tasteValue(String label, double salty, double sour, double sweet, double umami) {
        return switch (label) {
            case "塩味" -> salty;
            case "酸味" -> sour;
            case "甘味" -> sweet;
            default -> umami;
        };
    }

    private static void addTextureNote(List<String> notes, Map<String, Double> texture) {
        List<String> ranked = new ArrayList<>(TEXTURE_KEYS);
        ranked.sort((a, b) -> {
            int c = Double.compare(texture.get(b), texture.get(a));
            return c != 0 ? c : a.compareTo(b);
        });
        List<String> strong = new ArrayList<>();
        for (String k : ranked) {
            if (texture.get(k) >= .15 && strong.size() < 3)
                strong.add(k + " " + String.format(Locale.ROOT, "%.2f", texture.get(k)));
        }
        if (strong.isEmpty()) notes.add("実測値から目立つ食感はまだ出ていません。");
        else notes.add("実測の歯切れ・抵抗・弾力・水分から見た食感：" + String.join("・", strong) + "。");
    }

    private static void addAppearanceNotes(List<String> notes, double brown, double charred, double separation,
                                           double sticking, double oilOx, double oilAroma, Double adhesion,
                                           boolean craftPresent, double shedMg, double exudedMg, double oilMg,
                                           List<String> fibers, String gearMaterial, double gearMm, Boolean gearLid,
                                           double stockUmami) {
        if (brown > 0) notes.add("焼き色は" + (brown >= .4 ? "十分" : "控えめ") + "です。");
        if (charred >= 60) notes.add("焦げが強く、見た目の評価を下げています。");
        if (separation >= .35) notes.add("分離が目立ち、見た目が崩れています。");
        if (sticking > .05) notes.add("器具への付着が" + pct(sticking) + "あり、見た目を損ねています。");
        if (oilOx > .05) notes.add("油の酸化が" + pct(oilOx) + "進み、色艶と香りが落ちています。");
        if (oilAroma > .05) notes.add("油の香りが" + pct(oilAroma) + "残っています。");
        if (adhesion != null) notes.add("衣・具の付着は" + pct(adhesion) + "です。");
        if (craftPresent) {
            if (shedMg > 0) notes.add("剥がれ落ちた量は約" + String.format(Locale.ROOT, "%.1f", shedMg / 1000.0) + " gです。");
            if (exudedMg > 0) notes.add("肉汁などの滲出は約" + String.format(Locale.ROOT, "%.1f", exudedMg / 1000.0) + " gです。");
            if (oilMg > 0) notes.add("吸油量は約" + String.format(Locale.ROOT, "%.1f", oilMg / 1000.0) + " gです。");
            if (!fibers.isEmpty()) notes.add("繊維の向き：" + String.join("・", fibers) + "。");
        }
        List<String> bits = new ArrayList<>();
        if (!gearMaterial.isEmpty()) bits.add("器具材質" + gearMaterial);
        if (!Double.isNaN(gearMm)) bits.add("厚さ" + String.format(Locale.ROOT, "%.1f", gearMm) + " mm");
        if (gearLid != null) bits.add(gearLid ? "蓋あり" : "蓋なし");
        if (!bits.isEmpty()) notes.add("器具：" + String.join("・", bits) + "。");
        if (stockUmami > 0) notes.add("だしのうま味成分は約" + String.format(Locale.ROOT, "%.1f", stockUmami) + " mgです。");
    }

    private static String description(List<Row> rows, Map<String, Double> taste, Map<String, Double> texture,
                                      double lumps, double aging, double spice, double aromaticOil,
                                      Map<String, String> failures) {
        List<String> names = new ArrayList<>();
        for (Row r : rows) if (!r.role.equalsIgnoreCase("water") && names.size() < 4) names.add(r.name);
        if (names.isEmpty()) for (Row r : rows) if (names.size() < 4) names.add(r.name);
        String ingredients = names.isEmpty() ? "材料" : String.join("・", names);
        List<String> tastes = new ArrayList<>();
        for (String k : MAIN_TASTES) if (taste.get(k) >= .12) tastes.add(k);
        tastes.sort((a, b) -> {
            int c = Double.compare(taste.get(b), taste.get(a));
            return c != 0 ? c : a.compareTo(b);
        });
        String tasteText = tastes.isEmpty() ? "際立った味は控えめ"
            : joinTop(tastes, taste, 2, "、");
        List<String> textures = new ArrayList<>();
        for (String k : TEXTURE_KEYS) if (texture.get(k) >= .25) textures.add(k);
        textures.sort((a, b) -> {
            int c = Double.compare(texture.get(b), texture.get(a));
            return c != 0 ? c : a.compareTo(b);
        });
        String textureText = textures.isEmpty() ? "目立つ食感は少なめ" : joinTop(textures, texture, 2, "、");
        StringBuilder sb = new StringBuilder();
        sb.append(ingredients).append("を実際に使った料理で、味は").append(tasteText)
            .append("、食感は").append(textureText).append("です。味のバランスは")
            .append(pct(taste.get("バランス"))).append("。");
        List<String> extras = new ArrayList<>();
        if (lumps >= .1) extras.add("ルウのダマが" + pct(lumps) + "残っています");
        if (aging >= .1) extras.add("熟成" + pct(aging) + "が深みを加えています");
        if (spice >= .15 || aromaticOil >= .15) extras.add("香辛料や香味が効いています");
        if (!failures.isEmpty()) extras.add("失敗（" + String.join("・", failures.values()) + "）があるため評価を抑えています");
        if (!extras.isEmpty()) sb.append(String.join("。", extras)).append("。");
        return sb.toString();
    }

    private static String joinTop(List<String> keys, Map<String, Double> values, int n, String sep) {
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < Math.min(n, keys.size()); i++) {
            String k = keys.get(i);
            parts.add(k + "（" + String.format(Locale.ROOT, "%.2f", values.get(k)) + "）");
        }
        return String.join(sep, parts);
    }

    private static double appearance(double brown, double charred, double separation, double sticking,
                                     double oilOx, double oilAroma, Double adhesion, double shedMg,
                                     double exudedMg, double oilMg, double totalMg, String shape,
                                     Map<String, String> failures, double plating) {
        double score = .5;
        if (brown > 0) score += .18 * (brown <= .7 ? brown : Math.max(0, .7 - .3 * (brown - .7)));
        if (charred >= 60 || failures.containsKey("char")) score -= .25;
        score -= .25 * separation + (failures.containsKey("split") ? .10 : 0);
        score -= .18 * sticking + .18 * oilOx - .08 * oilAroma;
        if (adhesion != null) score += .12 * (adhesion - .5);
        double mass = Math.max(totalMg, 1.0);
        double shed = shedMg / mass, exuded = exudedMg / mass, oil = oilMg / mass;
        score -= Math.min(.20, 4 * shed) + Math.min(.15, 1.5 * exuded);
        if (oil > .05) score -= Math.min(.15, (oil - .05) * 1.5);
        if (shape != null && !shape.isEmpty()) score += .04;
        return .65 * clamp01(score) + .35 * plating;
    }

    private static double balance(double salty, double sour, double sweet, double umami, double bitter,
                                  double lumps, double separation) {
        double[] vals = {salty, sour, sweet, umami};
        int present = 0;
        double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
        for (double v : vals) if (v > .05) {
            present++;
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        double peak = Math.max(Math.max(Math.max(salty, sour), Math.max(sweet, umami)), bitter);
        double b;
        if (present == 0) b = 0;
        else {
            double spread = present > 1 ? max - min : 0;
            b = clamp01(1 - Math.abs(peak - .45) - .25 * spread
                - .6 * Math.max(0, bitter - .35) + .12 * (Math.min(present, 3) - 1));
        }
        return clamp01(b * (1 - .5 * lumps) * (1 - .5 * separation));
    }

    private static Result empty(Prefs prefs, String warning) {
        Map<String, Double> taste = new LinkedHashMap<>();
        for (String k : TASTE_KEYS) taste.put(k, 0.0);
        Map<String, Double> aroma = new LinkedHashMap<>();
        for (String k : AROMA_KEYS) aroma.put(k, 0.0);
        Map<String, Double> texture = new LinkedHashMap<>();
        for (String k : TEXTURE_KEYS) texture.put(k, 0.0);
        return new Result(unmodifiable(taste), unmodifiable(aroma), unmodifiable(texture), Map.of(),
            0, 0, 0, 0, 0, 0, .5, -1.0, .5, .5, .5, .5, 0, 20.0, 0.0,
            List.of(), List.of(), List.of(), List.of(), List.of(warning), "");
    }

    private static Map<String, Double> unmodifiable(Map<String, Double> map) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(map));
    }

    private static double clamp01(double x) {
        return Double.isFinite(x) ? Math.max(0, Math.min(1, x)) : 0;
    }

    private static double clamp(double x, double lo, double hi) {
        return Double.isFinite(x) ? Math.max(lo, Math.min(hi, x)) : lo;
    }

    private static double r3(double x) {
        double v = clamp01(x);
        double r = Math.round(v * 1000.0) / 1000.0;
        return r == 0 ? 0.0 : r;
    }

    private static double round(double x, int digits) {
        if (!Double.isFinite(x)) return 0;
        double p = Math.pow(10, digits);
        return Math.round(x * p) / p;
    }

    private static String pct(double x) {
        return String.format(Locale.ROOT, "%.0f%%", clamp01(x) * 100.0);
    }

    private static String pct1(double x) {
        return String.format(Locale.ROOT, "%.1f%%", clamp01(x) * 100.0);
    }

    private static String fmtAmount(double mg) {
        if (mg >= 1000) return String.format(Locale.ROOT, "%.1f g", mg / 1000.0);
        if (mg >= 1) return String.format(Locale.ROOT, "%.0f mg", mg);
        return String.format(Locale.ROOT, "%.1f mg", mg);
    }

    private static String strongestLabel(double sweet, double salty, double sour, double bitter, double umami) {
        String best = "甘味";
        double v = sweet;
        if (salty > v) { v = salty; best = "塩味"; }
        if (sour > v) { v = sour; best = "酸味"; }
        if (bitter > v) { v = bitter; best = "苦味"; }
        if (umami > v) { best = "うま味"; }
        return best;
    }

    private static double strongestValue(double sweet, double salty, double sour, double bitter, double umami) {
        return Math.max(Math.max(Math.max(sweet, salty), Math.max(sour, bitter)), umami);
    }
}
