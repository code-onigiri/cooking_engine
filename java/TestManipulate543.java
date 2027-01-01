package cooking.engine;

import cooking.engine.CurryModel.Meal;

/** Replay coverage for hand tools: every meal made here is also serialized and replayed by TestCraft59.make. */
public class TestManipulate543 {
    static int[] span(Meal m,String token){
        int lx=99,hx=-1,lz=99,hz=-1;
        for(var b:m.blocks())if(token.equals(b.token())){
            lx=Math.min(lx,b.x());hx=Math.max(hx,b.x()+b.w());
            lz=Math.min(lz,b.z());hz=Math.max(hz,b.z()+b.d());
        }
        assert hx>=0:token;
        return new int[]{lx,hx,lz,hz};
    }
    static double centerX(Meal m,String token){var s=span(m,token);return (s[0]+s[1])/2.;}
    static double centerZ(Meal m,String token){var s=span(m,token);return (s[2]+s[3])/2.;}
    static int tile(Meal m,String token,int x,int z,boolean top){
        int level=-1,y=top?-1:999;
        for(var b:m.blocks())if(token.equals(b.token())&&x>=b.x()&&x<b.x()+b.w()&&z>=b.z()&&z<b.z()+b.d()){
            int face=top?b.y()+b.h()-1:b.y();
            if(top?face>y:face<y){y=face;level=b.tile();}
        }
        assert level>=0:token;
        return level;
    }
    public static void main(String[] args)throws Exception{
        String browned="layer beef 80;size p0 8 5 4;pan p0 sear 85 190";
        var seared=TestCraft59.make(browned);
        var flipped=TestCraft59.make(browned+";spatula p0 flip");
        assert tile(seared,"p0",16,16,false)>tile(flipped,"p0",16,16,false);
        assert tile(seared,"p0",16,16,true)<tile(flipped,"p0",16,16,true);

        String tossBase="layer beef 60;size p0 8 5 3";
        var weak=TestCraft59.make(tossBase+";pan p0 toss 1");
        var strong=TestCraft59.make(tossBase+";pan p0 toss 95");
        assert weak.effect().contains("裏返らなかった")&&strong.effect().contains("振って返した");
        assert !weak.blocks().equals(strong.blocks());
        TestCraft59.make(tossBase+";pan p0 toss");
        TestCraft59.reject(weak,"pan p0 toss 0");
        TestCraft59.reject(weak,"pan p0 toss 101");

        var moved=TestCraft59.make("layer beef 60;size p0 8 5 3;tongs p0 grip;tongs held move 10 12;tongs held release");
        var s=span(moved,"p0");
        assert s[0]==6&&s[1]==14&&s[2]==10&&s[3]==15;
        var direct=TestCraft59.make("layer beef 60;size p0 8 5 3;tongs p0 move 10 12");
        assert span(direct,"p0")[0]==6;
        var emptyTongs=TestCraft59.make("layer beef 40");
        TestCraft59.reject(emptyTongs,"tongs held move 10 12");
        TestCraft59.reject(emptyTongs,"tongs held release");
        var fullTongs=TestCraft59.make("layer beef 40;tongs p0 grip");
        TestCraft59.reject(fullTongs,"tongs p0 grip");

        var xcut=TestCraft59.make("layer beef 80;size p0 8 5 3;knife p0 cut 2 x");
        var zcut=TestCraft59.make("layer beef 80;size p0 8 5 3;knife p0 cut 2 z");
        assert xcut.snapshot().parts().size()==2&&zcut.snapshot().parts().size()==2;
        assert centerX(xcut,"p1")>centerX(xcut,"p0");
        assert centerZ(zcut,"p1")>centerZ(zcut,"p0");
        var forced=TestCraft59.make("layer beef 80;size p0 8 5 3;knife p0 cut 2 chef 100 z");
        assert forced.snapshot().parts().size()==2&&centerZ(forced,"p1")>centerZ(forced,"p0");
        TestCraft59.reject(xcut,"knife p0 cut 2 y");
        TestCraft59.reject(xcut,"knife p0 cut 2 chef 100 y");
        System.out.println("TestManipulate543 OK: spatula flip, measured toss, tongs, knife axes");
    }
}
