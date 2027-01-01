package cooking.engine;

import java.io.IOException;
import java.util.Set;

/** Thread-safe multiplayer authority over one live CookingEngine session.
 * Players target a vessel explicitly and submit optimistic revisions; the host
 * creates vessels and only tick() advances simulated time. */
public final class SharedKitchen {
    public static final int MAX_TICKS = 72000;

    private static final Set<String> TIME_COMMANDS = Set.of(
        "tick", "wait", "cook", "preheat", "store", "knead", "rub", "stock", "steep", "proof");

    /** Revision and session snapshot returned by every successful authority mutation. */
    public record Result(long revision, CookingEngine.Snapshot snapshot) {}

    /** The caller's expected revision no longer matches the authoritative state. */
    public static final class StaleRevisionException extends IllegalStateException {
        public final long expected;
        public final long actual;

        StaleRevisionException(long expected, long actual) {
            super("stale revision: expected " + expected + ", actual " + actual);
            this.expected = expected;
            this.actual = actual;
        }
    }

    private final Object lock = new Object();
    private final CookingEngine.Session session;
    private long revision;

    private SharedKitchen(CookingEngine.Session session, long revision) {
        this.session = session;
        this.revision = revision;
    }

    public static SharedKitchen open() throws Exception {
        return new SharedKitchen(CookingEngine.open(), 0);
    }

    /** Restores the session with a fresh revision epoch so pre-save revisions cannot match. */
    public static SharedKitchen load(byte[] data) throws IOException {
        return new SharedKitchen(SessionNbt.read(data), System.nanoTime());
    }

    public byte[] save() throws IOException {
        synchronized (lock) {
            return SessionNbt.write(session);
        }
    }

    public long revision() {
        synchronized (lock) { return revision; }
    }

    public CookingEngine.Snapshot snapshot() {
        synchronized (lock) { return session.snapshot(); }
    }

    /** Host-side vessel creation through the session's normal use command. */
    public Result setupVessel(String vessel, String device) {
        requireVessel(vessel);
        requireDevice(device);
        synchronized (lock) {
            session.execute("use " + vessel + " " + device);
            revision++;
            return new Result(revision, session.snapshot());
        }
    }

    /** Run one player command against an explicit vessel at expectedRevision.
     * Time-advancing commands and vessel switching are rejected before execution. */
    public Result command(String player, String vessel, long expectedRevision, String command) {
        requireIdentity(player, "player");
        requireVessel(vessel);
        synchronized (lock) {
            if (expectedRevision != revision) throw new StaleRevisionException(expectedRevision, revision);
            String line = playerLine(command);
            CookingEngine.Snapshot snap = session.executeAt(vessel, line);
            revision++;
            return new Result(revision, snap);
        }
    }

    /** System clock advance. Only the authority calls this. */
    public Result tick(int ticks) {
        if (ticks < 1 || ticks > MAX_TICKS)
            throw new IllegalArgumentException("ticks must be 1.." + MAX_TICKS);
        synchronized (lock) {
            CookingEngine.Snapshot snap = session.tick(ticks);
            revision++;
            return new Result(revision, snap);
        }
    }

    private static String playerLine(String command) {
        if (command == null) throw new IllegalArgumentException("command is null");
        if (command.indexOf('\n') >= 0 || command.indexOf('\r') >= 0 || command.indexOf('\0') >= 0)
            throw new IllegalArgumentException("command must be one line");
        String line = command.trim();
        if (line.isEmpty() || line.length() > CookingEngine.MAX_LINE)
            throw new IllegalArgumentException("command length out of range");
        String[] parts = line.split("\\s+");
        String op = parts[0];
        if (op.equals("use")||op.equals("suspend")) throw new IllegalArgumentException("vessel control belongs to the authority");
        if (TIME_COMMANDS.contains(op) || (op.equals("process") && parts.length > 1 && parts[1].equals("dry")))
            throw new IllegalArgumentException("players may not advance time: " + op);
        return line;
    }

    private static void requireIdentity(String value, String label) {
        if (value == null || value.isBlank() || value.length() > 128
            || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0 || value.indexOf('\0') >= 0)
            throw new IllegalArgumentException("invalid " + label);
    }

    private static void requireVessel(String vessel) {
        if (vessel == null || !vessel.matches("[A-Za-z][A-Za-z0-9_]{0,23}"))
            throw new IllegalArgumentException("invalid vessel name: " + vessel);
    }

    private static void requireDevice(String device) {
        if (device == null || !device.matches("[A-Za-z][A-Za-z0-9_]{0,23}"))
            throw new IllegalArgumentException("invalid device: " + device);
    }
}
