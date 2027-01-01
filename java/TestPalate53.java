package cooking.engine;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Isolated checks for Palate53 against live Forge24 engines. No external dependencies. */
public final class TestPalate53 {
    private TestPalate53() {}

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static Forge24.Engine engine() throws Exception {
        Forge24.initialize();
        return new Forge24.Engine();
    }

    private static void cmd(Forge24.Engine e, String line) {
        e.command(line, 0.05);
    }

    private static void checkMaps(Palate53.Result r) {
        for (String k : Palate53.TASTE_KEYS) {
            Double v = r.taste().get(k);
            check(v != null && Double.isFinite(v) && v >= 0 && v <= 1, "taste " + k + " = " + v);
        }
        for (String k : Palate53.AROMA_KEYS) {
            Double v = r.aroma().get(k);
            check(v != null && Double.isFinite(v) && v >= 0 && v <= 1, "aroma " + k + " = " + v);
        }
        for (String k : Palate53.TEXTURE_KEYS) {
            Double v = r.texture().get(k);
            check(v != null && Double.isFinite(v) && v >= 0 && v <= 1, "texture " + k + " = " + v);
        }
        check(Double.isFinite(r.kcal()) && r.kcal() >= 0, "kcal");
        check(Double.isFinite(r.proteinG()) && r.proteinG() >= 0, "protein");
        check(Double.isFinite(r.fatG()) && r.fatG() >= 0, "fat");
        check(Double.isFinite(r.carbsG()) && r.carbsG() >= 0, "carbs");
        check(r.satiety() >= 0 && r.satiety() <= 1, "satiety");
        check(r.digestionMin() >= 0 && r.digestionMin() <= 720, "digestion");
        check(r.liking() >= 0 && r.liking() <= 1, "liking");
        check(r.tasteMatch() == -1 || (r.tasteMatch() >= 0 && r.tasteMatch() <= 1), "tasteMatch");
        check(r.quality() >= 0 && r.quality() <= 1, "quality");
        check(r.freshness() >= 0 && r.freshness() <= 1, "freshness");
        check(r.appearance() >= 0 && r.appearance() <= 1, "appearance");
        check(r.plating() >= 0 && r.plating() <= 1, "plating");
        check(r.deliciousness() >= 0 && r.deliciousness() <= 100, "deliciousness");
        check(r.likes() != null && r.dislikes() != null && r.notes() != null
            && r.reasons() != null && r.warnings() != null && r.description() != null, "lists");
    }

    private static Palate53.Result soup(double salt, double sugar, double msg, double temp) throws Exception {
        Forge24.Engine e = engine();
        cmd(e, "use435 pot1 pot");
        cmd(e, "add main water 300 0 " + temp + " water water");
        cmd(e, "add main rice 100 0 " + temp + " cereal rice");
        cmd(e, "add main salt " + salt + " 0 " + temp + " seasoning salt");
        cmd(e, "add main sugar " + sugar + " 0 " + temp + " sugar sugar");
        cmd(e, "add main msg " + msg + " 0 " + temp + " seasoning msg");
        cmd(e, "cook435 simmer 120 95 0.2");
        return Palate53.assess(e, Map.of("water", 300.0, "rice", 100.0, "salt", salt,
            "sugar", sugar, "msg", msg), null);
    }

