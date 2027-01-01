package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public final class TestStress559 {
    private static int top(Meal m,String id){
        return m.blocks().stream().filter(b->id.equals(b.token())&&b.x()<=16&&b.x()+b.w()>16&&b.z()<=16&&b.z()+b.d()>16)
                .mapToInt(b->b.y()+b.h()).max().orElseThrow();
    }
    public static void main(String[] args)throws Exception{
        String stack="layer loaf 60;size p0 6 6 4;layer tofu 40;size p1 6 6 4;layer loaf 60;size p2 6 6 4";
        var before=make(stack);
        var pressed=make(stack+";squeeze p2 100");
        assert pressed.snapshot().parts().equals(before.snapshot().parts());
        assert top(pressed,"p0")<top(before,"p0");
        assert top(pressed,"p2")-top(pressed,"p1")<4;
        assert pressed.blocks().stream().anyMatch(b->"p1".equals(b.token())&&
                (b.x()<13||b.z()<13||b.x()+b.w()>19||b.z()+b.d()>19)):pressed.effect();
        var light=make(stack+";squeeze p2 1");
        assert top(light,"p2")>top(pressed,"p2");
        reject(before,"squeeze p1 80");
        reject(before,"squeeze p2 0");
        reject(before,"squeeze p2 101");
        String side="layer tofu 40;size p0 4 4 5;move p0 8 16;layer loaf 50;size p1 4 4 5;move p1 24 16";
        var unpressed=make(side);
        var separate=make(side+";squeeze p1 100");
        assert separate.blocks().stream().filter(b->"p0".equals(b.token())).toList()
                .equals(unpressed.blocks().stream().filter(b->"p0".equals(b.token())).toList());
        System.out.println("TestStress559 OK");
    }
}
