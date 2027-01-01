package cooking.engine;

import java.nio.charset.StandardCharsets;

public final class TestWorld514 {
    public static void main(String[] args) throws Exception {
        String data;
        try(var in=TestWorld514.class.getResourceAsStream("/cooking/world514.tsv")){data=new String(in.readAllBytes(),StandardCharsets.UTF_8);}
        for (String row : data.lines().toList()) {
            String[] fields = row.split("\\t", 2);
            assert fields.length == 2 : row;
            var meal = TestCraft59.make(fields[1]);
            assert !meal.candidates().isEmpty():row;
            var best = meal.candidates().getFirst();
            assert best.name().equals(fields[0]) && best.confidence() >= .65 : fields[0] + " => " + best;
        }
        assert TestCraft59.make("layer potato 40;layer salt 5").candidates().isEmpty();
        assert TestCraft59.make("layer water 100").candidates().isEmpty();
        var curry=Dish53.identify("use pot pot\nadd water 180\nadd jp17051 35\ncook simmer 240 96 0.3\nplate\nscoop rice 150 19 16\ntake pour pot main 85 13 16");
        assert curry.name().equals("カレーライス")&&curry.kind().equals("plated")&&!curry.stage().equals("調理途中"):curry;
        var creative=TestCraft59.make("layer potato 40;layer jam 5");
        assert World514.finish(creative.snapshot(),creative.palate()).completion()>0;
        var burger=TestCraft59.make("layer jp01034 40;layer tofu 60;press p1 35;layer loaf 40");
        assert burger.candidates().getFirst().name().equals("ハンバーガー")&&burger.candidates().size()>1;
        assert TestCraft59.make("layer loaf 50 8 16;layer ham 30 23 16;layer loaf 50 8 16").candidates().isEmpty();
        assert TestCraft59.make("layer rice 1;layer egg 100").candidates().isEmpty();
        System.out.println("5.14: seven cuisines, substitution, separation and unknown plates OK");
    }
}
