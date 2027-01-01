package cooking.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import static java.lang.Math.max;
import static java.lang.Math.min;

/** Standalone checks for the freeform plate contract (Meal.empty/put, SharedTable.put, Menu54 plate). */
public final class TestPlating {
    private static final SharedTable.Intake ZERO = new SharedTable.Intake(0, 0, 0, 0, 0);

    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    private static void near(double actual, double expected, double tolerance, String msg) {
        check(Math.abs(actual - expected) <= tolerance, msg + ": " + actual + " vs " + expected);
    }

    @FunctionalInterface
    interface Action {
        void run() throws Exception;
    }

    private static void expectIae(Action action, String msg) throws Exception {
        try {
            action.run();
            throw new AssertionError(msg);
        } catch (IllegalArgumentException expected) {
        }
    }

    private static void expectStale(Action action, long expected, long actual, String msg) throws Exception {
        try {
            action.run();
            throw new AssertionError(msg);
        } catch (SharedTable.StaleRevisionException e) {
            check(e.expected == expected && e.actual == actual,
                msg + " fields: expected " + e.expected + ", actual " + e.actual);
        }
    }

    private static List<CurryModel.Block> withToken(CurryModel.Meal meal, String token) {
        List<CurryModel.Block> out = new ArrayList<>();
        for (CurryModel.Block b : meal.blocks()) if (token.equals(b.token())) out.add(b);
        return out;
    }

    private static List<CurryModel.Block> withToken(List<CurryModel.Block> blocks, String token) {
        List<CurryModel.Block> out = new ArrayList<>();
        for (CurryModel.Block b : blocks) if (token.equals(b.token())) out.add(b);
        return out;
    }

    private static List<CurryModel.Block> edible(CurryModel.Meal meal) {
        List<CurryModel.Block> out = new ArrayList<>();
        for (CurryModel.Block b : meal.blocks()) if (b.token() != null) out.add(b);
        return out;
    }

    private static Set<String> tokens(CurryModel.Meal meal) {
        Set<String> out = new TreeSet<>();
        for (CurryModel.Block b : meal.blocks()) if (b.token() != null) out.add(b.token());
        return out;
    }

    private static boolean hasToken(List<CurryModel.Block> blocks, String token) {
        for (CurryModel.Block b : blocks) if (token.equals(b.token())) return true;
        return false;
    }

    private static void assertTokens(CurryModel.Meal meal, String... expected) {
        Set<String> want = new TreeSet<>(List.of(expected));
        check(tokens(meal).equals(want), "edible tokens " + tokens(meal) + " expected " + want);
        for (String token : expected)
            check(!withToken(meal, token).isEmpty(), "missing edible blocks for " + token);
    }

    private static void assertGeometryBlocks(List<CurryModel.Block> blocks, String label) {
        check(!blocks.isEmpty(), label + " has no blocks");
        boolean porcelain = false;
        BitSet cells = new BitSet(32 * 32 * 32);
        for (CurryModel.Block b : blocks) {
            if (b.name().equals("porcelain")) porcelain = true;
            check(b.w() > 0 && b.h() > 0 && b.d() > 0, label + " nonpositive block: " + b);
            check(b.x() >= 0 && b.y() >= 0 && b.z() >= 0, label + " negative origin: " + b);
            check(b.x() + b.w() <= 32 && b.y() + b.h() <= 32 && b.z() + b.d() <= 32,
                label + " block out of bounds: " + b);
            if (b.token() != null)
                check(b.token().matches("p[0-9]+"), label + " non-sequential edible token: " + b);
            for (int y = b.y(); y < b.y() + b.h(); y++) {
                for (int z = b.z(); z < b.z() + b.d(); z++) {
                    for (int x = b.x(); x < b.x() + b.w(); x++) {
                        int i = x + 32 * z + 1024 * y;
                        check(!cells.get(i), label + " blocks intersect at " + x + "," + y + "," + z + ": " + b);
                        cells.set(i);
                    }
                }
            }
        }
        check(porcelain, label + " missing porcelain");
    }

