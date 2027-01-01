package cooking.engine;

import static cooking.engine.TestCraft59.*;
import static cooking.engine.TestPlateOps.at;

public class TestTools578 {
    public static void main(String[] args)throws Exception{
        String loaf="layer loaf 80;size p0 12 10 8";
        reject(make(loaf),"knife p0 presscut 2 chef 1");
        var pressed=make(loaf+";knife p0 presscut 2 chef 95 x");
        assert pressed.snapshot().activeMg()==80000&&pressed.snapshot().parts().size()==2;
        assert volume(pressed,"p0")<6*10*8&&volume(pressed,"p0")==volume(pressed,"p1");
        assert pressed.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.y()+b.h()==11);

        String bowl="ware bowl;layer tofu 20;size p0 3 3 2;pour stock409 180";
        var original=make(bowl);
        var scoop=make(bowl+";spoon 16 16 4");
        int floor=scoop.blocks().stream().filter(b->b.name().equals("spoon")).mapToInt(b->b.y()).min().orElseThrow();
        for(String token:new String[]{"p0","p1"}){
            assert scoop.blocks().stream().anyMatch(b->token.equals(b.token())&&b.y()>floor);
            assert volume(scoop,token)==volume(original,token);
        }
        assert scoop.blocks().stream().anyMatch(b->b.name().equals("spoon")&&b.y()>=floor+3);
        assert "p1".equals(at(scoop,16,3,16)):"the broth should fill the scoop mark";
        var eaten=make(bowl+";spoon 16 16 4;swallow");
        assert eaten.snapshot().parts().stream().noneMatch(p->p.massMg()>=(p.token().equals("p0")?20000:180000));

        for(String tool:new String[]{"pluck","pierce"}){
            var bite=make(bowl+";"+tool+" 16 16 4");
            assert "p1".equals(at(bite,16,3,16));
            assert bite.swallow()==20000&&bite.snapshot().activeMg()==180000;
        }
        var ramen=make("ware bowl;layer jp01048 35;pour stock409 80");
        long remaining=115000;
        while(remaining>0){
            var cell=ramen.blocks().stream().filter(b->b.token()!=null).findFirst().orElseThrow();
            ramen.apply("spoon "+cell.x()+" "+cell.z()+" 6");
            long taken=ramen.swallow();
            assert taken>0;
            remaining-=taken;
            assert ramen.snapshot().activeMg()==remaining;
        }
        assert ramen.blocks().equals(Ware526.BOWL.empty().blocks);
        var lift=make("ware bowl;layer jp01039 105;pour stock409 260;lift p0 13 chopsticks");
        var tip=lift.blocks().stream().filter(b->b.name().equals("chopsticks")).findFirst().orElseThrow();
        int x=tip.x()+5,z=tip.z()+1;
        for(int dx=-1;dx<=1;dx++)assert "p0".equals(at(lift,x+dx,tip.y(),z));
        assert lift.blocks().stream().anyMatch(b->b.name().equals("broth_drip"));
        System.out.println("TestTools578 OK");
    }
}
