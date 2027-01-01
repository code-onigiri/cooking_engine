package cooking.engine;

import java.util.Map;
import java.util.List;

public final class TestDiner520 {
    private static Palate53.Result bite(double kcal, double liking, double satiety) {
        return new Palate53.Result(Map.of(), Map.of(), Map.of(), Map.of(), kcal, 10, 5, 20, satiety, 60,
            liking, -1, .5, .5, .5, .5, 1, 60, 100, List.of(), List.of(), List.of(), List.of(), List.of(), "bite");
    }
    private static void near(double a, double b) { assert Math.abs(a - b) < 1e-9 : a + " != " + b; }
    public static void main(String[] args) {
        Diner520 diner = new Diner520();
        var before = diner.status();
        diner.eat("meal-a", bite(120, .8, .5), 1);
        var after = diner.status();
        assert after.kcal() == 120 && after.proteinG() == 10 && after.bites() == 1;
        assert after.hunger() < before.hunger() && after.fullness() > before.fullness();
        near(after.liking(), .8); near(after.freshness(), 1); near(after.variety(), 1);
        double fatigue = after.fatigue();
        diner.eat("meal-a", bite(80, .2, .5), .5);
        assert diner.status().fatigue() > fatigue && diner.status().variety() < 1;
        near(diner.status().freshness(), .75);
        diner.advance(3600);
        assert diner.status().hunger() > after.hunger() && diner.status().fullness() < after.fullness();
        assert diner.status().fatigue() < fatigue + .13;
        near(diner.feedback(bite(80, .2, .5)), .2 * (1 - diner.status().fatigue() * .45));
        assert diner.pairing(bite(80, .2, .5)).equals("軽め");
        Diner520 loaded = Diner520.load(diner.save());
        assert loaded.status().equals(diner.status());
        Palate53.Result acid = new Palate53.Result(Map.of("酸味", .9), Map.of(), Map.of(), Map.of(),
            10, 1, 0, 2, .3, 10, .7, -1, .5, .5, .5, .5, 1, 60, 20,
            List.of(), List.of(), List.of(), List.of(), List.of(), "acid");
        Diner520 flavored = new Diner520();
        flavored.eat("acid", acid, 1);
        Diner520 restored = Diner520.load(flavored.save());
        assert restored.tasteProfile().equals(Map.of("酸味", 1.0));
        assert restored.lastPairing().equals(flavored.lastPairing());
        try { Diner520.load("not a state"); throw new AssertionError("accepted invalid save"); }
        catch (IllegalArgumentException expected) {}
        try { diner.advance(-1); throw new AssertionError("accepted negative time"); }
        catch (IllegalArgumentException expected) {}
    }
}