    private static void assertGeometry(CurryModel.Meal meal, String label) {
        assertGeometryBlocks(meal.blocks(), label);
    }

    private static void assertMass(CurryModel.Meal meal, long expectedMg, String label) {
        check(meal.snapshot().activeMg() == expectedMg,
            label + ": activeMg " + meal.snapshot().activeMg() + " expected " + expectedMg);
    }

    private static void assertMass(SharedTable table, long expectedMg, String label) {
        check(table.snapshot().activeMg() == expectedMg,
            label + ": activeMg " + table.snapshot().activeMg() + " expected " + expectedMg);
    }

    private static int[] bbox(List<CurryModel.Block> blocks) {
        check(!blocks.isEmpty(), "bbox of empty blocks");
        int xmin = 99, ymin = 99, zmin = 99, xmax = -1, ymax = -1, zmax = -1;
        for (CurryModel.Block b : blocks) {
            xmin = min(xmin, b.x());
            ymin = min(ymin, b.y());
            zmin = min(zmin, b.z());
            xmax = max(xmax, b.x() + b.w());
            ymax = max(ymax, b.y() + b.h());
            zmax = max(zmax, b.z() + b.d());
        }
        return new int[]{xmin, ymin, zmin, xmax, ymax, zmax};
    }

    private static int volume(List<CurryModel.Block> blocks) {
        int total = 0;
        for (CurryModel.Block b : blocks) total += b.w() * b.h() * b.d();
        return total;
    }

    private static BitSet footprint(List<CurryModel.Block> blocks) {
        BitSet out = new BitSet(1024);
        for (CurryModel.Block b : blocks)
            for (int z = b.z(); z < b.z() + b.d(); z++)
                for (int x = b.x(); x < b.x() + b.w(); x++)
                    out.set(x + 32 * z);
        return out;
    }

    private static double fillRatio(BitSet footprint) {
        int xmin = 99, ymin = 99, xmax = -1, ymax = -1, count = 0;
        for (int i = footprint.nextSetBit(0); i >= 0; i = footprint.nextSetBit(i + 1)) {
            int x = i % 32, z = i / 32;
            xmin = min(xmin, x);
            xmax = max(xmax, x);
            ymin = min(ymin, z);
            ymax = max(ymax, z);
            count++;
        }
        check(count > 0, "empty footprint");
        return count / (double) ((xmax - xmin + 1) * (ymax - ymin + 1));
    }

    private static int[][] columnTop(CurryModel.Meal meal, String token) {
        int[][] out = new int[32][32];
        for (int[] row : out) Arrays.fill(row, -1);
        for (CurryModel.Block b : withToken(meal, token))
            for (int z = b.z(); z < b.z() + b.d(); z++)
                for (int x = b.x(); x < b.x() + b.w(); x++)
                    out[x][z] = max(out[x][z], b.y() + b.h());
        return out;
    }

    private static int[][] columnBottom(CurryModel.Meal meal, String token) {
        int[][] out = new int[32][32];
        for (int[] row : out) Arrays.fill(row, 99);
        for (CurryModel.Block b : withToken(meal, token))
            for (int z = b.z(); z < b.z() + b.d(); z++)
                for (int x = b.x(); x < b.x() + b.w(); x++)
                    out[x][z] = min(out[x][z], b.y());
        return out;
    }

