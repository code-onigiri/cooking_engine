package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

/** Edge tests: moisture/temperature-driven coating pickup, crisp/frozen-dependent peeling,
 *  steam blistering, and batter coverage in crowded bowls. */
public class TestCrust5226 {
    static long mass(Meal m,String id){
        return m.snapshot().parts().stream().filter(p->p.token().equals(id)).findFirst().orElseThrow().massMg();
    }
    static int onPlate(Meal m){
        return m.blocks().stream().filter(b->"p1".equals(b.token())&&b.y()==3).mapToInt(b->b.w()*b.d()).sum();
    }
    static int shell(Meal m,String id){
        return m.blocks().stream().filter(b->id.equals(b.token())&&b.tile()==63).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    static int lifted(Meal m){
        String effect=m.effect();
        assert effect.contains("蒸気で衣が浮いた"):effect;
        return Integer.parseInt(effect.replaceAll("[^0-9]*([0-9]+) 面","$1").replaceAll("[^0-9]",""));
    }
    public static void main(String[] args)throws Exception{
        // Pickup scales with substrate surface moisture and drops on a frying-hot surface.
        String fish="layer fish 60;size p0 14 5 3";
        var dried=make(fish+";dry p0 300 200");
        long driedMass=mass(dried,"p0");
        var fresh=make(fish+";layer ketchup 20;adhere p1,p0 60");
        var coolDry=make(fish+";dry p0 300 200;store room 1800;layer ketchup 20;adhere p2,p0 60");
        var hotDry=make(fish+";dry p0 300 200;layer ketchup 20;adhere p2,p0 60");
        long freshPick=mass(fresh,"p0")-60000,coolPick=mass(coolDry,"p0")-driedMass,hotPick=mass(hotDry,"p0")-driedMass;
        assert freshPick>coolPick&&coolPick>hotPick&&hotPick>0:"pickup "+freshPick+" "+coolPick+" "+hotPick;
        assert fresh.snapshot().grossMg()==80000&&coolDry.snapshot().grossMg()==hotDry.snapshot().grossMg();

        // A fried crust peels by its crispness: humid storage softens the weld, freezing cracks it.
        String FRIED="layer fish 60;size p0 14 5 3;layer flour 20;batter p1,p0 85;layer oil 40 16 24;size p2 4 4 1;fry p2,p0,p1 60 170";
        for(int force:new int[]{20,30}){
            var crisp=make(FRIED+";detach p1,p0 "+force);
            var soggy=make(FRIED+";store room 240;detach p1,p0 "+force);
            assert onPlate(soggy)>onPlate(crisp):"force "+force+" fresh "+onPlate(crisp)+" soggy "+onPlate(soggy);
            assert soggy.snapshot().activeMg()==crisp.snapshot().activeMg();
        }
        String eggfilm="layer fish 60;size p0 8 8 2;layer egg 20;spread p1,p0;bond p1,p0 60";
        for(int force:new int[]{30,40}){
            var warm=make(eggfilm+";detach p1,p0 "+force);
            var frozen=make(eggfilm+";store freeze 7200;detach p1,p0 "+force);
            assert onPlate(frozen)>onPlate(warm):"force "+force+" warm "+onPlate(warm)+" frozen "+onPlate(frozen);
            assert volume(frozen,"p1")==volume(warm,"p1");
        }
        reject(make(FRIED+";store room 240"),"detach p1,p0 0");
        reject(make(eggfilm),"detach p1,p0 101");

        // Steam blistering needs a set film, substrate moisture, and a weakly welded interface.
        String loaf="layer loaf 60;size p0 10 10 3";
        var moist=make(loaf+";layer crumb 10;spread p1,p0;bake p1 150 180;bond p1,p0 60");
        var dryBase=make(loaf+";dry p0 300 200;layer crumb 10;spread p1,p0;bake p1 150 180;bond p1,p0 60");
        var undercooked=make(loaf+";layer crumb 10;spread p1,p0;bake p1 40 220;bond p1,p0 60");
        assert lifted(moist)>lifted(dryBase)&&lifted(moist)>lifted(undercooked)&&lifted(undercooked)>0:
            lifted(moist)+" "+lifted(dryBase)+" "+lifted(undercooked);
        var sticky=make("layer rice 60;size p0 10 10 3;layer crumb 10;spread p1,p0;bake p1 150 180;bond p1,p0 60");
        assert lifted(moist)>lifted(sticky):"loaf "+lifted(moist)+" rice "+lifted(sticky);
        reject(make(loaf+";layer crumb 10;spread p1,p0"),"bond p1,p0 60");

        // Batter coats only free faces: a solid crowded by neighbours keeps the covered sides bare.
        String solo="layer fish 30;size p0 6 6 2;layer flour 20;size p1 4 4 1";
        var alone=make(solo+";batter p1,p0 60");
        var crowded=make("layer fish 30;size p0 6 6 2;move p0 16 16;layer beef 30;size p1 6 6 2;move p1 10 16;layer flour 20;size p2 4 4 1;batter p2,p0 60");
        int packed=0;
        for(var b:crowded.blocks())if("p0".equals(b.token())&&b.tile()==63)packed+=b.w()*b.h()*b.d();
        assert packed>0&&packed<shell(alone,"p0"):"crowded "+packed+" solo "+shell(alone,"p0");
        assert crowded.snapshot().activeMg()==80000&&alone.snapshot().activeMg()==50000;
        System.out.println("TestCrust5226 OK");
    }
}
