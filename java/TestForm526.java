package cooking.engine;

import static cooking.engine.TestCraft59.make;

public final class TestForm526 {
    public static void main(String[] args)throws Exception {
        var ball=make("layer tofu 80;size p0 8 8 8;sculpt p0 ball 8");
        assert ball.snapshot().activeMg()==80000&&TestCraft59.volume(ball,"p0")>0;
        var tube=make("layer tofu 80;size p0 8 8 3;sculpt p0 tube 8");
        assert tube.snapshot().activeMg()==80000&&TestCraft59.volume(tube,"p0")>0;
        var roughA=make("variant 42;layer tofu 80;size p0 8 8 5;sculpt p0 rough 8");
        var roughB=make("variant 42;layer tofu 80;size p0 8 8 5;sculpt p0 rough 8");
        assert roughA.blocks().equals(roughB.blocks());
        var noodles=make("layer jp01039 60;size p0 10 4 3;lift p0 12");
        assert noodles.snapshot().activeMg()==60000&&TestCraft59.volume(noodles,"p0")>1;
        String cup="layer flour 40;size p0 10 10 1;layer mince 25;stuff p0 p1;";
        var open=make(cup+"crimp p0 open");
        var twist=make(cup+"crimp p0 twist");
        var pleat=make(cup+"crimp p0 pleat");
        for(var m:new cooking.engine.CurryModel.Meal[]{open,twist,pleat})assert m.snapshot().activeMg()==65000&&TestCraft59.volume(m,"p1")>0;
        assert !open.blocks().equals(pleat.blocks())&&!twist.blocks().equals(pleat.blocks());
        int openTop=open.blocks().stream().filter(b->"p0".equals(b.token())).mapToInt(b->b.y()+b.h()).max().orElseThrow();
        int twistTop=twist.blocks().stream().filter(b->"p0".equals(b.token())).mapToInt(b->b.y()+b.h()).max().orElseThrow();
        assert open.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()+b.h()>=openTop-1);
        assert twist.blocks().stream().noneMatch(b->"p1".equals(b.token())&&b.y()+b.h()>=twistTop);
        assert noodles.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.y()+b.h()>15);
        assert noodles.blocks().stream().filter(b->b.name().equals("chopsticks")).anyMatch(tool->
                noodles.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.y()<=tool.y()+1&&b.y()+b.h()>tool.y()+1
                        &&b.z()<=tool.z()&&b.z()+b.d()>tool.z()&&b.x()<tool.x()+tool.w()&&b.x()+b.w()>tool.x()));
        var stew=make("layer pork 100;layer potato 80;layer water 500;simmer p2,p0,p1 600 95");
        assert stew.snapshot().parts().size()==3&&stew.snapshot().activeMg()>0;
        var meat=make("layer beef 60");
        TestCraft59.reject(meat,"lift p0 10");
        var partial=make(cup+"crimp p0 open;eat p1 10");
        assert partial.snapshot().activeMg()<65000&&partial.snapshot().activeMg()>0;
        var gyoza=make(cup+"crimp p0 twist;pan p0,p1 sear 60 160");
        assert gyoza.snapshot().activeMg()>0&&TestCraft59.volume(gyoza,"p0")>0&&TestCraft59.volume(gyoza,"p1")>0;
        System.out.println("TestForm526 OK");
    }
}
