package cooking.engine;

import static cooking.engine.TestCraft59.*;

public final class TestSoft548 {
    private static int bottom(CurryModel.Meal meal,int x){
        return meal.blocks().stream().filter(b->"p1".equals(b.token())&&b.x()<=x&&x<b.x()+b.w())
            .mapToInt(CurryModel.Block::y).min().orElseThrow();
    }

    public static void main(String[] args)throws Exception{
        String sheet="layer loaf 50;size p0 2 4 5;move p0 16 16;layer loaf 40;size p1 14 4 2;move p1 16 16";
        var flat=make(sheet);
        var shortRest=make(sheet+";relax p1 1");
        var draped=make(sheet+";relax p1 120");
        assert bottom(draped,16)==bottom(flat,16);
        assert bottom(draped,22)<bottom(shortRest,22);
        assert bottom(draped,22)==bottom(draped,9);
        String weighted=sheet+";layer ham 160;size p2 4 4 1;move p2 21 16;relax p1 120";
        var loaded=make(weighted);
        assert bottom(loaded,22)<bottom(draped,22);
        assert bottom(loaded,9)==bottom(draped,9);
        var released=make(weighted+";move p2 16 16;relax p1 120");
        assert bottom(released,22)>bottom(loaded,22);
        assert released.snapshot().activeMg()==250000;
        var initialLoad=make(weighted.substring(0,weighted.lastIndexOf(';')));
        assert volume(released,"p1")==volume(flat,"p1")&&volume(released,"p2")==volume(initialLoad,"p2");
        assert released.snapshot().clockSeconds()-initialLoad.snapshot().clockSeconds()==240;
        reject(flat,"relax p1 0");reject(flat,"relax p0,p1 5");
        System.out.println("TestSoft548 OK");
    }
}
