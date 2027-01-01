package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public class TestCoat549 {
    static long mass(Meal m,String id){
        return m.snapshot().parts().stream().filter(p->p.token().equals(id)).findFirst().orElseThrow().massMg();
    }
    static int wetFloor(Meal m){
        return m.blocks().stream().filter(b->"p0".equals(b.token())&&b.tile()==59).mapToInt(b->b.y()).min().orElseThrow();
    }
    static int shell(Meal m){
        return m.blocks().stream().filter(b->b.tile()==63&&"p0".equals(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    static final String FRIED="layer fish 60;size p0 14 5 3;layer flour 20;batter p1,p0 85;layer oil 40 16 24;size p2 4 4 1;fry p2,p0,p1 60 170";
    static final String PATCH=FRIED+";layer water 15;size p3 5 4 1";
    static void localDip(Meal before,Meal after){
        int wet=0;
        for(var b:after.blocks())if("p0".equals(b.token())&&b.tile()==59){
            wet+=b.w()*b.h()*b.d();
            for(int x=b.x();x<b.x()+b.w();x++)for(int z=b.z();z<b.z()+b.d();z++){
                int u=x,v=z;
                assert before.blocks().stream().anyMatch(s->"p3".equals(s.token())&&s.y()==b.y()+b.h()
                    &&u>=s.x()&&u<s.x()+s.w()&&v>=s.z()&&v<s.z()+s.d()):b;
            }
        }
        assert wet>0&&shell(after)>0&&shell(after)+wet==shell(before);
        assert mass(after,"p0")>mass(before,"p0")&&after.snapshot().grossMg()==before.snapshot().grossMg();
        assert TestContact538.get(after,"p0").crisp()<TestContact538.get(before,"p0").crisp();
    }
    public static void main(String[] args)throws Exception{
        String wet="layer loaf 60;pour ketchup 30";
        var before=make(wet);var shortDip=make(wet+";adhere p1,p0 5");var soaked=make(wet+";adhere p1,p0 120");
        assert mass(before,"p0")<mass(shortDip,"p0")&&mass(shortDip,"p0")<mass(soaked,"p0");
        assert mass(soaked,"p0")+mass(soaked,"p1")==90000&&volume(soaked,"p1")>0;
        reject(before,"adhere p1,p0 0");
        var both=make("layer loaf 40;layer water 30;layer loaf 40;adhere p1,p0,p2 60");
        assert mass(both,"p0")>40000&&mass(both,"p2")>40000&&both.snapshot().activeMg()==110000;
        reject(make("layer loaf 40 8 16;size p0 4 4 2;layer ketchup 15 24 16;size p1 4 4 1"),"adhere p1,p0 20");
        String fish="layer fish 60;size p0 14 5 3;layer flour ";
        var thin=make(fish+"5;batter p1,p0 10");var thick=make(fish+"20;batter p1,p0 85");
        assert shell(thin)<shell(thick)&&mass(thin,"p0")+mass(thin,"p1")==65000;
        String stack="layer loaf 80;size p0 10 10 4;layer cheese 40;size p1 10 10 2";
        reject(make(stack),"adhere p1,p0 30");
        var hot=make(stack+";bake p1 90 180;adhere p1,p0 30");
        assert hot.snapshot().grossMg()==120000&&volume(hot,"p0")==volume(make(stack),"p0");
        assert hot.blocks().stream().anyMatch(b->b.tile()==58&&b.y()<7);
        reject(make(stack),"bond p1,p0 60");
        String cheese=stack+";bake p1 90 180";
        var melted=make(cheese);var fused=make(cheese+";bond p1,p0 60");
        assert mass(fused,"p0")>mass(melted,"p0")&&fused.snapshot().grossMg()==120000;
        assert fused.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.tile()==58);
        assert volume(fused,"p0")+volume(fused,"p1")==volume(melted,"p0")+volume(melted,"p1");
        String crust="layer loaf 60;size p0 10 10 3;layer crumb 10;spread p1,p0";
        reject(make(crust),"bond p1,p0 60");
        String cooked=crust+";bake p1 90 180";
        var puffed=make(cooked+";bond p1,p0 60");
        assert volume(puffed,"p1")==volume(make(cooked),"p1");
        for(int y:new int[]{6,7})assert puffed.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.tile()==63&&b.y()==y);
        String sauce="layer loaf 60;size p0 10 10 6;layer ketchup 30;spread p1,p0";
        var first=make(sauce+";bond p1,p0 5");
        reject(first,"bond p1,p0 0");reject(first,"bond p1,p0 601");
        var second=make(sauce+";bond p1,p0 5;bond p1,p0 5");
        var deep=make(sauce+";bond p1,p0 240");
        assert wetFloor(first)>wetFloor(second)&&wetFloor(second)>wetFloor(deep);
        assert mass(first,"p0")<mass(second,"p0")&&mass(second,"p0")<mass(deep,"p0");
        assert mass(deep,"p0")+mass(deep,"p1")==90000;
        for(String film:new String[]{"egg","ketchup"}){
            String meal="layer fish 60;size p0 8 8 2;layer "+film+" 20;spread p1,p0";
            var joined=make(meal+";bond p1,p0 60");
            var separated=make(meal+";bond p1,p0 60;detach p1,p0 100");
            assert mass(joined,"p0")>60000&&mass(joined,"p1")>0;
            assert mass(separated,"p0")==mass(joined,"p0")&&separated.snapshot().activeMg()==80000;
            assert volume(separated,"p0")>volume(make(meal),"p0")&&volume(separated,"p1")==volume(joined,"p1");
        }
        var fried=make(FRIED);var humid=make(FRIED+";store room 240");
        var light=make(FRIED.replace("flour 20","flour 5"));
        assert TestContact538.get(light,"p0").centerC()>TestContact538.get(fried,"p0").centerC();
        assert shell(humid)<shell(fried)&&volume(humid,"p0")==volume(fried,"p0");
        assert mass(humid,"p0")==mass(fried,"p0");
        assert TestContact538.get(humid,"p0").crisp()<TestContact538.get(fried,"p0").crisp();
        var patch=make(PATCH);
        localDip(patch,make(PATCH+";soak p3,p0 30"));
        localDip(patch,make(PATCH+";contact p3,p0 30"));
        System.out.println("TestCoat549 OK");
    }
}
