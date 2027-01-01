package cooking.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/** Smoke test for SessionNbt: standard NBT wire, active-burner roundtrip, corruption, modified UTF. */
public final class TestNbt53 {
    static final String MAGIC = "COOKING-ENGINE-50";

    static void check(boolean ok, String msg) { if (!ok) throw new AssertionError(msg); }

    static void reject(byte[] data, String label) {
        try {
            SessionNbt.read(data);
            throw new AssertionError("accepted " + label);
        } catch (IOException expected) {}
    }

    static byte[] nbt(int version, String magic, int count, List<String> events) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bos);
        out.writeByte(10); out.writeUTF("");
        out.writeByte(8); out.writeUTF("Magic"); out.writeUTF(magic);
        out.writeByte(3); out.writeUTF("Version"); out.writeInt(version);
        out.writeByte(3); out.writeUTF("Count"); out.writeInt(count);
        out.writeByte(9); out.writeUTF("Events"); out.writeByte(8); out.writeInt(events.size());
        for (String e : events) out.writeUTF(e);
        out.writeByte(0);
        out.flush();
        return bos.toByteArray();
    }

    static byte[] rawEvents(byte[] listBody) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bos);
        out.writeByte(10); out.writeUTF("");
        out.writeByte(8); out.writeUTF("Magic"); out.writeUTF(MAGIC);
        out.writeByte(3); out.writeUTF("Version"); out.writeInt(1);
        out.writeByte(3); out.writeUTF("Count"); out.writeInt(1);
        out.writeByte(9); out.writeUTF("Events");
        out.write(listBody);
        out.writeByte(0);
        out.flush();
        return bos.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        CookingEngine.Session s = CookingEngine.open();
        for (String op : List.of("use a pot", "add water 200", "burn simmer 95 .2", "use b pan", "add chicken 150",
                "process grind", "assemble patty .9", "cook sear 30 180 .5", "use a")) s.execute(op);
        s.tick(2000); // many ticks, compressed as a repeat count in save text by the engine
        var snap = s.snapshot();
        check(snap.station().burner() != null, "expected active burner");
        check(snap.station().vessels().stream().anyMatch(v -> v.active()), "expected active vessel");
        String text = s.save();
        check(text.startsWith(MAGIC + " 1 "), "save header preserved");

        byte[] bytes = SessionNbt.write(s);
        check(bytes[0] == 10, "uncompressed NBT root compound");
        check(!(bytes.length > 1 && (bytes[0] & 0xff) == 0x1f && (bytes[1] & 0xff) == 0x8b), "must not be gzip");

        // Standard NBT wire layout: Magic, Version, Count, Events list of strings, TAG_End.
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        check(in.readUnsignedByte() == 10 && in.readUTF().isEmpty(), "root compound");
        check(in.readUnsignedByte() == 8 && in.readUTF().equals("Magic") && in.readUTF().equals(MAGIC), "Magic");
        check(in.readUnsignedByte() == 3 && in.readUTF().equals("Version") && in.readInt() == 1, "Version");
        check(in.readUnsignedByte() == 3 && in.readUTF().equals("Count"), "Count");
        String[] savedLines = text.split("\n", -1);
        check(in.readInt() == Integer.parseInt(savedLines[0].split(" ")[2]), "header count preserved");
        check(in.readUnsignedByte() == 9 && in.readUTF().equals("Events") && in.readUnsignedByte() == 8, "Events");
        int n = in.readInt();
        check(n == savedLines.length - 2, "event count");
        for (int i = 0; i < n; i++) check(in.readUTF().equals(savedLines[i + 1]), "event " + i);
        check(in.readUnsignedByte() == 0 && in.read() == -1, "end root");

        CookingEngine.Session resumed = SessionNbt.read(bytes);
        check(resumed.save().equals(text), "exact save text roundtrip");
        check(resumed.snapshot().equals(snap), "snapshot roundtrip");
        check(Arrays.equals(SessionNbt.write(resumed), bytes), "canonical byte roundtrip");

        check(SessionNbt.read(nbt(1, MAGIC, 0, List.of())).save().equals(MAGIC + " 1 0\n"), "empty session");

        // Corrupt / invalid / truncated inputs.
        reject(null, "null");
        reject(new byte[0], "empty");
        for (int cut : new int[]{1, bytes.length / 2, bytes.length - 1})
            reject(Arrays.copyOf(bytes, cut), "truncated " + cut);
        reject(Arrays.copyOf(bytes, bytes.length + 1), "trailing byte");
        byte[] badRoot = bytes.clone(); badRoot[0] = 9;
        reject(badRoot, "root tag");
        byte[] badCount = bytes.clone(); badCount[badCount.length - 1] = 1;
        reject(badCount, "extra byte");
        reject(nbt(2, MAGIC, 0, List.of()), "version");
        reject(nbt(1, "COOKING-ENGINE-49", 0, List.of()), "magic");
        reject(rawEvents(new byte[]{8, (byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff}), "negative list length");
        reject(rawEvents(new byte[]{8, 0x7f, (byte) 0xff, (byte) 0xff, (byte) 0xff}), "huge list length");
        reject(rawEvents(new byte[]{8, 0, 0, 0, 1, (byte) 0xff, (byte) 0xff}), "huge string length");
        reject(rawEvents(new byte[]{8, 0, 0, 0, 1, 0, 2, (byte) 0xff, (byte) 0xff}), "truncated string");
        reject(rawEvents(new byte[]{3, 0, 0, 0, 0}), "wrong list element type");

        // Modified UTF: valid non-ASCII decodes then fails command validation, malformed sequences fail NBT decode.
        reject(nbt(1, MAGIC, 1, List.of("use \u934b pot")), "non-ASCII event decoded then rejected by load");
        reject(nbt(1, MAGIC, 1, List.of("use \ud83d\ude00 pot")), "surrogate pair decoded then rejected by load");
        reject(rawEvents(new byte[]{8, 0, 0, 0, 1, 0, 2, (byte) 0xc3, 0x28}), "invalid modified UTF continuation");
        reject(rawEvents(new byte[]{8, 0, 0, 0, 1, 0, 4, (byte) 0xf0, (byte) 0x9f, (byte) 0x98, (byte) 0x80}),
            "standard 4-byte UTF-8 is not modified UTF");
        reject(rawEvents(new byte[]{8, 0, 0, 0, 1, 0, 2, (byte) 0xc0, (byte) 0x80}), "modified UTF NUL rejected");

        System.out.println("TestNbt53 OK: " + bytes.length + " bytes, " + n + " events");
    }
}
