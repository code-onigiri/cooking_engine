package cooking.engine;

import java.util.Arrays;
import java.util.List;

/** Engine-only, run with assertions enabled. */
public final class TestKitchenActions {
    private static SharedTable table(String setup) throws Exception {
        return new SharedTable(CurryModel.script(List.of(setup.split(";")), false));
    }

    private static SharedTable.Result act(SharedTable table, String line) throws Exception {
        return KitchenActions.apply(table, "cook", table.revision(), line);
    }

    private static void reject(SharedTable table, String line) throws Exception {
        byte[] saved = table.save();
        var before = table.snapshot();
        long revision = table.revision();
        try {
            act(table, line);
            throw new AssertionError(line);
        } catch (IllegalArgumentException expected) {
            assert table.revision() == revision && table.snapshot().equals(before) && Arrays.equals(saved, table.save()) : line;
        }
    }

    private static void eat(SharedTable table, String action) throws Exception {
        long mass = table.snapshot().activeMg();
        long revision = table.revision();
        var result = act(table, action);
        assert result.removedMg() > 0 && result.removedMg() == mass - table.snapshot().activeMg() : action;
        assert result.delta().massMg() == result.removedMg() && result.delta().kcal() > 0 : action;
        assert table.intake("cook").equals(result.delta()) && table.intake("other").massMg() == 0;
        assert result.revision() == revision + 1;
        try {
            KitchenActions.apply(table, "other", revision, action);
            throw new AssertionError("accepted stale action: " + action);
        } catch (SharedTable.StaleRevisionException expected) {
            assert table.intake("other").massMg() == 0;
        }
        var loaded = SharedTable.load(table.save());
        assert loaded.intake("cook").equals(result.total()) && loaded.snapshot().equals(table.snapshot());
    }

    private static void heatReplay() throws Exception {
        var pan=CurryModel.Meal.empty();
        pan.apply("ware pan");
        pan.apply("layer beef 150");
        var spare=CurryModel.Meal.load(pan.save());
        for(int i=0;i<3;i++)pan.apply("pan all sear 10 180");
        var next=pan.save();
        assert CurryModel.Meal.resume(next,spare)==spare;
        assert spare.snapshot().equals(pan.snapshot())&&spare.blocks().equals(pan.blocks());
        assert Arrays.equals(next,spare.save());
        var other=CurryModel.Meal.empty();
        other.apply("ware pan");
        other.apply("layer beef 120");
        byte[] shorter=other.save();
        for(int i=0;i<4;i++)other.apply("pan all sear 10 180");
        var changed=CurryModel.Meal.resume(other.save(),spare);
        assert changed!=spare&&changed.snapshot().equals(other.snapshot());
        assert CurryModel.Meal.resume(shorter,changed).snapshot().activeMg()==120000;
        try {
            CurryModel.Meal.resume(Arrays.copyOf(next,next.length+1),spare);
            throw new AssertionError("trailing data accepted on resumed replay");
        } catch(java.io.IOException expected) { assert expected.getMessage().equals("trailing data"); }
    }

    public static void main(String[] args) throws Exception {
        heatReplay();
        var potato = table("plate;layer potato 120");
        for (String line : List.of("scoop rice 100", "layer rice 1", "pour water 10", "harvest rice 100",
                "washware plate", "preset curry", "replay", "add potato 20", "eat all NaN", "eat all 1 extra",
                "store chill 604801", "bite -1 16 1", "eat all 1\nlayer rice 100", "equip plate" + " ".repeat(502)))
            reject(potato, line);
        act(potato, "lot p0 42");
        act(potato, "prep p0 aside");
        assert KitchenActions.inspect(potato).stream().anyMatch(s -> s.contains("serving_aside0 p0"));
        reject(potato, "take layer serving_aside0 p0 121 16 16");
        act(potato, "take layer serving_aside0 p0 40 16 16");
        assert potato.snapshot().activeMg() == 40000 && potato.snapshot().parkedMg() == 80000;
        eat(potato, "eat all 10");
        reject(potato, "take layer bite0 p0 1 16 16");
        reject(potato, "transfer slide bite0 p0 1 16 16 6 0");
        reject(potato, "take layer dish p0 1 16 16");
        var beef = table("use pan pan;add beef 100;cook sear 80 180 0;plate");
        long parked = beef.snapshot().parkedMg();
        act(beef, "transfer slide pan p0 50 14 16 6 0");
        assert beef.snapshot().activeMg() == 50000 && beef.snapshot().parkedMg() == parked - 50000;
        assert beef.intake("cook").massMg() == 0;
        act(beef, "store chill 60");
        assert SharedTable.load(beef.save()).snapshot().equals(beef.snapshot());
        var bread = "plate;layer loaf 80;size p0 14 12 4";
        eat(table(bread), "gnaw 16 10 5");
        eat(table(bread), "bite 16 16 3");
        var held = table(bread);
        act(held, "spoon 16 16 3");
        eat(held, "swallow");
        var noodles = table("plate;ware bowl;layer jp01039 105;pour stock409 260");
        act(noodles, "lift p0 13 chopsticks");
        eat(noodles, "slurp p0 22");
        var firm = table("plate;ware bowl;layer water 300;layer jp01039 100");
        var soft = table("plate;ware bowl;layer water 300;layer jp01039 100");
        act(firm, "boil p0,all 60 100");
        act(soft, "boil p0,all 180 100");
        assert Noodles529.profile(firm.snapshot().parts().stream().filter(Noodles529::noodle).findFirst().orElseThrow()).firmness()
            > Noodles529.profile(soft.snapshot().parts().stream().filter(Noodles529::noodle).findFirst().orElseThrow()).firmness();
    }
}
