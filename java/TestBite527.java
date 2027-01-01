package cooking.engine;

import java.util.List;
import java.util.Map;

public final class TestBite527 {
    private static Palate53.Result tasted(double massG) {
        return new Palate53.Result(Map.of(), Map.of(), Map.of("サクサク", .8), Map.of(), 100,
            10, 5, 20, .6, 60, .8, -1, .5, .5, .5, .5, 1, 62, massG,
            List.of("savory"), List.of(), List.of(), List.of(), List.of(), "curry");
    }

    public static void main(String[] args) {
        var part = new CookingEngine.Part("sauce", "pot", false, 1000, 50, 50, 50, 1, "",
            List.of(), null, 0, 0, 0, 0, "dice", 0, 0, 0, 0, 0, 0, 0);
        var before = new CookingEngine.Snapshot(1, "", 0, 0, 100, 0, 0, 100, null, List.of(part));
        var blocks = List.of(new CurryModel.Block("sauce", 3, 0, 0, 0, 1, 1, 1, "sauce"),
            new CurryModel.Block("crust", 6, 20, 0, 20, 2, 2, 2, "crust"));
        var fractions = Map.of("sauce", 1.0, "crust", 1.0);
        var result = Bite527.sample(before, blocks, fractions, tasted(100), "bite 1 2 3");
        assert result.tempC() == 50;
        assert result.texture().equals("とろみ");
        assert result.taste().equals("バランス");
        assert result.pairing().equals("軽め");
        assert result.satiety() == .6;
        var flagged = Bite527.sample(before, blocks, fractions, tasted(100), "pluck 1 2 3 31 grip");
        assert flagged.texture().equals("とろみ");
        assert Math.abs(Bite527.sample(before, blocks, fractions, tasted(12.5), "eat all 12.5").satiety() - .3) < 1e-9;
    }
}
