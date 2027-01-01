package cooking.engine;

import java.io.IOException;
import java.util.*;
import static cooking.engine.World528.*;

public final class TestWorld528 {
    static void rejects(Runnable r){try{r.run();throw new AssertionError("expected rejection");}catch(IllegalArgumentException|IllegalStateException expected){}}
    static CookingEngine.Part part(World528 w,UUID id){return w.view().items().stream().filter(i->i.handle().equals(id)).findFirst().orElseThrow().part();}
    public static void main(String[] args)throws Exception{
        var w=World528.open();
        w.placeBlock("a",new Pos(1,2,3),"pot",0);
        w.placeBlock("b",new Pos(-1,2,3),"pot",1);
        var beef=w.add("a","beef",100,2);var water=w.add("a","water",150,3);
        rejects(()->w.transfer(beef,"a","b",Tool.LADLE,4));
        var h=w.pickup(beef,"alice",4);
        assert part(w,h).massMg()==100000&&part(w,water).vessel().equals("a");
        rejects(()->w.drop(h,"bob","b",5));rejects(()->w.pickup(beef,"bob",5));
        var loaded=World528.restore(w.snapshot());
        var moved=loaded.drop(h,"alice","b",5);
        rejects(()->loaded.drop(h,"alice","a",6));
        loaded.slice(moved,Tool.KNIFE,"dice",4,8,6);
        var piece=loaded.view().items().stream().filter(i->!i.part().main()).findFirst().orElseThrow();
        var next=loaded.transfer(piece.handle(),"b","a",Tool.TONGS,7);
        rejects(()->loaded.transfer(piece.handle(),"b","a",Tool.TONGS,8));
        rejects(()->loaded.transfer(next,"a","b",Tool.TONGS,7));
        assert loaded.view().items().stream().mapToLong(i->i.part().massMg()).sum()==250000;
        var liquid=loaded.transfer(water,"a","b",Tool.LADLE,8);
        loaded.blockAction("a","burn simmer 95 0",9);loaded.blockAction("b","burn simmer 95 0",10);
        loaded.pauseChunk("-1,0",11);
        var paused=World528.restore(loaded.snapshot());
        rejects(()->paused.transfer(liquid,"b","a",Tool.LADLE,12));
        paused.tick(600,12);
        assert part(paused,liquid).tempC()==20&&part(paused,next).tempC()>20;
        paused.resumeChunk("-1,0",13);paused.tick(600,14);assert part(paused,liquid).tempC()>20;
        byte[] saved=paused.snapshot();var bad=saved.clone();bad[bad.length/2]^=1;
        for(var bytes:List.of(bad,Arrays.copyOf(saved,saved.length-1)))try{World528.restore(bytes);throw new AssertionError();}catch(IOException expected){}
        var path=java.nio.file.Files.createTempFile("world528",".dat");
        try{paused.save(path);assert World528.load(path).view().equals(paused.view());}finally{java.nio.file.Files.delete(path);}
        System.out.println("TestWorld528 OK: custody, tools, suspended heat and recovery");
    }
}
