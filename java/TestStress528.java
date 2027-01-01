package cooking.engine;

import java.lang.management.ManagementFactory;
import java.util.Random;

/** Deterministic randomized conservation, transfer, replay, rollback, and server-load check. */
public final class TestStress528 {
    private static final long[] SEEDS = {0x528L, 0x51A7E5L, 0xC00C1E};
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    private static void invariant(CookingEngine.Snapshot s, long seed, int step) {
        check(s.activeMg() + s.parkedMg() + s.vaporMg() + s.discardedMg() == s.grossMg(),
                "seed=" + seed + " step=" + step + " mass mismatch: " + s);
        check(s.activeMg() == s.parts().stream().mapToLong(CookingEngine.Part::massMg).sum(),
                "seed=" + seed + " step=" + step + " active/parts mismatch: " + s);
    }

    private static void randomized(long seed) throws Exception {
        Random random = new Random(seed);
        var s = CookingEngine.open();
        s.execute("use p1 pot");
        s.execute("use p2 pan");
        s.execute("use p1");
        for (int i = 0; i < 700; i++) {
            s.use("p1");
            if (random.nextBoolean()) s.add("water", 1 + random.nextInt(80));
            else s.add("potato", 1 + random.nextInt(70));
            invariant(s.snapshot(), seed, i);
            if (i % 3 == 0) {
                s.use("p2");
                s.move("p1", "all");
                invariant(s.snapshot(), seed, i);
            }
            if (i % 100 == 0) {
                String saved = s.save();
                var replay = CookingEngine.load(saved);
                check(replay.snapshot().equals(s.snapshot()), "seed=" + seed + " step=" + i + " replay mismatch");
                for (String bad : new String[]{"move missing all", "add missing 10", "cook sear NaN 160"}) {
                    var before = replay.snapshot();
                    String beforeSave = replay.save();
                    try { replay.execute(bad); throw new AssertionError("invalid command accepted: " + bad); }
                    catch (IllegalArgumentException expected) { }
                    check(before.equals(replay.snapshot()) && beforeSave.equals(replay.save()),
                            "seed=" + seed + " step=" + i + " rollback failed: " + bad);
                }
            }
        }
    }

    private static void serverLoad() throws Exception {
        var s = CookingEngine.open();
        s.execute("use p1 pot"); s.add("water", 500); s.add("potato", 200); s.burn("simmer", 95);
        s.execute("use p2 pan"); s.add("oil", 150); s.add("chicken", 200); s.burn("sear", 180);
        var bean = ManagementFactory.getThreadMXBean();
        long thread = Thread.currentThread().threadId();
        long allocatedBefore = bean instanceof com.sun.management.ThreadMXBean b && b.isThreadAllocatedMemorySupported()
                ? (b.isThreadAllocatedMemoryEnabled() ? b.getThreadAllocatedBytes(thread) : -1) : -1;
        long cpuBefore = bean.getThreadCpuTime(thread), wallBefore = System.nanoTime();
        s.use("p1");
        s.tick(2400); // 120 seconds at 20 tps; both station burners advance together.
        long wall = System.nanoTime() - wallBefore, cpu = bean.getThreadCpuTime(thread) - cpuBefore;
        long allocated = allocatedBefore < 0 ? -1 : ((com.sun.management.ThreadMXBean) bean).getThreadAllocatedBytes(thread) - allocatedBefore;
        invariant(s.snapshot(), 0x528L, 2400);
        System.out.printf("TestStress528 server workload: wall=%.1fms cpu=%.1fms allocated=%s%n",
                wall / 1e6, cpu / 1e6, allocated < 0 ? "unsupported" : allocated + "B");
    }

    public static void main(String[] args) throws Exception {
        for (long seed : SEEDS) randomized(seed);
        serverLoad();
        System.out.println("TestStress528 OK seeds=" + java.util.Arrays.toString(SEEDS));
    }
}
