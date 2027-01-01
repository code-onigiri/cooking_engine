package cooking.engine;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Standalone checks for SharedKitchen's multiplayer authority. */
public final class TestShared51 {
    static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    static long mass(SharedKitchen k, String vessel) {
        for (CookingEngine.Vessel v : k.snapshot().station().vessels())
            if (v.name().equals(vessel)) return v.massMg();
        throw new AssertionError("missing vessel " + vessel);
    }

    static void expectIae(Runnable action, String msg) {
        try { action.run(); throw new AssertionError(msg); }
        catch (IllegalArgumentException expected) { }
    }

    static void expectStale(SharedKitchen k, String player, String vessel, long rev, String cmd, String msg) {
        try { k.command(player, vessel, rev, cmd); throw new AssertionError(msg); }
        catch (SharedKitchen.StaleRevisionException expected) {
            check(expected.expected == rev && expected.actual == k.revision(), msg + " fields");
        }
    }

    static void raceAdd(SharedKitchen k, String player, String vessel, String cmd, CountDownLatch start) throws Exception {
        start.await();
        for (int i = 0; i < 10000; i++) {
            long rev = k.revision();
            try { k.command(player, vessel, rev, cmd); return; }
            catch (SharedKitchen.StaleRevisionException expected) { }
        }
        throw new AssertionError("starved player " + player);
    }

    static void setupTwo(SharedKitchen k) {
        k.setupVessel("pot", "pot");
        k.setupVessel("pan", "pan");
    }

    static void testSetupAndExplicitVessels() throws Exception {
        SharedKitchen k = SharedKitchen.open();
        check(k.revision() == 0, "initial revision");
        SharedKitchen.Result r = k.setupVessel("pot", "pot");
        check(r.revision() == 1, "setup revision");
        k.setupVessel("pan", "pan");
        check(k.snapshot().station().vessels().stream().anyMatch(v -> v.name().equals("pot")), "pot exists");
        check(k.snapshot().station().vessels().stream().anyMatch(v -> v.name().equals("pan")), "pan exists");
        long rev = k.revision();
        expectIae(() -> k.setupVessel("pot", "pot"), "duplicate vessel accepted");
        check(k.revision() == rev, "failed setup changed revision");

        r = k.command("alice", "pot", rev, "add water 200");
        r = k.command("bob", "pan", r.revision(), "add chicken 100");
        check(mass(k, "pot") == 200000, "pot mass");
        check(mass(k, "pan") == 100000, "pan mass");
        check(k.snapshot().station().name().equals("pan"), "explicit target active");
    }

    static void testRaceBetweenPlayers() throws Exception {
        SharedKitchen k = SharedKitchen.open();
        k.setupVessel("pot", "pot");
        CountDownLatch start = new CountDownLatch(1);
        List<Runnable> tasks = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            final String player = "p" + i;
            tasks.add(() -> {
                try { raceAdd(k, player, "pot", "add water 10", start); }
                catch (Exception e) { throw new RuntimeException(e); }
            });
        }
        // Run with a shared latch released by the helper's executor.
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        List<Future<?>> futures = new java.util.ArrayList<>();
        try {
            for (Runnable task : tasks) futures.add(pool.submit(task));
            start.countDown();
            for (Future<?> f : futures) f.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        check(mass(k, "pot") == 40000, "all four additions kept");
        check(k.revision() == 1 + 4, "one revision per success");
    }

    static void testDistinctMutualAdditions() throws Exception {
        SharedKitchen k = SharedKitchen.open();
        setupTwo(k);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> a = pool.submit(() -> { raceAdd(k, "alice", "pot", "add water 100", start); return null; });
            Future<?> b = pool.submit(() -> { raceAdd(k, "bob", "pan", "add chicken 50", start); return null; });
            start.countDown();
            a.get(20, TimeUnit.SECONDS);
            b.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        check(mass(k, "pot") == 100000, "alice addition stayed in pot");
        check(mass(k, "pan") == 50000, "bob addition stayed in pan");
    }

    static void testStaleAndRollback() throws Exception {
        SharedKitchen k = SharedKitchen.open();
        setupTwo(k);
        long rev = k.revision();
        CookingEngine.Snapshot before = k.snapshot();

        expectStale(k, "alice", "pot", rev - 1, "use pan", "stale spoofed switch accepted");
        expectStale(k, "alice", "pot", rev - 1, "add water 10", "stale valid command accepted");
        check(k.revision() == rev && k.snapshot().equals(before), "stale command changed state");

        for (String bad : List.of(
            "add missing 10", "use pan", "wait 10", "cook sear 5 160", "preheat 5 100",
            "store chill 5", "steep p0 fry 60 160", "proof 120 30", "knead 5 5", "rub 1 5", "stock 5 60", "process dry 5", "tick 1")) {
            expectIae(() -> k.command("alice", "pot", rev, bad), "accepted: " + bad);
            check(k.revision() == rev && k.snapshot().equals(before), "rollback failed: " + bad);
        }
        expectIae(() -> k.command("alice", "missing", rev, "add water 10"), "unknown vessel accepted");
        check(k.revision() == rev && k.snapshot().equals(before), "unknown vessel changed state");
    }

