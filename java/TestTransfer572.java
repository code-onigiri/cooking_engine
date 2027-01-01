package cooking.engine;

import java.util.List;
import static cooking.engine.TestCraft59.reject;
import static cooking.engine.TestCascade541.centerX;

public class TestTransfer572 {
    static CurryModel.Meal serve(String script,String command)throws Exception{
        var m=CurryModel.script(List.of(script.split(";")),false);
        var before=m.snapshot();
        m.apply(command);
        var after=m.snapshot();
        assert before.grossMg()==after.grossMg()&&after.activeMg()-before.activeMg()==50000;
        assert before.parkedMg()-after.parkedMg()==50000;
        var restored=CurryModel.Meal.load(m.save());
        assert restored.blocks().equals(m.blocks())&&restored.snapshot().equals(after);
        assert m.geometryAudit().isEmpty():m.geometryAudit();
        return m;
    }
    private static void boardPour()throws Exception{
        var board=TestCraft59.make("layer flour 70;layer wheat 30;pour water 45;layer salt 5;knead p0,p1,p2,p3 60;rollingpin p0 1;noodle p0 width 3");
        var pot=TestCraft59.make("ware bowl;pour water 250");
        var pour=new CurryModel.Meal.Pour();
        var strips=board.snapshot().parts();
        for(var p:strips)pour.move(board,pot,"layer",p.token(),p.massMg(),16,16);
        assert board.snapshot().activeMg()==0&&pot.snapshot().activeMg()==400000;
        assert pot.snapshot().parts().size()==1+strips.size();
        var restored=CurryModel.Meal.load(pot.save());
        assert restored.snapshot().equals(pot.snapshot())&&restored.blocks().equals(pot.blocks());
        // These saved 5.199 transfers include the original peel weights, down to 1 mg.
        var peeled=TestCraft59.make("layer potato 140.0 12 8;prep p0 peel;dispatch p0 125978;layer jp06214 90.0 11 16;prep p0 peel;dispatch p0 81031;dispatch p2 8969;dispatch p1 14022");
        assert CurryModel.Meal.load(peeled.save()).snapshot().activeMg()==0;
        // Two identical bowls emptied one after another are not the same physical token.
        var serving=TestCraft59.make("pour water 40");
        String packet=serving.dispatch("p0",40000);
        for(int i=0;i<2;i++)pot.receive("pour",packet,16,16);
        var both=CurryModel.Meal.load(pot.save());
        assert both.snapshot().activeMg()==480000&&both.snapshot().equals(pot.snapshot());
    }
    public static void main(String[] args)throws Exception{
        double prior=0;
        for(int bearing:new int[]{0,180}){
            var bowl=TestCraft59.make("ware bowl;pour water 200");
            var plate=CurryModel.Meal.empty();
            new CurryModel.Meal.Pour().move(bowl,plate,"pour","p0",45000,16,16,12,bearing);
            assert bowl.snapshot().activeMg()==155000&&plate.snapshot().activeMg()==45000;
            assert plate.snapshot().clockSeconds()==0:"a pour does not cook the dish";
            var replay=CurryModel.Meal.load(plate.save());
            assert replay.blocks().equals(plate.blocks())&&replay.snapshot().equals(plate.snapshot());
            double center=centerX(plate,"p0");
            if(bearing==180)assert center<prior-1:"stream direction had no effect";
            prior=center;
        }
        String pot="use pot pot;add water 220;add soy 10;add chicken 90;cook simmer 180 95 0.3;plate;scoop rice 120 18 16";
        String pour="transfer pour pot main 50 12 16 12 ";
        var east=serve(pot,pour+0);var west=serve(pot,pour+180);
        String soup=east.snapshot().parts().getLast().token();
        assert centerX(east,soup)>centerX(west,soup);
        reject(east,pour+360);reject(east,"transfer slide pot main 50 16 16 8 0");
        reject(east,"transfer pour pot main 500 16 16 8 0");
        String pan="use pan pan;add beef 100;cook sear 80 180 0;plate";
        String slide="transfer slide pan p0 50 14 16 6 ";
        var right=serve(pan,slide+0);var left=serve(pan,slide+180);
        String meat=right.snapshot().parts().getFirst().token();
        assert centerX(right,meat)>centerX(left,meat);
        reject(right,"transfer pour pan p0 5 16 16 4 0");
        reject(right,"transfer slide pan p0 5 29 16 24 0");
        boardPour();
        System.out.println("TestTransfer572 OK");
    }
}
