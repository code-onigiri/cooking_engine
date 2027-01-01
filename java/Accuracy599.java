package cooking.engine;

import java.util.*;

/** Report catalog replay separately from independently composed examples. */
final class Accuracy599 {
    static void run() throws Exception {
        var errors = new ArrayList<String>();
        var recipes = Menu53.recipes();
        for (var recipe : recipes) {
            var result = Dish53.identify(recipe.script());
            if (!result.name().equals(recipe.name()) || !result.kind().equals("known")
                    || !result.family().equals(recipe.family()) || !result.country().equals(recipe.country())
                    || !(result.score() >= .9 && result.score() <= 1))
                errors.add(recipe.name() + " → " + result);
        }
        int correct = recipes.size() - errors.size();
        System.out.printf(Locale.ROOT, "登録料理の再識別 %d/%d (%.2f%%)%n", correct, recipes.size(), 100.0 * correct / recipes.size());

        // Change portions, order and proportions without supplying a dish label.
        var alternatives = List.of(
            new Example("ご飯", "known", "add water 255 80+add grain 150+heat 900 103 0+serve bowl"),
            new Example("ご飯のアレンジ", "variant", "add grain 115+add water 170 80+heat 900 103 0+serve bowl"),
            new Example("肉うどんのアレンジ", "variant", "pan iron 95 1.2 26 16 cells meal+add stock409 380 90+add beef 85 prep trim slice 5 season 0.5 600+add jp01039 190+add jp06226 15 prep trim slice 5+add soy 14+add jp16025 10+fire 360 540 0.15+serve bowl"));
        int hits = 0;
        for (var example : alternatives) {
            var result = Dish53.identify(example.script());
            if (result.name().equals(example.name()) && result.kind().equals(example.kind())) hits++;
            else errors.add(example.name() + " → " + result);
        }

        var negatives = List.of(
            "add water 170 80+heat 900 103 0+add grain 100+serve bowl",
            "add water 170 80+add grain 5+heat 900 103 0+add grain 95+serve bowl",
            "add water 400+add leek 100+add ginger 20+heat 300 100 0.1+serve bowl",
            "add stock409 550 90+add ribs 150+add jp06173 60+add jp02023 60+heat 900 100 0.2+serve bowl");
        int falsePositives = 0;
        for (var script : negatives) {
            var result = Dish53.identify(script);
            if (!result.kind().equals("unknown") || !(result.score() <= .6)) {
                falsePositives++;
                errors.add(script + " → " + result);
            }
        }

        String rice = "scoop rice 80;", fish = "layer jp10134 25;", nori = "layer jp09004 5";
        var plates = Map.of(
            "握り寿司", rice + "grip p0 oval;" + fish + nori,
            "海鮮丼", rice + fish + nori,
            "おにぎり", rice + fish + "grip p0,p1 triangle;" + nori,
            "巻き寿司", nori + ";size p0 20 15 1;" + rice + fish + "roll p0 p1 p2");
        int plateHits = 0;
        for (var plate : plates.entrySet()) {
            var result = Dish53.identify("plate\n" + plate.getValue().replace(';', '\n'));
            if (result.name().equals(plate.getKey())) plateHits++;
            else errors.add(plate.getKey() + " → " + result);
        }
        System.out.printf("分量変更 %d/%d・同一食材の成形識別 %d/%d・誤検出 %d/%d%n",
            hits, alternatives.size(), plateHits, plates.size(), falsePositives, negatives.size());
        if (!errors.isEmpty())
            throw new IllegalStateException("識別精度不足: " + correct + "/" + recipes.size() + " " + errors.stream().limit(10).toList());
    }

    private record Example(String name, String kind, String script) {}
}