    static void testFireAndRemovingParts() throws Exception {
        SharedKitchen k = SharedKitchen.open();
        setupTwo(k);
        long rev = k.revision();
        SharedKitchen.Result r = k.command("alice", "pot", rev, "add water 200");
        rev = r.revision();
        r = k.command("alice", "pot", rev, "burn simmer 95 .2");
        rev = r.revision();
        check(r.snapshot().station().burner() != null
            && r.snapshot().station().burner().method().equals("simmer"), "fire change");

        long waterMass = mass(k, "pot");
        r = k.command("alice", "pot", rev, "drain water .5");
        rev = r.revision();
        long drainedMass = mass(k, "pot");
        check(drainedMass < waterMass, "drain removed water");

        r = k.command("bob", "pot", rev, "portion main pan .5");
        rev = r.revision();
        long portionedMass = mass(k, "pot");
        check(portionedMass < drainedMass, "portion left pot");
        check(mass(k, "pan") > 0, "portion reached pan");

        r = k.command("alice", "pot", rev, "add potato 100 20 10");
        rev = r.revision();
        long panBefore = mass(k, "pan");
        r = k.command("bob", "pan", rev, "move pot solids");
        rev = r.revision();
        check(mass(k, "pan") >= panBefore + 100000, "move removed solid into pan");
        check(k.snapshot().station().name().equals("pan"), "move target active");
    }

    static void testTickIsSystemControlled() throws Exception {
        SharedKitchen k = SharedKitchen.open();
        setupTwo(k);
        long rev = k.revision();
        SharedKitchen.Result r = k.command("alice", "pot", rev, "add water 200");
        rev = r.revision();
        r = k.command("alice", "pot", rev, "burn simmer 95 .2");
        rev = r.revision();
        double before = r.snapshot().clockSeconds();
        r = k.tick(20);
        check(r.revision() == rev + 1, "tick revision");
        check(Math.abs((r.snapshot().clockSeconds() - before) - 1.0) < 1e-9, "20 ticks = 1 second");

        CookingEngine.Snapshot snap = k.snapshot();
        for (int bad : new int[]{0, -1, SharedKitchen.MAX_TICKS + 1}) {
            expectIae(() -> k.tick(bad), "bad tick count accepted: " + bad);
            check(k.revision() == rev + 1 && k.snapshot().equals(snap), "bad tick changed state");
        }
    }

    static void testSaveLoadAndFreshEpoch() throws Exception {
        SharedKitchen k = SharedKitchen.open();
        setupTwo(k);
        long rev = k.revision();
        SharedKitchen.Result r = k.command("alice", "pot", rev, "add water 200");
        r = k.command("alice", "pot", r.revision(), "burn simmer 95 .2");
        k.tick(5);
        byte[] saved = k.save();
        SharedKitchen restored = SharedKitchen.load(saved);
        check(restored.snapshot().equals(k.snapshot()), "snapshot restored");
        expectStale(restored, "alice", "pot", k.revision(), "add water 10", "old epoch revision accepted");

        r = restored.command("bob", "pan", restored.revision(), "add chicken 20");
        check(r.snapshot().station().name().equals("pan"), "restored command targets pan");
        byte[] saved2 = restored.save();
        SharedKitchen restored2 = SharedKitchen.load(saved2);
        check(restored2.snapshot().equals(restored.snapshot()), "second round trip");

        try { SharedKitchen.load(Arrays.copyOf(saved, saved.length / 2)); throw new AssertionError("truncated state accepted"); }
        catch (IOException expected) { }
        try { SharedKitchen.load(new byte[0]); throw new AssertionError("empty state accepted"); }
        catch (IOException expected) { }
    }

    public static void main(String[] args) throws Exception {
        testSetupAndExplicitVessels();
        testRaceBetweenPlayers();
        testDistinctMutualAdditions();
        testStaleAndRollback();
        testFireAndRemovingParts();
        testTickIsSystemControlled();
        testSaveLoadAndFreshEpoch();
        System.out.println("TestShared51 OK");
    }
}
