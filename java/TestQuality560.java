package cooking.engine;

import java.util.*;
import static cooking.engine.TestCraft59.make;

public final class TestQuality560 {
    private static Quality560 grade(String steps)throws Exception{
        var meal=make(steps);
        var saved=meal.save();
        var result=Quality560.evaluate(meal,Audit553.inspect(meal));
        assert Arrays.equals(saved,meal.save());
        assert result.score()>=0&&result.score()<=100:result;
        assert result.faults().size()==result.advice().size()&&result.advice().stream().noneMatch(String::isBlank):result;
        return result;
    }
    public static void main(String[] args)throws Exception{
        var sushi=grade("scoop rice 80;grip p0 oval;layer jp10134 25;layer jp09004 5");
        var raw=grade("layer chicken 100");
        assert sushi.faults().isEmpty()&&raw.faults().contains("加熱不足")&&raw.score()<sushi.score():raw;
        var burnt=grade("layer beef 120;pan p0 sear 160 220;pan p0 flip");
        assert burnt.faults().contains("焦げ"):burnt;

        String phases="layer water 30;layer oil 40";
        String split=phases+";whisk p0,p1 emulsify 10;rest p0,p1 90";
        var broken=grade(split);
        assert broken.faults().contains("乳化の分離"):broken;
        assert grade(phases).score()>broken.score();
        assert grade(phases+";whisk p0,p1 emulsify 180;rest p0,p1 90").score()>broken.score();
        assert grade(split+";whisk p0,p1 emulsify 180").score()>broken.score();

        String sheet="layer flour 50;size p0 8 8 2";
        var torn=grade(sheet+";stretch p0 12 12;equip board");
        assert torn.faults().contains("皮の破れ")&&grade(sheet).score()>torn.score():torn;
        String stew="pour water 500;layer potato 65";
        var collapsed=grade(stew+";simmer p0,p1 600 100;simmer p0,p1 600 100");
        assert collapsed.faults().contains("煮崩れ")&&grade(stew+";simmer p0,p1 30 95").score()>collapsed.score():collapsed;
    }
}