    private static void assertStacked(CurryModel.Meal meal, String... tokens) {
        int prevMaxTop = -1;
        int prevMinBottom = -1;
        int[][] prevTop = null;
        for (int i = 0; i < tokens.length; i++) {
            List<CurryModel.Block> layer = withToken(meal, tokens[i]);
            check(!layer.isEmpty(), "missing layer " + tokens[i]);
            int[] box = bbox(layer);
            int minBottom = box[1], maxTop = box[4];
            check(maxTop > prevMaxTop, "layer " + tokens[i] + " top not above previous layer");
            if (i > 0) check(minBottom >= prevMinBottom, "layer " + tokens[i] + " drops below previous base");
            int[][] bottom = columnBottom(meal, tokens[i]);
            if (prevTop != null) {
                int overlap = 0;
                for (int x = 0; x < 32; x++) {
                    for (int z = 0; z < 32; z++) {
                        if (prevTop[x][z] < 0 || bottom[x][z] >= 99) continue;
                        overlap++;
                        check(bottom[x][z] >= prevTop[x][z],
                            "layer " + tokens[i] + " interleaves at " + x + "," + z
                                + ": bottom " + bottom[x][z] + " < previous top " + prevTop[x][z]);
                    }
                }
                check(overlap > 0, "layer " + tokens[i] + " has no shared footprint with previous layer");
            }
            prevTop = columnTop(meal, tokens[i]);
            prevMinBottom = minBottom;
            prevMaxTop = maxTop;
        }
    }

    private static void assertUnchanged(SharedTable table, long revision, List<CurryModel.Block> blocks,
            CookingEngine.Snapshot snapshot, SharedTable.Intake alice, String label) {
        check(table.revision() == revision, label + " revision changed");
        check(table.blocks().equals(blocks), label + " blocks changed");
        check(table.snapshot().equals(snapshot), label + " snapshot changed");
        check(table.intake("alice").equals(alice), label + " intake changed");
    }

    private static void testEmptyPlate() throws Exception {
        CurryModel.Meal meal = CurryModel.Meal.empty();
        assertGeometry(meal, "empty plate");
        check(edible(meal).isEmpty(), "empty plate has edible blocks");
        assertMass(meal, 0, "empty plate mass");
        check(meal.revision() == 0, "empty plate revision");

        SharedTable table = Menu54.open("plate");
        check(table.revision() == 0, "Menu54 plate revision");
        check(table.snapshot().activeMg() == 0, "Menu54 plate mass");
        check(table.intake("alice").equals(ZERO), "Menu54 plate initial intake");
        assertGeometryBlocks(table.blocks(), "Menu54 plate");
    }

    private static void testScoopGeometry() throws Exception {
        CurryModel.Meal meal = CurryModel.Meal.empty();
        meal.put("scoop", "rice", 100, 9, 16);
        assertGeometry(meal, "scoop at 9,16");
        assertTokens(meal, "p0");
        assertMass(meal, 100000, "scoop at 9,16 mass");

        meal.put("scoop", "rice", 100, 23, 16);
        assertGeometry(meal, "two separate scoops");
        assertTokens(meal, "p0", "p1");
        assertMass(meal, 200000, "two separate scoops mass");
        int[] left = bbox(withToken(meal, "p0"));
        int[] right = bbox(withToken(meal, "p1"));
        near((left[0] + left[3]) / 2.0, 9, 5, "left scoop x center");
        near((left[2] + left[5]) / 2.0, 16, 5, "left scoop z center");
        near((right[0] + right[3]) / 2.0, 23, 5, "right scoop x center");
        near((right[2] + right[5]) / 2.0, 16, 5, "right scoop z center");
        check(Math.abs((left[0] + left[3]) / 2.0 - (right[0] + right[3]) / 2.0) > 8,
            "separate scoops not placed apart");

        CurryModel.Meal arbitrary = CurryModel.Meal.empty();
        arbitrary.put("scoop", "rice", 87.5, 16, 16);
        assertGeometry(arbitrary, "arbitrary grams");
        assertTokens(arbitrary, "p0");
        assertMass(arbitrary, 87500, "arbitrary grams mass");

        CurryModel.Meal less = CurryModel.Meal.empty();
        less.put("scoop", "rice", 25, 16, 16);
        CurryModel.Meal more = CurryModel.Meal.empty();
        more.put("scoop", "rice", 180, 16, 16);
        assertGeometry(less, "less scoop");
        assertGeometry(more, "more scoop");
        assertMass(less, 25000, "less mass");
        assertMass(more, 180000, "more mass");
        check(volume(edible(more)) > volume(edible(less)), "more grams should occupy more volume");
        int[] lb = bbox(edible(less)), mb = bbox(edible(more));
        check(mb[4] > lb[4] || mb[3] - mb[0] > lb[3] - lb[0] || mb[5] - mb[2] > lb[5] - lb[2],
            "more grams should not be geometrically smaller");
    }

