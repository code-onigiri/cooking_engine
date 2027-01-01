package cooking.engine;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.CRC32;

/** Linearizable multiplayer authority over one shared meal.
 * Every mutation requires the caller's expected revision and a player identity;
 * successful mutations advance the revision and credit the removed food to that
 * player's cumulative intake. */
public final class SharedTable {
    public static final int MAX_PLAYERS = 1024;
    public static final int MAX_SAVE_BYTES = 8 * 1024 * 1024;
    private static final int MAX_MEAL_BYTES = 4 * 1024 * 1024;
    private static final int MAX_PLAYER_CHARS = 128;
    private static final int MAX_SELECTOR_CHARS = 64;
    private static final int MAGIC = 0x53544142; // "STAB"
    private static final int VERSION = 2;
    private static final Intake ZERO = new Intake(0, 0, 0, 0, 0);

    /** Immutable cumulative intake for one player. */
    public record Intake(long massMg, double kcal, double proteinG, double fatG, double carbsG) {}

    /** Outcome of one accepted mutation. delta is credited to the player; total is their new cumulative intake. */
    public record Result(long revision, long removedMg, Intake delta, Intake total) {}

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

    private final CurryModel.Meal meal;
    private final Map<String, Intake> intakes = new TreeMap<>();
    private final Map<String,Diner520> diners=new TreeMap<>();
    public synchronized Diner520.Status appetite(String player){
        requirePlayer(player);
        var diner=diners.get(player);
        return (diner==null?new Diner520():diner).status();
    }
    private void elapsed(double start){
        int seconds=(int)(meal.snapshot().clockSeconds()-start);
        if(seconds>0)for(var diner:diners.values())diner.advance(seconds);
    }
    public synchronized Result store(String player,long expectedRevision,String mode,int seconds)throws Exception{
        requirePlayer(player);
        requireRevision(expectedRevision);
        if(mode==null||!mode.matches("room|freeze|chill|thaw|warm"))throw new IllegalArgumentException("Invalid storage");
        double start=meal.snapshot().clockSeconds();
        meal.apply("store "+mode+" "+seconds);
        elapsed(start);
        revision++;
        return noop(player);
    }
    private long revision;

    public SharedTable(CurryModel.Meal meal) {
        if (meal == null) throw new IllegalArgumentException("meal is null");
        this.meal = meal;
        this.revision = 0;
    }

    static SharedTable placed(CurryModel.Meal meal){
        var table=new SharedTable(meal);
        table.revision=freshRevision();
        return table;
    }

    synchronized SharedTable withMeal(CurryModel.Meal next){
        var replacement=placed(next);
        replacement.intakes.putAll(intakes);
        replacement.diners.putAll(diners);
        return replacement;
    }

    synchronized Result harvest(String player,long expectedRevision,String food,int grams,int x,int z)throws Exception{
        requirePlayer(player);
        requireRevision(expectedRevision);
        Supply594.direct(food);
        meal.apply("harvest "+food+" "+grams+" "+x+" "+z);
        revision++;
        return noop(player);
    }

    public synchronized Result put(String player,long expectedRevision,String action,String food,double grams,int x,int z)throws Exception {
        requirePlayer(player);
        requireRevision(expectedRevision);
        meal.put(action,food,grams,x,z);
        return new Result(++revision,0,ZERO,intakes.getOrDefault(player,ZERO));
    }

    public synchronized Result take(String player,long expectedRevision,String action,String vessel,String token,double grams,int x,int z)throws Exception{
        requirePlayer(player);
        requireRevision(expectedRevision);
        meal.take(action,vessel,token,grams,x,z);
        return new Result(++revision,0,ZERO,intakes.getOrDefault(player,ZERO));
    }

    synchronized Result transfer(String player,long expectedRevision,String command)throws Exception{
        requirePlayer(player);
        requireRevision(expectedRevision);
        if(!command.startsWith("transfer "))throw new IllegalArgumentException("Expected transfer");
        meal.apply(command);
        revision++;
        return noop(player);
    }

