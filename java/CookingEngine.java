package cooking.engine;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;

/** Standalone, Minecraft-ready facade over Forge24 station cooking.
 * Sessions are independent, save/load by bounded replay, and never print or touch files. */
public final class CookingEngine {
    public static final double DT = 0.25;
    public static final int MAX_COMMANDS = 2048;
    public static final int MAX_LINE = 512;
    public static final int MAX_SAVE_BYTES = 2 * 1024 * 1024;
    public static final double MAX_TOTAL_SECONDS = 366.0 * 86400.0;
    public static final int MAX_VESSELS = 16;
    public static final int MAX_PARALLEL = 1024;

    private static final String MAGIC = "COOKING-ENGINE-50";
    private static final int VERSION = 1;
    private static final Set<String> COAT_KEYS = Set.of(
        "flour", "jp01015", "wheat", "egg", "jp12004", "white", "yolk", "crumb", "jp01079");
    private static final Set<String> PROCESS_IN_PLACE = Set.of("grind", "press", "strain", "dry", "crumb");
    private static final Set<String> PROCESS_NEW_SOLID = Set.of("churn", "curdle", "wrapper", "batter");
    private static final Set<String> ASSEMBLE_FORMS = Set.of("wrap", "roll", "sandwich", "stuff", "stack", "patty");

    private record Food(String id, String family, String role, double defaultMM) {}
    private record Input(String key, double grams) {}
    private record Applied(String canonical, double seconds) {}

    private static volatile boolean initialized;
    private static volatile Map<String, Food> foods = Map.of();

    public record Burner(String method, double targetC, double stir) {}
    public record Gear(String material, double mm, boolean lid, double sticking, double storageSeconds) {}
    public record Assembly(String form, double integrity, long leakMg, boolean broken) {}
    public record Vessel(String name, String device, boolean active, long massMg, double tempC, String burnerMethod) {}
    public record CraftInfo(String fiber, double adhesion, String layers, long coatMg, long oilMg,
                            long shedMg, long exudedMg, double saltRubMg, Blend blend) {}
    /** Ratios relative to flour mass; protein counts cereals only, not egg protein. */
    public record Blend(double hydration,double protein,double salt,double alkali,double egg,double durum) {
        boolean dry(){return hydration<.32;}
        boolean sticky(){return hydration>.70;}
        double strength(){return Math.clamp(protein*6+.12+Math.min(.12,salt*2)+Math.min(.08,alkali*6),.25,1);}
        String texture(){return dry()?"ぽろぽろ":sticky()?"べたつく":"まとまる";}
        String noodle(double mm){
            if(dry()||sticky())return "手打ち麺";
            if(alkali>=.002&&alkali<=.04)return "中華麺";
            if(durum>=.5||egg>=.25)return "パスタ";
            if(salt>=.005&&salt<=.09&&hydration<=.6)return mm<1.3?"そうめん":"うどん";
            return "手打ち麺";
        }
    }
    private static Blend blend(List<Input> inputs){
        double flour=0,water=0,protein=0,salt=0,alkali=0,egg=0,durum=0;
        for(var in:inputs){
            String key=in.key();double grams=in.grams();
            switch(role(key)){
                case "flour","wheat" -> {
                    flour+=grams;protein+=grams*Forge24.library.get(key)[Forge24.P]/100;
                    if(key.equals("semolina"))durum+=grams;
                }
                case "water" -> water+=grams;
                case "egg","white","yolk" -> {egg+=grams;water+=grams*Forge24.library.get(key)[Forge24.W]/100;}
                case "salt" -> salt+=grams;
                case "kansui" -> alkali+=grams;
                default -> {return null;}
            }
        }
        return flour==0?null:new Blend(water/flour,protein/flour,salt/flour,alkali/flour,egg/flour,durum/flour);
    }
    public record Part(String token, String vessel, boolean main, long massMg, double tempC,
                       double surfaceC, double centerC, double mm, String product,
                       List<String> inputs, CraftInfo craft, double breakdown, double brothMg,
                       double flavorMg, double crisp, String cut, double x, double y,
                       double contactJ, double brown, long waterMg, double coreSet, double frySeconds) {}
    public record Station(String name, String device, double tempC, double boilingC, Burner burner,
                          Gear gear, Assembly assembly, String shape, List<Vessel> vessels,
                          int capacityMl, long spilledMg, double foam, double charred) {}
    public record Snapshot(int index, String command, double clockSeconds, long vaporMg,
                           long activeMg, long parkedMg, long discardedMg, long grossMg,
                           Station station, List<Part> parts) {}

    private static final class TokenInfo {
        final List<Input> inputs = new ArrayList<>();
        final BitSet history = new BitSet();
        // The kneading ratios travel with each piece; absorbed broth is not mixing water.
        Blend dough;
        void receive(TokenInfo source, double fraction) {
            if(inputs.isEmpty())dough=source.dough;
            history.or(source.history);
            if (product.isEmpty()) product = source.product;
            if (fraction == 1) inputs.addAll(source.inputs);
            else {
                for (Input in : source.inputs) inputs.add(new Input(in.key, in.grams * fraction));
                source.inputs.replaceAll(in -> new Input(in.key, in.grams * (1-fraction)));
            }
        }
        String product = "";
    }

    private CookingEngine() {}

