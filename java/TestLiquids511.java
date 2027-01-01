package cooking.engine;

import java.util.*;

/** Executable assertions for liquid separation, foam, emulsion and rest. */
public final class TestLiquids511 {
    public static void main(String[] args) throws Exception {
        var meal = CurryModel.Meal.empty();
        meal.apply("layer water 30");
        meal.apply("layer oil 40");
        long before = meal.snapshot().activeMg();
        Map<String, Integer> originalTiles = new HashMap<>();
        for (var b : meal.blocks()) if (b.token() != null) originalTiles.put(b.token(), b.tile());
        meal.apply("whisk p0,p1 emulsify 20");
        meal.apply("rest p0,p1 120");
        assert meal.snapshot().activeMg() == before;
        for (var b : meal.blocks()) if (originalTiles.containsKey(b.token()))
            assert b.tile() == originalTiles.get(b.token()) : b;

        var quick = CurryModel.Meal.empty();
        quick.apply("layer water 30"); quick.apply("layer oil 40");
        quick.apply("whisk p0,p1 emulsify 10");
        var longWhisk = CurryModel.Meal.empty();
        longWhisk.apply("layer water 30"); longWhisk.apply("layer oil 40");
        longWhisk.apply("whisk p0,p1 emulsify 180");
        assert quick.snapshot().activeMg() == longWhisk.snapshot().activeMg();
        assert !quick.blocks().equals(longWhisk.blocks()) : "whisk time must affect mixture stability";
        assert quick.blocks().stream().filter(b -> b.token() != null).allMatch(b -> b.tile() == 61);
        noOverlap(quick); noOverlap(longWhisk);
        quick.apply("rest p0,p1 90");longWhisk.apply("rest p0,p1 90");
        assert quick.blocks().stream().noneMatch(b->b.tile()==61);
        assert longWhisk.blocks().stream().anyMatch(b->b.tile()==61);
        var foam=TestCraft59.make("layer cream 40;whisk p0 foam 60");
        int volume=TestCraft59.volume(foam,"p0");
        foam.apply("rest p0 120");
        assert volume>TestCraft59.volume(foam,"p0")&&foam.snapshot().activeMg()==40000;
        for(String mode:List.of("surface","bottom")){
            var m=TestCraft59.make("layer water 40;layer oil 25;ladle p1,p0 "+mode+" 10 6 7");
            var child=m.snapshot().parts().stream().filter(p->p.token().equals("p2")).findFirst().orElseThrow();
            assert child.inputs().contains(mode.equals("surface")?"oil":"water")&&child.massMg()==10000;
            TestCraft59.reject(m,"ladle p2 surface 20 9 9");
            m.apply("ladle p2 surface 10 14 14");
            assert m.snapshot().parts().size()==3;
        }
        for(String mode:List.of("drain","filter","strain")){
            var m=TestCraft59.make("layer jp01039 80;pour water 60;sieve p0,p1 "+mode);
            assert m.snapshot().activeMg()==80000&&m.snapshot().parkedMg()==60000;
            m.apply("take pour serving_sieve0 p1 30 16 16");
            assert m.snapshot().activeMg()==110000;
            var shared=new SharedTable(m);
            shared.take("guest",0,"pour","serving_sieve0","p1",30,16,16);
            assert SharedTable.load(shared.save()).snapshot().activeMg()==140000;
        }
        System.out.println("TestLiquids511 OK");
    }

    private static void noOverlap(CurryModel.Meal meal) {
        var occupied = new HashSet<Integer>();
        for (var b : meal.blocks()) if (b.token() != null)
            for (int y = b.y(); y < b.y() + b.h(); y++)
                for (int z = b.z(); z < b.z() + b.d(); z++)
                    for (int x = b.x(); x < b.x() + b.w(); x++)
                        assert occupied.add(Craft59.at(x, y, z)) : "overlap at " + x + "," + y + "," + z;
    }
}
