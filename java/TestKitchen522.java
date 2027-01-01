package cooking.engine;

import java.util.*;
import java.io.IOException;
import java.nio.file.Path;

public class TestKitchen522 {
    private static Kitchen522.Vessel vessel(Kitchen522 k,String name){return k.state(-1).vessels().stream().filter(v->v.name().equals(name)).findFirst().orElseThrow();}
    private static Kitchen522.Frame act(Kitchen522 k,String v,String s){return k.action("alice",k.state(-1).revision(),v,s);}
    public static void main(String[] args)throws Exception{
        var k=new Kitchen522(new Registry524(Path.of(System.getProperty("pack524","examples/pack524"))));
        long rev=k.state(-1).revision();assert k.state(rev).vessels().isEmpty();
        var add=act(k,"board","add beef 120");assert add.vessels().size()==1&&add.equals(k.state(rev));
        try{k.action("bob",rev,"pot","add water 150");throw new AssertionError();}catch(SharedKitchen.StaleRevisionException ok){}
        act(k,"board","slice p0 dice 4 8");assert k.state(rev).full();
        act(k,"board","transfer p0 hand all");act(k,"hand","transfer p0 pan 10");
        assert Math.abs(vessel(k,"hand").massMg()-20000)<8;
        act(k,"pot","add water 250");act(k,"plate2","capacity 100");
        act(k,"pot","transfer main plate2 135");assert vessel(k,"plate2").spilledMg()==35000;
        act(k,"pan","burn sear 180 0");act(k,"pot","burn simmer 96 0.3");
        act(k,"pan","speed 5");k.pulse();act(k,"pan","advance 15");act(k,"pot","speed 0");k.pulse();
        assert Math.abs(k.state(-1).time()-20)<1e-6;
        var p=vessel(k,"pan").parts().getFirst();assert p.surfaceC()>p.centerC()&&vessel(k,"pot").tempC()>20;
        act(k,"pot","create copper example:copper_pot");act(k,"copper","add example:thick_carrot 20");
        assert vessel(k,"copper").capacityMl()==1500&&vessel(k,"copper").parts().getFirst().mm()==18;
        var now=k.state(-1);var bytes=k.save();
        for(String bad:List.of("use pan","tick 99","speed 40","advance 601","transfer main pot 900","add water NaN","add water 5\nuse pot","create pan oven","capacity -1")){
            try{act(k,"pot",bad);throw new AssertionError(bad);}catch(IllegalArgumentException ok){}
            assert now.equals(k.state(-1))&&Arrays.equals(bytes,k.save()):bad;
        }
        try{k.load(now.revision(),Arrays.copyOf(bytes,bytes.length-1));throw new AssertionError();}catch(IOException ok){}
        assert now.equals(k.state(-1));
        var plain=new Kitchen522(new Registry524());var loaded=plain.load(plain.state(-1).revision(),bytes);
        assert loaded.full()&&loaded.vessels().equals(now.vessels());
        assert Studio515.scene(k.script()+"take pour pot main 20 16 16",CurryModel.atlas()).contains("\"mass\":20.0");
        var old=CookingEngine.open();old.use("c","pot");old.add("water",50);
        assert plain.load(loaded.revision(),SessionNbt.write(old)).vessels().getFirst().massMg()==50000;
        System.out.println("TestKitchen522 OK: two burners, partial hand transfer, capacity, stale write, pack-free replay, 3D copy");
    }
}