    public synchronized Result shape(String player,long expectedRevision,String command){
        requirePlayer(player);
        requireRevision(expectedRevision);
        long before=meal.revision();
        double start=meal.snapshot().clockSeconds();
        meal.shape(command);
        elapsed(start);
        if(meal.revision()!=before)revision++;
        return noop(player);
    }

    public synchronized Result bite(String player, long expectedRevision, int x, int z, int radius) throws Exception {
        requirePlayer(player);
        requireCoordinates(x, z, radius);
        requireRevision(expectedRevision);
        requireCapacity(player);
        double[] before = nutrition();
        long removed = meal.bite(x, z, radius);
        if (removed < 0) throw new IllegalStateException("meal returned negative mass");
        if (removed == 0) return noop(player);
        return commit(player, removed, before, nutrition());
    }

    public synchronized Result swallow(String player,long expectedRevision)throws Exception{
        requirePlayer(player);requireRevision(expectedRevision);requireCapacity(player);
        double[] before=nutrition();
        return commit(player,meal.swallow(),before,nutrition());
    }

    public synchronized Result gnaw(String player,long expectedRevision,int x,int z,int radius)throws Exception{
        requirePlayer(player);requireCoordinates(x,z,radius);requireRevision(expectedRevision);requireCapacity(player);
        double[] before=nutrition();long removed=meal.gnaw(x,z,radius);
        return removed==0?noop(player):commit(player,removed,before,nutrition());
    }

    public synchronized Result slurp(String player,long expectedRevision,String token,double grams)throws Exception{
        requirePlayer(player);requireRevision(expectedRevision);requireCapacity(player);
        double[] before=nutrition();
        long removed=meal.slurp(token,grams);
        return commit(player,removed,before,nutrition());
    }

    public synchronized Result eat(String player, long expectedRevision, String selector, double grams) throws Exception {
        requirePlayer(player);
        requireSelector(selector);
        if (!Double.isFinite(grams) || grams <= 0)
            throw new IllegalArgumentException("grams must be finite and positive");
        requireRevision(expectedRevision);
        requireCapacity(player);
        double[] before = nutrition();
        long removed = meal.eat(selector, grams);
        if (removed < 0) throw new IllegalStateException("meal returned negative mass");
        if (removed == 0) return noop(player);
        return commit(player, removed, before, nutrition());
    }

    public synchronized Result mix(String player, long expectedRevision, int x, int z, int radius) throws Exception {
        requirePlayer(player);
        requireCoordinates(x, z, radius);
        requireRevision(expectedRevision);
        long before = meal.revision();
        meal.mix(x, z, radius);
        if (meal.revision() == before) return noop(player);
        revision++;
        return new Result(revision, 0, ZERO, intakes.getOrDefault(player, ZERO));
    }

    public synchronized Intake intake(String player) {
        requirePlayer(player);
        return intakes.getOrDefault(player, ZERO);
    }

    public synchronized long revision() {
        return revision;
    }

    public synchronized Display523.State display(double distance) {
        return new Display523.State(revision,Display523.lod(meal.blocks(),distance));
    }

    CurryModel.Meal meal(){return meal;}
    synchronized Ware526 ware(){return meal.ware();}
    public synchronized List<CurryModel.Block> blocks() {
        return meal.blocks();
    }

    public synchronized Palate53.Result palate(){return meal.palate();}
    public synchronized Dish53.Result dish(){return meal.dish();}
    public synchronized List<World514.Candidate> candidates(){return meal.candidates();}
    public synchronized Palate53.Result lastBite(){return meal.lastBite();}
    public synchronized Bite527 biteDetail(){return meal.biteDetail();}
    public synchronized List<Recognition527.Reading> readings(){return meal.readings();}
    public record Tasting(Result intake,Palate53.Result taste){}
    /** The player's profile applies only to this transaction, never to the next diner. */
    public synchronized Tasting tasteBite(String player,long expectedRevision,int x,int z,int radius,Map<String,Double> preferences)throws Exception{
        var previous=meal.preferences();
        meal.preferences(preferences);
        try{
            var result=bite(player,expectedRevision,x,z,radius);
            return new Tasting(result,result.removedMg()==0?null:meal.lastBite());
        }finally{meal.preferences(previous);}
    }
    public synchronized String effect(){return meal.effect();}

