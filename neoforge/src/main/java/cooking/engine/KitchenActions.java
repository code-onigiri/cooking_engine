package cooking.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/** One player action, never an engine script. Ingredient placement and washing require inventory. */
final class KitchenActions {
    private KitchenActions() {}

    private static final List<String> VERBS;
    static {
        var verbs = new TreeSet<>(Craft59.VERBS);
        Collections.addAll(verbs, "move", "turn", "align", "size", "flatten", "flip", "wrap", "roll", "fold", "stuff",
            "tongs", "spatula", "pan", "lift", "twirl", "replate", "ware", "settle", "variant", "equip",
            "pluck", "pierce", "spoon", "return", "swallow", "slurp", "store", "transfer", "take",
            "eat", "bite", "gnaw", "mix");
        VERBS = List.copyOf(verbs);
    }

    static List<String> verbs() { return VERBS; }

    private static void arity(String[] words, int count) {
        if (words.length != count) throw new IllegalArgumentException(words[0] + " の引数の数が違います");
    }

    static SharedTable.Result apply(SharedTable table, String player, long revision, String line) throws Exception {
        if (line == null || line.length() > 512 || !line.matches("[a-zA-Z0-9_.,+ -]+"))
            throw new IllegalArgumentException("操作は半角英数字と記号で1行512文字以内です");
        String command = line.strip();
        String[] p = command.split(" +");
        if (Collections.binarySearch(VERBS, p[0]) < 0) throw new IllegalArgumentException("使えない調理操作です");
        // Use the table's intake transactions, not Meal.apply, for every way to eat.
        return switch (p[0]) {
            case "swallow" -> {
                arity(p, 1);
                yield table.swallow(player, revision);
            }
            case "slurp", "eat" -> {
                arity(p, 3);
                double grams = Double.parseDouble(p[2]);
                yield p[0].equals("eat") ? table.eat(player, revision, p[1], grams)
                    : table.slurp(player, revision, p[1], grams);
            }
            case "bite", "gnaw", "mix" -> {
                arity(p, 4);
                int x = Integer.parseInt(p[1]), z = Integer.parseInt(p[2]), radius = Integer.parseInt(p[3]);
                yield switch (p[0]) {
                    case "bite" -> table.bite(player, revision, x, z, radius);
                    case "gnaw" -> table.gnaw(player, revision, x, z, radius);
                    default -> table.mix(player, revision, x, z, radius);
                };
            }
            case "store" -> {
                arity(p, 3);
                yield table.store(player, revision, p[1], Integer.parseInt(p[2]));
            }
            case "take" -> {
                arity(p, 7);
                yield table.take(player, revision, p[1], p[2], p[3], Double.parseDouble(p[4]),
                    Integer.parseInt(p[5]), Integer.parseInt(p[6]));
            }
            case "transfer" -> table.transfer(player, revision, command);
            default -> table.shape(player, revision, command);
        };
    }

    private static String strongest(java.util.Map<String,Double> values){
        String label="控えめ";
        double best=.01;
        for(var e:values.entrySet())if(!e.getKey().equals("バランス")&&e.getValue()>best){
            best=e.getValue();label=e.getKey();
        }
        return label;
    }

    static List<String> taste(CurryModel.Meal meal){
        var frame=meal.snapshot();
        if(frame.activeMg()==0)return List.of("味見できる料理がありません");
        var p=meal.palate();
        var ready=World514.finish(frame,p);
        var lines=new ArrayList<String>();
        lines.add(String.format(Locale.ROOT,"%s ・ %.1f℃ ・ 見た目 %.0f/100 ・ %s",meal.dish().name(),p.tempC(),p.appearance()*100,ready.stage()));
        lines.add("味："+strongest(p.taste())+" ・ 食感："+strongest(p.texture())+" ・ 香り："+strongest(p.aroma()));
        lines.add(String.format(Locale.ROOT,"残り %.1fg の目安：%.0fkcal ・ たんぱく質 %.1fg ・ 脂質 %.1fg ・ 炭水化物 %.1fg",
                p.massG(),p.kcal(),p.proteinG(),p.fatG(),p.carbsG()));
        lines.addAll(ready.hints());
        return lines;
    }

    static List<String> inspect(SharedTable table) {
        synchronized (table) {
            var meal = table.meal();
            var frame = meal.snapshot();
            var quality = Quality560.evaluate(meal, Audit553.inspect(meal));
            var lines = new ArrayList<String>();
            lines.add(String.format(Locale.ROOT, "%s · 品質 %d点 · %.2f g / %d ml · %.0f秒 · 操作 %d/512",
                meal.ware().name().toLowerCase(Locale.ROOT), quality.score(), frame.activeMg() / 1000.,
                meal.ware().capacityMl, frame.clockSeconds(), meal.revision()));
            if(frame.activeMg()>0)lines.addAll(taste(meal));
            lines.addAll(quality.faults());
            lines.addAll(quality.advice());
            for (var p : frame.parts()) {
                var heat = meal.qualitySurface().heat.get(p.token());
                var age = meal.age(p.token());
                lines.add(String.format(Locale.ROOT, "%s %s %.2f g · 表面 %.1f℃ · 中心 %.1f℃ · 凝固 %.0f%% · 劣化 %.0f%%",
                    p.token(), food(p), p.massMg() / 1000., p.surfaceC(), heat == null ? p.centerC() : heat.centerC(),
                    100 * (heat == null ? p.coreSet() : heat.coreSet()), 100 * age.spoilage()));
            }
            for (var p : meal.sources())
                lines.add(String.format(Locale.ROOT, "取り分け元 %s %s · %s %.2f g", p.vessel(), p.token(), food(p), p.massMg() / 1000.));
            if (!meal.dirtyWare().isEmpty()) lines.add("要洗浄: " + meal.dirtyWare().toString().toLowerCase(Locale.ROOT));
            return lines;
        }
    }

    private static String food(CookingEngine.Part p) {
        return p.product().isEmpty() ? String.join(",", p.inputs()) : p.product();
    }
}
