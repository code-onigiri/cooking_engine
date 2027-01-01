package cooking.engine;

import static cooking.engine.TestCraft59.*;

public final class TestAge587 {
    public static void main(String[] args)throws Exception{
        String rice="scoop rice 80;store ";
        var cold=make(rice+"chill 86400");
        var chilled=cold.age("p0");
        var room=make(rice+"room 86400").age("p0");
        var frozen=make(rice+"freeze 86400").age("p0");
        assert room.spoilage()>chilled.spoilage()&&chilled.spoilage()>frozen.spoilage();
        assert room.oxidation()>chilled.oxidation()&&room.drying()>chilled.drying();
        assert chilled.maturation()>frozen.maturation()&&frozen.freezerBurn()>0&&chilled.freezerBurn()==0;
        var hot=make(rice+"chill 86400;reheat p0 180 120");
        var state=hot.age("p0");
        assert state.reheats()==1&&state.spoilage()==chilled.spoilage()&&state.drying()>chilled.drying();
        assert hot.snapshot().parts().getFirst().tempC()>cold.snapshot().parts().getFirst().tempC();
        assert cold.snapshot().activeMg()==80000&&hot.snapshot().grossMg()==80000;
        assert CurryModel.Meal.load(hot.save()).age("p0").equals(state);
        var spoiled=make("layer tofu 80;store room 172800;reheat p0 120 140");
        var grade=Quality560.evaluate(spoiled,java.util.List.of());
        assert grade.score()==0&&grade.faults().contains("腐敗"):grade;
        reject(hot,"reheat p0 0 100");reject(hot,"reheat p0 60 181");
        assert hot.age("p0").equals(state);
        System.out.println("TestAge587 OK");
    }
}
