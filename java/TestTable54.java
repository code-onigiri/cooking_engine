package cooking.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.zip.CRC32;

/** Standalone checks for SharedTable's multiplayer authority, intake accounting and bounded saves. */
public final class TestTable54 {
    static final SharedTable.Intake ZERO = new SharedTable.Intake(0, 0, 0, 0, 0);

    static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    static void near(double actual, double expected, String msg) {
        check(Math.abs(actual - expected) <= 1e-6, msg + ": " + actual + " vs " + expected);
    }

    @FunctionalInterface
    interface Action {
        void run() throws Exception;
    }

    static void expectStale(Action action, long expected, long actual, String msg) throws Exception {
        try {
            action.run();
            throw new AssertionError(msg);
        } catch (SharedTable.StaleRevisionException e) {
            check(e.expected == expected && e.actual == actual, msg + " fields");
        }
    }

    static void expectIae(Action action, String msg) throws Exception {
        try {
            action.run();
            throw new AssertionError(msg);
        } catch (IllegalArgumentException expected) {
        }
    }

    static void expectIo(Action action, String msg) throws Exception {
        try {
            action.run();
            throw new AssertionError(msg);
        } catch (IOException expected) {
        }
    }

    static CookingEngine.Session currySession() throws Exception {
        CookingEngine.Session s = CookingEngine.open();
        for (String line : List.of(
            "use plate plate",
            "add rice 170 65 3",
            "add water 200 90",
            "add beef 120 20 14",
            "add potato 60 20 10",
            "add jp06143 40 20 8",
            "add onion 20 20 5",
            "add jp17051 30",
            "serve rice")) s.execute(line);
        return s;
    }

    static SharedTable.Result eatChecked(SharedTable t, CurryModel.Meal meal, String player,
            String selector, double grams, String label) throws Exception {
        SharedTable.Intake prev = t.intake(player);
        long rev = t.revision();
        long activeBefore = meal.snapshot().activeMg();
        double[] before = meal.nutrition().clone();
        SharedTable.Result r = t.eat(player, rev, selector, grams);
        double[] after = meal.nutrition().clone();
        check(r.revision() == rev + 1, label + " revision");
        check(r.removedMg() > 0, label + " removed mass");
        check(activeBefore - meal.snapshot().activeMg() == r.removedMg(), label + " active drop");
        check(r.delta().massMg() == r.removedMg(), label + " delta mass");
        near(r.delta().kcal(), after[0] - before[0], label + " kcal delta");
        near(r.delta().proteinG(), after[1] - before[1], label + " protein delta");
        near(r.delta().fatG(), after[2] - before[2], label + " fat delta");
        near(r.delta().carbsG(), after[3] - before[3], label + " carbs delta");
        check(r.total().equals(t.intake(player)), label + " total intake");
        check(r.total().massMg() == prev.massMg() + r.removedMg(), label + " cumulative mass");
        near(r.total().kcal(), prev.kcal() + r.delta().kcal(), label + " cumulative kcal");
        near(r.total().proteinG(), prev.proteinG() + r.delta().proteinG(), label + " cumulative protein");
        near(r.total().fatG(), prev.fatG() + r.delta().fatG(), label + " cumulative fat");
        near(r.total().carbsG(), prev.carbsG() + r.delta().carbsG(), label + " cumulative carbs");
        return r;
    }