    public static void main(String[] args) throws Exception {
        // 1. Empty engine is neutral and does not throw.
        Palate53.Result empty = Palate53.assess(engine(), Map.of(), null);
        checkMaps(empty);
        check(empty.massG() == 0 && empty.kcal() == 0 && empty.warnings().size() == 1, "empty");
        checkMaps(Palate53.assess(null, null, null));

        // 2. Basic composition, taste and nutrition.
        Palate53.Result base = soup(2, 10, 1, 20);
        checkMaps(base);
        check(base.massG() > 300, "mass " + base.massG());
        check(base.kcal() > 100, "kcal " + base.kcal());
        check(base.proteinG() > 1 && base.carbsG() > 30, "macros " + base.proteinG() + "/" + base.carbsG());
        check(base.taste().get("塩味") > .05, "saltiness");
        check(base.taste().get("甘味") > .05, "sweetness");
        check(base.taste().get("うま味") > .05, "umami");
        check(base.satiety() > 0 && base.digestionMin() >= 20, "satiety");
        check(base.liking() == .5 && base.tasteMatch() == -1, "neutral prefs");
        check(base.description().contains("実際に使った"), "description");
        check(!base.notes().isEmpty() && !base.reasons().isEmpty(), "notes/reasons");

        // 3. Taste drivers move monotonically.
        Palate53.Result lowSalt = soup(1, 10, 1, 20);
        Palate53.Result highSalt = soup(10, 10, 1, 20);
        check(highSalt.taste().get("塩味") > lowSalt.taste().get("塩味"), "more salt");
        Palate53.Result lowSugar = soup(2, 2, 1, 20);
        Palate53.Result highSugar = soup(2, 30, 1, 20);
        check(highSugar.taste().get("甘味") > lowSugar.taste().get("甘味"), "more sugar");
        Palate53.Result lowMsg = soup(2, 10, .1, 20);
        Palate53.Result highMsg = soup(2, 10, 5, 20);
        check(highMsg.taste().get("うま味") > lowMsg.taste().get("うま味"), "more msg");

        // 4. Cold attenuation.
        Forge24.Engine coldE = engine();
        cmd(coldE, "use435 pot1 pot");
        cmd(coldE, "add main water 300 0 5 water water");
        cmd(coldE, "add main sugar 30 0 5 sugar sugar");
        Forge24.Engine warmE = engine();
        cmd(warmE, "use435 pot1 pot");
        cmd(warmE, "add main water 300 0 80 water water");
        cmd(warmE, "add main sugar 30 0 80 sugar sugar");
        Palate53.Result cold = Palate53.assess(coldE, Map.of("water", 300.0, "sugar", 30.0), null);
        Palate53.Result warm = Palate53.assess(warmE, Map.of("water", 300.0, "sugar", 30.0), null);
        check(cold.taste().get("甘味") < warm.taste().get("甘味"), "cold sweet attenuation");

        // 5. Player food palate and taste-intensity preferences.
        Forge24.Engine palE = engine();
        cmd(palE, "use435 pot1 pot");
        cmd(palE, "add main water 300 0 20 water water");
        cmd(palE, "add main rice 200 0 20 cereal rice");
        cmd(palE, "add main chicken 100 0 20 meat chicken");
        cmd(palE, "cook435 simmer 120 95 0.2");
        Map<String, Double> palate = new LinkedHashMap<>();
        palate.put("rice", -.2);
        palate.put("chicken", .8);
        Palate53.Result liked = Palate53.assess(palE, Map.of("water", 300.0, "rice", 200.0, "chicken", 100.0), palate);
        checkMaps(liked);
        double expected = .5 + .5 * ((200 * -.2 + 100 * .8) / 300.0);
        check(Math.abs(liked.liking() - expected) < .003, "liking " + liked.liking() + " vs " + expected);
        check(liked.likes().size() == 1 && liked.dislikes().size() == 1, "likes/dislikes");

        Map<String, Double> tastePrefs = new LinkedHashMap<>();
        tastePrefs.put("sweet", .5);
        tastePrefs.put("salty", .3);
        tastePrefs.put("crisp", .2);
        Palate53.Result matched = Palate53.assess(palE, Map.of("water", 300.0, "rice", 200.0, "chicken", 100.0), tastePrefs);
        check(matched.matches().keySet().equals(tastePrefs.keySet()), "matches keys " + matched.matches());
        check(matched.tasteMatch() >= 0 && matched.tasteMatch() <= 1, "tasteMatch");
        check(matched.liking() == .5, "taste prefs must not change food liking");
        try {
            Palate53.assess(palE, Map.of(), Map.of("sweet", 1.5));
            throw new AssertionError("invalid taste preference accepted");
        } catch (IllegalArgumentException expectedEx) {
            // ok
        }
        // Food id "sour" as a negative palate value.
        Forge24.Engine sourE = engine();
        cmd(sourE, "use435 pot1 pot");
        cmd(sourE, "add main water 200 0 20 water water");
        cmd(sourE, "add main sour 10 0 20 seasoning sour");
        Palate53.Result sour = Palate53.assess(sourE, Map.of("water", 200.0, "sour", 10.0), Map.of("sour", -.5));
        check(sour.liking() < .5, "sour food palate " + sour.liking());
        Palate53.Result sourLike = Palate53.assess(sourE, Map.of("water", 200.0, "sour", 10.0), Map.of("sour", .5));
        check(sourLike.liking() > .5 && sourLike.tasteMatch() == -1, "sour food id collision");

        // 6. Parked vessels are excluded from the active serving.
        Forge24.Engine parkedE = engine();
        cmd(parkedE, "use435 pot1 pot");
        cmd(parkedE, "add main water 100 0 20 water water");
        cmd(parkedE, "add main rice 100 0 20 cereal rice");
        cmd(parkedE, "use435 pot2 pot");
        cmd(parkedE, "add main water 200 0 20 water water");
        Palate53.Result parked = Palate53.assess(parkedE, Map.of("water", 200.0), null);
        checkMaps(parked);
        check(Math.abs(parked.massG() - 200.0) < .01, "parked mass " + parked.massG());
        check(parked.proteinG() == 0 && parked.carbsG() == 0, "parked nutrition");

        // 7. Origin ledger beats the raw grams fallback and is keyed by food id.
        Forge24.Engine ledgerE = engine();
        cmd(ledgerE, "use435 pot1 pot");
        cmd(ledgerE, "add main beef 100 0 20 meat beef");
        Forge24.Body beef = ledgerE.all.get("main");
        beef.shell.origin = new Matter411.Stock();
        for (int k = 0; k < 7; k++) beef.shell.origin.add("1@beef", k, beef.shell.q[k]);
        Palate53.Result ledger = Palate53.assess(ledgerE, Map.of("rice", 500.0), Map.of("beef", 1.0));
        checkMaps(ledger);
        check(ledger.liking() == 1.0, "ledger not preferred " + ledger.liking());
        check(ledger.description().contains("うし") && !ledger.description().contains("こめ"), "ledger food name");

        // 8. Burn/char is visible in aroma and caps the score.
        Forge24.Engine burnE = engine();
        cmd(burnE, "use435 pan1 pan");
        cmd(burnE, "add p0 beef 50 14 20 meat beef");
        cmd(burnE, "cook435 sear 300 220 0.2");
        Palate53.Result burned = Palate53.assess(burnE, Map.of("beef", 50.0), null);
        checkMaps(burned);
        check(burned.aroma().get("焦げ") > 0, "burn aroma " + burned.aroma().get("焦げ"));
        check(burned.deliciousness() <= 60, "burn cap " + burned.deliciousness());
        check(burned.notes().stream().anyMatch(s -> s.contains("焦げ")), "burn note");

        // 9. Dashi extraction contributes to umami aroma.
        Forge24.Engine dashiE = engine();
        cmd(dashiE, "use435 pot1 pot");
        cmd(dashiE, "add main water 500 0 20 water water");
        cmd(dashiE, "add p0 kelp 10 2 20 seaweed kelp");
        cmd(dashiE, "add p1 ribs 50 14 20 meat beef");
        cmd(dashiE, "cook435 simmer 600 90 0.1");
        Palate53.Result dashi = Palate53.assess(dashiE, Map.of("water", 500.0, "kelp", 10.0, "ribs", 50.0), null);
        checkMaps(dashi);
        check(dashi.aroma().get("だし") > 0, "dashi aroma " + dashi.aroma().get("だし"));
        check(dashi.notes().stream().anyMatch(s -> s.contains("だしのうま味")), "dashi note");

        System.out.println("TestPalate53: ok");
    }
}
