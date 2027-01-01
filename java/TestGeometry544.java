package cooking.engine;

import java.util.*;
import static cooking.engine.TestCraft59.*;

public class TestGeometry544 {
    static int extent(CurryModel.Meal meal,String id,int x,int z){
        int height=0;
        for(var b:meal.blocks())if(id.equals(b.token())&&x>=b.x()&&x<b.x()+b.w()&&z>=b.z()&&z<b.z()+b.d())height+=b.h();
        return height;
    }
    public static void main(String[] args)throws Exception{
        var bun=make("layer jp01213 55");
        assert extent(bun,"p0",16,16)>extent(bun,"p0",23,16)&&extent(bun,"p0",23,16)>0;
        var flat=make("layer flour 65;layer water 35;knead p0,p1 60;proof p0 1500 31;pizza p0 20");
        assert extent(flat,"p0",16,16)==1&&extent(flat,"p0",25,16)==2;
        for(String tool:List.of("pan","pot","sieve","board","knife","oven")){
            var filled=make("layer loaf 75;size p0 22 16 4;layer tomato 60;equip "+tool);
            assert filled.blocks().stream().allMatch(b->b.x()>=0&&b.y()>=0&&b.z()>=0&&b.x()+b.w()<=32&&b.y()+b.h()<=32&&b.z()+b.d()<=32);
            assert filled.snapshot().grossMg()==135000;
        }
        var skew=make("layer ham 40;size p0 8 6 2;equip board;tongs p0 grip;tongs held move 10 12");
        assert skew.blocks().stream().anyMatch(b->b.name().equals("tool_jaw"));
        assert TestPlateOps.at(skew,10,3,12)==null;
        skew.apply("tongs held release");
        assert "p0".equals(TestPlateOps.at(skew,10,3,12));
        var flipped=make("equip pan;layer beef 120;size p0 12 9 4;pan p0 sear 80 185;spatula p0 flip");
        var blade=flipped.blocks().stream().filter(b->b.name().equals("tool_spatula")).findFirst().orElseThrow();
        assert flipped.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.y()==blade.y()+blade.h()
            &&b.x()<blade.x()+blade.w()&&blade.x()<b.x()+b.w()&&b.z()<blade.z()+blade.d()&&blade.z()<b.z()+b.d());
        flipped.apply("pan p0 sear 60 175");
        assert flipped.blocks().stream().noneMatch(b->b.name().equals("tool_spatula"));
        String stack="layer loaf 60;layer ham 30;layer cheese 15;layer loaf 50";
        for(String axis:List.of("x","z")){
            var sliced=make(stack+";equip knife;knife p0,p1,p2,p3 cut 2 "+axis);
            var edge=sliced.blocks().stream().filter(b->b.name().equals("tool_edge")).findFirst().orElseThrow();
            assert (edge.d()>edge.w())==axis.equals("x");
            assert sliced.snapshot().parts().size()==8&&sliced.snapshot().grossMg()==155000;
        }
        var bitten=make(stack+";bite 16 16 4;layer tomato 35");
        assert bitten.snapshot().activeMg()<190000&&bitten.snapshot().parkedMg()>0;
        System.out.println("TestGeometry544 OK");
    }
}