    static void testStaleInvalidEmptyAndMix() throws Exception {
        CookingEngine.Session s = currySession();
        CurryModel.Meal meal = new CurryModel.Meal(s);
        SharedTable t = new SharedTable(meal);
        check(t.revision() == 0, "initial revision");
        check(t.intake("alice").equals(ZERO), "initial intake");
        long rev = t.revision();
        CookingEngine.Snapshot snap = t.snapshot();
        List<CurryModel.Block> blocks = t.blocks();
        check(!blocks.isEmpty(), "blocks present");

        expectStale(() -> t.bite("alice", rev - 1, 16, 16, 8), rev - 1, t.revision(), "stale bite");
        expectStale(() -> t.eat("alice", rev - 1, "meat", 5), rev - 1, t.revision(), "stale eat");
        expectStale(() -> t.mix("alice", rev - 1, 16, 16, 8), rev - 1, t.revision(), "stale mix");
        check(t.revision() == rev && t.snapshot().equals(snap) && t.blocks().equals(blocks),
            "stale changed state");
        check(t.intake("alice").equals(ZERO), "stale credited intake");

        for (String bad : new String[]{null, "", " ", "a\nb", "a\rb", "a\0b", "x".repeat(129)}) {
            expectIae(() -> t.eat(bad, rev, "meat", 5), "bad player " + bad);
        }
        expectIae(() -> t.intake(null), "intake null player");
        expectIae(() -> t.bite("", rev, 16, 16, 5), "bite blank player");
        expectIae(() -> t.mix(" ", rev, 16, 16, 5), "mix blank player");
        for (String bad : new String[]{null, "", "bad selector", "meat;drop", "x".repeat(65)}) {
            expectIae(() -> t.eat("alice", rev, bad, 5), "bad selector " + bad);
        }
        for (double g : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            expectIae(() -> t.eat("alice", rev, "meat", g), "bad grams " + g);
        }
        expectIae(() -> t.eat("alice", rev, "not_a_food", 5), "unknown food selector");
        for (int[] c : new int[][]{{-1, 0, 1}, {32, 0, 1}, {0, -1, 1}, {0, 32, 1}, {0, 0, 0}, {0, 0, 33}}) {
            final int x = c[0], z = c[1], radius = c[2];
            expectIae(() -> t.bite("alice", rev, x, z, radius), "bad bite coords");
            expectIae(() -> t.mix("alice", rev, x, z, radius), "bad mix coords");
        }
        check(t.revision() == rev && t.snapshot().equals(snap) && t.blocks().equals(blocks),
            "invalid changed state");
        check(t.intake("alice").equals(ZERO), "invalid credited intake");

        SharedTable.Result emptyBite = t.bite("alice", rev, 0, 0, 1);
        check(emptyBite.removedMg() == 0 && emptyBite.revision() == rev
            && emptyBite.delta().equals(ZERO) && emptyBite.total().equals(ZERO), "empty bite");
        check(t.revision() == rev && t.snapshot().equals(snap), "empty bite changed state");

        SharedTable.Result eatAll = t.eat("alice", rev, "meat", 100000);
        long afterMeat = t.revision();
        SharedTable.Intake alice = t.intake("alice");
        check(eatAll.removedMg() > 0 && afterMeat == rev + 1 && alice.equals(eatAll.total()),
            "meat eaten");
        SharedTable.Result emptyEat = t.eat("bob", afterMeat, "meat", 10);
        check(emptyEat.removedMg() == 0 && emptyEat.revision() == afterMeat
            && emptyEat.delta().equals(ZERO) && emptyEat.total().equals(ZERO), "empty eat");
        check(t.revision() == afterMeat && t.intake("alice").equals(alice)
            && t.intake("bob").equals(ZERO), "empty eat changed state");

        long beforeMix = t.revision();
        SharedTable.Result mixed = t.mix("carol", beforeMix, 16, 16, 16);
        check(mixed.removedMg() == 0 && mixed.delta().equals(ZERO) && mixed.total().equals(ZERO),
            "mix intake");
        check(mixed.revision() == t.revision(), "mix revision result");
        check(mixed.revision() == beforeMix || mixed.revision() == beforeMix + 1, "mix revision step");
        if (mixed.revision() != beforeMix) {
            expectStale(() -> t.eat("carol", beforeMix, "rice", 1), beforeMix, t.revision(),
                "stale after mix");
        }
        check(t.intake("carol").equals(ZERO), "mix credited carol");
    }

