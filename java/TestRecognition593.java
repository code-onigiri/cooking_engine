package cooking.engine;

import java.nio.charset.StandardCharsets;
import static cooking.engine.TestCraft59.make;

public final class TestRecognition593 {
    public static void main(String[] args)throws Exception{
        try(var in=TestRecognition593.class.getResourceAsStream("/cooking/world591.tsv")){
            for(String line:new String(in.readAllBytes(),StandardCharsets.UTF_8).lines().toList()){
                String[] row=line.split("\t",2);
                var candidates=make(row[1]).candidates();
                assert !candidates.isEmpty():row[0];
                var best=candidates.getFirst();
                assert best.name().equals(row[0])&&best.confidence()>=.65:row[0]+" => "+candidates;
            }
        }
        var fried=make("layer jp10329 55;layer flour 18;batter p1,p0 85;pour oil 45;fry p2,p0,p1 90 170;sieve p0,p2 drain");
        assert fried.candidates().getFirst().name().equals("海老天ぷら"):fried.candidates();
        var plant=make("layer loaf 40;layer tofu 60;press p1 35;layer cheese 20;layer loaf 40");
        assert plant.candidates().getFirst().name().equals("チーズバーガー"):plant.candidates();
        String wine="layer beef 90;layer jp16011 45;pour stock409 110;";
        String sear="pan p0 sear 75 170",simmer="simmer p2,p0,p1 150 95";
        var first=make(wine+sear+";"+simmer).candidates().getFirst();
        var second=make(wine+simmer+";"+sear).candidates().getFirst();
        assert first.name().equals("牛肉の赤ワイン煮")&&first.name().equals(second.name())&&first.confidence()>second.confidence():first+" / "+second;
        var creative=make("layer potato 60;layer jam 15;pan p0,p1 sear 45 150;steam p0,p1 60 95").readings().getFirst();
        assert creative.name().endsWith("の蒸し物")&&creative.region().equals("不明"):creative;
        assert make("layer jp10321 55;layer flour 20;pour oil 50").candidates().isEmpty();
        var udon=make("ware bowl;layer jp01039 105;pour stock409 260;layer jp17044 18;simmer p1,p0,p2 80 95");
        assert udon.candidates().getFirst().name().equals("うどん"):udon.candidates();
        var farmed=make("layer jp10025 95;layer salt 2;dust p1,p0;bake p0,p1 160 165").candidates().getFirst();
        assert farmed.name().equals("鮎の塩焼き")&&farmed.family().equals("魚介料理"):farmed;
        assert make("layer jp10021 95;pan p0 sear 120 165").candidates().isEmpty();
        String trout="layer jp10146 130;layer flour 12;layer butter 16;";
        assert make(trout+"dust p1,p0;pan p0,p1,p2 sear 150 155").candidates().getFirst().name().equals("ニジマスのムニエル");
        assert make(trout+"pan p0,p1,p2 sear 150 155;dust p1,p0").candidates().isEmpty();
        String cress="layer jp06077 55;layer potato 80;pour milk 130;simmer p2,p0,p1 210 95";
        assert make(cress).candidates().isEmpty();
        assert make(cress+";blend p0,p1,p2 90").candidates().getFirst().name().equals("クレソンのポタージュ");
        var raw=make("layer loaf 40;layer jp11183 30;layer jp06314 16;layer tomato 30;layer loaf 40");
        assert raw.candidates().getFirst().name().equals("サンドイッチ"):raw.candidates();
        String toast="layer loaf 45 9 16;layer tomato 25 9 16;layer loaf 45 9 16;";
        var beside=make(toast+"layer mince 70 24 16;layer cheese 30 24 16");
        assert beside.candidates().getFirst().name().equals("サンドイッチ"):beside.candidates();
        var plain=make("layer loaf 45 9 16;layer mince 65 9 16;layer loaf 45 9 16;layer cheese 35 24 16");
        assert plain.candidates().getFirst().name().equals("ハンバーガー"):plain.candidates();
        assert make("layer chicken 50;layer leek 20;skewer p0,p1").candidates().isEmpty();
        assert make("layer tomato 110;layer egg 80;stir p0,p1 3").candidates().isEmpty();
        var change=make("layer jp13025 175;layer jp06065 80;layer jp06223 4;layer leek 5;stir p0,p1,p2,p3 4");
        assert change.dish().name().equals("ジャジュク"):change.dish();
        var surprise=make("layer potato 95;layer jam 25;pan p0,p1 sear 50 145");
        assert !surprise.dish().name().equals("焼き肉"):surprise.dish();
        var onStove=make("layer egg 95;layer tomato 115;pan all sear 70 150;stir p0,p1 3");
        assert onStove.dish().name().equals("トマトと卵の中華炒め"):onStove.dish();
        assert CurryModel.Meal.load(onStove.save()).dish().equals(onStove.dish());
        var late=make("layer egg 95;pan all sear 70 150;layer tomato 115;stir p0,p2 3");
        assert late.candidates().stream().noneMatch(c->c.name().equals("トマトと卵の中華炒め")):late.candidates();
        System.out.println("TestRecognition593 OK");
    }
}