    private static void testPourAndSauces() throws Exception {
        CurryModel.Meal meal = CurryModel.Meal.empty();
        meal.put("scoop", "rice", 120, 16, 16);
        meal.put("pour", "ketchup", 30, 16, 16);
        assertGeometry(meal, "ketchup over rice");
        assertTokens(meal, "p0", "p1");
        assertMass(meal, 150000, "ketchup over rice mass");
        int[][] riceTop = columnTop(meal, "p0");
        int[][] sauceBottom = columnBottom(meal, "p1");
        int sauceColumns = 0, overlap = 0;
        for (int x = 0; x < 32; x++) {
            for (int z = 0; z < 32; z++) {
                if (sauceBottom[x][z] >= 99) continue;
                sauceColumns++;
                if (riceTop[x][z] >= 0) {
                    overlap++;
                    check(sauceBottom[x][z] >= riceTop[x][z],
                        "ketchup inside rice at " + x + "," + z + ": " + sauceBottom[x][z] + " < " + riceTop[x][z]);
                }
            }
        }
        check(sauceColumns > 1, "pour should spread over the surface, got " + sauceColumns + " column(s)");
        check(overlap > 0, "ketchup poured over rice does not touch rice footprint");
        check(overlap * 3 >= sauceColumns, "ketchup not mainly over rice: " + overlap + " of " + sauceColumns);

        meal.put("pour", "soy", 20, 16, 16);
        assertGeometry(meal, "multiple sauces");
        assertTokens(meal, "p0", "p1", "p2");
        assertMass(meal, 170000, "multiple sauces mass");
        check(!withToken(meal, "p1").isEmpty() && !withToken(meal, "p2").isEmpty(),
            "multiple sauces lost a token");

        CurryModel.Meal apart = CurryModel.Meal.empty();
        apart.put("pour", "ketchup", 25, 10, 12);
        apart.put("pour", "jam", 25, 22, 20);
        assertGeometry(apart, "separate sauces");
        assertTokens(apart, "p0", "p1");
        assertMass(apart, 50000, "separate sauces mass");
    }

    private static void testLayersAndBreadShapes() throws Exception {
        CurryModel.Meal sandwich = CurryModel.Meal.empty();
        String[] foods = {"loaf", "egg", "tofu", "tomato", "loaf"};
        double[] grams = {40, 50, 40, 30, 40};
        for (int i = 0; i < foods.length; i++) sandwich.put("layer", foods[i], grams[i], 16, 16);
        assertGeometry(sandwich, "layer sandwich");
        assertTokens(sandwich, "p0", "p1", "p2", "p3", "p4");
        assertMass(sandwich, 200000, "layer sandwich mass");
        assertStacked(sandwich, "p0", "p1", "p2", "p3", "p4");

        CurryModel.Meal breadless = CurryModel.Meal.empty();
        breadless.put("layer", "egg", 40, 16, 16);
        breadless.put("layer", "tofu", 40, 16, 16);
        breadless.put("layer", "tomato", 30, 16, 16);
        assertGeometry(breadless, "breadless layered stack");
        assertTokens(breadless, "p0", "p1", "p2");
        assertMass(breadless, 110000, "breadless layered mass");
        assertStacked(breadless, "p0", "p1", "p2");

        CurryModel.Meal bun = CurryModel.Meal.empty();
        bun.put("layer", "jp01213", 50, 16, 16);
        CurryModel.Meal loaf = CurryModel.Meal.empty();
        loaf.put("layer", "loaf", 50, 16, 16);
        assertGeometry(bun, "round bun");
        assertGeometry(loaf, "loaf");
        assertTokens(bun, "p0");
        assertTokens(loaf, "p0");
        assertMass(bun, 50000, "round bun mass");
        assertMass(loaf, 50000, "loaf mass");
        check(!bun.blocks().equals(loaf.blocks()), "round bun and loaf geometry should differ");
        double bunFill = fillRatio(footprint(withToken(bun, "p0")));
        double loafFill = fillRatio(footprint(withToken(loaf, "p0")));
        check(bunFill < loafFill - 0.02, "round bun should be rounder than loaf: " + bunFill + " vs " + loafFill);
        check(bunFill < 0.95, "bun footprint should have rounded corners: " + bunFill);
    }

