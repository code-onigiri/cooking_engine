package cooking.engine;

import java.nio.file.Path;
import java.util.List;

public final class TestRegistry524 {
    public static void main(String[] args) throws Exception {
        Registry524 r = new Registry524(Path.of(System.getProperty("pack524","examples/pack524")));
        assert r.foods().equals(List.of("example:thick_carrot"));
        assert r.devices().equals(List.of("example:copper_pot"));
        var s=CookingEngine.open();
        r.use("pot1","example:copper_pot").forEach(s::execute);
        var result=s.execute(r.add("example:thick_carrot",25));
        assert result.station().gear().material().equals("copper")&&result.station().capacityMl()==1500;
        var p=result.parts().getFirst();
        assert p.inputs().contains("jp06214")&&p.mm()==18&&Math.abs(p.tempC()-12)<1e-6;
        r.registerFood("other:chilled_beef","beef",11,4);
        r.registerDevice("other:tin","pan",800,"steel",1);
        assert r.add("other:chilled_beef",15).equals("add beef 15 4 11");
        try{r.registerFood("other:chilled_beef","egg",11,3);throw new AssertionError();}catch(IllegalArgumentException ok){}
        assert SessionNbt.read(SessionNbt.write(s)).snapshot().equals(result);
        assert r.add("jp06212", 25).equals("add jp06212 25 20 6");
        assert r.use("pot1", "example:copper_pot").equals(List.of("use pot1 pot", "gear copper 2", "capacity 1500"));
        assert r.use("pot1", "pot").equals(List.of("use pot1 pot"));
        try { r.add("example:thick_carrot", Double.NaN); throw new AssertionError("accepted NaN grams"); }
        catch (IllegalArgumentException expected) { }
        var root=java.nio.file.Files.createTempDirectory("pack524-");
        var folder=java.nio.file.Files.createDirectories(root.resolve("data/test/cooking_engine/foods"));
        var file=folder.resolve("bad.json");
        try{
            for(String json:List.of("{\"base\":\"beef\",\"mm\":10,\"temperature\":7,}",
                    "{\"base\":\"egg\",\"mm\":1,\"mm\":4,\"temperature\":5}",
                    "{\"base\":\"unknown\",\"mm\":2,\"temperature\":3}",
                    "{\"base\":\"beef\",\"mm\":2,\"temperature\":1e999}")){
                java.nio.file.Files.writeString(file,json);
                try{new Registry524(root);throw new AssertionError(json);}catch(java.io.IOException ok){}
            }
        }finally{
            for(Path entry=file;entry.startsWith(root);entry=entry.getParent())java.nio.file.Files.deleteIfExists(entry);
        }
        System.out.println("TestRegistry524 OK");
    }
}
