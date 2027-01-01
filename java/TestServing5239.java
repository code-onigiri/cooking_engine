package cooking.engine;

import java.util.*;
import static cooking.engine.TestCraft59.*;

/** Milligrams must survive the path from board to plate, through a save and the last bite. */
public final class TestServing5239 {
    private static void audit(CurryModel.Meal meal,long mg){
        var frame=meal.snapshot();
        assert frame.activeMg()==mg:frame.activeMg()+" != "+mg;
        assert frame.parts().stream().mapToLong(CookingEngine.Part::massMg).sum()==mg;
        var drawn=new HashSet<String>();
        for(var b:meal.qualityBlocks())if(b.token()!=null)drawn.add(b.token());
        for(var p:frame.parts())assert drawn.remove(p.token()):"invisible "+p.token();
        assert drawn.isEmpty():drawn;
        assert meal.geometryAudit().isEmpty():meal.geometryAudit();
    }
    public static void main(String[] args)throws Exception{
        // The same aimed spoonful weighed 33.207 g on the 5.219 grid.
        var bytes=new java.io.ByteArrayOutputStream();
        byte[] empty=CurryModel.Meal.empty().save();
        bytes.write(empty,0,empty.length-2);
        var log=new java.io.DataOutputStream(bytes);
        log.writeShort(6);
        for(String event:List.of("layer beef 150.0 16 15","pan p0 sear 110 185","pan p0 flip",
                                  "pan p0 sear 110 185","spoon 15 17 4","swallow"))log.writeUTF(event);
        var old=CurryModel.Meal.load(bytes.toByteArray());
        assert old.snapshot().activeMg()==116793:old.snapshot().activeMg();
        assert Arrays.equals(old.save(),bytes.toByteArray());
        old.apply("layer tofu 20");
        var reopened=CurryModel.Meal.load(old.save());
        assert reopened.snapshot().activeMg()==136793&&reopened.blocks().equals(old.blocks());
        for(int angle=0;angle<360;angle+=15){
            var board=make("layer potato 73.021;size p0 8 8 4;move p0 16 16;section p0 stroke 16 16 "+angle);
            audit(board,73021);
            var plate=make("layer loaf 40;size p0 14 14 2");
            var piece=board.snapshot().parts().getLast();
            plate.receive("layer",board.dispatch(piece.token(),piece.massMg()),16,16,(angle/90)%4);
            audit(board,73021-piece.massMg());
            long plated=40000+piece.massMg();
            plate.apply("carrytilt 6 -4");
            audit(plate,plated);
            var table=SharedTable.placed(plate);
            table.eat("a",table.revision(),"p0",40);
            audit(table.meal(),piece.massMg());
            var restored=SharedTable.load(table.save());
            assert restored.meal().blocks().equals(plate.blocks());
            restored.eat("b",restored.revision(),"all",1000);
            audit(restored.meal(),0);
            assert board.snapshot().activeMg()+restored.intake("a").massMg()+restored.intake("b").massMg()==113021;
        }
        var bowl=make("ware bowl;layer water 120;layer oil 25;phase p0,p1 emulsify 90");
        var receiver=make("ware bowl;pour water 50");
        var pour=new CurryModel.Meal.Pour();
        var dose=Flow517.dose(bowl,90,10001);
        assert dose.size()==2;
        for(var entry:dose.entrySet())pour.move(bowl,receiver,"pour",entry.getKey(),entry.getValue(),16,16,4,315);
        audit(bowl,134999);
        audit(receiver,60001);
        var loaded=CurryModel.Meal.load(receiver.save());
        assert loaded.blocks().equals(receiver.blocks())&&loaded.snapshot().equals(receiver.snapshot());
        assert loaded.eat("all",1000)==60001;
        audit(loaded,0);
    }
}