    private static String tofuToken(CurryModel.Meal meal) {
        // Partial bites allocate their own tokens on the collection plate.
        return meal.snapshot().parts().stream().filter(p->p.inputs().contains("tofu")).findFirst().orElseThrow().token();
    }

    private static void testConsumptionAndReplate() throws Exception {
        CurryModel.Meal meal = CurryModel.Meal.empty();
        meal.put("scoop", "rice", 100, 16, 16);
        meal.put("pour", "ketchup", 30, 16, 16);
        assertTokens(meal, "p0", "p1");
        assertMass(meal, 130000, "before consumption");
        long revision = meal.revision();

        long riceRemoved = meal.eat("p0", 40);
        check(riceRemoved > 0 && riceRemoved <= 40000, "partial rice removal: " + riceRemoved);
        check(meal.revision() == revision + 1, "eat advances revision");
        assertMass(meal, 130000 - riceRemoved, "after partial rice removal");
        check(!withToken(meal, "p0").isEmpty(), "partial rice should leave some rice blocks");
        check(!withToken(meal, "p1").isEmpty(), "rice consumption should not remove sauce");
        assertTokens(meal, "p0", "p1");
        assertGeometry(meal, "after partial rice removal");

        long sauceRemoved = meal.eat("ketchup", 10);
        check(sauceRemoved > 0 && sauceRemoved <= 10000, "partial sauce removal: " + sauceRemoved);
        assertMass(meal, 130000 - riceRemoved - sauceRemoved, "after partial sauce removal");
        check(!withToken(meal, "p1").isEmpty(), "partial sauce should remain");
        assertGeometry(meal, "after partial sauce removal");

        long beforeReplate = meal.snapshot().activeMg();
        meal.put("layer", "tofu", 40, 16, 16);
        check(meal.revision() == revision + 3, "put after consumption advances revision");
        assertGeometry(meal, "after partial re-plating");
        assertTokens(meal, "p0", "p1", tofuToken(meal));
        assertMass(meal, beforeReplate + 40000, "after partial re-plating mass");

        CurryModel.Meal bitten = CurryModel.Meal.empty();
        bitten.put("scoop", "rice", 120, 16, 16);
        long beforeBite = bitten.snapshot().activeMg();
        long bit = bitten.bite(16, 16, 2);
        check(bit > 0 && bit <= beforeBite, "bite on plate removed " + bit);
        assertMass(bitten, beforeBite - bit, "after bite");
        assertGeometry(bitten, "after bite");
        check(!edible(bitten).isEmpty(), "bite should leave food on the plate");
    }