    static void testSelectorsPlayersConservation() throws Exception {
        CookingEngine.Session s = currySession();
        CurryModel.Meal meal = new CurryModel.Meal(s);
        SharedTable t = new SharedTable(meal);
        long initialActive = meal.snapshot().activeMg();
        double[] initialNutrition = meal.nutrition().clone();

        String onionToken = null;
        for (CookingEngine.Part p : meal.snapshot().parts())
            if (p.inputs().contains("onion")) onionToken = p.token();
        check(onionToken != null, "onion token");

        SharedTable.Result a1 = eatChecked(t, meal, "alice", onionToken, 5, "token selector");
        SharedTable.Result b1 = eatChecked(t, meal, "bob", "potato", 4, "food id selector");
        SharedTable.Result c1 = eatChecked(t, meal, "carol", "meat", 6, "meat selector");
        SharedTable.Result a2 = eatChecked(t, meal, "alice", "rice", 3, "rice selector");
        SharedTable.Result b2 = eatChecked(t, meal, "bob", "soup", 2, "soup selector");

        check(t.intake("alice").massMg() == a1.removedMg() + a2.removedMg(), "alice cumulative mass");
        check(t.intake("bob").massMg() == b1.removedMg() + b2.removedMg(), "bob cumulative mass");
        check(t.intake("carol").equals(c1.total()), "carol cumulative intake");
        check(!t.intake("alice").equals(t.intake("bob")), "players distinct");
        check(!t.intake("alice").equals(ZERO) && !t.intake("bob").equals(ZERO)
            && !t.intake("carol").equals(ZERO), "players credited");
        check(t.intake("dave").equals(ZERO), "unknown player zero");

        long consumedMass = 0;
        double[] consumed = new double[4];
        for (String player : List.of("alice", "bob", "carol")) {
            SharedTable.Intake in = t.intake(player);
            consumedMass += in.massMg();
            consumed[0] += in.kcal();
            consumed[1] += in.proteinG();
            consumed[2] += in.fatG();
            consumed[3] += in.carbsG();
        }
        check(consumedMass == initialActive - meal.snapshot().activeMg(), "mass conservation");
        double[] finalNutrition = meal.nutrition();
        for (int i = 0; i < 4; i++)
            near(consumed[i], finalNutrition[i] - initialNutrition[i], "nutrition conservation " + i);
    }

    static void testNoAliasing() throws Exception {
        CookingEngine.Session s = currySession();
        SharedTable t = new SharedTable(new CurryModel.Meal(s));
        List<CurryModel.Block> view = t.blocks();
        List<CurryModel.Block> frozen = List.copyOf(view);
        check(!view.isEmpty() && view.equals(frozen), "blocks view");
        try {
            view.add(frozen.getFirst());
            throw new AssertionError("blocks mutable");
        } catch (UnsupportedOperationException expected) {
        }
        try {
            view.clear();
            throw new AssertionError("blocks clearable");
        } catch (UnsupportedOperationException expected) {
        }
        List<CurryModel.Block> original = new ArrayList<>(frozen);
        SharedTable.Result bite = t.bite("alice", t.revision(), 16, 16, 20);
        check(bite.removedMg() > 0, "bite for alias test");
        check(frozen.equals(original), "old blocks view mutated");
        check(!t.blocks().equals(original), "bite did not change blocks");

        byte[] a = t.save();
        byte[] b = t.save();
        check(Arrays.equals(a, b), "save deterministic");
        byte[] savedCopy = a.clone();
        a[0] ^= 0x5a;
        check(Arrays.equals(savedCopy, t.save()), "save returns internal array");

        byte[] input = t.save();
        SharedTable loaded = SharedTable.load(input);
        CookingEngine.Snapshot snap = loaded.snapshot();
        List<CurryModel.Block> loadedBlocks = loaded.blocks();
        SharedTable.Intake alice = loaded.intake("alice");
        Arrays.fill(input, (byte) 0);
        check(loaded.snapshot().equals(snap) && loaded.blocks().equals(loadedBlocks)
            && loaded.intake("alice").equals(alice), "load aliases input");
    }

    static void testConcurrentRace() throws Exception {
        CookingEngine.Session s = currySession();
        CurryModel.Meal meal = new CurryModel.Meal(s);
        SharedTable t = new SharedTable(meal);
        long rev = t.revision();
        long active0 = meal.snapshot().activeMg();
        CountDownLatch gate = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Object> f1 = pool.submit(() -> {
                gate.await();
                try {
                    return t.bite("alice", rev, 16, 16, 25);
                } catch (SharedTable.StaleRevisionException e) {
                    return e;
                }
            });
            Future<Object> f2 = pool.submit(() -> {
                gate.await();
                try {
                    return t.bite("bob", rev, 16, 16, 25);
                } catch (SharedTable.StaleRevisionException e) {
                    return e;
                }
            });
            gate.countDown();
            Object o1 = f1.get(20, TimeUnit.SECONDS);
            Object o2 = f2.get(20, TimeUnit.SECONDS);
            int wins = (o1 instanceof SharedTable.Result ? 1 : 0)
                + (o2 instanceof SharedTable.Result ? 1 : 0);
            int stales = (o1 instanceof SharedTable.StaleRevisionException ? 1 : 0)
                + (o2 instanceof SharedTable.StaleRevisionException ? 1 : 0);
            check(wins == 1 && stales == 1, "same-revision race: wins=" + wins + " stales=" + stales);
            boolean aliceWon = o1 instanceof SharedTable.Result;
            SharedTable.Result win = (SharedTable.Result) (aliceWon ? o1 : o2);
            check(win.revision() == rev + 1 && t.revision() == rev + 1, "race revision");
            check(win.removedMg() > 0 && win.removedMg() == active0 - meal.snapshot().activeMg(),
                "race mass");
            check(t.intake(aliceWon ? "alice" : "bob").equals(win.total()), "winner intake");
            check(t.intake(aliceWon ? "bob" : "alice").equals(ZERO), "loser credited");
        } finally {
            pool.shutdownNow();
        }

