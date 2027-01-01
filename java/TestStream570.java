package cooking.engine;

import static cooking.engine.TestCraft59.*;
import static cooking.engine.TestCascade541.centerX;

public final class TestStream570 {
    private static double centerZ(CurryModel.Meal m){
        double sum=0;
        for(var b:m.blocks())if("p0".equals(b.token()))sum+=(b.z()+(b.d()-1)*.5)*b.w()*b.h()*b.d();
        return sum/volume(m,"p0");
    }

    public static void main(String[] args)throws Exception{
        String water="pour water 45 16 16";
        var start=make(water);
        var east=make(water+";trickle p0 8 0");
        var west=make(water+";trickle p0 8 180");
        var south=make(water+";trickle p0 8 90");
        assert centerX(east,"p0")>centerX(start,"p0")&&centerX(start,"p0")>centerX(west,"p0");
        assert centerZ(south)>centerZ(start);
        assert volume(east,"p0")==volume(start,"p0")&&east.snapshot().activeMg()==45000;
        var jam=make("pour jam 45 16 16;trickle p0 8 0");
        assert centerX(jam,"p0")<centerX(east,"p0");
        String cheese="layer beef 100;size p0 8 8 5;layer cheese 50;melt p1 90 95";
        var melted=make(cheese);var drawn=make(cheese+";trickle p1 12 30");
        assert volume(melted,"p1")==volume(drawn,"p1")&&drawn.snapshot().activeMg()==melted.snapshot().activeMg();
        assert !drawn.blocks().equals(melted.blocks());
        reject(make("layer cheese 50"),"trickle p0 10 0");
        for(String args2:new String[]{"0 0","601 0","1 -1","1 360"})reject(start,"trickle p0 "+args2);

        String bowl="ware bowl;layer jp01048 105;pour stock409 260";
        var soup=make(bowl);
        var lifted=make(bowl+";lift p0 13 chopsticks");
        var drop=lifted.blocks().stream().filter(b->b.name().equals("broth_drip")).findFirst().orElseThrow();
        assert "p1".equals(drop.token());
        assert lifted.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.y()==drop.y()+1&&
                b.x()<=drop.x()&&drop.x()<b.x()+b.w()&&b.z()<=drop.z()&&drop.z()<b.z()+b.d());
        assert volume(lifted,"p1")==volume(soup,"p1")&&lifted.snapshot().activeMg()==365000;
        assert volume(make(bowl+";lift p0 13 chopsticks;lift p0 15 fork"),"p1")==volume(soup,"p1");
        System.out.println("TestStream570 OK");
    }
}
