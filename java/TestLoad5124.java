package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public final class TestLoad5124 {
    private static int bottom(Meal m,String id,int x){
        return m.blocks().stream().filter(b->id.equals(b.token())&&b.x()<=x&&x<b.x()+b.w()
                &&b.z()<=16&&16<b.z()+b.d()).mapToInt(b->b.y()).min().orElseThrow();
    }
    private static int footprint(Meal m){
        return m.blocks().stream().filter(b->"p0".equals(b.token())&&b.y()==3).mapToInt(b->b.w()*b.d()).sum();
    }
    public static void main(String[] args)throws Exception{
        String base="layer loaf 80;size p0 18 16 4;layer mince ";
        var light=make(base+"20");var heavy=make(base+"150");
        assert bottom(heavy,"p1",16)<bottom(light,"p1",16);
        assert TestGeometry544.extent(heavy,"p0",16,16)<TestGeometry544.extent(light,"p0",16,16);
        assert heavy.snapshot().activeMg()==230000;
        var rice=make("scoop rice 150");var pressed=make("scoop rice 150;layer mince 150");
        assert footprint(pressed)>footprint(rice);
        assert pressed.snapshot().activeMg()==300000;
        String filling="layer loaf 80;layer tomato 60 20 16;size p1 8 8 ";
        var thick=make(filling+"5;layer loaf 65");var thin=make(filling+"1;layer loaf 65");
        assert bottom(thick,"p2",21)-bottom(thick,"p2",9)>bottom(thin,"p2",21)-bottom(thin,"p2",9);
        String bun="layer jp01213 60",patty=";layer mince 115";
        var single=make(bun+patty+";"+bun);var triple=make(bun+patty.repeat(3)+";"+bun);
        assert bottom(triple,"p4",16)>bottom(single,"p2",16);
        assert triple.snapshot().activeMg()==465000;
        reject(triple,"layer mince 150 32 16");
        System.out.println("TestLoad5124 OK");
    }
}