        CookingEngine.Session s2 = currySession();
        CurryModel.Meal meal2 = new CurryModel.Meal(s2);
        SharedTable t2 = new SharedTable(meal2);
        long startRev = t2.revision();
        long initialActive = meal2.snapshot().activeMg();
        double[] initialNutrition = meal2.nutrition().clone();
        final int threads = 8, perThread = 5;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool2 = Executors.newFixedThreadPool(threads);
        List<SharedTable.Result> results = Collections.synchronizedList(new ArrayList<>());
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                final String player = "player" + i;
                futures.add(pool2.submit(() -> {
                    start.await();
                    int done = 0, attempts = 0;
                    while (done < perThread) {
                        if (++attempts > 100000) throw new AssertionError("starved " + player);
                        long rv = t2.revision();
                        try {
                            SharedTable.Result r = t2.eat(player, rv, "rice", 1);
                            if (r.removedMg() == 0) break;
                            results.add(r);
                            done++;
                        } catch (SharedTable.StaleRevisionException e) {
                        }
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : futures) f.get(30, TimeUnit.SECONDS);
        } finally {
            pool2.shutdownNow();
        }
        List<SharedTable.Result> ordered = new ArrayList<>(results);
        check(!ordered.isEmpty(), "no concurrent eats");
        ordered.sort(Comparator.comparingLong(SharedTable.Result::revision));
        long expectedRev = startRev;
        long removedSum = 0;
        for (SharedTable.Result r : ordered) {
            check(r.revision() == ++expectedRev, "concurrent revisions not consecutive unique");
            check(r.removedMg() > 0, "concurrent removed nonpositive");
            removedSum += r.removedMg();
        }
        check(t2.revision() == expectedRev, "concurrent final revision");
        check(removedSum == initialActive - meal2.snapshot().activeMg(), "concurrent mass conservation");
        long intakeMass = 0;
        double[] intakeNutrition = new double[4];
        for (int i = 0; i < threads; i++) {
            SharedTable.Intake in = t2.intake("player" + i);
            intakeMass += in.massMg();
            intakeNutrition[0] += in.kcal();
            intakeNutrition[1] += in.proteinG();
            intakeNutrition[2] += in.fatG();
            intakeNutrition[3] += in.carbsG();
        }
        check(intakeMass == removedSum, "concurrent intake mass conservation");
        double[] finalNutrition = meal2.nutrition();
        for (int i = 0; i < 4; i++)
            near(intakeNutrition[i], finalNutrition[i] - initialNutrition[i],
                "concurrent nutrition conservation " + i);
    }

    static void testSaveLoadAndFreshEpoch() throws Exception {
        CookingEngine.Session s = currySession();
        CurryModel.Meal meal = new CurryModel.Meal(s);
        SharedTable t = new SharedTable(meal);
        t.eat("alice", t.revision(), "meat", 10);
        t.eat("bob", t.revision(), "rice", 10);
        t.mix("alice", t.revision(), 16, 16, 8);
        SharedTable.Intake alice = t.intake("alice");
        SharedTable.Intake bob = t.intake("bob");
        CookingEngine.Snapshot snap = t.snapshot();
        List<CurryModel.Block> blocks = t.blocks();
        long oldRev = t.revision();
        byte[] saved = t.save();

        t.eat("alice", t.revision(), "rice", 10);
        check(!t.intake("alice").equals(alice), "original advanced after save");

        SharedTable r = SharedTable.load(saved);
        check(r.revision() != oldRev && r.revision() != t.revision(), "fresh revision epoch");
        check(r.snapshot().equals(snap), "snapshot restored");
        check(r.blocks().equals(blocks), "blocks restored");
        check(r.intake("alice").equals(alice) && r.intake("bob").equals(bob), "intakes restored");
        check(r.intake("carol").equals(ZERO), "unknown intake restored zero");
        expectStale(() -> r.eat("alice", oldRev, "rice", 1), oldRev, r.revision(),
            "old epoch revision accepted");
        expectStale(() -> r.eat("alice", t.revision(), "rice", 1), t.revision(), r.revision(),
            "mutated revision accepted");
        check(r.snapshot().equals(snap) && r.intake("alice").equals(alice),
            "stale load call changed state");

        SharedTable.Result rr = r.eat("carol", r.revision(), "soup", 10);
        check(rr.removedMg() > 0 && rr.revision() == r.revision(), "restored mutation");
        check(r.intake("alice").equals(alice) && r.intake("bob").equals(bob),
            "restored player intakes kept");
        check(r.intake("carol").equals(rr.total()), "carol credited");

        SharedTable r2 = SharedTable.load(r.save());
        check(r2.intake("alice").equals(alice) && r2.intake("bob").equals(bob)
            && r2.intake("carol").equals(rr.total()), "second round trip intakes");
        check(r2.snapshot().equals(r.snapshot()) && r2.blocks().equals(r.blocks()),
            "second round trip state");
        check(r2.revision() != r.revision(), "second fresh epoch");
    }

    record Entry(String player, long massMg, double kcal, double proteinG, double fatG, double carbsG) {}

    static int readInt(byte[] data, int offset) {
        return ((data[offset] & 0xff) << 24) | ((data[offset + 1] & 0xff) << 16)
            | ((data[offset + 2] & 0xff) << 8) | (data[offset + 3] & 0xff);
    }

    static byte[] putInt(byte[] data, int offset, int value) {
        byte[] copy = data.clone();
        copy[offset] = (byte) (value >>> 24);
        copy[offset + 1] = (byte) (value >>> 16);
        copy[offset + 2] = (byte) (value >>> 8);
        copy[offset + 3] = (byte) value;
        return copy;
    }

    static byte[] withCrc(byte[] body) {
        CRC32 crc = new CRC32();
        crc.update(body);
        byte[] data = Arrays.copyOf(body, body.length + 4);
        int value = (int) crc.getValue();
        data[body.length] = (byte) (value >>> 24);
        data[body.length + 1] = (byte) (value >>> 16);
        data[body.length + 2] = (byte) (value >>> 8);
        data[body.length + 3] = (byte) value;
        return data;
    }

    static List<Entry> parseEntries(byte[] body, int offset) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(body, offset, body.length - offset));
        int count = in.readInt();
        List<Entry> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(new Entry(in.readUTF(), in.readLong(), in.readDouble(), in.readDouble(),
                in.readDouble(), in.readDouble()));
        }
        for(int i=0;i<count;i++)Diner520.load(in.readUTF());
        check(in.available() == 0, "entry parse leftover");
        return list;
    }

    static byte[] buildPayload(byte[] mealBytes, List<Entry> entries) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(out);
        d.writeInt(0x53544142);
        d.writeInt(1);
        d.writeInt(mealBytes.length);
        d.write(mealBytes);
        d.writeInt(entries.size());
        for (Entry e : entries) {
            d.writeUTF(e.player());
            d.writeLong(e.massMg());
            d.writeDouble(e.kcal());
            d.writeDouble(e.proteinG());
            d.writeDouble(e.fatG());
            d.writeDouble(e.carbsG());
        }
        d.flush();
        return out.toByteArray();
    }

    static void testTamper() throws Exception {
        CookingEngine.Session s = currySession();
        SharedTable t = new SharedTable(new CurryModel.Meal(s));
        t.eat("alice", t.revision(), "meat", 10);
        t.eat("bob", t.revision(), "rice", 10);
        byte[] saved = t.save();

        expectIo(() -> SharedTable.load(null), "null state accepted");
        expectIo(() -> SharedTable.load(new byte[0]), "empty state accepted");
        expectIo(() -> SharedTable.load(Arrays.copyOf(saved, saved.length - 1)), "truncated state accepted");
        expectIo(() -> SharedTable.load(Arrays.copyOf(saved, saved.length / 2)), "half state accepted");
        byte[] trailing = new byte[saved.length + 1];
        System.arraycopy(saved, 0, trailing, 0, saved.length);
        expectIo(() -> SharedTable.load(trailing), "trailing byte accepted");
        byte[] flipped = saved.clone();
        flipped[0] ^= 1;
        expectIo(() -> SharedTable.load(flipped), "payload flip accepted");
        byte[] flippedCrc = saved.clone();
        flippedCrc[saved.length - 1] ^= 1;
        expectIo(() -> SharedTable.load(flippedCrc), "crc flip accepted");
        expectIo(() -> SharedTable.load(new byte[SharedTable.MAX_SAVE_BYTES + 1]), "oversized state accepted");

        byte[] body = Arrays.copyOf(saved, saved.length - 4);
        int mealLen = readInt(body, 8);
        int countOffset = 12 + mealLen;

        expectIo(() -> SharedTable.load(withCrc(putInt(body, 0, 0x12345678))), "bad magic accepted");
        expectIo(() -> SharedTable.load(withCrc(putInt(body, 4, 99))), "bad version accepted");
        expectIo(() -> SharedTable.load(withCrc(putInt(body, 8, -1))), "negative meal length accepted");
        expectIo(() -> SharedTable.load(withCrc(putInt(body, 8, Integer.MAX_VALUE))), "huge meal length accepted");
        expectIo(() -> SharedTable.load(withCrc(putInt(body, countOffset, -1))), "negative player count accepted");
        expectIo(() -> SharedTable.load(withCrc(putInt(body, countOffset, SharedTable.MAX_PLAYERS + 1))),
            "huge player count accepted");
        byte[] extra = Arrays.copyOf(body, body.length + 1);
        expectIo(() -> SharedTable.load(withCrc(extra)), "trailing payload accepted with valid crc");

        byte[] mealBytes = Arrays.copyOfRange(body, 12, 12 + mealLen);
        List<Entry> entries = parseEntries(body, countOffset);
        check(entries.size() == 2, "two saved entries");
        Entry e0 = entries.getFirst();

        List<Entry> duplicate = new ArrayList<>(entries);
        duplicate.add(e0);
        expectIo(() -> SharedTable.load(withCrc(buildPayload(mealBytes, duplicate))),
            "duplicate player accepted");
        List<Entry> negative = new ArrayList<>(entries);
        negative.set(0, new Entry(e0.player(), -1, e0.kcal(), e0.proteinG(), e0.fatG(), e0.carbsG()));
        expectIo(() -> SharedTable.load(withCrc(buildPayload(mealBytes, negative))),
            "negative mass accepted");
        List<Entry> nan = new ArrayList<>(entries);
        nan.set(0, new Entry(e0.player(), e0.massMg(), Double.NaN, e0.proteinG(), e0.fatG(), e0.carbsG()));
        expectIo(() -> SharedTable.load(withCrc(buildPayload(mealBytes, nan))),
            "nan nutrient accepted");
        List<Entry> blank = new ArrayList<>(entries);
        blank.set(0, new Entry(" ", e0.massMg(), e0.kcal(), e0.proteinG(), e0.fatG(), e0.carbsG()));
        expectIo(() -> SharedTable.load(withCrc(buildPayload(mealBytes, blank))),
            "blank player accepted");
        byte[] badMeal = Arrays.copyOf(mealBytes, mealBytes.length - 1);
        expectIo(() -> SharedTable.load(withCrc(buildPayload(badMeal, entries))),
            "truncated meal accepted with valid crc");
    }

    static void testMenuIntegration() throws Exception {
        SharedTable curry = Menu54.open("curry");
        check(!curry.blocks().isEmpty(), "Menu54 curry blocks");
        SharedTable.Result bite = curry.bite("alice", curry.revision(), 16, 16, 12);
        check(bite.removedMg() > 0 && bite.revision() == 1, "Menu54 curry bite");
        check(curry.intake("alice").equals(bite.total()), "Menu54 curry intake");

        SharedTable ramen = Menu54.open("ramen");
        SharedTable.Result noodles = ramen.eat("bob", ramen.revision(), "noodles", 5);
        check(noodles.removedMg() > 0 && noodles.revision() == 1, "Menu54 ramen noodles");
        SharedTable.Result soup = ramen.eat("bob", ramen.revision(), "soup", 5);
        check(soup.removedMg() > 0 && soup.revision() == 2, "Menu54 ramen soup");

        SharedTable burger = Menu54.open("burger");
        SharedTable.Result burgerBite = burger.bite("carol", burger.revision(), 16, 16, 12);
        check(burgerBite.removedMg() > 0 && burgerBite.revision() == 1, "Menu54 burger bite");
    }

    public static void main(String[] args) throws Exception {
        testStaleInvalidEmptyAndMix();
        testSelectorsPlayersConservation();
        testNoAliasing();
        testConcurrentRace();
        testSaveLoadAndFreshEpoch();
        testTamper();
        testMenuIntegration();
        System.out.println("TestTable54 OK");
    }
}
