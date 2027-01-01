package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;
import static cooking.engine.TestManipulate543.tile;

public final class TestHeat565 {
    static int raw(Meal m){
        return m.blocks().stream().filter(b->"p0".equals(b.token())&&b.tile()==48)
            .mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    static Heat565 field(Meal m){return m.qualitySurface().heat.get("p0");}
    static int[] levels(Meal meal,boolean alongX,int gap){
        var levels=new int[32*32*32];
        // Pan juices can constrain either half. Register the parent against the blade at 15.
        int offset=gap==0?0:15-meal.blocks().stream().filter(b->"p0".equals(b.token()))
            .mapToInt(b->alongX?b.x()+b.w():b.z()+b.d()).max().orElseThrow();
        for(var b:meal.blocks())if(b.token()!=null&&b.tile()>=48&&b.tile()<=55){
            int shift="p0".equals(b.token())?offset:offset-gap;
            for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)
                levels[Craft59.at(x+(alongX?shift:0),y,z+(alongX?0:shift))]=b.tile();
        }
        return levels;
    }
    public static void main(String[] args)throws Exception{
        String steak="layer beef 180;size p0 12 10 7;pan p0 sear 140 230";
        var hot=make(steak);
        assert tile(hot,"p0",16,16,false)==55;
        assert tile(hot,"p0",10,16,false)<tile(hot,"p0",16,16,false);
        assert hot.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.tile()==48&&b.y()<=6&&b.y()+b.h()>6
            &&b.x()<=16&&b.x()+b.w()>16&&b.z()<=16&&b.z()+b.d()>16);
        assert tile(hot,"p0",16,16,true)==48;
        var thin=make("layer beef 180;size p0 12 10 2;pan p0 sear 140 230");
        assert field(thin).centerC()>field(hot).centerC()&&field(thin).coreSet()>field(hot).coreSet();
        String shorter="layer beef 180;size p0 12 10 7;pan p0 sear 70 230";
        var turned=make(shorter+";pan p0 flip;pan p0 sear 70 230");
        assert tile(turned,"p0",16,16,true)>50&&tile(turned,"p0",16,16,false)>50;
        assert tile(turned,"p0",16,16,false)<tile(hot,"p0",16,16,false);
        assert field(make(shorter)).centerC()<field(hot).centerC();
        for(String axis:new String[]{"x","z"}){
            var cut=make(steak+";section p0 "+axis+" 15 5");
            assert java.util.Arrays.equals(levels(hot,true,0),levels(cut,axis.equals("x"),5));
        }
        var rested=make(steak+";residual p0 180");
        assert raw(rested)<raw(hot);
        assert field(rested).centerC()>field(hot).centerC();
        var cold=make(steak+";store chill 3600");
        assert field(cold).centerC()<field(hot).centerC()&&field(cold).coreSet()>=field(hot).coreSet();
        assert tile(rested,"p0",16,16,false)==55;
        assert rested.snapshot().grossMg()==hot.snapshot().grossMg()&&volume(rested,"p0")==volume(hot,"p0");
        assert rested.snapshot().clockSeconds()>hot.snapshot().clockSeconds();
        reject(rested,"residual p0 0");reject(rested,"residual p0 601");
        System.out.println("TestHeat565 OK");
    }
}
