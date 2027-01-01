package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestWare551 {
    public static void main(String[] args)throws Exception{
        String bitten="layer loaf 60;layer ham 22;layer cheese 20;layer loaf 60;gnaw 16 21 4";
        var original=make(bitten);
        var replated=make(bitten+";replate round");
        assert replated.ware()==Ware526.ROUND&&original.snapshot().parts().equals(replated.snapshot().parts());
        assert original.blocks().stream().filter(b->b.token()!=null).toList().equals(
                replated.blocks().stream().filter(b->b.token()!=null).toList());
        reject(make("layer loaf 60;size p0 19 12 3"),"replate saucer");
        reject(make("scoop rice 200"),"replate saucer");
        String steps="ware auto;scoop rice 110";
        var small=make(steps);
        assert small.ware()==Ware526.SAUCER;
        steps+=";scoop rice 120";
        var medium=make(steps);
        assert medium.ware()==Ware526.SMALL&&volume(medium,"p0")==volume(small,"p0");
        steps+=";pour stock409 300";
        var round=make(steps);
        assert round.ware()==Ware526.ROUND&&round.snapshot().activeMg()==530000;
        assert Audit553.inspect(round).isEmpty():Audit553.inspect(round);
        var large=make("ware auto;pour water 950;eat soup 850");
        assert large.ware()==Ware526.LARGE&&large.autoWare&&large.snapshot().activeMg()==100000;
        reject(round,"pour water 1071");
        assert round.ware()==Ware526.ROUND;
        var offset=make("ware auto;layer onion 10 6 16");
        assert offset.ware().radius>small.ware().radius;
        assert make("ware auto;ware tray;layer tofu 20").ware()==Ware526.TRAY;
        var noodles=make("ware auto;layer jp01048 115;pour stock409 355;simmer p1,p0 90 95;lift p0 12");
        assert noodles.ware()==Ware526.SMALL&&Audit553.inspect(noodles).isEmpty():Audit553.inspect(noodles);
        var wide=make("layer loaf 60;size p0 23 12 3;replate auto");
        assert wide.ware()==Ware526.PLATE;
        var smallDish=make("layer tofu 55;size p0 5 5 3;replate auto");
        assert smallDish.ware()==Ware526.SAUCER&&smallDish.autoWare;
        smallDish.apply("pour stock409 500");
        assert smallDish.ware()==Ware526.ROUND;
        var deep=make("ware bowl;pour stock409 550;replate auto");
        assert deep.ware().deep()&&deep.ware().capacityMl>=550;
        reject(make("layer loaf 50"),"replate missing");
        System.out.println("TestWare551 OK");
    }
}
