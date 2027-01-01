package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestGrip571 {
    private static int bottom(CurryModel.Meal meal){
        return meal.blocks().stream().filter(b->"p0".equals(b.token())).mapToInt(CurryModel.Block::y).min().orElseThrow();
    }
    public static void main(String[] args)throws Exception{
        String tofu="layer tofu 80;size p0 8 8 5";
        var plate=make(tofu);
        for(String tool:new String[]{"spatula","sticks","tongs"}){
            var held=make(tofu+";handle p0 "+tool+" 50 6");
            assert bottom(held)==bottom(plate)+6;
            assert held.snapshot().activeMg()==80000&&volume(held,"p0")==volume(plate,"p0");
            assert held.geometryAudit().isEmpty();
            reject(held,"drop p0 1 1 6");
            reject(held,"layer rice 10");
            held.apply("settle");
            assert held.lifted()==null&&bottom(held)==bottom(plate);
        }
        var slip=make(tofu+";handle p0 sticks 5 6");
        assert slip.effect().contains("滑")&&slip.blocks().equals(plate.blocks());
        var crushed=make(tofu+";handle p0 tongs 95 6");
        assert crushed.snapshot().activeMg()==80000&&volume(crushed,"p0")<volume(plate,"p0");
        String wrap="layer loaf 80;size p0 12 10 4;layer cream 45;wrap p0,p1";
        var burst=make(wrap+";handle p0 sticks 95 5");
        assert burst.snapshot().activeMg()==125000&&burst.effect().contains("流れ出た");
        assert burst.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()==3);
        reject(make(tofu+";layer cheese 20"),"handle p0 spatula 90 12");
        reject(plate,"handle p0 fork 50 6");reject(plate,"handle p0 sticks 101 6");reject(plate,"handle p0 sticks 50 0");
        System.out.println("TestGrip571 OK");
    }
}
