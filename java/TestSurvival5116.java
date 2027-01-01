package cooking.engine;

import java.util.Set;
import static cooking.engine.TestCraft59.*;

public final class TestSurvival5116 {
    public static void main(String[] args)throws Exception{
        var meal=make("harvest potato 80;store chill 60;prep p0 wash;steam p0 90 100;replate japanese;eat all 1000");
        assert meal.dirtyWare().equals(Set.of(Ware526.PLATE,Ware526.JAPANESE));
        reject(meal,"harvest jp06214 60");
        double start=meal.snapshot().clockSeconds();
        meal.apply("washware japanese");
        reject(meal,"washware japanese");
        reject(meal,"harvest flour 60");
        meal.apply("harvest jp06214 60");
        reject(meal,"replate plate");
        meal.apply("washware plate");
        var loaded=CurryModel.Meal.load(meal.save());
        assert loaded.dirtyWare().isEmpty()&&loaded.washWaterMl()==200;
        assert Math.abs(loaded.snapshot().clockSeconds()-start-20)<1e-5;
        assert loaded.snapshot().activeMg()==60000&&loaded.snapshot().equals(meal.snapshot());
        var table=Menu54.open("plate");
        table.harvest("cook",0,"potato",80,16,16);
        try{table.harvest("guest",0,"egg",55,16,16);throw new AssertionError();}
        catch(SharedTable.StaleRevisionException expected){assert expected.actual==1;}
        assert table.snapshot().activeMg()==80000;
        System.out.println("TestSurvival5116 OK");
    }
}
