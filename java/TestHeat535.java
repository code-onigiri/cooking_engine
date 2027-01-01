package cooking.engine;

import static cooking.engine.TestCraft59.make;
import static cooking.engine.TestCraft59.volume;

public final class TestHeat535 {
    public static void main(String[] args) throws Exception {
        for (String method : new String[]{"pan", "steam", "bake"}) {
            int temperature = method.equals("steam") ? 100 : 180;
            var meat = make("layer beef 60;" + method + " p0 " + (method.equals("pan")?"sear ":"") + "120 " + temperature);
            assert meat.snapshot().grossMg() == 60000;
            assert meat.snapshot().parts().stream().anyMatch(p -> p.tempC() > 45);
            assert meat.effect().contains("収縮") || meat.effect().contains("肉が反り返った");
        }

        var bread = make("layer loaf 60;bake p0 120 180");
        assert bread.snapshot().grossMg() == 60000;
        assert bread.effect().contains("膨張");
        assert volume(bread, "p0") > 0;

        var fish=make("layer fish 90;size p0 12 8 3;pan p0 sear 120 170");
        assert volume(fish,"p0")<288&&fish.snapshot().grossMg()==90000;
        String skin="layer jp10134 90;size p0 12 8 4;anatomy p0";
        var grilled=make(skin+";bake p0 160 180");
        assert grilled.effect().contains("皮が縮んだ"):grilled.effect();
        assert TestCut596.tissue(grilled,"skin")<TestCut596.tissue(make(skin),"skin");
        assert grilled.snapshot().grossMg()==90000;
        var steak=make("layer beef 120;size p0 12 8 3;pan p0 sear 90 185");
        assert steak.blocks().stream().anyMatch(b->b.name().equals("juices")&&b.token()!=null);
        assert steak.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.y()+b.h()>6);
        var leaf = make("layer jp06312 60;size p0 10 8 4;steam p0 120 100");
        assert volume(leaf,"p0")<320;
        assert leaf.snapshot().grossMg() == 60000;
        assert leaf.effect().contains("軟化");
        System.out.println("TestHeat535 OK");
    }
}
