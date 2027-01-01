package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public final class TestStack579 {
    private static int left(Meal m){
        return m.blocks().stream().filter(b->"p1".equals(b.token())).mapToInt(b->b.x()).min().orElseThrow();
    }
    private static int center(Meal m,String id,boolean alongX){
        return (int)(m.blocks().stream().filter(b->id.equals(b.token()))
            .mapToLong(b->(long)(2*(alongX?b.x():b.z())+(alongX?b.w():b.d()))*b.w()*b.h()*b.d()).sum()
            /m.blocks().stream().filter(b->id.equals(b.token())).mapToLong(b->(long)b.w()*b.h()*b.d()).sum());
    }
    public static void main(String[] args)throws Exception{
        String stack="layer loaf 60;size p0 10 10 4;layer tofu 40;size p1 10 10 6;layer loaf 60;size p2 10 10 4";
        String push=";stackpress p0,p1,p2 100 ";
        var before=make(stack);var soft=make(stack+push+"0");
        assert soft.snapshot().parts().equals(before.snapshot().parts());
        assert volume(soft,"p1")<volume(before,"p1")&&left(soft)>left(before);
        assert left(soft)>left(make(stack.replace("tofu","jp06214")+push+"0"));
        assert left(soft)>left(make(stack.replace("10 10 6","10 10 1")+push+"0"));
        assert left(make(stack+push+"180"))<left(before);
        reject(before,"stackpress p0,p2 100 0");
        reject(before,"stackpress p0,p1,p2 100 360");

        String meal="layer jp09004 5;size p0 18 14 1;layer rice 80;layer egg 18;wrap p0 p1 p2";
        var sealed=make(meal);String open=meal+";unwrap p0,p1,p2";
        var exposed=make(open);var closed=make(open+";rewrap p0,p1,p2");
        assert volume(exposed,"p0")<volume(closed,"p0");
        assert sealed.snapshot().parts().equals(closed.snapshot().parts());
        for(String id:new String[]{"p1","p2"}){
            assert volume(sealed,id)==volume(exposed,id)&&volume(exposed,id)==volume(closed,id);
        }
        assert Audit553.inspect(exposed).isEmpty()&&Audit553.inspect(closed).isEmpty();
        reject(exposed,"unwrap p0,p1,p2");
        reject(closed,"rewrap p0,p1,p2");

        var aligned=make("layer loaf 80 12 16;size p0 8 8 1;layer ham 20 12 16;size p1 4 4 1");
        var arranged=make("layer loaf 80 12 16;size p0 8 8 1;layer ham 20 12 16;size p1 4 4 1;arrange all");
        for(String id:new String[]{"p0","p1"}){
            assert center(arranged,id,true)==center(aligned,id,true):id+" shifted despite stable placement";
            assert center(arranged,id,false)==center(aligned,id,false):id+" shifted despite stable placement";
        }
        System.out.println("TestStack579 OK");
    }
}