    public synchronized CookingEngine.Snapshot snapshot() {
        return meal.snapshot();
    }

    /** Wraps Meal.save() with a bounded, checksummed schema containing every player's intake.
     * The revision is deliberately not saved: load() starts a fresh epoch. */
    public synchronized byte[] save() throws IOException {
        byte[] mealBytes = meal.save();
        if (mealBytes == null) throw new IOException("meal save is null");
        if (mealBytes.length == 0 || mealBytes.length > MAX_MEAL_BYTES)
            throw new IOException("meal state size out of range");

        ByteArrayOutputStream payload = new ByteArrayOutputStream(Math.min(MAX_SAVE_BYTES, mealBytes.length + 4096));
        DataOutputStream out = new DataOutputStream(payload);
        out.writeInt(MAGIC);
        out.writeInt(VERSION);
        out.writeInt(mealBytes.length);
        out.write(mealBytes);
        out.writeInt(intakes.size());
        for (Map.Entry<String, Intake> entry : intakes.entrySet()) {
            Intake v = entry.getValue();
            out.writeUTF(entry.getKey());
            out.writeLong(v.massMg());
            out.writeDouble(v.kcal());
            out.writeDouble(v.proteinG());
            out.writeDouble(v.fatG());
            out.writeDouble(v.carbsG());
        }
        for(String player:intakes.keySet())out.writeUTF(diners.get(player).save());
        out.flush();
        byte[] body = payload.toByteArray();
        if (body.length > MAX_SAVE_BYTES - 4) throw new IOException("table state exceeds bound");

        CRC32 crc = new CRC32();
        crc.update(body);
        ByteArrayOutputStream full = new ByteArrayOutputStream(body.length + 4);
        DataOutputStream writer = new DataOutputStream(full);
        writer.write(body);
        writer.writeInt((int) crc.getValue());
        writer.flush();
        byte[] data = full.toByteArray();
        if (data.length > MAX_SAVE_BYTES) throw new IOException("table state exceeds bound");
        return data;
    }

