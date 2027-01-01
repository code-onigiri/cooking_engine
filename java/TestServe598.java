package cooking.engine;

import static cooking.engine.TestCraft59.*;

public final class TestServe598 {
    private static int floor(CurryModel.Meal meal,String id){
        return meal.blocks().stream().filter(b->id.equals(b.token())&&b.y()==3).mapToInt(b->b.w()*b.d()).sum();
    }
    public static void main(String[] args)throws Exception{
        String base="layer loaf 90;size p0 12 10 3";
        String stack=base+";layer ham 20;size p1 6 5 1";
        var before=make(stack);var after=make(stack+";arrange all");
        assert after.snapshot().activeMg()==110000&&floor(after,"p1")==0;
        for(String id:new String[]{"p0","p1"})assert volume(before,id)==volume(after,id);
        var water=make(base+";layer water 15;arrange p1");
        var jam=make(base+";layer jam 15;arrange p1");
        assert floor(water,"p1")==volume(water,"p1")&&floor(jam,"p1")<volume(jam,"p1");
        assert jam.snapshot().activeMg()==105000;
        reject(jam,"arrange p1,p1");reject(jam,"arrange p0 extra");reject(jam,"arrange p9");
        System.out.println("TestServe598 OK");
    }
}
