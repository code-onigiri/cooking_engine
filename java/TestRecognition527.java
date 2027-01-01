package cooking.engine;

import java.util.List;
import java.util.Map;

/** Standalone realistic plate-recognition checks. */
public final class TestRecognition527 {
    public static void main(String[] args) throws Exception {
        var sandwich = meal("layer loaf 55;layer chicken 45;pan p1 sear 45 180;layer tomato 15;layer cheese 20;layer loaf 55");
        var readings = sandwich.readings();
        assert sandwich.dish().name().equals("グリルチキンチーズサンド"):sandwich.dish();
        assert readings.size() == 1 : readings;
        assert readings.getFirst().name().equals("グリルチキンチーズサンド") : readings;
        assert !readings.getFirst().tokens().isEmpty() && !readings.getFirst().reasons().isEmpty();
        try { readings.getFirst().tokens().add("bad"); throw new AssertionError("tokens must be immutable"); }
        catch (UnsupportedOperationException expected) {}

        var regional = meal("layer beef 50;layer jp13025 25;layer jp06223 8;pan p0 sear 55 170");
        var ancestry = Recognition527.analyze(regional.snapshot(), regional.blocks(), Map.of(), Map.of(),
                List.of("pan p0 sear 55 170"));
        assert ancestry.stream().anyMatch(r -> r.region().equals("トルコ")) : ancestry;

        var plain = meal("layer loaf 40;layer ham 25;layer loaf 40");
        var fallback = Recognition527.analyze(plain.snapshot(), plain.blocks(), Map.of(), Map.of(), List.of());
        assert fallback.size() == 1 && fallback.getFirst().name().equals("サンドイッチ") : fallback;

        var independent=meal("layer loaf 35 8 16;layer ham 20 8 16;layer loaf 35 8 16;layer beef 20 24 16").readings();
        assert independent.size()==2&&!independent.getLast().advice().isEmpty():independent;
        System.out.println("TestRecognition527: OK");
    }

    private static CurryModel.Meal meal(String script) throws Exception {
        var meal = CurryModel.Meal.empty();
        for (String step : script.split(";")) meal.apply(step);
        return meal;
    }
}
