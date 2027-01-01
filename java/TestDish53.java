package cooking.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Standalone checks for Dish53: all catalog scripts, scaling, changes, unknown and live sessions. */
public final class TestDish53 {
    private static int checks;

    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    private static String scaleScript(String script, double factor) {
        StringBuilder out = new StringBuilder();
        for (String line : script.split("\n", -1)) {
            if (out.length() > 0) out.append('\n');
            String[] t = line.trim().split("\\s+");
            if (t.length == 0 || t[0].isEmpty()) {
                out.append(line);
                continue;
            }
            String op = t[0].toLowerCase(Locale.ROOT);
            switch (op) {
                case "add", "coat" -> {
                    if (t.length > 2 && !isNum(t[1])) t[2] = fmt(Double.parseDouble(t[2]) * factor);
                    scalePrep(t, factor);
                }
                case "rub" -> {
                    if (t.length > 1 && isNum(t[1])) t[1] = fmt(Double.parseDouble(t[1]) * factor);
                    else if (t.length > 2 && isNum(t[2])) t[2] = fmt(Double.parseDouble(t[2]) * factor);
                }
                case "layer", "under" -> {
                    int prep = indexOf(t, "prep");
                    int end = prep >= 0 ? prep : t.length;
                    for (int i = 4; i < end; i += 2) {
                        if (isNum(t[i])) t[i] = fmt(Double.parseDouble(t[i]) * factor);
                    }
                    scalePrep(t, factor);
                }
                default -> {}
            }
            out.append(String.join(" ", t));
        }
        return out.toString();
    }

    private static void scalePrep(String[] t, double factor) {
        for (int i = 0; i + 1 < t.length; i++) {
            if (t[i].equals("season") && isNum(t[i + 1])) {
                t[i + 1] = fmt(Double.parseDouble(t[i + 1]) * factor);
            }
        }
    }

