package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestLot582 {
    public static void main(String[] args)throws Exception{
        String base="layer potato 120;lot p0 ";
        var first=make(base+42);
        var same=make(base+42);
        var other=make(base+3);
        assert first.blocks().equals(same.blocks())&&first.effect().equals(same.effect());
        assert !first.blocks().equals(other.blocks())&&!first.effect().equals(other.effect());
        assert first.snapshot().activeMg()==120000&&other.snapshot().activeMg()==120000;
        assert volume(first,"p0")>0&&volume(other,"p0")>0;
        var split=make(base+42+";divide p0 2 x");
        assert split.snapshot().activeMg()==120000;
        assert first.palate().freshness()!=other.palate().freshness();
        assert split.palate().freshness()==first.palate().freshness();
        reject(split,"lot p1 3");
        var shared=make(base+"42;prep p0 aside;take layer serving_aside0 p0 40 16 16");
        assert shared.snapshot().activeMg()==40000&&shared.palate().freshness()==first.palate().freshness();
        var raw=make("layer potato 120");
        reject(raw,"lot p0");
        reject(raw,"lot p0 1.5");
        reject(raw,"lot p0 1 2");
    }
}
