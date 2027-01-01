package cooking.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Uncompressed Minecraft NBT (root TAG_Compound, modified UTF via writeUTF) for session save text. */
public final class SessionNbt {
    private static final String MAGIC = "COOKING-ENGINE-50";
    private static final int FORMAT_VERSION = 1;
    private static final int MAX_NBT_BYTES = 4 * 1024 * 1024;
    private static final int MAX_EVENTS = CookingEngine.MAX_COMMANDS;
    private static final int MAX_NAME_BYTES = 32;
    private static final int MAX_EVENT_BYTES = CookingEngine.Session.MAX_RECEIVE;

    private SessionNbt() {}

    /** Encode a live session as uncompressed NBT: Magic, Version, Count, ordered Events. */
    public static byte[] write(CookingEngine.Session session) throws IOException {
        return encode(session,false);
    }

    /** The live kitchen adds an integrity tag; ordinary v1 files remain readable. */
    static byte[] checked(CookingEngine.Session session)throws IOException{return encode(session,true);}

    private static int checksum(String text){
        var crc=new java.util.zip.CRC32C();
        crc.update(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return (int)crc.getValue();
    }
    private static byte[] encode(CookingEngine.Session session,boolean checked)throws IOException{
        if (session == null) throw new IOException("session is null");
        String saved = session.save();
        String[] lines = saved.split("\n", -1);
        if (lines.length < 2 || !lines[lines.length - 1].isEmpty())
            throw new IOException("invalid session save text");
        String[] header = lines[0].split(" ", -1);
        if (header.length != 3 || !header[0].equals(MAGIC) || !header[1].equals(Integer.toString(FORMAT_VERSION)))
            throw new IOException("invalid session save header");
        int count;
        try { count = Integer.parseInt(header[2]); }
        catch (NumberFormatException e) { throw new IOException("invalid session save count", e); }
        if (count < 0) throw new IOException("invalid session save count");
        int n = lines.length - 2;
        if (n > MAX_EVENTS) throw new IOException("too many session events");

        ByteArrayOutputStream bytes = new ByteArrayOutputStream(Math.min(MAX_NBT_BYTES, saved.length() * 2 + 64));
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeByte(10); // root TAG_Compound
        out.writeUTF(""); // root name
        out.writeByte(8); out.writeUTF("Magic"); out.writeUTF(MAGIC);
        out.writeByte(3); out.writeUTF("Version"); out.writeInt(FORMAT_VERSION);
        out.writeByte(3); out.writeUTF("Count"); out.writeInt(count);
        out.writeByte(9); out.writeUTF("Events"); out.writeByte(8); out.writeInt(n);
        for (int i = 0; i < n; i++) {
            String event = lines[i + 1];
            if (event.isEmpty() || event.length() > CookingEngine.Session.lineLimit(event) || event.indexOf('\r') >= 0
                || event.indexOf('\0') >= 0 || !event.equals(event.trim()))
                throw new IOException("invalid session event");
            out.writeUTF(event);
        }
        if(checked){out.writeByte(3);out.writeUTF("CRC32C");out.writeInt(checksum(saved));}
        out.writeByte(0); // TAG_End
        out.flush();
        byte[] data = bytes.toByteArray();
        if (data.length > MAX_NBT_BYTES) throw new IOException("NBT state exceeds bound");
        return data;
    }

    /** Validate and decode uncompressed NBT, then rebuild the session via CookingEngine.load. */
    public static CookingEngine.Session read(byte[] data) throws IOException {
        return read(data, events -> {});
    }

    static CookingEngine.Session read(byte[] data,java.util.function.Consumer<List<String>> validate) throws IOException {
        if (data == null) throw new IOException("NBT data is null");
        if (data.length == 0) throw new IOException("NBT data is empty");
        if (data.length > MAX_NBT_BYTES) throw new IOException("NBT data too large");
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        try {
            if (in.readUnsignedByte() != 10) throw new IOException("NBT root must be TAG_Compound");
            if (!readUtf(in, MAX_NAME_BYTES, 32).isEmpty()) throw new IOException("NBT root name must be empty");
            String magic = null;
            Integer version = null;
            Integer count = null;
            Integer crc = null;
            List<String> events = null;
            while (true) {
                int type = in.readUnsignedByte();
                if (type == 0) break;
                if (type < 1 || type > 12) throw new IOException("invalid NBT tag type " + type);
                String name = readUtf(in, MAX_NAME_BYTES, 32);
                switch (name) {
                    case "Magic" -> {
                        requireType(type, 8);
                        if (magic != null) throw new IOException("duplicate NBT tag Magic");
                        magic = readUtf(in, MAX_NAME_BYTES, 32);
                    }
                    case "Version" -> {
                        requireType(type, 3);
                        if (version != null) throw new IOException("duplicate NBT tag Version");
                        version = readInt(in);
                    }
                    case "Count" -> {
                        requireType(type, 3);
                        if (count != null) throw new IOException("duplicate NBT tag Count");
                        count = readInt(in);
                    }
                    case "CRC32C" -> {
                        requireType(type,3);
                        if(crc!=null)throw new IOException("duplicate CRC32C");
                        crc=readInt(in);
                    }
                    case "Events" -> {
                        requireType(type, 9);
                        if (events != null) throw new IOException("duplicate NBT tag Events");
                        events = readEvents(in);
                    }
                    default -> throw new IOException("unexpected NBT tag " + name);
                }
            }
            if (in.read() != -1) throw new IOException("trailing bytes after NBT compound");
            if (!MAGIC.equals(magic)) throw new IOException("invalid NBT Magic");
            if (version == null || version != FORMAT_VERSION) throw new IOException("unsupported NBT Version");
            if (count == null || count < 0) throw new IOException("invalid NBT Count");
            if (events == null) throw new IOException("missing NBT Events");
            validate.accept(events);

            StringBuilder text = new StringBuilder();
            text.append(MAGIC).append(' ').append(FORMAT_VERSION).append(' ').append(count).append('\n');
            for (String event : events) text.append(event).append('\n');
            if (text.length() > CookingEngine.MAX_SAVE_BYTES) throw new IOException("saved session too large");
            try {
                String saved=text.toString();
                if(crc!=null&&crc!=checksum(saved))throw new IOException("NBT checksum mismatch");
                return CookingEngine.load(saved);
            } catch (Exception e) {
                throw e instanceof IOException io ? io : new IOException("invalid saved session", e);
            }
        } catch (EOFException e) {
            throw new IOException("truncated NBT", e);
        }
    }

    private static List<String> readEvents(DataInputStream in) throws IOException {
        if (in.readUnsignedByte() != 8) throw new IOException("NBT Events must be a string list");
        int n = readInt(in);
        if (n < 0 || n > MAX_EVENTS) throw new IOException("invalid NBT event count");
        if (n > in.available() / 2) throw new IOException("NBT event count exceeds remaining bytes");
        List<String> events = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            String event = readUtf(in, MAX_EVENT_BYTES, MAX_EVENT_BYTES);
            if (event.isEmpty() || event.length() > CookingEngine.Session.lineLimit(event) || event.indexOf('\n') >= 0 || event.indexOf('\r') >= 0
                || event.indexOf('\0') >= 0 || !event.equals(event.trim()))
                throw new IOException("invalid NBT event");
            events.add(event);
        }
        return events;
    }

    private static String readUtf(DataInputStream in, int maxBytes, int maxChars) throws IOException {
        in.mark(2);
        int len = in.readUnsignedShort();
        if (len > maxBytes || len > in.available()) throw new IOException("invalid NBT string length");
        in.reset();
        String s = in.readUTF();
        if (s.length() > maxChars) throw new IOException("NBT string too long");
        return s;
    }

    private static int readInt(DataInputStream in) throws IOException {
        if (in.available() < 4) throw new IOException("truncated NBT int");
        return in.readInt();
    }

    private static void requireType(int actual, int expected) throws IOException {
        if (actual != expected) throw new IOException("wrong NBT tag type " + actual);
    }
}