    public static SharedTable load(byte[] data) throws Exception {
        if (data == null) throw new IOException("table data is null");
        if (data.length < 8) throw new IOException("table data too short");
        if (data.length > MAX_SAVE_BYTES) throw new IOException("table data too large");
        int bodyLength = data.length - 4;
        CRC32 crc = new CRC32();
        crc.update(data, 0, bodyLength);
        int stored = ((data[bodyLength] & 0xff) << 24) | ((data[bodyLength + 1] & 0xff) << 16)
            | ((data[bodyLength + 2] & 0xff) << 8) | (data[bodyLength + 3] & 0xff);
        if (stored != (int) crc.getValue()) throw new IOException("table checksum mismatch");

        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data, 0, bodyLength));
        try {
            if (in.readInt() != MAGIC) throw new IOException("invalid table magic");
            int version=in.readInt();
            if (version!=1&&version!=VERSION) throw new IOException("unsupported table version");
            int mealLength = in.readInt();
            if (mealLength <= 0 || mealLength > MAX_MEAL_BYTES || mealLength > in.available())
                throw new IOException("invalid meal length");
            byte[] mealBytes = new byte[mealLength];
            in.readFully(mealBytes);
            int playerCount = in.readInt();
            if (playerCount < 0 || playerCount > MAX_PLAYERS)
                throw new IOException("invalid player count");
            if (playerCount > in.available() / 43)
                throw new IOException("player count exceeds remaining data");
            Map<String, Intake> loaded = new TreeMap<>();
            for (int i = 0; i < playerCount; i++) {
                String player = readPlayer(in);
                long massMg = in.readLong();
                double kcal = readNutrient(in);
                double proteinG = readNutrient(in);
                double fatG = readNutrient(in);
                double carbsG = readNutrient(in);
                if (massMg < 0) throw new IOException("invalid intake mass");
                Intake value = new Intake(massMg, kcal, proteinG, fatG, carbsG);
                if (loaded.putIfAbsent(player, value) != null)
                    throw new IOException("duplicate player intake");
            }
            var profiles=new TreeMap<String,Diner520>();
            try{
                for(String player:loaded.keySet())profiles.put(player,version==1?new Diner520():Diner520.load(in.readUTF()));
            }catch(IllegalArgumentException bad){throw new IOException("invalid diner state",bad);}
            if (in.read() != -1) throw new IOException("trailing bytes in table data");
            CurryModel.Meal meal;
            try {
                meal = CurryModel.Meal.load(mealBytes);
            } catch (IOException e) {
                throw e;
            } catch (Exception e) {
                throw new IOException("invalid meal state", e);
            }
            if (meal == null) throw new IOException("meal state is null");
            SharedTable table = new SharedTable(meal);
            table.intakes.putAll(loaded);
            table.diners.putAll(profiles);
            table.revision = freshRevision();
            return table;
        } catch (EOFException e) {
            throw new IOException("truncated table data", e);
        }
    }

    synchronized Result noop(String player) {
        return new Result(revision, 0, ZERO, intakes.getOrDefault(player, ZERO));
    }

    private Result commit(String player, long removedMg, double[] before, double[] after) {
        Intake previous = intakes.getOrDefault(player, ZERO);
        double[] diff = new double[4];
        for (int i = 0; i < 4; i++) {
            if (!Double.isFinite(before[i]) || !Double.isFinite(after[i]))
                throw new IllegalStateException("invalid meal nutrition");
            diff[i] = Math.max(0, after[i] - before[i]);
        }
        Intake delta = new Intake(removedMg, diff[0], diff[1], diff[2], diff[3]);
        Intake total = new Intake(previous.massMg() + delta.massMg(),
            previous.kcal() + delta.kcal(), previous.proteinG() + delta.proteinG(),
            previous.fatG() + delta.fatG(), previous.carbsG() + delta.carbsG());
        meal.credit(diners.computeIfAbsent(player,key->new Diner520()));
        intakes.put(player, total);
        revision++;
        return new Result(revision, removedMg, delta, total);
    }

    private double[] nutrition() {
        return meal.nutrition();
    }

    private void requireRevision(long expectedRevision) {
        if (expectedRevision != revision)
            throw new StaleRevisionException(expectedRevision, revision);
    }

    private void requireCapacity(String player) {
        if (!intakes.containsKey(player) && intakes.size() >= MAX_PLAYERS)
            throw new IllegalStateException("table player limit exceeded");
    }

    private static void requirePlayer(String player) {
        if (player == null || player.isBlank() || player.length() > MAX_PLAYER_CHARS
            || player.indexOf('\n') >= 0 || player.indexOf('\r') >= 0 || player.indexOf('\0') >= 0)
            throw new IllegalArgumentException("invalid player");
    }

    private static void requireSelector(String selector) {
        if (selector == null || selector.isEmpty() || selector.length() > MAX_SELECTOR_CHARS
            || !selector.matches("[A-Za-z0-9_]+"))
            throw new IllegalArgumentException("invalid selector");
    }

    private static void requireCoordinates(int x, int z, int radius) {
        if (x < 0 || x >= 32 || z < 0 || z >= 32 || radius < 1 || radius > 32)
            throw new IllegalArgumentException("bite X Z RADIUS: X,Z 0..31; radius 1..32");
    }

    private static String readPlayer(DataInputStream in) throws IOException {
        in.mark(2);
        int length = in.readUnsignedShort();
        if (length == 0 || length > MAX_PLAYER_CHARS * 3 || length > in.available())
            throw new IOException("invalid player length");
        in.reset();
        String player = in.readUTF();
        try {
            requirePlayer(player);
        } catch (IllegalArgumentException e) {
            throw new IOException("invalid player", e);
        }
        return player;
    }

    private static double readNutrient(DataInputStream in) throws IOException {
        double value = in.readDouble();
        if (!Double.isFinite(value) || value < 0) throw new IOException("invalid intake nutrient");
        return value;
    }

    // Reserve disjoint revision ranges for adjacent dishes and replacements at one position.
    private static final java.util.concurrent.atomic.AtomicLong epochs=
        new java.util.concurrent.atomic.AtomicLong(System.nanoTime()|1L);
    private static long freshRevision() {
        return epochs.getAndAdd(1L<<32);
    }
}