    private static boolean isNum(String s) {
        try {
            Double.parseDouble(s);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static int indexOf(String[] t, String word) {
        for (int i = 0; i < t.length; i++) if (t[i].equals(word)) return i;
        return -1;
    }

    private static String fmt(double x) {
        if (Math.abs(x - Math.rint(x)) < 1e-9) return Long.toString(Math.round(x));
        return Double.toString(Math.round(x * 10000.0) / 10000.0);
    }

    private static Menu53.Recipe find(String name) {
        for (Menu53.Recipe r : Menu53.recipes()) if (r.name().equals(name)) return r;
        throw new AssertionError("missing recipe " + name);
    }

    private static String replaceToken(String script, String from, String to) {
        String[] lines = script.split("\n", -1);
        StringBuilder out = new StringBuilder();
        for (String line : lines) {
            if (out.length() > 0) out.append('\n');
            String[] t = line.trim().split("\\s+");
            for (int i = 0; i < t.length; i++) if (t[i].equals(from)) t[i] = to;
            out.append(String.join(" ", t));
        }
        return out.toString();
    }

    private static String replaceLineStart(String script, String prefix, String replacement) {
        String[] lines = script.split("\n", -1);
        StringBuilder out = new StringBuilder();
        boolean done = false;
        for (String line : lines) {
            if (out.length() > 0) out.append('\n');
            if (!done && line.trim().startsWith(prefix)) {
                out.append(replacement);
                done = true;
            } else {
                out.append(line);
            }
        }
        return out.toString();
    }

    public static void main(String[] args) throws Exception {
        long start = System.nanoTime();
        List<Menu53.Recipe> recipes = Menu53.recipes();
        check(!recipes.isEmpty(), "catalog is empty");

        // All catalog scripts must be recognized without their titles.
        List<String> failures = new ArrayList<>();
        for (Menu53.Recipe r : recipes) {
            Dish53.Result result = Dish53.identify(r.script());
            if (!"known".equals(result.kind()) || !r.name().equals(result.name())
                || result.score() < 0.9 || result.advice().isEmpty()
                || result.family().isEmpty() || result.country().isEmpty()) {
                failures.add(r.name() + " -> " + result.kind() + "/" + result.name()
                    + " score=" + result.score() + " family=" + result.family() + " country=" + result.country());
            }
        }
        check(failures.isEmpty(), "catalog misrecognitions: " + failures.size() + " " + failures.subList(0, Math.min(20, failures.size())));

        // Scaling invariance, including the layered pan recipes and prep-season salt.
        for (String name : List.of("肉うどん", "カツ丼風", "カレーライス")) {
            Menu53.Recipe r = find(name);
            for (double f : new double[] {2.0, 0.5}) {
                Dish53.Result s = Dish53.identify(scaleScript(r.script(), f));
                check("known".equals(s.kind()) && r.name().equals(s.name()),
                    "scaling " + name + " x" + f + " -> " + s.kind() + "/" + s.name());
            }
        }

        // Changed ingredient is honored, not silently mapped to the original recipe.
        Menu53.Recipe beefUdon = find("肉うどん");
        Dish53.Result changedIngredient = Dish53.identify(replaceToken(beefUdon.script(), "beef", "pork"));
        check(!"known".equals(changedIngredient.kind()), "changed ingredient stayed known: " + changedIngredient);
        check(!changedIngredient.name().isEmpty() && !changedIngredient.name().equals(beefUdon.name()),
            "changed ingredient name " + changedIngredient.name());
        check(changedIngredient.name().matches(".*[\\u3040-\\u30ff\\u4e00-\\u9fff].*"),
            "changed ingredient name is not Japanese: " + changedIngredient.name());
        check(!changedIngredient.advice().isEmpty(), "changed ingredient advice empty");

        // Changed method is honored.
        Dish53.Result changedMethod = Dish53.identify(replaceLineStart(beefUdon.script(), "fire", "hold 60 20 0"));
        check(!"known".equals(changedMethod.kind()), "changed method stayed known: " + changedMethod);
        check(!"完成".equals(changedMethod.stage()), "cold changed method stage " + changedMethod.stage());
        check(!changedMethod.advice().isEmpty(), "changed method advice empty");
        Dish53.Result changedCook = Dish53.identify(replaceLineStart(beefUdon.script(), "fire", "cook boil 360 100 0.15"));
        check(!"known".equals(changedCook.kind()), "changed fire->boil stayed known: " + changedCook);

        // Unknown creation: Japanese automatic name, region, family, stage and advice.
        String unknownScript = "add water 400+add leek 100+add ginger 20+heat 300 100 0.1+serve bowl";
        Dish53.Result unknown = Dish53.identify(unknownScript);
        check("unknown".equals(unknown.kind()), "unknown script -> " + unknown.kind() + "/" + unknown.name());
        check(unknown.name().matches(".*[\\u3040-\\u30ff\\u4e00-\\u9fff].*") && !unknown.name().isBlank(),
            "unknown name " + unknown.name());
        check(!unknown.country().isBlank() && !unknown.family().isBlank(), "unknown region/family blank");
        check(!unknown.stage().isBlank() && !unknown.advice().isEmpty(), "unknown stage/advice blank");
        check(unknown.score() <= 0.6, "unknown score too high " + unknown.score());

        // Partial/ambiguous mixture of two similar soups must not claim either title.
        String partial = "add stock409 550 90+add ribs 150+add jp06173 60+add jp02023 60"
            + "+heat 900 100 0.2+serve bowl";
        Dish53.Result ambiguous = Dish53.identify(partial);
        check("unknown".equals(ambiguous.kind()), "partial mixture -> " + ambiguous.kind() + "/" + ambiguous.name());
        check(!ambiguous.advice().isEmpty(), "ambiguous advice empty");

        // Live-session product recognition: cutlet.
        Map<String, Double> cutletGrams = new LinkedHashMap<>();
        cutletGrams.put("pork", 150.0);
        cutletGrams.put("jp01015", 18.0);
        cutletGrams.put("egg", 25.0);
        cutletGrams.put("jp01079", 30.0);
        cutletGrams.put("oil", 150.0);
        List<String> cutletEvents = List.of(
            "use board1 board", "add pork 150 prep trim slice 10 season 1 600",
            "fiber across", "coat jp01015 18", "coat egg 25", "coat jp01079 30",
            "use fryer1 fryer", "add oil 150 175", "move board1 solids", "cook fry 210 175 0.1",
            "serve plate");
        Dish53.Result cutlet = Dish53.assess(null, cutletGrams, cutletEvents);
        check(("known".equals(cutlet.kind()) || "variant".equals(cutlet.kind()))
            && (cutlet.name().contains("カツ") || cutlet.name().contains("とんかつ")),
            "cutlet -> " + cutlet);
        check(!cutlet.family().isBlank() && !cutlet.advice().isEmpty() && "完成".equals(cutlet.stage()),
            "cutlet fields " + cutlet);

        // Live-session product recognition: curry rice.
        Map<String, Double> curryGrams = new LinkedHashMap<>();
        curryGrams.put("onion", 60.0);
        curryGrams.put("potato", 60.0);
        curryGrams.put("chicken", 70.0);
        curryGrams.put("water", 260.0);
        curryGrams.put("jp17051", 35.0);
        curryGrams.put("rice", 170.0);
        List<String> curryEvents = List.of(
            "add onion 60 prep peel wedge 10", "add potato 60 prep peel roll 16 soak 300",
            "add chicken 70 prep trim dice 18 season 0.5 600", "add water 260 90",
            "heat 800 105 0.3", "add jp17051 35", "heat 250 100 0.4", "add rice 170 65", "serve rice");
        Dish53.Result curry = Dish53.assess(null, curryGrams, curryEvents);
        check(curry.name().contains("カレー"), "curry -> " + curry);
        check(!curry.family().isBlank() && !curry.advice().isEmpty(), "curry fields " + curry);

        // Actual physical state: raw protein in a live engine yields stage 生 and advice.
        Forge24.initialize();
        Forge24.Engine rawEngine = new Forge24.Engine();
        rawEngine.add("p0", "pork", 150, 14, 20);
        rawEngine.add("main", "egg", 50, 0, 20);
        Map<String, Double> rawGrams = new LinkedHashMap<>();
        rawGrams.put("pork", 150.0);
        rawGrams.put("egg", 50.0);
        Dish53.Result raw = Dish53.assess(rawEngine, rawGrams, List.of("add pork 150", "add egg 50", "serve plate"));
        check("生".equals(raw.stage()), "raw engine stage " + raw.stage() + " " + raw);
        check(!raw.advice().isEmpty() && raw.advice().get(0).contains("火が通って"), "raw advice " + raw.advice());

        // Actual physical state: charred dish yields stage 失敗 and char advice.
        Forge24.Engine charEngine = new Forge24.Engine();
        charEngine.add("main", "pork", 150, 14, 20);
        Forge24.Body charBody = charEngine.all.get("main");
        charBody.shell.den = 1;
        charBody.core.den = 1;
        charBody.shell.t = 180;
        charBody.core.t = 180;
        charBody.hotSeconds = 120;
        charBody.charred = 100;
        Dish53.Result charred = Dish53.assess(charEngine, Map.of("pork", 150.0),
            List.of("add pork 150", "heat 300 180 0.1", "serve plate"));
        check("失敗".equals(charred.stage()), "charred stage " + charred.stage() + " " + charred);
        check(charred.advice().stream().anyMatch(a -> a.contains("焦げ")), "charred advice " + charred.advice());

        long ms = (System.nanoTime() - start) / 1_000_000L;
        System.out.println("TestDish53 OK: " + recipes.size() + " dishes, " + checks + " checks, " + ms + " ms");
    }
}
