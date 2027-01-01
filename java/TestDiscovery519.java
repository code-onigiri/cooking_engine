package cooking.engine;

import java.util.List;
import java.util.Map;

/** Standalone checks for conservative plated-meal discovery. */
public final class TestDiscovery519 {
    public static void main(String[] args) throws Exception {
        var meal=CurryModel.Meal.empty();
        var empty=meal.discovery();
        assert empty.name()!=null&&!empty.name().isBlank();
        assert empty.region().equals("不明");
        assert !empty.name().contains("和え物") : "water-only plates are not salads";
        assert empty.confidence()>=0&&empty.confidence()<=1;

        meal.put("scoop","rice",120,8,8);
        var rice=meal.discovery();
        assert rice.name()!=null&&!rice.name().isBlank();
        assert rice.region().equals("不明") : "a staple alone must not imply ancestry";
        assert rice.techniques()!=null&&rice.reasons()!=null;
        try { rice.techniques().add("invalid"); throw new AssertionError("techniques must be immutable"); }
        catch(UnsupportedOperationException expected) {}

        var frame=meal.snapshot();
        var samples=Map.of(
            "日本","layer kelp 8;layer jp17044 15;steam p0,p1 40 95",
            "中国","layer soy 10;layer jp06102 8;layer jp06223 6;steam p0,p1,p2 40 95",
            "トルコ","layer beef 50;layer jp13025 25;layer jp06223 8;pan p0 sear 55 170",
            "スペイン","layer tomato 25;layer potato 40;layer egg 40;bake p0,p1,p2 45 150",
            "イタリア","layer tomato 40;layer jp06223 5;layer jp14001 5;bake p0,p1,p2 40 150",
            "フランス","layer butter 10;layer flour 40;layer egg 20;bake p0,p1,p2 40 150",
            "アメリカ","layer loaf 50;layer mince 40;layer cheese 20;bake p0,p1,p2 40 150");
        for(var e:samples.entrySet()){
            var r=TestCraft59.make(e.getValue()).discovery();
            assert r.region().equals(e.getKey()):e.getKey()+" -> "+r;
        }
        var variant=TestCraft59.make("scoop rice 120;layer onion 30;layer cheese 40").discovery();
        assert variant.parent().equals("丼")&&variant.name().contains("チーズ"):variant;

        var known=new Dish53.Result("カレーライス","日本","米料理","known","完成",.9,List.of());
        var preserved=Discovery519.read(frame,meal.blocks(),Map.of(),Map.of(),List.of(),known,List.of());
        assert preserved.name().equals("カレーライス") : "known names must be preserved";
        var techniques=Discovery519.read(frame,meal.blocks(),Map.of(),Map.of("p0","mash"),
                List.of("mash p0 1","fry old 10 180"),known,List.of());
        assert techniques.techniques().contains("つぶす");
        assert !techniques.techniques().contains("揚げる") : "stale-token actions must be ignored";
        System.out.println("TestDiscovery519: OK");
    }
}