    private static void testMealInvalid() throws Exception {
        CurryModel.Meal meal = CurryModel.Meal.empty();
        meal.put("scoop", "rice", 50, 16, 16);
        long revision = meal.revision();
        List<CurryModel.Block> blocks = meal.blocks();
        CookingEngine.Snapshot snapshot = meal.snapshot();
        for (String action : new String[]{null, "", "mix", "stir", "unknown"}) {
            expectIae(() -> meal.put(action, "rice", 10, 16, 16), "Meal invalid action " + action);
            check(meal.revision() == revision && meal.blocks().equals(blocks)
                && meal.snapshot().equals(snapshot), "Meal state changed by invalid action " + action);
        }
        for (String food : new String[]{null, "", "no_such_food", "rice "}) {
            expectIae(() -> meal.put("scoop", food, 10, 16, 16), "Meal invalid food " + food);
            check(meal.revision() == revision && meal.blocks().equals(blocks)
                && meal.snapshot().equals(snapshot), "Meal state changed by invalid food " + food);
        }
        for (double grams : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            expectIae(() -> meal.put("scoop", "rice", grams, 16, 16), "Meal invalid grams " + grams);
            check(meal.revision() == revision && meal.blocks().equals(blocks)
                && meal.snapshot().equals(snapshot), "Meal state changed by invalid grams " + grams);
        }
        for (int[] at : new int[][]{{-1, 16}, {32, 16}, {16, -1}, {16, 32}}) {
            expectIae(() -> meal.put("scoop", "rice", 10, at[0], at[1]),
                "Meal invalid coords " + Arrays.toString(at));
            check(meal.revision() == revision && meal.blocks().equals(blocks)
                && meal.snapshot().equals(snapshot), "Meal state changed by invalid coords " + Arrays.toString(at));
        }
        assertGeometry(meal, "Meal after invalid puts");
        assertTokens(meal, "p0");
        assertMass(meal, 50000, "Meal after invalid puts mass");
    }

    private static void testMealSaveLoad() throws Exception {
        CurryModel.Meal meal = CurryModel.Meal.empty();
        meal.put("scoop", "rice", 120, 12, 16);
        meal.put("pour", "ketchup", 25, 12, 16);
        meal.put("layer", "loaf", 40, 16, 16);
        meal.put("layer", "egg", 35, 16, 16);
        long removed = meal.eat("p0", 30);
        check(removed > 0, "partial removal before save");
        byte[] saved = meal.save();
        CurryModel.Meal loaded = CurryModel.Meal.load(saved);
        check(loaded.revision() == meal.revision(), "meal load revision");
        check(loaded.snapshot().equals(meal.snapshot()), "meal load snapshot");
        check(loaded.blocks().equals(meal.blocks()), "meal load blocks");
        double[] a = meal.nutrition(), b = loaded.nutrition();
        check(a.length == b.length, "meal load nutrition length");
        for (int i = 0; i < a.length; i++) near(b[i], a[i], 1e-9, "meal load nutrition " + i);
        assertGeometry(loaded, "loaded meal");
        assertTokens(loaded, "p0", "p1", "p2", "p3");
        assertMass(loaded, meal.snapshot().activeMg(), "loaded meal mass");
        check(Arrays.equals(saved, loaded.save()), "meal save after load differs");

        long beforeContinue = loaded.snapshot().activeMg();
        loaded.put("scoop", "tofu", 20, 24, 10);
        assertGeometry(loaded, "continued loaded meal");
        assertTokens(loaded, "p0", "p1", "p2", "p3", tofuToken(loaded));
        assertMass(loaded, beforeContinue + 20000, "continued loaded meal mass");
        assertMass(meal, beforeContinue, "original meal changed by loaded mutation");
        check(tokens(meal).equals(new TreeSet<>(List.of("p0", "p1", "p2", "p3"))),
            "original meal tokens changed by loaded mutation");
    }

