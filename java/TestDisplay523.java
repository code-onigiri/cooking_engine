package cooking.engine;

import java.util.*;

public class TestDisplay523 {
    public static void main(String[] args) throws Exception {
        var meal = CurryModel.Meal.empty();
        meal.apply("scoop rice 80");
        var original = meal.blocks();
        var moderate = Display523.lod(original, 16);
        var far = Display523.lod(original, 40);
        assert Display523.lod(original, 8).equals(original);
        assert inside(moderate) && inside(far);
        assert !overlaps(moderate) && !overlaps(far);
        assert moderate.size() < original.size() && far.size() < moderate.size();
        assert far.stream().anyMatch(b -> b.name().equals("porcelain"));
        assert far.stream().anyMatch(b -> "p0".equals(b.token()));

        // Adjacent independently moving bundles must retain the newly exposed sides.
        var pieces=new ArrayList<CurryModel.Block>();
        for(int z=0;z<8;z++)for(int x=0;x<16;x++)
            pieces.add(new CurryModel.Block("noodle",22,x,3,z,1,1,1,"p"+x));
        var faces=Display523.movableFaces(pieces);
        for(int i=0;i<faces.length;i++)
            assert faces[i]==(51|(i<16?4:0)|(i>=112?8:0)):i+" "+faces[i];
        var changed = new ArrayList<>(original);
        changed.add(new CurryModel.Block("test", 1, 20, 6, 20, 1, 1, 1, "test"));
        var patch = Display523.patch(4, 5, original, changed);
        var state = Display523.apply(new Display523.State(4, original), patch);
        assert state != null && state.revision() == 5 && state.blocks().equals(changed);
        assert Display523.apply(state, patch) == null;
        assert Display523.apply(state,new Display523.Patch(5,6,1,Integer.MAX_VALUE,List.of()))==null;
        assert Display523.apply(new Display523.State(3, original), patch) == null;
        System.out.printf("TestDisplay523 OK: blocks %d -> %d -> %d, patch %d insert/%d remove%n",
                original.size(), moderate.size(), far.size(), patch.insert().size(), patch.remove());
    }

    private static boolean inside(List<CurryModel.Block> blocks) {
        return blocks.stream().allMatch(b -> b.x() >= 0 && b.y() >= 0 && b.z() >= 0
                && b.w() > 0 && b.h() > 0 && b.d() > 0
                && b.x() + b.w() <= 32 && b.y() + b.h() <= 32 && b.z() + b.d() <= 32);
    }

    private static boolean overlaps(List<CurryModel.Block> blocks) {
        for (int i = 0; i < blocks.size(); i++) for (int j = i + 1; j < blocks.size(); j++) {
            var a = blocks.get(i); var b = blocks.get(j);
            if (a.x() < b.x() + b.w() && b.x() < a.x() + a.w()
                    && a.y() < b.y() + b.h() && b.y() < a.y() + a.h()
                    && a.z() < b.z() + b.d() && b.z() < a.z() + a.d()) return true;
        }
        return false;
    }
}