    static void init() throws Exception {
        if (initialized) return;
        synchronized (CookingEngine.class) {
            if (initialized) return;
            Forge24.initialize();
            Map<String, Food> loaded = new LinkedHashMap<>();
            InputStream in = CookingEngine.class.getResourceAsStream("/cooking/foods.tsv");
            if (in == null) throw new IllegalStateException("missing classpath resource /cooking/foods.tsv");
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                int row = 0;
                while ((line = r.readLine()) != null) {
                    row++;
                    if (line.isEmpty()) throw new IllegalStateException("empty foods.tsv row " + row);
                    String[] p = line.split("\t", -1);
                    if (p.length != 4) throw new IllegalStateException("bad foods.tsv row " + row);
                    String id = p[0], family = p[1], role = p[2];
                    if (!id.matches("[A-Za-z0-9_]+") || family.isEmpty() || role.isEmpty()
                        || family.matches(".*\\s.*") || role.matches(".*\\s.*"))
                        throw new IllegalStateException("bad foods.tsv row " + row);
                    double mm;
                    try { mm = Double.parseDouble(p[3]); }
                    catch (NumberFormatException e) { throw new IllegalStateException("bad defaultMM row " + row, e); }
                    if (!Double.isFinite(mm) || mm < 0 || mm > 200)
                        throw new IllegalStateException("bad defaultMM row " + row);
                    if (loaded.putIfAbsent(id, new Food(id, family, role, mm)) != null)
                        throw new IllegalStateException("duplicate foods.tsv id " + id);
                }
            }
            if (loaded.isEmpty()) throw new IllegalStateException("empty foods.tsv");
            foods = Map.copyOf(loaded);
            initialized = true;
        }
    }

    static boolean knownFood(String id) { return foods.containsKey(id); }
    static Set<String> foodIds() { return foods.keySet(); }
    static double defaultMM(String key){return foods.get(key).defaultMM;}
    static String role(String id) { return knownFood(id)?foods.get(id).role():id; }
    static String family(String id) { return knownFood(id)?foods.get(id).family():""; }
    static boolean hasRole(String id,String role) {
        Food f=foods.get(id);
        return role.equals(id)||f!=null&&role.equals(f.role());
    }
    static boolean meat(String id) {
        Food f=foods.get(id);
        return f!=null&&"meat".equals(f.family());
    }
    public static Session open() throws Exception {
        init();
        return new Session();
    }

    public static Session load(String saved) throws Exception {
        init();
        if (saved == null) throw new IllegalArgumentException("saved state is null");
        if (saved.length() > MAX_SAVE_BYTES) throw new IllegalArgumentException("saved state too large");
        if (saved.indexOf('\r') >= 0 || saved.indexOf('\0') >= 0)
            throw new IllegalArgumentException("invalid saved state characters");
        String[] lines = saved.split("\n", -1);
        if (lines.length < 2) throw new IllegalArgumentException("invalid saved state header");
        String[] h = lines[0].split(" ", -1);
        if (h.length != 3 || !h[0].equals(MAGIC) || !h[1].equals(Integer.toString(VERSION)))
            throw new IllegalArgumentException("invalid saved state header");
        int count;
        try { count = Integer.parseInt(h[2]); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("invalid saved state count", e); }
        if (count < 0 || count > MAX_COMMANDS) throw new IllegalArgumentException("saved command count out of range");
        if (lines.length != count + 2 || !lines[lines.length - 1].isEmpty())
            throw new IllegalArgumentException("saved state length mismatch");
        Session s = new Session();
        for (int i = 0; i < count; i++) {
            String line = lines[i + 1];
            if (line.isEmpty() || line.length() > Session.lineLimit(line) || !line.equals(line.trim()))
                throw new IllegalArgumentException("invalid saved command line " + (i + 1));
            try { s.executeLine(line, false); }
            catch (RuntimeException | AssertionError e) {
                throw new IllegalArgumentException("invalid saved session at command " + (i + 1), e);
            }
        }
        return s;
    }

    /** Run independent scripts in fresh sessions using the caller's executor, keeping at most
     * maxParallel tasks in flight. Results are in script order. */
    public static List<Snapshot> runBatch(List<List<String>> scripts, Executor executor, int maxParallel) throws Exception {
        init();
        Objects.requireNonNull(scripts, "scripts");
        Objects.requireNonNull(executor, "executor");
        if (maxParallel < 1 || maxParallel > MAX_PARALLEL)
            throw new IllegalArgumentException("maxParallel must be 1.." + MAX_PARALLEL);
        List<List<String>> copy = new ArrayList<>(scripts.size());
        for (List<String> script : scripts) {
            if (script == null) throw new IllegalArgumentException("null script");
            copy.add(List.copyOf(script));
        }
        if (copy.isEmpty()) return List.of();
        Snapshot[] out = new Snapshot[copy.size()];
        record Pending(int index, Future<Snapshot> future) {}
        ArrayDeque<Pending> inflight = new ArrayDeque<>();
        Exception failure = null;
        int failureIndex = -1;
        for (int i = 0; i < copy.size(); i++) {
            final int idx = i;
            final List<String> script = copy.get(i);
            while (inflight.size() >= maxParallel) {
                Pending p = inflight.removeFirst();
                try { out[p.index()] = p.future().get(); }
                catch (ExecutionException ex) {
                    if (failure == null) {
                        failure = ex.getCause() instanceof Exception ex2 ? ex2 : new RuntimeException(ex.getCause());
                        failureIndex = p.index();
                    }
                }
            }
            FutureTask<Snapshot> f = new FutureTask<>(() -> {
                Session s = open();
                for (String line : script) s.execute(line);
                return s.snapshot();
            });
            try {
                executor.execute(f);
            } catch (RuntimeException ex) {
                for (Pending p : inflight) p.future().cancel(true);
                throw ex;
            }
            inflight.addLast(new Pending(idx, f));
        }
        while (!inflight.isEmpty()) {
            Pending p = inflight.removeFirst();
            try { out[p.index()] = p.future().get(); }
            catch (ExecutionException ex) {
                if (failure == null) {
                    failure = ex.getCause() instanceof Exception ex2 ? ex2 : new RuntimeException(ex.getCause());
                    failureIndex = p.index();
                }
            }
        }
        if (failure != null) throw new IllegalArgumentException("script " + failureIndex + " failed", failure);
        return List.of(out);
    }

    public static final class Session {
        private Forge24.Engine engine = new Forge24.Engine();
        private final List<String> log = new ArrayList<>();
        private final Map<String, Map<String, TokenInfo>> inventory = new HashMap<>();
        private double totalSeconds;
        private long variation;
        long variation(){return variation;}
        int capacityMl(String vessel){
            var v=engine.boil.vessels.get(vessel);
            return v==null?Boil51.DEFAULT_CAPACITY_ML:v.capacityMl;
        }
        long spilledMg(String vessel){
            var v=engine.boil.vessels.get(vessel);
            return v==null?0:v.spilled;
        }
        long boiloverMg(){
            long total=0;
            for(var entry:engine.boil.vessels.entrySet())if(entry.getKey().startsWith("serving_pot"))total+=entry.getValue().spilled;
            return total;
        }
        boolean suspended(String vessel){return engine.device!=null&&engine.device.suspended.contains(vessel);}
        double charred(String vessel){
            var v=engine.boil.vessels.get(vessel);
            return v==null?0:v.charred;
        }
        double boilingC(String device){return Device435.boilingFor(device);}
        double targetC(String vessel){
            var heat=engine.device.burners.get(vessel);
            return heat==null?0:heat.target();
        }
        private Snapshot last;
        private final Map<Forge24.Body,Double> platedHeat=new java.util.IdentityHashMap<>();

        private Session() {
            last = buildSnapshot(0, "");
        }

        public Snapshot snapshot() { return last; }
        double elasticity(String token){return Forge24.clamp01(engine.all.get(token).net);}
        double hydration(String token){
            var item=infoOrNull(active(),token);
            if(item==null)return 0;
            var mix=item.dough==null?blend(item.inputs):item.dough;
            return mix==null?0:mix.hydration();
        }
        double fermentation(){
            var state=engine.process.state(active());
            return state.fermE/Math.max(1,state.fermM);
        }
        public int commandCount() { return log.size(); }

        public String save() {
            StringBuilder sb = new StringBuilder();
            sb.append(MAGIC).append(' ').append(VERSION).append(' ').append(log.size()).append('\n');
            for (String line : log) sb.append(line).append('\n');
            if (sb.length() > MAX_SAVE_BYTES) throw new IllegalStateException("saved state exceeds bound");
            return sb.toString();
        }

        public Snapshot execute(String line) { return executeLine(line, true); }

        /** Select and apply as one operation: an invalid command also rolls back selection. */
        public Snapshot executeAt(String vessel, String command) {
            if (engine.station == null || !engine.station.has(vessel) || command == null
                    || command.trim().split("\\s+", 2)[0].equals("use"))
                throw new IllegalArgumentException("expected a known vessel and an action");
            if (active().equals(vessel)) return execute(command);
            int mark = log.size();
            try {
                executeLine("use " + vessel, false);
                return executeLine(command, false);
            } catch (RuntimeException | AssertionError ex) {
                log.subList(mark,log.size()).clear();
                restore();
                throw ex;
            }
        }

        public Snapshot tick() { return tick(1); }
        public Snapshot tick(int ticks) { return execute("tick " + ticks); }
        public Snapshot capacity(int ml) { return execute("capacity " + ml); }
        public Snapshot serve(String ware) { return execute("serve " + ware); }
        public Snapshot slice(String token,String cut,int count,double mm) {
            return execute("slice " + token + " " + cut + " " + count + " " + fmt(mm));
        }
        public Snapshot place(String token,double x,double y) {
            return execute("place " + token + " " + fmt(x) + " " + fmt(y));
        }
        public Snapshot portion(String token,String destination,double fraction) {
            return execute("portion " + token + " " + destination + " " + fmt(fraction));
        }

        private Map<String,Double> ingredients(BitSet events) {
            Map<String,Double> grams = new LinkedHashMap<>();
            for (Part part : last.parts()) {
                TokenInfo ti = infoOrNull(active(),part.token());
                if (ti == null) continue;
                if (events != null) events.or(ti.history);
                for (Input in : ti.inputs) grams.merge(in.key,in.grams,Double::sum);
            }
            return grams;
        }

        public Dish53.Result dish() {
            activeWithContents();
            BitSet events = new BitSet();
            var grams = ingredients(events);
            return Dish53.assess(engine,grams,events.stream().mapToObj(log::get).toList());
        }
        double[] intake(String vessel) {
            long protein=0,fat=0,carbs=0;
            for (var b:bodies(vessel).values()) {
                protein+=b.q(Forge24.P);
                fat+=b.q(Forge24.F);
                carbs+=b.q(Forge24.S)+b.q(Forge24.U);
            }
            return new double[]{(4*protein+9*fat+4*carbs)/1000.,protein/1000.,fat/1000.,carbs/1000.};
        }
        Palate53.Result plated(Plate512.Sensory changes,Map<String,Double> portions,Map<String,Double> preferences){
            activeWithContents();
            return Palate53.plated(engine,ingredients(null),preferences,changes,portions);
        }
        public Palate53.Result palate() { return palate(Map.of()); }
        public Palate53.Result palate(Map<String,Double> preferences) {
            activeWithContents();
            return Palate53.assess(engine,ingredients(null),preferences);
        }

        private Snapshot executeLine(String line, boolean rollback) {
            return executeLine(line,rollback,null);
        }
        // A serving carries a bounded replay, encoded as ASCII in one writeUTF event.
        static final int MAX_RECEIVE=60000;
        static int lineLimit(String line){return line.startsWith("receive ")?MAX_RECEIVE:MAX_LINE;}
        private Snapshot executeLine(String line,boolean rollback,Session donor){
            if (line == null) throw new IllegalArgumentException("command is null");
            if (line.indexOf('\n') >= 0 || line.indexOf('\r') >= 0 || line.indexOf('\0') >= 0)
                throw new IllegalArgumentException("command must be one line");
            String s = line.trim();
            if (s.isEmpty() || s.length() > lineLimit(s))
                throw new IllegalArgumentException("command length out of range");
            int previous = 0;
            if (s.startsWith("tick ") && !log.isEmpty() && log.getLast().startsWith("tick ")) {
                int n = Integer.parseInt(log.getLast().substring(5));
                if (n + (long)Integer.parseInt(s.substring(5).trim()) <= 72000) previous = n;
            }
            if (log.size() >= MAX_COMMANDS && previous == 0)
                throw new IllegalArgumentException("session command limit exceeded");
            try {
                Applied a = apply(s,donor);
                int index = log.size() - (previous == 0 ? 0 : 1);
                String event = previous == 0 ? a.canonical : "tick " + (previous + Integer.parseInt(a.canonical.substring(5)));
                last = buildSnapshot(index+1, event);
                if (previous == 0) log.add(event);
                else log.set(index,event);
                if (!event.startsWith("use ")) {
                    for (var entry : inventory.entrySet()) {
                        String vessel = entry.getKey();
                        if (!suspended(vessel)&&(vessel.equals(active()) || (a.seconds > 0 && engine.device.burners.containsKey(vessel))))
                            for (TokenInfo ti : entry.getValue().values()) ti.history.set(index);
                    }
                }
                totalSeconds += a.seconds();
                return last;
            } catch (RuntimeException | AssertionError ex) {
                if (rollback) restore();
                throw ex;
            }
        }

        private void restore() {
            List<String> prior = new ArrayList<>(log);
            engine = new Forge24.Engine();
            platedHeat.clear();log.clear();
            inventory.clear();
            totalSeconds = 0;
            variation = 0;
            last = null;
            try {
                for (String line : prior) executeLine(line, false);
            } catch (RuntimeException | AssertionError ex) {
                throw new IllegalStateException("session rollback failed", ex);
            }
            if (last == null) last = buildSnapshot(0, "");
        }

        // ---- Public command API ---------------------------------------------------------

        public Snapshot use(String name) { return execute("use " + name); }
        public Snapshot use(String name, String device) { return execute("use " + name + " " + device); }
        public Snapshot add(String key, double grams) { return execute("add " + key + " " + fmt(grams)); }
        public Snapshot add(String key, double grams, double tempC) {
            return execute("add " + key + " " + fmt(grams) + " " + fmt(tempC));
        }
        public Snapshot add(String key, double grams, double tempC, double mm) {
            return execute("add " + key + " " + fmt(grams) + " " + fmt(tempC) + " " + fmt(mm));
        }
        public Snapshot cook(String method, double seconds, double tempC) {
            return execute("cook " + method + " " + fmt(seconds) + " " + fmt(tempC));
        }
        public Snapshot cook(String method, double seconds, double tempC, double stir) {
            return execute("cook " + method + " " + fmt(seconds) + " " + fmt(tempC) + " " + fmt(stir));
        }
        public Snapshot burn(String method, double tempC) {
            return execute("burn " + method + " " + fmt(tempC));
        }
        public Snapshot burn(String method, double tempC, double stir) {
            return execute("burn " + method + " " + fmt(tempC) + " " + fmt(stir));
        }
        long saltMg(String id){return engine.all.get(id).q(Forge24.N);}
        long fatMg(String id){return engine.all.get(id).q(Forge24.F);}
        public Snapshot waitSeconds(double seconds) { return execute("wait " + fmt(seconds)); }
        public Snapshot off() { return execute("off"); }
        public Snapshot move(String vessel, String selector) {
            return execute("move " + vessel + " " + selector);
        }
        public Snapshot drain(String kind) { return execute("drain " + kind); }
        public Snapshot drain(String kind, double fraction) {
            return execute("drain " + kind + " " + fmt(fraction));
        }
        public Snapshot gear(String metal, double mm) {
            return execute("gear " + metal + " " + fmt(mm));
        }
        public Snapshot lid(boolean on) { return execute("lid " + (on ? "on" : "off")); }
        public Snapshot preheat(double seconds, double tempC) {
            return execute("preheat " + fmt(seconds) + " " + fmt(tempC));
        }
        public Snapshot store(String mode, double seconds) {
            return execute("store " + mode + " " + fmt(seconds));
        }
        public Snapshot shape(String form) { return execute("shape " + form); }
        public Snapshot knead(double work, double restSeconds) {
            return execute("knead " + fmt(work) + " " + fmt(restSeconds));
        }
        public Snapshot coat(String key, double grams) {
            return execute("coat " + key + " " + fmt(grams));
        }
        public Snapshot fiber(String direction) { return execute("fiber " + direction); }
        public Snapshot rub(double grams, double seconds) {
            return execute("rub " + fmt(grams) + " " + fmt(seconds));
        }
        public Snapshot stock(double seconds, double tempC) {
            return execute("stock " + fmt(seconds) + " " + fmt(tempC));
        }
        public Snapshot flip() { return execute("flip"); }
        public Snapshot process(String kind) { return execute("process " + kind); }
        public Snapshot process(String kind, double seconds) {
            return execute("process " + kind + " " + fmt(seconds));
        }
        public Snapshot assemble(String form) { return execute("assemble " + form); }
        public Snapshot assemble(String form, double strength) {
            return execute("assemble " + form + " " + fmt(strength));
        }
        public Snapshot coatfrom(String vessel) { return execute("coatfrom " + vessel); }
        public Snapshot coatfrom(String vessel, String targetToken, String sourceToken) {
            return execute("coatfrom " + vessel + " " + targetToken + " " + sourceToken);
        }

        // ---- Validation and command mapping --------------------------------------------

        // The temporary pocket only exists during a split. Nothing remains parked
        // for a second take, and exported nutrients never pass through the bite tray.
        private Forge24.Body dispatch(String token,long mg,String out){
            String v=activeWithContents();
            var body=engine.all.get(token);
            // A whole condensate pool can be smaller than the resolution of a split.
            if(!Station435.isSolid(token)||body==null||mg<=0||mg>body.mass()||mg<10&&mg!=body.mass())
                throw bad("dispatch TOKEN MG");
            long before=body.mass();
            var pocket=new HashMap<String,Forge24.Body>();
            String id=mg==before?token:nextSolid();
            engine.station.parked.put("$",pocket);
            try{engine.pieces.portion(token,"$",mg/(double)before,id,true);}
            finally{engine.station.parked.remove("$");}
            var piece=pocket.get(id);
            if(mg<before&&(piece.mass()<10||body.mass()<10))throw bad("portion below mass resolution");
            if(out!=null)info("$",out).receive(info(v,token),piece.mass()/(double)before);
            if(mg==before)inventory.get(v).remove(token);
            for(int k=0;k<Forge24.K;k++)engine.input[k]-=piece.q(k);
            engine.audit();
            return piece;
        }

        private static <T> void adopt(Forge24.Body b,Map<Forge24.Body,T> from,Map<Forge24.Body,T> to){
            var value=from.get(b);
            if(value!=null)to.put(b,value);
        }
        Snapshot receive(String packet,Session donor){
            return executeLine("receive "+packet,true,donor);
        }
        private Applied apply(String line,Session donor) {
            String[] p = line.split("\\s+");
            String canonical;
            double duration = 0;
            switch (p[0]) {
                case "dispatch" -> {
                    if(p.length!=3)throw bad("dispatch TOKEN MG");
                    dispatch(p[1],Long.parseLong(p[2]),null);
                    canonical=line;
                }
                case "receive" -> {
                    if(p.length!=4||!"plate".equals(engine.station.device))throw bad("receive TOKEN MG SOURCE");
                    if(donor==null)donor=CurryModel.Meal.unpack(p[3]).sessionForTransfer();
                    String token=nextSolid();
                    var b=donor.dispatch(p[1],Long.parseLong(p[2]),token);
                    var src=donor.engine;
                    adopt(b,src.pieces.slots,engine.pieces.slots);
                    adopt(b,src.structure.parts,engine.structure.parts);
                    adopt(b,src.transport.tracks,engine.transport.tracks);
                    adopt(b,src.craft.states,engine.craft.states);
                    adopt(b,src.extract.states,engine.extract.states);
                    adopt(b,src.device.faces,engine.device.faces);
                    adopt(b,src.device.vaporCarry,engine.device.vaporCarry);
                    adopt(b,donor.platedHeat,platedHeat);
                    engine.all.put(token,b);
                    var ti=donor.info("$",token);
                    ti.history.clear();
                    inventory.computeIfAbsent(active(),k->new HashMap<>()).put(token,ti);
                    for(int k=0;k<Forge24.K;k++)engine.input[k]+=b.q(k);
                    engine.audit();
                    canonical=line;
                }
                case "suspend" -> {
                    active();
                    if(p.length!=3||!Set.of("on","off").contains(p[2]))throw bad("suspend VESSEL[,VESSEL] on|off");
                    var names=List.of(p[1].split(",",-1));
                    for(var name:names)if(!engine.station.has(name))throw bad("unknown vessel: "+name);
                    if(p[2].equals("on"))engine.device.suspended.addAll(names);
                    else engine.device.suspended.removeAll(names);
                    canonical="suspend "+p[1]+" "+p[2];
                }
                case "variant" -> {
                    if(p.length!=2)throw bad("variant SEED");
                    variation=Long.parseLong(p[1]);
                    canonical="variant "+variation;
                }
                // Old saves retain the original boil-only rule. A live pour includes displacement.
                case "bounded" -> {
                    if(p.length<3||!Set.of("add","portion","capacity").contains(p[1]))
                        throw bad("bounded add|portion|capacity ...");
                    var result=apply(line.substring(7).strip(),null);
                    String vessel=p[1].equals("portion")?p[3]:active();
                    var bath=bodies(vessel).get("main");
                    long before=bath==null?0:bath.mass();
                    engine.boil.overflow(vessel);
                    if(before>0&&bath.mass()<before){
                        var ti=infoOrNull(vessel,"main");
                        if(ti!=null){
                            double remaining=bath.mass()/(double)before;
                            if(remaining==0)inventory.get(vessel).remove("main");
                            else ti.inputs.replaceAll(in->new Input(in.key,in.grams*remaining));
                        }
                    }
                    engine.audit();
                    canonical="bounded "+result.canonical;
                }
                case "use" -> {
                    if (p.length < 2 || p.length > 3) throw bad("use NAME [DEVICE]");
                    String name = p[1];
                    if (!name.matches("[A-Za-z][A-Za-z0-9_]{0,23}"))
                        throw new IllegalArgumentException("invalid vessel name: " + name);
                    if (p.length == 3) {
                        String dev = p[2];
                        if (!Station435.isDevice(dev)) throw new IllegalArgumentException("unknown device: " + dev);
                        if (engine.station != null && (engine.station.has(name) || engine.station.devices.containsKey(name)))
                            throw new IllegalArgumentException("vessel already exists: " + name);
                        if (engine.station != null && engine.station.devices.size() >= MAX_VESSELS)
                            throw new IllegalArgumentException("vessel limit exceeded");
                        cmd("use435 " + name + " " + dev);
                        inventory.computeIfAbsent(name, k -> new HashMap<>());
                        canonical = "use " + name + " " + dev;
                    } else {
                        if (engine.station == null || !engine.station.has(name))
                            throw new IllegalArgumentException("unknown vessel: " + name);
                        cmd("use435 " + name);
                        inventory.computeIfAbsent(name, k -> new HashMap<>());
                        canonical = "use " + name;
                    }
                }
                case "tick" -> {
                    active();
                    if (p.length != 2) throw bad("tick COUNT");
                    int count = Integer.parseInt(p[1]);
                    if (count < 1 || count > 72000) throw bad("tick 1..72000");
                    duration = count / 20.0;
                    checkTime(duration);
                    for (int i=0;i<count;i++) engine.device.advance(.05,DT,null);
                    engine.audit();
                    canonical = "tick " + count;
                }
                case "serve" -> {
                    activeWithContents();
                    if (p.length!=2 || !Set.of("plate","rice","cup","bowl","stack").contains(p[1]))
                        throw bad("serve plate|rice|cup|bowl|stack");
                    cmd("off436");
                    canonical = "serve " + p[1];
                }
                case "capacity" -> {
                    active();
                    if (p.length != 2) throw bad("capacity ML");
                    int ml = Integer.parseInt(p[1]);
                    engine.boil.capacity(ml);
                    canonical = "capacity " + ml;
                }
                case "place" -> {
                    activeWithContents();
                    if (p.length != 4) throw bad("place TOKEN X Y");
                    double x=number(p[2],"x"), y=number(p[3],"y");
                    engine.pieces.place(p[1],x,y);
                    canonical = "place " + p[1] + " " + fmt(x) + " " + fmt(y);
                }
                case "slice" -> {
                    String v=activeWithContents();
                    if (p.length != 5) throw bad("slice TOKEN CUT COUNT MM");
                    int count=Integer.parseInt(p[3]);
                    if (count < 2 || count > 64) throw bad("slice count 2..64");
                    double mm=number(p[4],"thickness");
                    var tokens = freeTokens(count-1);
                    engine.pieces.slice(p[1],p[2],count,mm,tokens);
                    TokenInfo source = info(v,p[1]);
                    int remaining=count;
                    for (String token : tokens) info(v,token).receive(source,1.0/remaining--);
                    engine.audit();
                    canonical = "slice " + p[1] + " " + p[2] + " " + count + " " + fmt(mm);
                }
                case "steep" -> {
                    activeWithContents();
                    if(p.length!=5||!switch(engine.station.device){
                        case "pan" -> Set.of("simmer","stir","fry").contains(p[2]);
                        case "pot" -> Set.of("simmer","boil","reduce").contains(p[2]);
                        default -> false;
                    })throw bad("steep LIQUID simmer|boil|reduce|stir|fry SECONDS TEMP");
                    var liquid=engine.all.get(p[1]);
                    var bath=engine.all.get("main");
                    if(liquid==null||liquid.mm<=0||liquid.thermal!=null||bath!=null&&bath.mass()>0)
                        throw bad("Expected a separate liquid portion in a dry pan");
                    duration=number(p[3],"seconds");
                    double temp=number(p[4],"temperature");
                    if(duration<1||duration>600||temp<40||temp>220)throw bad("Invalid steep time or temperature");
                    checkTime(duration);
                    // The poured portion is the continuous bath during transport, then returns to its original token.
                    engine.all.remove(p[1]);
                    double mm=liquid.mm;
                    Forge24.portion(liquid.core,liquid.shell,1);
                    liquid.mm=0;
                    engine.all.put("main",liquid);
                    cmd("cook435 "+p[2]+" "+fmt(duration)+" "+fmt(temp)+" 0.6");
                    if(liquid.mass()==0)throw bad("Liquid boiled dry");
                    liquid.mm=mm;
                    engine.all.put(p[1],liquid);
                    engine.all.put("main",bath==null?new Forge24.Body(0):bath);
                    engine.audit();
                    canonical=line;
                }
                case "deposit" -> {
                    // Keep a ladleful separate from the next sauce on the plate.
                    String vessel=activeWithContents();
                    Forge24.Body sauce=engine.all.get("main");
                    if(p.length!=1||!"plate".equals(engine.station.device)||sauce==null||sauce.mass()==0)
                        throw bad("deposit requires liquid on a plate");
                    String token=nextSolid();
                    sauce.mm=1;
                    // A pressed juice can originate in an empty bath, without an ingredient-add track.
                    engine.transport.tracks.computeIfAbsent(sauce,b->new Transport436.Track());
                    engine.all.put("main",new Forge24.Body(0));
                    engine.all.put(token,sauce);
                    // Oven drippings can be created by heating, without an explicit liquid input.
                    TokenInfo contents=info(vessel,"main");
                    inventory.get(vessel).remove("main");
                    inventory.get(vessel).put(token,contents);
                    engine.audit();
                    canonical="deposit";
                }
                case "proof" -> {
                    activeWithContents();
                    if(p.length!=3)throw bad("proof SECONDS CELSIUS");
                    duration=number(p[1],"seconds");double c=number(p[2],"temperature");
                    if(duration<1||duration>3600||c<0||c>60)throw bad("proof seconds 1..3600 Celsius 0..60");
                    checkTime(duration);
                    cmd("mature435 proof "+fmt(duration)+" "+fmt(c));
                    canonical="proof "+fmt(duration)+" "+fmt(c);
                }
                case "thin" -> {
                    activeWithContents();
                    if(p.length!=4||!engine.station.solidTokens().contains(p[1]))throw bad("thin TOKEN RATIO DAMAGE");
                    double ratio=number(p[2],"ratio"),damage=number(p[3],"damage");
                    if(ratio<=0||ratio>1||damage<0||damage>1)throw bad("invalid pressure");
                    var b=engine.all.get(p[1]);
                    b.mm=Math.max(.1,b.mm*ratio);b.damage+=(1-b.damage)*damage;
                    canonical=line;
                }
                case "combine","enrich" -> {
                    String v=activeWithContents();
                    boolean combine=p[0].equals("combine");
                    if((combine?p.length!=3:p.length!=4&&p.length!=5)||!engine.station.device.equals("plate")||p[1].equals(p[2]))
                        throw bad("combine TARGET SOURCE | enrich PRIMARY RESIDUE COMPONENT");
                    var a=portionBody(p[1]);var b=portionBody(p[2]);
                    if(combine){
                        b.mixTo(a,1);
                        info(v,p[1]).receive(info(v,p[2]),1);
                        inventory.get(v).remove(p[2]);engine.all.remove(p[2]);
                    }else{
                        int component=switch(p[3]){
                            case "water" -> Forge24.W;case "fat" -> Forge24.F;case "salt" -> Forge24.N;
                            case "protein" -> Forge24.P;case "starch" -> Forge24.S;
                            default -> throw bad("unknown component");
                        };
                        double fraction=p.length==5?number(p[4],"fraction"):1;
                        if(fraction<0||fraction>1)throw bad("invalid recovery");
                        enrich(a,b,component,fraction);
                    }
                    engine.audit();canonical=line;
                }
                case "convert" -> {
                    String v=activeWithContents();
                    if(p.length!=3||!engine.station.device.equals("plate"))throw bad("convert TOKEN FOOD");
                    var body=portionBody(p[1]);var output=food(p[2]);
                    var ti=info(v,p[1]);
                    ti.inputs.clear();ti.inputs.add(new Input(p[2],body.mass()/1000.));
                    body.product=ti.product=output.role();
                    canonical=line;
                }
                case "byproduct" -> {
                    String v=activeWithContents();
                    if(p.length!=3||!engine.station.device.equals("plate")||!engine.station.solidTokens().contains(p[1])
                        ||!Set.of("bone","skin","shell","seed","fat","bran","meal","pulp","whey","buttermilk","lees","brine","soaked").contains(p[2]))
                        throw bad("unknown byproduct");
                    engine.all.get(p[1]).product=info(v,p[1]).product=p[2];
                    canonical=line;
                }
                case "hydrate" -> {
                    String v=activeWithContents();
                    if(p.length!=4||!engine.station.device.equals("plate"))throw bad("hydrate SOURCES TARGET WORK");
                    var ids=p[1].split(",",-1);
                    var flour=portionBody(p[2]);var dry=info(v,p[2]);
                    double work=number(p[3],"work");
                    if(work<1||work>100||ids.length>31)throw bad("作業量は1〜100です");
                    var seen=new HashSet<String>();seen.add(p[2]);
                    var inputs=new ArrayList<>(dry.inputs);
                    for(String id:ids){
                        if(!seen.add(id))throw bad("食材が重複しています");
                        portionBody(id);inputs.addAll(info(v,id).inputs);
                    }
                    var mix=blend(inputs);
                    if(mix==null||mix.hydration()<=0)throw bad("粉と水か卵を用意してください。塩・かんすいも加えられます");
                    for(String id:ids){
                        engine.all.remove(id).mixTo(flour,1);
                        dry.receive(inventory.get(v).remove(id),1);
                    }
                    flour.knead(Math.clamp(100*mix.hydration(),32,70),work,0);
                    flour.net*=mix.strength();
                    flour.product=dry.product="dough";
                    dry.dough=mix;
                    engine.audit();canonical=line;
                }
                case "doughrest" -> {
                    activeWithContents();
                    if(p.length!=4)throw bad("doughrest TOKEN SECONDS CELSIUS");
                    var b=portionBody(p[1]);
                    duration=number(p[2],"seconds");double c=number(p[3],"temperature");
                    if(!b.product.equals("dough")||duration<1||duration>7200||c<0||c>45)throw bad("生地の休ませは1〜7200秒・0〜45℃です");
                    checkTime(duration);
                    engine.device.advance(duration,DT,c,true);
                    b.tension*=Math.exp(-duration*Math.pow(2,(c-20)/10)/1200);
                    canonical=line;
                }
                case "touch" -> {
                    String v=activeWithContents();
                    if(p.length!=6||!engine.station.device.equals("plate")||p[1].equals(p[2]))throw bad("touch SOURCE TARGET AREA SECONDS WICK");
                    var a=engine.all.get(p[1]);var b=engine.all.get(p[2]);
                    int area=Integer.parseInt(p[3]),seconds=Integer.parseInt(p[4]),wick=Integer.parseInt(p[5]);
                    if(a==null||b==null||a.mm<=0||b.mm<=0||a.thermal!=null||b.thermal!=null||area<1||area>98304||seconds<1||seconds>1800||wick<0||wick>1)
                        throw bad("invalid contact");
                    double dt=seconds*.5,initial=a.shell.t;
                    Forge24.exchange(a.shell,b.shell,area*.032,dt);
                    double joules=Math.abs(a.shell.cap()*(a.shell.t-initial));
                    platedHeat.merge(a,joules,Double::sum);platedHeat.merge(b,joules,Double::sum);
                    Forge24.exchange(a.shell,a.core,a.shell.cap()*.12,dt);
                    Forge24.exchange(b.shell,b.core,b.shell.cap()*.12,dt);
                    if(wick==1&&a.shell.t>0&&b.shell.t>0){
                        double wet=a.q(Forge24.W)/(double)a.mass();
                        double capacity=Math.max(0,.78*b.mass()-b.q(Forge24.W));
                        long water=Math.round(Math.min(Math.min(capacity,a.shell.q[Forge24.W]*.15),area*wet*125*Forge24.rate(dt/90.)));
                        if(water>0){
                            long before=a.mass();double share=water/(double)a.shell.q[Forge24.W];
                            long salt=Forge24.move(a.shell,b.shell,Forge24.N,Math.round(a.shell.q[Forge24.N]*share));
                            long sugar=Flow37.dissolved(a.shell,b.shell,Math.round(a.shell.dissolved()*share));
                            Forge24.move(a.shell,b.shell,Forge24.W,water);
                            if(a.shell.t>42)Forge24.move(a.shell,b.shell,Forge24.F,Math.round(a.shell.q[Forge24.F]*share*.35));
                            b.coverWater+=water;var physical=engine.structure.part(b);
                            physical.brothMg+=water;physical.flavorMg+=salt+sugar;
                            info(v,p[2]).receive(info(v,p[1]),1-a.mass()/(double)before);
                        }
                    }
                    engine.audit();canonical=line;
                }
                case "drybatch" -> {
                    String v=activeWithContents();
                    if(p.length!=3||!engine.station.device.equals("plate"))throw bad("drybatch SOLIDS SECONDS");
                    int seconds=Integer.parseInt(p[2]);
                    if(seconds<1||seconds>7200)throw bad("drybatch seconds out of range");
                    checkTime(seconds);
                    var targets=new LinkedHashMap<String,Forge24.Body>();
                    for(String token:p[1].split(",",-1)){
                        if(!Station435.isSolid(token)||targets.put(token,engine.mill.solid(token))!=null)
                            throw bad("Expected distinct solids");
                    }
                    engine.device.advance(seconds,DT,null);
                    targets.forEach((token,body)->{
                        engine.mill.evaporate(body,seconds);
                        body.product=info(v,token).product="dried";
                        engine.structure.product(body,body.product);
                    });
                    engine.audit();canonical="drybatch "+p[1]+" "+seconds;duration=seconds;
                }
                case "exude","soften" -> {
                    String v=activeWithContents();
                    if(p.length!=3||!"plate".equals(engine.station.device))throw bad("Expected a plated portion and amount");
                    var b=engine.all.get(p[1]);
                    if(b==null||b.mm<=0||b.thermal!=null)throw bad("Expected a plated solid");
                    if(p[0].equals("soften")){
                        double fraction=number(p[2],"fraction");
                        if(fraction<0||fraction>1)throw bad("Expected fraction 0..1");
                        engine.structure.part(b).crisp*=1-fraction;
                    }else{
                        long mg=Long.parseLong(p[2]),before=b.mass();
                        if(mg<1||mg>=before)throw bad("Expected a partial release in mg");
                        long moved=Craft43.moveMobileWater(b,engine.all.get("main").shell,mg);
                        if(moved>0){
                            engine.craft.state(b).exudedMg+=moved;
                            b.released+=moved;
                            info(v,"main").receive(info(v,p[1]),moved/(double)before);
                        }
                    }
                    engine.audit();canonical=line;
                }
                case "infuse","film" -> {
                    String v=activeWithContents();
                    boolean film=p[0].equals("film");
                    if(p.length!=(film?5:4)||p[1].equals(p[2]))throw bad("infuse SOURCE TARGET FRACTION");
                    var from=engine.all.get(p[1]);var to=engine.all.get(p[2]);
                    double f=number(p[3],"fraction");
                    if(!"plate".equals(engine.station.device)||from==null||to==null||from.mm<=0||to.mm<=0
                            ||from.thermal!=null||to.thermal!=null||f<=0||f>=1)throw bad("infuse requires two plated portions");
                    long before=from.mass(),water=from.q(Forge24.W);
                    if(film){
                        int force=Integer.parseInt(p[4]);
                        if(force<1||force>100)throw bad("Expected adhesion pressure 1..100");
                        var craft=engine.craft.state(to);
                        String key=info(v,p[1]).inputs.getFirst().key();
                        engine.craft.addLayer(craft,Craft43.layerType(key,food(key).role()));
                        craft.adhesion+=(1-craft.adhesion)*force/100.;
                        long[] initial=new long[Forge24.K];
                        for(int k=0;k<initial.length;k++)initial[k]=from.q(k);
                        from.mixTo(to,f);
                        for(int k=0;k<initial.length;k++)craft.coatQ[k]+=initial[k]-from.q(k);
                        engine.structure.batter(to,before-from.mass());
                    }else from.mixTo(to,f);
                    if(from.mass()==0||from.mass()==before)throw bad("infusion below mass resolution");
                    to.coverWater+=water-from.q(Forge24.W);
                    info(v,p[2]).receive(info(v,p[1]),1-from.mass()/(double)before);
                    engine.audit();
                    canonical=line;
                }
                case "portion","weigh" -> {
                    String v=activeWithContents();
                    if (p.length != 4) throw bad("portion TOKEN DESTINATION FRACTION");
                    double fraction=number(p[3],"fraction");
                    String token=p[1], dest=p[2];
                    if (v.equals(dest) || !engine.station.has(dest) || fraction<=0 || fraction>1)
                        throw new IllegalArgumentException("invalid portion");
                    String out=token.equals("main") || fraction==1 ? token : nextSolid();
                    Forge24.Body source = engine.all.get(token);
                    if (source==null || source.mass()==0) throw new IllegalArgumentException("missing portion source");
                    long before=source.mass();
                    // Geometric cuts must replay their original per-nutrient rounding:
                    // later dispatch records refer to the resulting exact milligrams.
                    engine.pieces.portion(token,dest,fraction,out,p[0].equals("weigh"));
                    if (fraction<1) {
                        fraction=1-source.mass()/(double)before;
                        if (fraction<=0 || fraction>=1) throw new IllegalArgumentException("portion below mass resolution");
                    }
                    info(dest,out).receive(info(v,token),fraction);
                    if (fraction==1) inventory.get(v).remove(token);
                    engine.audit();
                    canonical = p[0] + " " + token + " " + dest + " " + p[3];
                }
                case "add" -> {
                    String v = active();
                    if (p.length < 3 || p.length > 5) throw bad("add KEY GRAMS [TEMP [MM]]");
                    String key = p[1];
                    Food f = food(key);
                    double grams = number(p[2], "grams");
                    if (grams < .01 || grams > 100000) throw new IllegalArgumentException("grams out of range");
                    double temp = p.length >= 4 ? number(p[3], "temperature") : 20;
                    if (temp < 0 || temp > 300) throw new IllegalArgumentException("temperature out of range");
                    double mm = p.length == 5 ? number(p[4], "mm") : f.defaultMM();
                    if (mm < 0 || mm > 200) throw new IllegalArgumentException("mm out of range");
                    String token = mm > 0 ? nextSolid() : "main";
                    cmd("add " + token + " " + key + " " + fmt(grams) + " " + fmt(mm) + " " + fmt(temp)
                        + " " + f.family() + " " + f.role());
                    TokenInfo ti = info(v, token);
                    if (mm > 0) { ti.inputs.clear(); ti.product = "";ti.dough=null; }
                    ti.inputs.add(new Input(key, grams));
                    canonical = "add " + key + " " + fmt(grams) + " " + fmt(temp) + " " + fmt(mm);
                }
                case "cook" -> {
                    activeWithContents();
                    if (p.length < 4 || p.length > 5) throw bad("cook METHOD SECONDS TEMP [STIR]");
                    String method = p[1];
                    if (!Device435.isMethod(method)) throw new IllegalArgumentException("unknown cook method: " + method);
                    String dev = engine.station.device;
                    if (!Device435.supports(dev, method))
                        throw new IllegalArgumentException("method " + method + " is not supported on " + dev);
                    double sec = number(p[2], "seconds");
                    if (sec < 1 || sec > 3600) throw new IllegalArgumentException("cook seconds out of range");
                    double temp = number(p[3], "temperature");
                    double max = Device435.maxTemp(dev);
                    if (temp < 0 || temp > max) throw new IllegalArgumentException("temperature out of range");
                    double stir = p.length == 5 ? number(p[4], "stir") : defaultStir(method);
                    if (stir < 0 || stir > 1) throw new IllegalArgumentException("stir out of range");
                    checkTime(sec);
                    cmd("cook435 " + method + " " + fmt(sec) + " " + fmt(temp) + " " + fmt(stir));
                    duration = sec;
                    canonical = "cook " + method + " " + fmt(sec) + " " + fmt(temp) + " " + fmt(stir);
                }
                case "burn" -> {
                    activeWithContents();
                    if (p.length < 3 || p.length > 4) throw bad("burn METHOD TEMP [STIR]");
                    String method = p[1];
                    if (!Device435.isMethod(method) || method.equals("rest"))
                        throw new IllegalArgumentException("unknown burn method: " + method);
                    String dev = engine.station.device;
                    if (!Device435.supports(dev, method))
                        throw new IllegalArgumentException("method " + method + " is not supported on " + dev);
                    double temp = number(p[2], "temperature");
                    double max = Device435.maxTemp(dev);
                    if (temp < 0 || temp > max) throw new IllegalArgumentException("temperature out of range");
                    double stir = p.length == 4 ? number(p[3], "stir") : defaultStir(method);
                    if (stir < 0 || stir > 1) throw new IllegalArgumentException("stir out of range");
                    cmd("burn436 " + method + " " + fmt(temp) + " " + fmt(stir));
                    canonical = "burn " + method + " " + fmt(temp) + " " + fmt(stir);
                }
                case "wait" -> {
                    activeWithContents();
                    if (p.length != 2) throw bad("wait SECONDS");
                    double sec = number(p[1], "seconds");
                    if (sec < 1 || sec > 86400) throw new IllegalArgumentException("wait seconds out of range");
                    checkTime(sec);
                    cmd("wait436 " + fmt(sec));
                    duration = sec;
                    canonical = "wait " + fmt(sec);
                }
                case "off" -> {
                    active();
                    if (p.length != 1) throw bad("off");
                    cmd("off436");
                    canonical = "off";
                }
                case "move" -> {
                    String v = active();
                    if (p.length != 3) throw bad("move VESSEL SELECTOR");
                    String other = p[1], selector = p[2];
                    if (other.equals(v)) throw new IllegalArgumentException("source and destination vessels must differ");
                    if (!engine.station.has(other)) throw new IllegalArgumentException("unknown vessel: " + other);
                    Map<String, Forge24.Body> src = bodies(other);
                    if (src == null) throw new IllegalArgumentException("unknown vessel: " + other);
                    Map<String, Forge24.Body> before = new LinkedHashMap<>(src);
                    boolean moveMain = false;
                    List<String> solids = new ArrayList<>();
                    if (selector.equals("all") || selector.equals("solids") || selector.equals("liquid")) {
                        if (!selector.equals("solids")) {
                            Forge24.Body sm = before.get("main");
                            moveMain = sm != null && sm.mass() > 0;
                        }
                        if (!selector.equals("liquid")) {
                            for (String k : before.keySet()) if (Station435.isSolid(k)) solids.add(k);
                            solids.sort(Comparator.comparingInt(Station435::solidIndex));
                        }
                        cmd("move435 " + other + " " + selector);
                    } else if (Station435.isSolid(selector)) {
                        Forge24.Body b = before.get(selector);
                        if (b == null || b.mass() == 0) throw new IllegalArgumentException("solid not in " + other + ": " + selector);
                        cmd("move435 " + other + " " + selector);
                        solids.add(selector);
                    } else {
                        food(selector);
                        for (String k : before.keySet()) {
                            if (!Station435.isSolid(k) || before.get(k).mass() == 0) continue;
                            TokenInfo ti = infoOrNull(other, k);
                            if (ti != null && ti.inputs.stream().anyMatch(in -> in.key().equals(selector)))
                                solids.add(k);
                        }
                        if (solids.isEmpty())
                            throw new IllegalArgumentException("no solid " + selector + " in " + other);
                        solids.sort(Comparator.comparingInt(Station435::solidIndex));
                        for (String k : solids) cmd("move435 " + other + " " + k);
                    }
                    if (moveMain) moveMainTracking(other, v);
                    for (String k : solids) moveSolidTracking(other, v, k);
                    canonical = "move " + other + " " + selector;
                }
                case "drain" -> {
                    activeWithContents();
                    if (p.length < 2 || p.length > 3) throw bad("drain water|oil [FRACTION]");
                    String kind = p[1];
                    if (!kind.equals("water") && !kind.equals("oil")) throw new IllegalArgumentException("unknown drain kind: " + kind);
                    double f = p.length == 3 ? number(p[2], "fraction") : 1;
                    if (f < .001 || f > 1) throw new IllegalArgumentException("drain fraction out of range");
                    cmd("drain435 " + kind + " " + fmt(f));
                    canonical = "drain " + kind + " " + fmt(f);
                }
                case "gear" -> {
                    active();
                    if (p.length != 3) throw bad("gear METAL MM");
                    String metal = p[1];
                    if (!metal.equals("steel") && !metal.equals("iron") && !metal.equals("copper") && !metal.equals("clay"))
                        throw new IllegalArgumentException("unknown gear material: " + metal);
                    double mm = number(p[2], "mm");
                    if (mm < .5 || mm > 20) throw new IllegalArgumentException("gear mm out of range");
                    requireHeatingDevice();
                    cmd("gear43 " + metal + " " + fmt(mm));
                    canonical = "gear " + metal + " " + fmt(mm);
                }
                case "lid" -> {
                    active();
                    if (p.length != 2) throw bad("lid on|off");
                    String state = p[1];
                    if (!state.equals("on") && !state.equals("off")) throw new IllegalArgumentException("lid must be on or off");
                    requireHeatingDevice();
                    cmd("lid43 " + state);
                    canonical = "lid " + state;
                }
                case "preheat" -> {
                    String v = active();
                    if (p.length != 3) throw bad("preheat SECONDS TEMP");
                    if (engine.station.active() != 0) throw new IllegalArgumentException("preheat requires an empty vessel");
                    requireHeatingDevice();
                    double sec = number(p[1], "seconds");
                    if (sec < 1 || sec > 3600) throw new IllegalArgumentException("preheat seconds out of range");
                    double temp = number(p[2], "temperature");
                    double max = Device435.maxTemp(engine.station.device);
                    if (temp < 20 || temp > max) throw new IllegalArgumentException("temperature out of range");
                    checkTime(sec);
                    cmd("preheat43 " + fmt(sec) + " " + fmt(temp));
                    duration = sec;
                    canonical = "preheat " + fmt(sec) + " " + fmt(temp);
                }
                case "store" -> {
                    activeWithContents();
                    if (p.length != 3) throw bad("store freeze|chill|thaw|warm|room SECONDS");
                    String mode = p[1];
                    if (!Set.of("freeze","chill","thaw","warm","room").contains(mode))
                        throw new IllegalArgumentException("unknown storage mode: " + mode);
                    double sec = number(p[2], "seconds");
                    if (sec < 1 || sec > 604800) throw new IllegalArgumentException("store seconds out of range");
                    checkTime(sec);
                    cmd("store43 " + mode + " " + fmt(sec));
                    duration = sec;
                    canonical = "store " + mode + " " + fmt(sec);
                }
                case "shape" -> {
                    String v = activeWithContents();
                    if (p.length != 2) throw bad("shape loaf|pizza|noodle");
                    String form = p[1];
                    if (!form.equals("loaf") && !form.equals("pizza") && !form.equals("noodle"))
                        throw new IllegalArgumentException("unknown shape: " + form);
                    Forge24.Body main = engine.all.get("main");
                    if (main == null || main.mass() == 0 || !(main.net > 0))
                        throw new IllegalArgumentException("shape requires kneaded dough");
                    String token = nextSolid();
                    cmd("shape435 " + form + " " + token);
                    TokenInfo old = inventory.get(v).remove("main");
                    TokenInfo ti = info(v, token);
                    ti.inputs.clear();
                    ti.product = old == null ? "" : old.product;
                    if (old != null) ti.receive(old,1);
                    canonical = "shape " + form;
                }
                case "knead" -> {
                    String v = activeWithContents();
                    if (p.length != 3) throw bad("knead WORK REST");
                    double work = number(p[1], "work");
                    double rest = number(p[2], "rest");
                    if (work <= 0 || work > 300) throw new IllegalArgumentException("knead work out of range");
                    if (rest < 0 || rest > 7200) throw new IllegalArgumentException("knead rest out of range");
                    double flour = 0, water = 0;
                    TokenInfo mi = infoOrNull(v, "main");
                    if (mi != null) for (Input in : mi.inputs) {
                        Food f = food(in.key());
                        if (f.role().equals("flour") || f.role().equals("wheat")) flour += in.grams();
                        else if (in.key().equals("water") || f.role().equals("water")) water += in.grams();
                    }
                    if (!(flour > 0) || water / flour < .32 || water / flour > .70)
                        throw new IllegalArgumentException("knead requires flour and 32-70% water in main");
                    double hydration = 100 * water / flour;
                    checkTime(rest);
                    cmd("knead435 " + fmt(work) + " " + fmt(rest) + " " + fmt(hydration));
                    duration = rest;
                    canonical = "knead " + fmt(work) + " " + fmt(rest);
                }
                case "coat" -> {
                    String v = activeWithContents();
                    if (p.length != 3) throw bad("coat KEY GRAMS");
                    String key = p[1];
                    if (!COAT_KEYS.contains(key)) throw new IllegalArgumentException("not a coating ingredient: " + key);
                    Food f = food(key);
                    double grams = number(p[2], "grams");
                    if (grams < .01 || grams > 100000) throw new IllegalArgumentException("grams out of range");
                    String target = lastSolid();
                    cmd("coat43 " + target + " " + key + " " + fmt(grams) + " " + f.role());
                    info(v, target).inputs.add(new Input(key, grams));
                    canonical = "coat " + key + " " + fmt(grams);
                }
                case "fiber" -> {
                    activeWithContents();
                    if (p.length != 2&&p.length!=3) throw bad("fiber [TOKEN] along|across");
                    String dir = p[p.length-1];
                    if (!dir.equals("along") && !dir.equals("across"))
                        throw new IllegalArgumentException("fiber direction must be along or across");
                    String target = p.length==2?lastSolid():p[1];
                    if(!engine.station.solidTokens().contains(target))throw bad("Expected solid token");
                    cmd("fiber43 " + target + " " + dir);
                    canonical = "fiber " + (p.length==2?"":target+" ") + dir;
                }
                case "rub" -> {
                    String v = activeWithContents();
                    if (p.length != 3) throw bad("rub GRAMS SECONDS");
                    double grams = number(p[1], "grams");
                    double sec = number(p[2], "seconds");
                    if (grams < .01 || grams > 100000) throw new IllegalArgumentException("grams out of range");
                    if (sec < 1 || sec > 3600) throw new IllegalArgumentException("rub seconds out of range");
                    String target = lastSolid();
                    TokenInfo ti = infoOrNull(v, target);
                    double base = ti != null && !ti.inputs.isEmpty()
                        ? ti.inputs.get(0).grams() : engine.all.get(target).mass() / 1000.0;
                    if (grams > base * .1) throw new IllegalArgumentException("salt rub exceeds 10% of food mass");
                    checkTime(sec);
                    cmd("rub43 " + target + " " + fmt(grams) + " " + fmt(sec));
                    duration = sec;
                    info(v, target).inputs.add(new Input("salt", grams));
                    info(v, "main").inputs.add(new Input("salt", grams));
                    canonical = "rub " + fmt(grams) + " " + fmt(sec);
                }
                case "stock" -> {
                    activeWithContents();
                    if (p.length != 3) throw bad("stock SECONDS TEMP");
                    double sec = number(p[1], "seconds");
                    double temp = number(p[2], "temperature");
                    if (sec < 1 || sec > 3600) throw new IllegalArgumentException("stock seconds out of range");
                    if (temp < 40 || temp > 120) throw new IllegalArgumentException("stock temperature out of range");
                    checkTime(sec);
                    cmd("cook435 simmer " + fmt(sec) + " " + fmt(temp) + " .05");
                    duration = sec;
                    canonical = "stock " + fmt(sec) + " " + fmt(temp);
                }
                case "flip" -> {
                    activeWithContents();
                    if (p.length != 1) throw bad("flip");
                    lastSolid();
                    cmd("flip435");
                    canonical = "flip";
                }
                case "process" -> {
                    String v = activeWithContents();
                    if (p.length < 2 || p.length > 3) throw bad("process KIND [dry SECONDS]");
                    String kind = p[1];
                    boolean dry = kind.equals("dry");
                    if (!PROCESS_IN_PLACE.contains(kind) && !PROCESS_NEW_SOLID.contains(kind))
                        throw new IllegalArgumentException("unknown process kind: " + kind);
                    double sec;
                    if (dry) {
                        if (p.length != 3) throw new IllegalArgumentException("process dry requires SECONDS");
                        sec = number(p[2], "seconds");
                        if (sec < 1 || sec > 3600) throw new IllegalArgumentException("dry seconds out of range");
                    } else {
                        if (p.length != 2) throw new IllegalArgumentException("process " + kind + " takes no seconds");
                        sec = 0;
                    }
                    String token;
                    if (PROCESS_IN_PLACE.contains(kind)) {
                        token = lastSolid();
                    } else {
                        Forge24.Body main = engine.all.get("main");
                        if (main == null || main.mass() == 0)
                            throw new IllegalArgumentException("process " + kind + " requires main contents");
                        token = nextSolid();
                    }
                    checkTime(sec);
                    long sourceMass = PROCESS_IN_PLACE.contains(kind) ? engine.all.get(token).mass() : 0;
                    cmd("process50 " + kind + " " + token + " " + fmt(sec));
                    duration = dry ? sec : 0;
                    if (PROCESS_IN_PLACE.contains(kind)) {
                        TokenInfo target = info(v, token);
                        if (kind.equals("press") || kind.equals("strain")) {
                            target.product = "pomace";
                            TokenInfo mainInfo = info(v, "main");
                            mainInfo.product = kind.equals("press") ? "juice" : "puree";
                            mainInfo.receive(target,1-engine.all.get(token).mass()/(double)sourceMass);
                        } else {
                            target.product = switch (kind) {
                                case "grind" -> "mince";
                                case "dry" -> "dried";
                                case "crumb" -> "crumb";
                                default -> throw new IllegalStateException(kind);
                            };
                        }
                    } else {
                        TokenInfo old = info(v,"main");
                        if (engine.all.get("main").mass()==0) inventory.get(v).remove("main");
                        TokenInfo created = info(v, token);
                        created.inputs.clear();
                        created.product = switch (kind) {
                            case "churn" -> "butter";
                            case "curdle" -> "cheese";
                            case "wrapper" -> "wrapper";
                            case "batter" -> "batter";
                            default -> throw new IllegalStateException(kind);
                        };
                        if (old != null) {
                            long made=engine.all.get(token).mass();
                            created.receive(old,(double)made/(made+engine.all.get("main").mass()));
                        }
                    }
                    canonical = dry ? "process dry " + fmt(sec) : "process " + kind;
                }
                case "assemble" -> {
                    String v = activeWithContents();
                    if (p.length < 2 || p.length > 3) throw bad("assemble FORM [STRENGTH]");
                    String form = p[1];
                    if (!ASSEMBLE_FORMS.contains(form)) throw new IllegalArgumentException("unknown assembly form: " + form);
                    double strength = p.length == 3 ? number(p[2], "strength") : .7;
                    if (strength < 0 || strength > 1) throw new IllegalArgumentException("assembly strength out of range");
                    cmd("assemble50 " + form + " " + fmt(strength));
                    canonical = "assemble " + form + " " + fmt(strength);
                }
                case "coatfrom" -> {
                    String v = activeWithContents();
                    if (p.length < 2 || p.length > 4) throw bad("coatfrom VESSEL [TARGET SOURCE]");
                    String vessel = p[1];
                    if (vessel.equals(v)) throw new IllegalArgumentException("coatfrom source must be another vessel");
                    if (!engine.station.has(vessel)) throw new IllegalArgumentException("unknown vessel: " + vessel);
                    String target, source;
                    if (p.length == 2) {
                        target = lastSolid();
                        source = preparedSource(vessel);
                        canonical = "coatfrom " + vessel;
                    } else if (p.length == 4) {
                        target = p[2];
                        source = p[3];
                        if (!Station435.isSolid(target) || !Station435.isSolid(source))
                            throw new IllegalArgumentException("target and source must be solid tokens");
                        Map<String, Forge24.Body> tb = bodies(v);
                        Map<String, Forge24.Body> sb = bodies(vessel);
                        if (tb == null || tb.get(target) == null || tb.get(target).mass() == 0)
                            throw new IllegalArgumentException("target solid not in " + v + ": " + target);
                        if (sb == null || sb.get(source) == null || sb.get(source).mass() == 0)
                            throw new IllegalArgumentException("source solid not in " + vessel + ": " + source);
                        canonical = "coatfrom " + vessel + " " + target + " " + source;
                    } else {
                        throw bad("coatfrom VESSEL [TARGET SOURCE]");
                    }
                    cmd("coatfrom50 " + vessel + " " + target + " " + source);
                    TokenInfo st = infoOrNull(vessel, source);
                    if (st != null) info(v, target).receive(st,1);
                    duration = 0;
                }
                default -> throw new IllegalArgumentException("unknown command: " + p[0]);
            }
            return new Applied(canonical, duration);
        }

        private Forge24.Body portionBody(String token){
            var b=engine.all.get(token);
            if(b==null||b.mm<=0||b.mass()==0||b.thermal!=null||b.shell.ice>0||b.core.ice>0)
                throw bad("解凍した食材を選んでください");
            return b;
        }

        // Exchange equal mg, not labels: each parcel keeps its mass and the ledger keeps every component.
        private static void enrich(Forge24.Body primary,Forge24.Body residue,int component,double fraction){
            for(var b:List.of(residue.shell,residue.core)){
                long remaining=Math.round(b.q[component]*fraction);
                for(var a:List.of(primary.shell,primary.core)){
                    for(int k=0;k<Forge24.K&&remaining>0;k++){
                        if(k==component||a.q[k]==0)continue;
                        long mg=Forge24.move(b,a,component,Math.min(remaining,a.q[k]));
                        Forge24.move(a,b,k,mg);
                        remaining-=mg;
                    }
                }
            }
        }
        private String preparedSource(String vessel) {
            Map<String, Forge24.Body> m = bodies(vessel);
            if (m == null) throw new IllegalArgumentException("unknown vessel: " + vessel);
            String best = null;
            int bestIndex = -1;
            for (var en : m.entrySet()) {
                if (!Station435.isSolid(en.getKey()) || en.getValue().mass() == 0) continue;
                TokenInfo ti = infoOrNull(vessel, en.getKey());
                if (ti == null || !(ti.product.equals("crumb") || ti.product.equals("batter"))) continue;
                int idx = Station435.solidIndex(en.getKey());
                if (idx > bestIndex) { bestIndex = idx; best = en.getKey(); }
            }
            if (best == null) throw new IllegalArgumentException("no prepared crumb or batter in " + vessel);
            return best;
        }

        private void requireHeatingDevice() {
            String dev = engine.station.device;
            if (dev.equals("board") || dev.equals("plate"))
                throw new IllegalArgumentException("device does not support heating controls: " + dev);
        }

        private void cmd(String internal) { engine.command(internal, DT); }

        private String active() {
            if (engine.station == null || engine.station.name == null || engine.station.name.isEmpty())
                throw new IllegalArgumentException("no active vessel");
            return engine.station.name;
        }

        private String activeWithContents() {
            String v = active();
            if (engine.station.active() == 0) throw new IllegalArgumentException("vessel is empty");
            return v;
        }

        private Map<String, Forge24.Body> bodies(String vessel) {
            if (engine.station == null) return null;
            return engine.station.stationBodies(vessel);
        }

        private String lastSolid() { return lastSolid(active()); }

        private String lastSolid(String vessel) {
            Map<String, Forge24.Body> m = bodies(vessel);
            if (m == null) throw new IllegalArgumentException("unknown vessel: " + vessel);
            String best = null;
            int bestIndex = -1;
            for (var en : m.entrySet()) {
                if (!Station435.isSolid(en.getKey()) || en.getValue().mass() == 0) continue;
                int idx = Station435.solidIndex(en.getKey());
                if (idx > bestIndex) { bestIndex = idx; best = en.getKey(); }
            }
            if (best == null) throw new IllegalArgumentException("no solid food in vessel: " + vessel);
            return best;
        }

        private String nextSolid() { return freeTokens(1).getFirst(); }

        private List<String> freeTokens(int count) {
            Set<String> used = new HashSet<>(engine.all.keySet());
            for (Map<String, Forge24.Body> m : engine.station.parked.values()) used.addAll(m.keySet());
            if (used.size()+count > MAX_COMMANDS+1) throw new IllegalArgumentException("too many pieces");
            List<String> tokens=new ArrayList<>(count);
            for (int i=0;tokens.size()<count;i++) {
                String t="p"+i;
                if (!used.contains(t)) tokens.add(t);
            }
            return tokens;
        }

        private TokenInfo info(String vessel, String token) {
            return inventory.computeIfAbsent(vessel, k -> new HashMap<>())
                .computeIfAbsent(token, k -> new TokenInfo());
        }

        private TokenInfo infoOrNull(String vessel, String token) {
            Map<String, TokenInfo> m = inventory.get(vessel);
            return m == null ? null : m.get(token);
        }

        private void moveMainTracking(String src, String dst) {
            Map<String, TokenInfo> sm = inventory.get(src);
            if (sm == null) return;
            TokenInfo si = sm.remove("main");
            if (si == null) return;
            TokenInfo di = info(dst, "main");
            di.receive(si,1);
        }

        private void moveSolidTracking(String src, String dst, String token) {
            Map<String, TokenInfo> sm = inventory.get(src);
            if (sm == null) return;
            TokenInfo ti = sm.remove(token);
            if (ti == null) return;
            TokenInfo existing = infoOrNull(dst, token);
            if (existing == null) {
                inventory.computeIfAbsent(dst, k -> new HashMap<>()).put(token, ti);
            } else {
                existing.receive(ti,1);
            }
        }

        private void checkTime(double seconds) {
            if (!Double.isFinite(seconds) || seconds < 0)
                throw new IllegalArgumentException("invalid duration");
            if (totalSeconds + seconds > MAX_TOTAL_SECONDS)
                throw new IllegalArgumentException("session simulated time limit exceeded");
        }

        private Food food(String key) {
            Food f = foods.get(key);
            if (f == null) throw new IllegalArgumentException("unknown food: " + key);
            if (!Forge24.library.containsKey(key)) throw new IllegalArgumentException("food not loaded by engine: " + key);
            return f;
        }

        // ---- Snapshot ------------------------------------------------------------------

        private Snapshot buildSnapshot(int index, String command) {
            Forge24.Engine e = engine;
            if (e.station == null || e.station.name == null || e.station.name.isEmpty()) {
                Station empty = new Station("", "", Device435.AMBIENT, 100, null, null, null, "", List.of(),0,0,0,0);
                return new Snapshot(index, command, e.clock, e.vapor, 0, 0, 0, e.vapor, empty, List.of());
            }
            Station435 st = e.station;
            Device435 dev = e.device;
            String active = st.name;
            List<Vessel> vessels = new ArrayList<>();
            for (var en : st.devices.entrySet()) {
                String name = en.getKey();
                boolean act = name.equals(active);
                Map<String, Forge24.Body> m = act ? e.all : st.parked.get(name);
                long mass = 0;
                if (m != null) for (Forge24.Body b : m.values()) mass += b.mass();
                double temp = act ? (dev == null ? Device435.AMBIENT : dev.temp)
                    : (dev == null ? Device435.AMBIENT : dev.savedTemp.getOrDefault(name, Device435.AMBIENT));
                Device435.Burner br = dev == null ? null : dev.burners.get(name);
                vessels.add(new Vessel(name, en.getValue(), act, mass, temp, br == null ? "" : br.method()));
            }
            Device435.Gear g = dev == null ? null : dev.gear;
            Gear gear = g == null ? null : new Gear(g.material, g.mm, g.lid, g.sticking, g.storage);
            Device435.Burner ab = dev == null ? null : dev.burners.get(active);
            Burner burner = ab == null ? null : new Burner(ab.method(), ab.target(), ab.stir());
            var as = e.structure.activeAssembly();
            Assembly assembly = as == null ? null : new Assembly(as.form, as.integrity, as.leakMg, as.broken);
            String shape = e.process.state(active).shape;

            List<Part> parts = new ArrayList<>();
            Forge24.Body main = e.all.get("main");
            if (main != null && main.mass() > 0) parts.add(part(e, active, "main", true, main));
            for (String token : st.solidTokens()) {
                Forge24.Body b = e.all.get(token);
                if (b != null && b.mass() > 0) parts.add(part(e, active, token, false, b));
            }
            long activeMg = st.active();
            long parkedMg = st.parked();
            long discardedMg = st.discarded();
            long vaporMg = e.vapor;
            long grossMg = activeMg + parkedMg + discardedMg + vaporMg;
            Station station = new Station(active, st.device,
                dev == null ? Device435.AMBIENT : dev.temp,
                dev == null ? 100 : dev.boiling,
                burner, gear, assembly, shape, List.copyOf(vessels),
                e.boil.capacity(),e.boil.spilled(),e.boil.foam(),e.boil.charred());
            return new Snapshot(index, command, e.clock, vaporMg, activeMg, parkedMg, discardedMg,
                grossMg, station, List.copyOf(parts));
        }

        List<Part> parked(String tray){
            var result=new ArrayList<Part>();
            for(var vessel:last.station().vessels())if(!vessel.active()&&vessel.massMg()>0&&!vessel.name().equals(tray))
                bodies(vessel.name()).forEach((id,b)->{
                    if(b.mass()>0)result.add(part(engine,vessel.name(),id,id.equals("main"),b));
                });
            return List.copyOf(result);
        }
        private Part part(Forge24.Engine e, String vessel, String token, boolean main, Forge24.Body b) {
            double surface = b.shell.t;
            double center = b.mm == 0 || b.core.mass()==0 ? surface : b.core.t;
            double temp = Math.max(surface,center);
            TokenInfo ti = infoOrNull(vessel, token);
            String product = b.product;
            List<String> inputs = new ArrayList<>();
            if (ti != null) for (Input in : ti.inputs) inputs.add(in.key());
            CraftInfo craft;
            Blend mix=ti!=null&&product.equals("dough")?ti.dough:null;
            Craft43.State cs = e.craft == null ? null : e.craft.states.get(b);
            if (cs == null) {
                craft = new CraftInfo("none", 0, "", 0, 0, 0, 0, 0,mix);
            } else {
                long coat = 0;
                for (long x : cs.coatQ) coat += x;
                StringBuilder layers = new StringBuilder();
                for (char c : cs.layers) layers.append(c);
                craft = new CraftInfo(cs.fiber, cs.adhesion, layers.toString(), coat,
                    cs.oilMg, cs.shedMg, cs.exudedMg, cs.saltRubMg,mix);
            }
            var physical = e.structure.part(b);
            var piece = e.pieces.info(b);
            return new Part(token, vessel, main, b.mass(), temp, surface, center, b.mm,
                product, List.copyOf(inputs), craft, physical.breakdown, physical.brothMg,
                physical.flavorMg, e.structure.bodyCrisp(b), piece.cut(),piece.x(),piece.y(),
                piece.contactJ()+platedHeat.getOrDefault(b,0.),b.shell.brown,b.q(Forge24.W),
                Math.max(b.core.den,b.core.gel),b.frySeconds);
        }
    }

    // ---- Small validation helpers ------------------------------------------------------

    private static IllegalArgumentException bad(String usage) {
        return new IllegalArgumentException("usage: " + usage);
    }

    private static double number(String s, String label) {
        double x;
        try { x = Double.parseDouble(s); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("invalid " + label + ": " + s, e); }
        if (!Double.isFinite(x)) throw new IllegalArgumentException("invalid " + label + ": " + s);
        return x;
    }

    private static double defaultStir(String method) {
        return switch (method) {
            case "stir" -> .75;
            case "reduce" -> .3;
            case "simmer" -> .15;
            default -> 0;
        };
    }

    static String fmt(double x) {
        if (!Double.isFinite(x)) throw new IllegalArgumentException("non-finite number");
        if (x == 0) return "0";
        if (x == Math.rint(x) && Math.abs(x) < 1e15) return Long.toString((long) x);
        return Double.toString(x);
    }
}