    private static void testSharedTable() throws Exception {
        SharedTable table = Menu54.open("plate");
        check(table.revision() == 0, "shared plate revision");
        assertGeometryBlocks(table.blocks(), "shared plate");

        long revision = table.revision();
        SharedTable.Result first = table.put("alice", revision, "scoop", "rice", 100, 16, 16);
        check(first.revision() == revision + 1, "shared put revision");
        check(first.removedMg() == 0, "shared put should not remove mass");
        check(first.delta().equals(ZERO), "shared put delta should be zero");
        check(first.total().equals(table.intake("alice")), "shared put total intake");
        check(table.revision() == revision + 1, "shared revision after put");
        check(table.intake("alice").equals(ZERO), "shared put should not credit intake");
        assertMass(table, 100000, "shared put mass");
        assertGeometryBlocks(table.blocks(), "shared after put");
        check(hasToken(table.blocks(), "p0"), "shared put missing p0");

        long afterPut = table.revision();
        List<CurryModel.Block> blocks = table.blocks();
        CookingEngine.Snapshot snapshot = table.snapshot();
        SharedTable.Intake alice = table.intake("alice");
        expectStale(() -> table.put("alice", revision, "pour", "ketchup", 20, 16, 16),
            revision, afterPut, "stale put");
        assertUnchanged(table, afterPut, blocks, snapshot, alice, "stale put");

        for (String action : new String[]{null, "", "mix", "stir", "unknown"}) {
            expectIae(() -> table.put("alice", afterPut, action, "rice", 10, 16, 16),
                "invalid action " + action);
            assertUnchanged(table, afterPut, blocks, snapshot, alice, "invalid action " + action);
        }
        for (String food : new String[]{null, "", "no_such_food", "rice "}) {
            expectIae(() -> table.put("alice", afterPut, "scoop", food, 10, 16, 16),
                "invalid food " + food);
            assertUnchanged(table, afterPut, blocks, snapshot, alice, "invalid food " + food);
        }
        for (double grams : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            expectIae(() -> table.put("alice", afterPut, "scoop", "rice", grams, 16, 16),
                "invalid grams " + grams);
            assertUnchanged(table, afterPut, blocks, snapshot, alice, "invalid grams " + grams);
        }
        for (int[] at : new int[][]{{-1, 16}, {32, 16}, {16, -1}, {16, 32}}) {
            expectIae(() -> table.put("alice", afterPut, "scoop", "rice", 10, at[0], at[1]),
                "invalid coords " + Arrays.toString(at));
            assertUnchanged(table, afterPut, blocks, snapshot, alice, "invalid coords " + Arrays.toString(at));
        }
        for (String player : new String[]{null, "", " ", "bad\nname"}) {
            expectIae(() -> table.put(player, afterPut, "scoop", "rice", 10, 16, 16),
                "invalid player " + player);
            assertUnchanged(table, afterPut, blocks, snapshot, alice, "invalid player " + player);
        }

        SharedTable.Result second = table.put("bob", afterPut, "pour", "ketchup", 25, 16, 16);
        check(second.revision() == afterPut + 1, "bob put revision");
        check(second.removedMg() == 0 && second.delta().equals(ZERO), "bob put delta");
        check(second.total().equals(table.intake("bob")), "bob put total");
        check(table.intake("bob").equals(ZERO), "bob put should not credit intake");
        assertMass(table, 125000, "shared two puts mass");
        assertGeometryBlocks(table.blocks(), "shared two puts");

        long afterSecond = table.revision();
        expectStale(() -> table.put("alice", afterPut, "scoop", "tofu", 10, 8, 8),
            afterPut, afterSecond, "stale after second put");

        SharedTable.Intake beforeEat = table.intake("alice");
        long activeBefore = table.snapshot().activeMg();
        long revBeforeEat = table.revision();
        SharedTable.Result eaten = table.eat("alice", revBeforeEat, "rice", 30);
        check(eaten.revision() == revBeforeEat + 1, "shared eat revision");
        check(eaten.removedMg() > 0 && eaten.removedMg() <= 30000, "shared eat removed " + eaten.removedMg());
        check(table.snapshot().activeMg() == activeBefore - eaten.removedMg(), "shared eat mass drop");
        check(eaten.delta().massMg() == eaten.removedMg(), "shared eat delta mass");
        check(eaten.total().massMg() == beforeEat.massMg() + eaten.removedMg(), "shared eat cumulative mass");
        check(eaten.total().equals(table.intake("alice")), "shared eat total intake");
        check(hasToken(table.blocks(), "p0"), "shared partial eat should leave rice");
        assertGeometryBlocks(table.blocks(), "shared after eat");

        long afterEat = table.revision();
        List<CurryModel.Block> blocksAfterEat = table.blocks();
        CookingEngine.Snapshot snapAfterEat = table.snapshot();
        SharedTable.Intake aliceAfterEat = table.intake("alice");
        expectIae(() -> table.put("alice", afterEat, "scoop", "rice", 0, 16, 16),
            "shared zero grams at current revision");
        assertUnchanged(table, afterEat, blocksAfterEat, snapAfterEat, aliceAfterEat, "failed shared put");

        byte[] saved = table.save();
        SharedTable loaded = SharedTable.load(saved);
        check(loaded.blocks().equals(table.blocks()), "shared load blocks");
        check(loaded.snapshot().equals(table.snapshot()), "shared load snapshot");
        check(loaded.intake("alice").equals(table.intake("alice")), "shared load alice");
        check(loaded.intake("bob").equals(table.intake("bob")), "shared load bob");
        assertGeometryBlocks(loaded.blocks(), "shared loaded");
        long loadedRevision = loaded.revision();
        check(loadedRevision != 0, "shared load fresh revision");
        SharedTable.Result loadedPut = loaded.put("carol", loadedRevision, "layer", "tofu", 40, 16, 16);
        check(loadedPut.revision() == loadedRevision + 1, "loaded put revision");
        check(loadedPut.removedMg() == 0 && loadedPut.delta().equals(ZERO), "loaded put delta");
        check(loaded.intake("carol").equals(ZERO), "loaded put intake");
        check(loaded.snapshot().activeMg() == table.snapshot().activeMg() + 40000, "loaded put mass");
        assertGeometryBlocks(loaded.blocks(), "loaded after put");
        expectStale(() -> loaded.put("carol", loadedRevision, "layer", "egg", 10, 16, 16),
            loadedRevision, loadedRevision + 1, "loaded stale put");
        check(table.snapshot().activeMg() == snapAfterEat.activeMg(), "original changed by loaded put");
    }

    private static void testWareFootprint() throws Exception {
        var part=TestCraft59.make("layer rice 100").snapshot().parts().getFirst();
        for(var ware:List.of(Ware526.SAUCER,Ware526.GLASS)){
            var model=ware.empty();
            Plating.put(model,"layer",part,16,16,ware,List.of(part),0,false);
            check(model.blocks.stream().filter(b->b.token()!=null).allMatch(b->{
                for(int x=b.x();x<b.x()+b.w();x++)for(int z=b.z();z<b.z()+b.d();z++)
                    if(!ware.contains(x,z))return false;
                return true;
            }),"layer escaped "+ware);
        }
    }

    public static void main(String[] args) throws Exception {
        var pot=CookingEngine.open();
        pot.use("pot","pot");
        pot.add("water",200,90);
        pot.add("jp17051",30);
        pot.add("potato",60,80,10);
        pot.execute("cook simmer 30 98 .2");
        pot.use("dish","plate");
        var plate=new CurryModel.Meal(pot);
        plate.put("scoop","rice",150,17,16);
        long gross=plate.snapshot().grossMg();
        plate.take("pour","pot","main",100,13,16);
        plate.take("pour","pot","main",20,22,16);
        plate.take("layer","pot","p0",20,16,16);
        check(plate.snapshot().grossMg()==gross&&plate.snapshot().parts().size()==4,"separate ladles and potato");
        check(Math.abs(plate.snapshot().activeMg()-290000)<15,"transferred cooked amounts");
        var plated=plate.snapshot();
        expectIae(()->plate.take("pour","pot","main",500,15,16),"overdraw");
        check(plate.snapshot().equals(plated),"overdraw rollback");
        plate.mix(16,16,7);
        check(plate.blocks().equals(CurryModel.Meal.load(plate.save()).blocks()),"cooked plate replay");
        plate.eat("all",1000);
        check(plate.snapshot().activeMg()==0&&plate.snapshot().grossMg()==gross,"cooked plate conservation");
        testEmptyPlate();
        testScoopGeometry();
        testWareFootprint();
        testPourAndSauces();
        testLayersAndBreadShapes();
        testConsumptionAndReplate();
        testMealInvalid();
        testMealSaveLoad();
        testSharedTable();
        System.out.println("TestPlating OK");
    }
}
