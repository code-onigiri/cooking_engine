package cooking.engine;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static java.lang.Math.*;

/** 32 texels per block. The same edible boxes drive Blockbench and the server display. */
public class CurryModel {
    private final List<String> cubes=new ArrayList<>(), ids=new ArrayList<>();
    public record Block(String name,int tile,int x,int y,int z,int w,int h,int d,String token,boolean loose){
        public Block(String name,int tile,int x,int y,int z,int w,int h,int d,String token){
            this(name,tile,x,y,z,w,h,d,token,false);
        }
    }
    final List<Block> blocks=new ArrayList<>();
    String token;
    Noodles529.Grip grip;
    private static final Map<String,Integer> tiles=Map.of("beef",4,"jp06214",7,"potato",8,"jp06023",9,
        "jp06143",10,"onion",11,"chicken",12,"pork",13,"tomato",14);
    private static String point(int x,int y,int z){return "["+x*.5+","+y*.5+","+z*.5+"]";}
    // One integer unit here is half a Java block-model unit, i.e. one texel.
    void box(String name,int tile,int x,int y,int z,int w,int h,int d){
        box(name,tile,x,y,z,w,h,d,false);
    }
    void box(String name,int tile,int x,int y,int z,int w,int h,int d,boolean loose){
        blocks.add(new Block(name,tile,x,y,z,w,h,d,token,loose));
    }
    private void emit(Block block,Texture521 palette,int mask,int cuts){
        String name=block.name;int tile=block.tile,x=block.x,y=block.y,z=block.z,w=block.w,h=block.h,d=block.d;
        int[] textures=palette==null?null:palette.indices(block),inside=palette==null?null:palette.interior(block);
        int n=cubes.size();
        int side=0;
        String id="\""+UUID.nameUUIDFromBytes((name+n).getBytes(StandardCharsets.UTF_8))+"\"";
        ids.add(id);
        var faces=new StringJoiner(",");
        for(String face:List.of("up","down","north","south","east","west")){
            boolean cap=face.equals("up")||face.equals("down");
            int a=face.equals("east")||face.equals("west")?d:w,b=cap?d:h;
            boolean cut=inside!=null&&(cuts&(1<<side))!=0;
            int index=cut?inside[side]:textures==null?tile:textures[side];
            side++;
            int u=index%8*32+(face.equals("east")||face.equals("west")?z:x);
            int v=index%64/8*32+(cap?z:32-y-h);
            faces.add("\""+face+"\":{\"texture\":"+(index/64)+",\"uv\":["+u/16.+","+v/16.+","+(u+a)/16.+","+(v+b)/16.+"]}");
        }
        boolean film=name.equals("stain")||name.equals("film_layer")||h==1&&(name.equals("juices")||name.equals("condensate"));
        String to=film?"["+(x+w)*.5+","+(y*.5+.045)+","+(z+d)*.5+"]":point(x+w,y+h,z+d);
        Double light=palette==null?null:palette.transmission.get(block.token);
        int layer=tile==Tools539.GLASS&&Tools539.material(block)?4:palette==null?0:palette.liquidLayer(block);
        String optical=layer>0?",\"opticalLayer\":"+layer:light==null?"":",\"transmission\":"+light;
        cubes.add("{\"visibleMask\":"+mask+optical+",\"interior\":"+Arrays.toString(inside)+",\"name\":\""+name+"_"+n+"\",\"type\":\"cube\",\"uuid\":"+id+",\"autouv\":0,\"box_uv\":false,\"from\":"+point(x,y,z)+",\"to\":"+to+",\"faces\":{"+faces+"}}");
    }
    void oval(String name,int mat,int x,int y,int z,int w,int h,int d,int c){
        box(name,mat,x+c,y,z,w-2*c,h,d);
        for(int edge:new int[]{x,x+w-c})box(name,mat,edge,y,z+c,c,h,d-2*c);
    }
    void porcelain(){
        oval("foot",1,5,0,7,22,1,18,3);
        // Horizontal runs of the stepped oval. The blue edge sits under the white lip.
        int[] inset={8,6,4,3,2,2,1,1,0,0,0,0,0,0};
        for(int z=0;z<28;){
            int a=inset[min(z,27-z)],end=z+1;
            while(end<28 && inset[min(end,27-end)]==a)end++;
            box("porcelain",0,a,1,z+2,32-2*a,2,end-z);
            int edge=z==0||end==28?16-a:z<2||end>26?5:2;
            for(int x:new int[]{a,32-a-edge}){
                box("cobalt",1,x,3,z+2,edge,1,end-z);
                box("lip",0,x,4,z+2,edge,1,end-z);
            }
            z=end;
        }
    }
    private void base(double rice,double liquid,int roux){
        porcelain();
        if(liquid>0){
            token="main";
            int width=rice>0?15:26;
            oval("curry",roux,3,3,6,width,1,20,2);
            box("curry",roux,7,3,5,width-8,1,1);
            box("curry",roux,7,3,26,width-8,1,1);
        }
        if(rice>0){
            token="rice";
            int h=clamp((int)round(rice/55),1,6),x=liquid>0?18:10;
            oval("rice",2,x,3,6,11,h,20,2);
            oval("rice",2,x-1,3+h,8,11,2,16,2);
            oval("rice",2,x,5+h,10,9,1,12,2);
            for(int[] p:new int[][]{{2,13},{4,16},{6,14},{3,19}})box("grain",2,x+p[0],6+h,p[1],2,1,1);
        }
    }
    private void fixed(){
        base(170,200,3);
        oval("beef",4,6,4,8,6,3,4,1);
        oval("beef",4,11,4,18,5,3,5,1);
        oval("potato",8,4,4,14,5,3,5,1);
        oval("potato",8,12,4,12,4,3,4,1);
        box("carrot",7,13,4,7,3,2,4);
        box("carrot",7,6,4,21,4,2,3);
        box("onion",11,9,4,15,3,1,2);
        box("pea",9,10,4,13,1,1,1);
        box("pea",9,5,4,12,1,1,1);
        box("pea",9,9,4,19,1,1,1);
        box("pickle",10,15,4,23,2,2,2);
        box("pickle",10,16,4,21,2,1,2);
    }
    record Piece(int w,int h,int d){}
    static Piece piece(CookingEngine.Part p,int tile){
        double scale=cbrt(p.massMg()/500.0)*(1-.22*p.breakdown());
        int w=clamp((int)round(scale),1,6),d=w,h=clamp((int)round(p.mm()/5),1,4);
        switch(p.cut()){
            case "slice" -> {w=min(6,w+1);if(p.inputs().contains("jp06214"))d=w=max(4,w);h=1;}
            case "dice" -> h=min(w,h);
            case "julienne" -> {w=1;d=min(8,d+4);h=1;}
            case "mince" -> {w=d=min(2,w);h=1;}
            case "grate" -> {w=1;d=min(3,d);h=1;}
            case "roll" -> {d=min(6,d+1);if(p.token().hashCode()%2==0){int t=w;w=d;d=t;}}
            case "wedge" -> d=min(6,d+1);
        }
        if(tile==9||tile==10){w=d=min(2,w);h=1;}
        return new Piece(w,h,d);
    }
    void cutPiece(CookingEngine.Part p,int tile,int bx,int by,int bz,Piece size){
        int w=size.w,h=size.h,d=size.d;
        String label=p.inputs().getFirst()+"_"+p.token()+"_"+p.cut();
        if(p.cut().equals("roll") && min(w,d)>=3){
            box(label,tile,bx,by,bz,w-1,h,d);
            box(label,tile,bx+w-1,by,bz+1,1,max(1,h-1),d-1);
        }else if(p.cut().equals("wedge") && min(w,h)>=2){
            int split=w/2;
            box(label,tile,bx,by,bz,split,h,d);
            box(label,tile,bx+split,by,bz,w-split,max(1,h/2),d);
        }else if(min(w,d)>=4&&!p.cut().equals("dice"))oval(label,tile,bx,by,bz,w,h,d,1);
        else box(label,tile,bx,by,bz,w,h,d);
    }
    private void live(CookingEngine.Snapshot frame){
        double rice=0,liquid=0;
        int sauce=3;
        var solids=new ArrayList<CookingEngine.Part>();
        for(var p:frame.parts()){
            if(p.main()){liquid+=p.massMg()/1000.; if(p.waterMg()<.6*p.massMg())sauce=15;}
            else if(p.inputs().contains("rice")){
                rice+=p.massMg()/1000.;
            }
            else solids.add(p);
        }
        base(rice,liquid,sauce);
        int maxX=rice>0?17:27;
        if(liquid==0 && rice>0 && !solids.isEmpty())
            throw new IllegalArgumentException("Curry with toppings needs a liquid base");
        int[][] level=new int[32][32];
        for(var col:level)Arrays.fill(col,liquid>0?4:3);
        solids.sort(Comparator.comparingLong(CookingEngine.Part::massMg).reversed());
        for(var p:solids){
            token=p.token();
            String key=p.inputs().getFirst();
            if(!tiles.containsKey(key))throw new IllegalArgumentException("No curry texture for "+key);
            int tile=tiles.get(key);
            if(p.brown()>=65)tile=6;
            else if(p.brown()>=7 && (tile==4||tile==12||tile==13))tile=5;
            var size=piece(p,tile);
            int w=size.w,h=size.h,d=size.d;
            // Prefer the lowest free site nearest the piece's pan position, then stack.
            int bx=0,bz=0,by=0;double best=Double.POSITIVE_INFINITY;
            int seed=p.token().hashCode();
            double tx=tile==10?maxX-w:4+(maxX-w-4)*(.5+.32*p.x()+.18*sin(seed*17.));
            double tz=tile==10?24-d:7+(18-d)*(.5+.3*p.y()+.2*cos(seed*3.7));
            // On a bare plate spread small pieces out so their silhouettes stay readable.
            if(liquid==0){
                tx=4+(maxX-w-4)*(.5+.46*sin(seed*2.4));
                tz=7+(18-d)*(.5+.46*cos(seed*1.7));
            }
            for(int x=4;x+w<=maxX;x++)for(int z=7;z+d<=25;z++){
                int y=0;for(int i=x;i<x+w;i++)for(int j=z;j<z+d;j++)y=max(y,level[i][j]);
                double cost=y*1000+pow(x-tx,2)+pow(z-tz,2);
                if(liquid==0){
                    for(int i=x-1;i<=x+w;i++)for(int j=z-1;j<=z+d;j++)
                        if(level[i][j]>3)cost+=100;
                }
                if(cost<best){best=cost;bx=x;bz=z;by=y;}
            }
            if(by+h>32)throw new IllegalArgumentException("Plate full; portion into another serving");
            for(int i=bx;i<bx+w;i++)Arrays.fill(level[i],bz,bz+d,by+h);
            cutPiece(p,tile,bx,by,bz,size);
        }
    }
    enum Kind { CURRY,BURGER,RAMEN,PLATE }
    private static Kind kind(CookingEngine.Snapshot s){
        if(s.parts().stream().anyMatch(Ramen54::noodle))return Kind.RAMEN;
        if(s.parts().stream().anyMatch(Burger54::bun))return Kind.BURGER;
        return Kind.CURRY;
    }
    static CurryModel draw(CookingEngine.Snapshot frame,Kind kind){
        var m=new CurryModel();
        switch(kind){
            case RAMEN -> Ramen54.draw(m,frame);
            case BURGER -> Burger54.draw(m,frame);
            case CURRY -> m.live(frame);
            case PLATE -> m.porcelain();
        }
        return m;
    }
    public static byte[] atlas()throws IOException{
        try(var stream=CurryModel.class.getResourceAsStream("/cooking/serving.png")){
            if(stream==null)throw new FileNotFoundException("serving.png");
            return Surface512.atlas(stream.readAllBytes());
        }
    }
    /** A separate fork owns the table. Transfers go to an inaccessible collection plate. */
    public static final class Meal {
        private CookingEngine.Session session;
        private final String tray;
        private final Kind kind;
        private final byte[] initial;
        // Old bites and transfers use voxel coordinates. Replay only their original prefix with old physics.
        private int legacyEvents,preAbsorptionEvents;
        private boolean legacy(){return actions.size()<legacyEvents;}
        private final List<String> actions=new ArrayList<>();
        // Resolve appliance-wide and spatial actions when they happen, not after later additions.
        private final List<String> techniques=new ArrayList<>();
        private CurryModel model;
        private final Map<String,Integer> cutSides=new HashMap<>();
        private Section5128.Stroke stroke;
        private int strokeRevision;
        Section5128.Stroke stroke(){return strokeRevision==actions.size()?stroke:null;}
        private final Map<String,Body525.Spring> springs=new HashMap<>();
        private Utensil533 held;
        private List<Block> mouthful=List.of();
        List<Block> mouthful(){return mouthful;}
        private String equipment="plate";
        private final EnumSet<Ware526> dirty=EnumSet.noneOf(Ware526.class);
        private int washes;
        Set<Ware526> dirtyWare(){return Collections.unmodifiableSet(dirty);}
        int washWaterMl(){return washes*100;}
        private boolean bladeAlongZ;
        private CurryModel accessorySource,accessoryView;
        private String spatulaToken;
        private String lifted,liftTool;
        private final BitSet ruptures=new BitSet();
        String lifted(){return lifted;}
        String gripped(){return surface.held;}
        private void lowerTools(){
            surface.held=null;spatulaToken=null;lifted=null;liftTool=null;accessorySource=null;
        }
        String equipment(){return equipment;}
        private CurryModel shown(){
            if(held!=null)return held.preview();
            if(equipment.equals("plate")&&surface.held==null&&spatulaToken==null&&lifted==null)return model;
            if(accessorySource!=model){
                boolean occupied=lifted!=null||surface.held!=null||spatulaToken!=null;
                boolean idleHand=switch(equipment){case "sticks","tongs","spatula","ladle","whisk" -> true;default -> false;};
                accessoryView=equipment.equals("plate")||occupied&&idleHand?model:Tools539.show(model,equipment,bladeAlongZ,surface.vessel);
                if(lifted!=null)accessoryView=Tools539.handle(accessoryView,lifted,liftTool);
                else if(surface.held!=null)accessoryView=Tools539.lift(accessoryView,surface.held,false);
                else if(spatulaToken!=null)accessoryView=Tools539.lift(accessoryView,spatulaToken,true);
                accessorySource=model;
            }
            return accessoryView;
        }
        boolean holding(){return held!=null;}
        private Ware526 ware=Ware526.PLATE;
        boolean autoWare;
        public synchronized Ware526 ware(){return ware;}
        public synchronized List<Recognition527.Reading> readings(){
            return Recognition527.analyze(snapshot(),model.blocks,placements,forms,techniques);
        }
        private final Set<String> rice=new LinkedHashSet<>();

        private final Map<String,String> placements=new HashMap<>();
        private final Map<String,String> forms=new HashMap<>();
        private String effect="";
        public synchronized String effect(){return effect;}
        private final Plate512 surface=new Plate512();
        Age587.State age(String token){return surface.ages.getOrDefault(token,Age587.FRESH);}
        Season592.State season(String token){return surface.season.getOrDefault(token,Season592.FRESH);}
        public synchronized List<World514.Candidate> candidates(){
            return World514.rank(snapshot(),model.blocks,placements,forms,techniques);
        }
        public synchronized Dish53.Result dish(){
            var ranked=candidates();
            var base=identify(ranked,null);
            var result=base.kind().equals("unknown")?named(base,discover(base,ranked)):base;
            return result.name().equals("サンドイッチ")?specialize(result,readings()):result;
        }
        public synchronized Discovery519.Reading discovery(){
            var ranked=candidates();
            return discover(identify(ranked,null),ranked);
        }
        Discovery519.Reading discover(Dish53.Result base,List<World514.Candidate> ranked){
            return Discovery519.read(snapshot(),model.blocks,placements,forms,techniques,base,ranked);
        }
        static Dish53.Result named(Dish53.Result base,Discovery519.Reading reading){
            if(!base.kind().equals("unknown"))return base;
            return new Dish53.Result(reading.name(),base.country(),base.family(),base.kind(),base.stage(),base.score(),reading.reasons());
        }
        static Dish53.Result specialize(Dish53.Result dish,List<Recognition527.Reading> readings){
            if(dish.name().equals("サンドイッチ"))for(var r:readings)
                if(r.name().endsWith("サンド")&&r.name().startsWith("グリル"))
                    return new Dish53.Result(r.name(),dish.country(),dish.family(),dish.kind(),dish.stage(),dish.score(),dish.advice());
            return dish;
        }
        Dish53.Result identify(List<World514.Candidate> ranked,World514.Finish finish){
            var base=Identity59.identify(session,model.blocks,placements,forms,surface);
            if(ranked.isEmpty()||ranked.getFirst().confidence()<.65||base.name().equals("おにぎり"))return base;
            var top=ranked.getFirst();
            if(base.name().equals("海鮮丼")&&top.name().equals("丼"))return base;
            if(finish==null)finish=World514.finish(snapshot(),palate());
            String stage=base.name().equals("焼き肉")?base.stage():finish.stage();
            return new Dish53.Result(top.name(),top.country(),top.family(),"plated",stage,top.confidence(),List.of(top.reason()));
        }
        private Palate53.Result biteTaste;
        private Bite527 biteDetail;
        public synchronized Bite527 biteDetail(){return biteDetail;}
        private String biteKey;
        void credit(Diner520 diner){diner.eat(biteKey,biteTaste,biteTaste.freshness());}
        private Map<String,Double> preferences=Map.of();
        synchronized Map<String,Double> preferences(){return preferences;}
        public synchronized void preferences(Map<String,Double> values){
            Palate53.validatePreferences(values);
            preferences=Map.copyOf(values);
        }
        private Palate53.Result sample(Map<String,Double> portions,Map<String,Double> prefs){
            return session.plated(surface.sensory(snapshot(),model.blocks,forms,portions),portions,prefs);
        }
        public synchronized Palate53.Result palate(){return sample(Map.of(),preferences);}
        public synchronized Palate53.Result lastBite(){return biteTaste;}
        List<String> tokens(){return surface.spatial(shown()).blocks.stream().map(Block::token).toList();}
        public static Meal empty()throws Exception{
            var s=CookingEngine.open();
            s.use("dish","plate");
            return new Meal(s);
        }
        public Meal(CookingEngine.Session source)throws Exception{
            this(SessionNbt.write(source));
        }
        private Meal(byte[] data)throws IOException{
            initial=data;
            session=SessionNbt.read(data);
            var frame=session.snapshot();
            if(frame.activeMg()==0&&!"plate".equals(frame.station().device()))
                throw new IllegalArgumentException("Start plating on an empty plate");
            kind=frame.activeMg()==0?Kind.PLATE:kind(frame);
            model=draw(frame,kind);
            if(kind==Kind.CURRY)for(var part:frame.parts())
                if(!part.main()&&part.inputs().contains("rice"))rice.add(part.token());
            var names=new HashSet<String>();
            for(var v:frame.station().vessels())names.add(v.name());
            int n=0;
            while(names.contains("bite"+n))n++;
            tray="bite"+n;
            session.use(tray,"plate");
            session.use(frame.station().name());
        }
        public synchronized CookingEngine.Snapshot snapshot(){return session.snapshot();}
        public synchronized long revision(){return actions.size();}
        public synchronized List<Block> blocks(){return surface.display(shown().blocks);}
        synchronized List<String> geometryAudit(){return Audit553.inspect(model,actions,lifted,ruptures);}
        List<String> qualityActions(){return actions;}
        List<Block> qualityBlocks(){return model.blocks;}
        Plate512 qualitySurface(){return surface;}
        Map<String,Integer> cutSides(){return Collections.unmodifiableMap(cutSides);}
        long boiloverMg(){return session.boiloverMg();}
        public synchronized double[] nutrition(){return session.intake(tray);}
        public synchronized List<CookingEngine.Part> sources(){return session.parked(tray);}
        Texture521 palette(List<Block> blocks){
            return new Texture521(blocks,surface.faces,snapshot().parts(),forms,actions,session.variation(),surface.doughs,surface.phase);
        }
        public synchronized String render(byte[] atlas){
            var view=surface.spatial(shown());
            return view.project(atlas,palette(view.blocks),cutSides);
        }
        private void room(){
            Craft59.check(lifted==null,"持ち上げた食材を drop で移すか settle で置いてください");
            eventRoom();
        }
        private void eventRoom(){
            Craft59.check(held==null,"先に一口を食べるか皿に戻してください");
            if(actions.size()>=512)throw new IllegalStateException("meal event limit");
        }
        public synchronized void put(String action,String food,double grams,int x,int z)throws Exception{
            if(food==null||!CookingEngine.knownFood(food))throw new IllegalArgumentException("Unknown ingredient: "+food);
            place(action,null,food,grams,x,z,0,0);
        }
        /** Ladle an actual cooked portion out of a parked vessel, not a fresh ingredient. */
        public synchronized void take(String action,String vessel,String token,double grams,int x,int z)throws Exception{
            Craft59.check(vessel!=null,"Expected source vessel");
            place(action,vessel,token,grams,x,z,0,0);
        }
        private void place(String action,String vessel,String source,double grams,int x,int z,int height,int degrees)throws Exception{
            place(action,vessel,source,grams,x,z,height,degrees,null,null);
        }
        CookingEngine.Session sessionForTransfer(){return session;}
        static Meal unpack(String encoded){
            try{return load(Base64.getDecoder().decode(encoded));}
            catch(Exception e){throw new IllegalArgumentException("取り分けた食材の記録を読み込めません",e);}
        }
        private static final int MAX_PACKET=CookingEngine.Session.MAX_RECEIVE-50;
        synchronized String dispatch(String token,long mg)throws Exception{
            String packet=token+" "+mg+" "+Base64.getEncoder().encodeToString(save());
            Craft59.check(packet.length()<MAX_PACKET,"調理履歴が長すぎて取り分けられません");
            removePortion(token,mg);
            return packet;
        }
        static List<Block> parcelBlocks(String packet){
            var p=packet.split(" ",3);
            Craft59.check(p.length==3,"不正な取り分けデータ");
            var meal=unpack(p[2]);
            var part=meal.snapshot().parts().stream().filter(v->v.token().equals(p[0])).findFirst().orElseThrow();
            long mg=Long.parseLong(p[1]);
            Craft59.check(mg==part.massMg()||mg>=10&&mg<part.massMg(),"不正な取り分け量");
            if(mg==part.massMg())return meal.qualityBlocks().stream().filter(b->p[0].equals(b.token())).toList();
            var fractions=Map.of(p[0],mg/(double)part.massMg());
            var grid=new ServingGrid(meal.model,meal.kind);
            var cells=grid.removal(fractions);
            // Read the parcel before gravity fills the hole with a different topping.
            for(int i=cells.nextSetBit(0);i>=0;i=cells.nextSetBit(i+1))grid.food[i]=null;
            return meal.morsel(fractions,grid);
        }
        private void removePortion(String token,long mg){
            room();
            var part=snapshot().parts().stream().filter(p->p.token().equals(token)).findFirst()
                .orElseThrow(()->new IllegalArgumentException("取り分ける食材がありません"));
            Craft59.check(kind==Kind.PLATE&&(mg==part.massMg()||mg>=10&&mg<part.massMg()),"取り分ける量を確認してください");
            var grid=new ServingGrid(model,kind);
            grid.remove(Map.of(token,mg/(double)part.massMg()));
            var remainder=grid.model();
            String line="dispatch "+token+" "+mg;
            session.execute(line);
            if(snapshot().activeMg()==0){
                model=ware.empty();
                dirty.add(ware);
            }else model=remainder;
            if(mg==part.massMg()){
                placements.remove(token);forms.remove(token);cutSides.remove(token);
                surface.forget(token);surface.faces.remove(token);surface.heat.remove(token);
            }
            springs.remove(token);
            lowerTools();
            actions.add(line);
        }
        // A board can carry many cut pieces from the same dough. Replay that donor once,
        // not once per strand. Session.receive consumes a token, so never reuse it twice.
        static final class Pour {
            private String encoded;
            private Meal donor;
            private final Set<String> sent=new HashSet<>();
            private Meal read(String data,String token){
                if(!data.equals(encoded)||!sent.add(token)){
                    encoded=data;
                    donor=unpack(data);
                    sent.clear();
                    sent.add(token);
                }
                return donor;
            }
            void move(Meal source,Meal dest,String method,String token,long mg,int x,int z)throws Exception{
                move(source,dest,method,token,mg,x,z,0,0);
            }
            void move(Meal source,Meal dest,String method,String token,long mg,int x,int z,int impulse,int bearing)throws Exception{
                if(encoded==null)read(Base64.getEncoder().encodeToString(source.save()),token);
                else Craft59.check(sent.add(token),"同じ食材を二度移せません");
                String packet=token+" "+mg+" "+encoded;
                Craft59.check(packet.length()<MAX_PACKET,"調理履歴が長すぎて取り分けられません");
                source.removePortion(token,mg);
                dest.place(method,null,token,mg/1000.,x,z,impulse,bearing,packet,donor);
            }
        }
        synchronized void receive(String action,String packet,int x,int z)throws Exception{
            receive(action,packet,x,z,0);
        }
        synchronized void receive(String action,String packet,int x,int z,int quarterTurns)throws Exception{
            receive(action,packet,x,z,null,quarterTurns,0,0);
        }
        private void receive(String action,String packet,int x,int z,Pour pour,int quarterTurns,int impulse,int bearing)throws Exception{
            var p=packet.split(" ");
            Craft59.check(p.length==3&&packet.length()<MAX_PACKET,"取り分けの記録が壊れています");
            Craft59.check(quarterTurns>=-3&&quarterTurns<=3,"回転は±1〜3です");
            place(action,null,p[0],Long.parseLong(p[1])/1000.,x,z,impulse,bearing,packet,pour==null?unpack(p[2]):pour.read(p[2],p[0]),quarterTurns);
        }
        private void place(String action,String vessel,String source,double grams,int x,int z,int height,int degrees,String packet,Meal donor)throws Exception{
            place(action,vessel,source,grams,x,z,height,degrees,packet,donor,0);
        }
        private void place(String action,String vessel,String source,double grams,int x,int z,int height,int degrees,String packet,Meal donor,int quarterTurns)throws Exception{
            if(vessel!=null&&(vessel.equals(tray)||vessel.equals(snapshot().station().name())
                ||!vessel.matches("[A-Za-z][A-Za-z0-9_]{0,23}")||source==null||!source.matches("main|p[0-9]+")))
                throw new IllegalArgumentException("Expected source vessel and token");
            if(kind!=Kind.PLATE||action==null||!Set.of("scoop","pour","layer").contains(action))
                throw new IllegalArgumentException("Use scoop, pour or layer on a free plate");
            if(!Double.isFinite(grams)||grams<(packet==null?.01:.001)||grams>100000)throw new IllegalArgumentException("Invalid grams");
            ServingGrid.bounds(x,z,1);
            String residueNote="";
            room();
            String checkpoint=session.save();
            var before=snapshot();
            try{
                boolean intact=false;
                if(packet!=null){
                    Craft59.check(!dirty.contains(ware),"先に器を洗ってください");
                    Craft59.check(height==0||action.equals("pour")&&height>0&&height<=24&&degrees>=0&&degrees<360,"注ぐ勢いと方向を確認してください");
                    Craft59.check(checkpoint.length()+packet.length()+MAX_PACKET<CookingEngine.MAX_SAVE_BYTES,
                        "調理履歴がいっぱいです。別の器に移してください");
                    intact=action.equals("layer")&&donor.snapshot().parts().stream()
                        .anyMatch(p->p.token().equals(source)&&p.massMg()==round(grams*1000));
                    session.receive(packet,donor.session);
                }else if(vessel==null){
                    // Distinct portions, including two sauces of the same type, need independent tokens.
                    session.add(source,grams,20,1);
                }else{
                    var origin=session.use(vessel);
                    var part=origin.parts().stream().filter(p->p.token().equals(source)).findFirst()
                        .orElseThrow(()->new IllegalArgumentException("Missing source portion"));
                    if(height>0){
                        boolean liquid=Liquids511.liquid(part)&&(!Material58.role(part,"egg")||part.coreSet()<.82);
                        Craft59.check(liquid==action.equals("pour"),"液体は注ぎ、固形の食材は滑らせてください");
                    }
                    long mg=round(grams*1000);
                    if(mg>part.massMg())throw new IllegalArgumentException("Not enough food");
                    if(action.equals("pour")&&vessel!=null){
                        // A viscous film clings to the vessel walls; only the excess can pour out.
                        // The residue never erodes between pours and stays behind for scraping.
                        long movable=Flow517.pourableMg(part);
                        if(mg>movable){
                            if(movable<10)throw new IllegalArgumentException("器に付着した残りだけです。道具で掻き出してください");
                            residueNote=" · 器に付着残り "+(part.massMg()-movable)/1000.+" g・道具で掻き出せます";
                            mg=movable;
                        }
                    }
                    session.execute("weigh "+source+" "+before.station().name()+" "+mg/(double)part.massMg());
                    session.use(before.station().name());
                    if(part.main())session.execute("deposit");
                }
                var added=snapshot().parts().stream().filter(p->before.parts().stream().noneMatch(q->q.token().equals(p.token()))).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("Empty portion"));
                var target=autoWare?ware.fit(snapshot().activeMg(),x,z):ware;
                if(snapshot().activeMg()>target.capacityMl*1000L)
                    throw new IllegalArgumentException("器の容量を超えています。量を減らして取り分けてください");
                var next=target==ware?new CurryModel():target.empty();
                for(var b:model.blocks)if(!Noodles529.tool(b)&&(target==ware||b.token()!=null||b.name().equals("skewer")))next.blocks.add(b);
                if(target!=ware){
                    session.capacity(target.capacityMl);
                    for(var p:before.parts())if(Noodles529.broth(p)&&"pour".equals(placements.get(p.token())))
                        next=Noodles529.immerse(next,p,16,16,target);
                }
                var broth=packet!=null&&target.deep()&&Noodles529.handCut(added)?
                    before.parts().stream().filter(Noodles529::broth).findFirst().orElse(null):null;
                // Drippings have no ingredient ID. Keep their liquid material on
                // transfer instead of rebuilding each as a fresh mound of sauce.
                Block drip=donor!=null&&action.equals("pour")&&added.inputs().isEmpty()&&!legacy()
                    ?donor.model.blocks.stream().filter(b->source.equals(b.token())&&
                        (b.name().equals("juices")||b.name().equals("condensate"))).findFirst().orElse(null):null;
                if(drip!=null){
                    var job=new Craft59(next,session,new String[]{"trickle",added.token()});
                    job.ware=target;
                    Material58.poolAt(job,new Block(drip.name(),drip.tile(),0,0,0,1,1,1,added.token()),added.massMg(),x,z);
                    next=job.grid.model();
                }
                else if(broth!=null)next=Noodles529.submerge(next,added,broth,x,z,target,session.variation(),legacy());
                else if(intact)Plating.relocate(next,donor.model,source,added.token(),x,z,target,quarterTurns);
                else Plating.put(next,action,added,x,z,target,before.parts(),session.variation(),legacy());
                if(!intact&&Noodles529.noodle(added)&&added.cut().equals("none")){
                    var job=new Craft59(next,session,new String[]{"noodle",added.token(),"tangle","3"});
                    job.legacy=legacy();
                    job.ware=target;
                    next=job.run();
                    for(var b:model.blocks)if(b.token()!=null&&x>=b.x()&&x<b.x()+b.w()&&z>=b.z()&&z<b.z()+b.d()){
                        var soup=before.parts().stream().filter(q->q.token().equals(b.token())&&Noodles529.broth(q)).findFirst();
                        if(soup.isPresent()){next=Noodles529.immerse(next,soup.get(),x,z,target);break;}
                    }
                }
                if(action.equals("pour")&&Noodles529.broth(added)&&(target.deep()||before.parts().stream().anyMatch(Noodles529::noodle)))
                    next=Noodles529.immerse(next,added,x,z,target);
                if(action.equals("layer")&&forms.containsValue("triangle")&&added.inputs().stream().anyMatch(k->CookingEngine.family(k).equals("seaweed"))){
                    Block top=null;
                    for(var b:model.blocks)if(b.token()!=null&&x>=b.x()&&x<b.x()+b.w()&&z>=b.z()&&z<b.z()+b.d()
                            &&(top==null||top.y()+top.h()<b.y()+b.h()))top=b;
                    if(top!=null&&"triangle".equals(forms.get(top.token())))
                        next=new Craft59(next,session,new String[]{"grip",added.token()}).foldSheet(top.token());
                }
                String landing="";
                if(height>0){
                    String id=added.token();
                    if(action.equals("pour")){
                        var job=new Craft59(next,session,new String[]{"trickle",id});
                        job.ware=target;
                        if(donor!=null){
                            Craft59.check(Liquids511.liquid(added),"液体を選んでください");
                            job.phase.receive(donor.surface.phase,source,id);
                        }
                        Stream570.run(job,id,height,degrees);
                        next=job.grid.model();
                        landing="注いだ";
                    }else{
                        double distance=sqrt(height)*(1-Matter554.of(added).friction())*1.6;
                        int tx=x+(int)round(cos(toRadians(degrees))*distance);
                        int tz=z+(int)round(sin(toRadians(degrees))*distance);
                        var job=new Craft59(next,session,new String[]{"drop",id,""+tx,""+tz,""+height});
                        job.ware=target;
                        next=job.run();
                        landing="滑らせた · "+job.effect;
                    }
                }
                String absorption="";
                if(action.equals("pour")&&added.waterMg()>0&&Liquids511.liquid(added)){
                    absorption=Flow517.absorb(next,added,before.parts(),session);
                    String powder=Powder5214.absorb(next,added,before.parts(),session,legacy());
                    if(!powder.isEmpty())absorption=absorption.isEmpty()?powder:absorption+" · "+powder;
                }
                next=ServingGrid.land(next);
                if(!action.equals("pour")&&!before.parts().isEmpty())
                    next=Load5124.apply(next,snapshot().parts(),added.token(),target);
                target.checkFit(next);
                ware=target;
                model=next;
                if(vessel==null||!added.token().equals(source)){
                    surface.forget(added.token());
                    if(vessel!=null)surface.inherit(source,added.token());
                }
                placements.put(added.token(),action);
                lowerTools();
                effect=(height==0?absorption:(vessel==null?"":vessel+" から ")+grams+" g "+landing+(absorption.isEmpty()?"":" · "+absorption))+residueNote;
                String prefix=height>0?"transfer "+(action.equals("pour")?"pour":"slide")+" "+vessel:
                        vessel==null?action:"take "+action+" "+vessel;
                if(donor!=null){
                    String id=added.token();
                    surface.receive(donor.surface,source,id);
                    if(donor.forms.containsKey(source))forms.put(id,donor.forms.get(source));
                    if(quarterTurns!=0)surface.turn(List.of(id),false,quarterTurns);
                    if(donor.cutSides.containsKey(source))cutSides.put(id,ServingGrid.orient(donor.cutSides.get(source),false,quarterTurns));
                    actions.add("receive "+action+" "+x+" "+z+" "+packet+(height>0?" "+height+" "+degrees:quarterTurns==0?"":" "+quarterTurns));
                }else actions.add(prefix+" "+source+" "+grams+" "+x+" "+z+(height>0?" "+height+" "+degrees:""));
            }catch(RuntimeException|AssertionError ex){
                session=CookingEngine.load(checkpoint);
                throw ex;
            }
        }
        public synchronized void mix(int x,int z,int r){
            if(kind!=Kind.CURRY&&kind!=Kind.PLATE)throw new IllegalArgumentException("Mix on a plate only");
            room();
            var grid=new ServingGrid(model,kind);
            var mixed=new LinkedHashSet<String>();
            if(grid.mix(x,z,r,mixed)){
                techniques.add("stir "+String.join(",",mixed));
                model=grid.model();
                effect="";
                lowerTools();
                actions.add("mix "+x+" "+z+" "+r);
            }
        }
        public synchronized long swallow()throws Exception{
            Craft59.check(held!=null,"先に道具で一口を持ち上げてください");
            var serving=held;
            var grid=new ServingGrid(model,kind);
            var portions=grid.removeSelected(serving.selected());
            held=null;
            try{
                long mg=transfer(portions,grid,"swallow");
                mouthful=serving.morsel();
                effect=mg/1000.+" g 食べた";
                return mg;
            }catch(Exception ex){held=serving;throw ex;}
        }
        public synchronized long gnaw(int x,int z,int r)throws Exception{
            Craft59.check(kind!=Kind.RAMEN,"麺は箸で持ち上げてください");
            var grid=new ServingGrid(model,kind);
            return transfer(grid.scoop(x,z,r,true),grid,"gnaw "+x+" "+z+" "+r);
        }
        public synchronized long bite(int x,int z,int r)throws Exception{
            ServingGrid.bounds(x,z,r);
            if(kind==Kind.RAMEN){
                for(String part:List.of("noodles","soup","all")){
                    long mg=eat(part,15);
                    if(mg>0)return mg;
                }
                return 0;
            }
            var grid=new ServingGrid(model,kind);
            var portions=grid.scoop(x,z,r);
            return transfer(portions,grid,"bite "+x+" "+z+" "+r);
        }
        private boolean matches(CookingEngine.Part p,String selector){
            return switch(selector){
                case "meat" -> !p.main()&&p.inputs().stream().anyMatch(CookingEngine::meat);
                case "noodles" -> Noodles529.noodle(p);
                case "soup" -> p.main()||"pour".equals(placements.get(p.token()));
                case "all" -> true;
                default -> p.token().equals(selector)||p.inputs().contains(selector);
            };
        }
        private CookingEngine.Part strand(String id){
            var p=snapshot().parts().stream().filter(q->q.token().equals(id)).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("麺を選んでください"));
            Craft59.check(Noodles529.noodle(p)||"noodle".equals(forms.get(id)),"麺を選んでください");
            return p;
        }
        public synchronized long slurp(String id,double grams)throws Exception{
            var p=strand(id);
            Craft59.check(Double.isFinite(grams)&&grams>=.01&&grams<=100000,"すする量を g で指定してください");
            double fraction=min(1,round(grams*1000)/(double)p.massMg());
            var grid=kind==Kind.RAMEN||fraction<1?null:new ServingGrid(model,kind);
            var amounts=Map.of(id,fraction);
            if(grid!=null)grid.remove(amounts);
            return transfer(amounts,grid,"slurp "+id+" "+grams);
        }
        public synchronized long eat(String selector,double grams)throws Exception{
            if(selector==null||!selector.matches("[A-Za-z0-9_]{1,48}")||!Double.isFinite(grams)||grams<.01||grams>100000)
                throw new IllegalArgumentException("Expected food or token and grams 0.01..100000");
            if(!Set.of("meat","noodles","soup","rice","all","main").contains(selector)
                    && !selector.matches("p[0-9]+")&&!CookingEngine.knownFood(selector))
                throw new IllegalArgumentException("Unknown food: "+selector);
            var portions=new LinkedHashMap<String,Double>();
            long need=round(grams*1000),riceTotal=0,taken=0;
            var parts=snapshot().parts();
            boolean primary=CookingEngine.knownFood(selector)&&parts.stream().anyMatch(p->!p.inputs().isEmpty()&&p.inputs().getFirst().equals(selector));
            for(var p:parts){
                if(rice.contains(p.token()))riceTotal+=p.massMg();
                if(!matches(p,selector)||need==0)continue;
                if(primary&&(p.inputs().isEmpty()||!p.inputs().getFirst().equals(selector)))continue;
                long mg=min(need,p.massMg());
                if(rice.contains(p.token()))taken+=mg;
                else portions.put(p.token(),mg/(double)p.massMg());
                need-=mg;
            }
            if(taken>0)portions.put("rice",taken/(double)riceTotal);
            if(portions.isEmpty())return 0;
            if(model.grip!=null&&portions.size()==1&&portions.containsKey(model.grip.id()))
                return slurp(model.grip.id(),grams);
            var grid=kind==Kind.RAMEN?null:new ServingGrid(model,kind);
            if(grid!=null)grid.remove(portions);
            return transfer(portions,grid,"eat "+selector+" "+grams);
        }
        private long transfer(Map<String,Double> portions,ServingGrid grid,String action)throws Exception{
            if(portions.isEmpty())return 0;
            room();
            var original=snapshot();
            long before=original.activeMg();
            var fractions=new LinkedHashMap<String,Double>();
            for(var p:original.parts()){
                Double f=portions.get(rice.contains(p.token())?"rice":p.token());
                if(f!=null)fractions.put(p.token(),f);
            }
            var tasted=sample(fractions,preferences);
            var detail=Bite527.sample(snapshot(),model.blocks,fractions,tasted,action.equals("swallow")?actions.getLast():action);
            var morsel=action.equals("swallow")?List.<Block>of():morsel(portions,grid);
            var ingredients=new TreeSet<String>();
            for(var p:snapshot().parts())if(fractions.containsKey(p.token()))
                for(String key:p.inputs())ingredients.add(CookingEngine.role(key));
            Noodles529.Grip hold=null;
            if(action.startsWith("slurp ")){
                String id=fractions.keySet().iterator().next();
                if(fractions.get(id)<1)hold=model.grip!=null&&model.grip.id().equals(id)?model.grip:
                        Noodles529.grip(model,strand(id),new String[]{"lift",id,"10"});
            }
            String checkpoint=session.save();
            try{
                if(action.startsWith("eat ")||action.startsWith("slurp "))
                    fractions.forEach((token,f)->session.execute("weigh "+token+" "+tray+" "+f));
                else fractions.forEach((token,f)->session.portion(token,tray,f));
                if(snapshot().activeMg()==0){
                    model=kind==Kind.PLATE||kind==Kind.CURRY?ware.empty():draw(snapshot(),kind);
                    dirty.add(ware);
                }else if(hold!=null)model=Noodles529.hold(model,kind,strand(hold.id()),hold,session.variation(),ware,legacy());
                else{
                    if(kind==Kind.PLATE&&grid!=null){
                        var liquids=new HashSet<String>();
                        for(var p:original.parts())if(Liquids511.liquid(p)&&!Noodles529.broth(p))liquids.add(p.token());
                        grid.residue(model.blocks,liquids);
                        if(action.startsWith("bite ")||action.startsWith("gnaw "))grid.crumbs(model.blocks,original.parts());
                    }
                    if(grid!=null&&ware.deep())for(var p:snapshot().parts())
                        if(Noodles529.broth(p)&&"pour".equals(placements.get(p.token()))){
                            // A physical scoop already removed exact cells. Re-pouring by mass
                            // would round the remainder back up to a full layer.
                            Bath576.refill(grid.food,ware,p.token());
                        }
                    model=grid==null?draw(snapshot(),kind):grid.model();
                }
            }catch(RuntimeException ex){
                session=CookingEngine.load(checkpoint);
                throw ex;
            }
            effect=action.startsWith("slurp ")?(before-snapshot().activeMg())/1000.+" g すすった":"";
            fractions.keySet().forEach(springs::remove);
            biteTaste=tasted;
            biteDetail=detail;
            mouthful=morsel;
            biteKey=Integer.toUnsignedString(ingredients.hashCode(),36);
            lowerTools();
            actions.add(action);
            return before-snapshot().activeMg();
        }
        // Before gravity closes the hole, sample the removed cells. Slurping redraws
        // strands by weight rather than deleting cells, so take the strand itself.
        private List<Block> morsel(Map<String,Double> portions,ServingGrid grid){
            var result=new ArrayList<Block>();
            for(var b:model.blocks){
                if(b.token()==null||!portions.containsKey(b.token()))continue;
                if(grid==null)result.add(b);
                else for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++){
                    int row=y*1024+z*32;
                    for(int x=b.x();x<b.x()+b.w();){
                        if(grid.food[row+x]!=null){x++;continue;}
                        int start=x++;
                        while(x<b.x()+b.w()&&grid.food[row+x]==null)x++;
                        result.add(new Block(b.name(),b.tile(),start,y,z,x-start,1,1,b.token(),b.loose()));
                        if(result.size()==256)return result;
                    }
                }
                if(result.size()==256)break;
            }
            return result;
        }
        public synchronized void shape(String command){
            if(command==null||command.length()>512)throw new IllegalArgumentException("Invalid shape command");
            String[] original=command.strip().split("\\s+");
            if(command.strip().equals("return")){
                Craft59.check(held!=null,"持ち上げた一口がありません");
                held=null;actions.add("return");effect="皿に戻した";return;
            }
            String[] words=surface.command(original);
            String expanded=null;
            String verb=words[0];
            if(lifted!=null&&(verb.equals("settle")||verb.equals("drop")&&words.length>1&&words[1].equals(lifted)))eventRoom();
            else room();
            if(Set.of("spoon","pierce","pluck").contains(verb)){
                boolean grip=!verb.equals("spoon")&&words[words.length-1].equals("grip");
                int fields=words.length-(grip?1:0);
                Craft59.check(kind==Kind.PLATE&&(fields==4||fields==5),"自由皿で pluck / spoon / pierce X Z 半径 [高さ] [grip]");
                Craft59.check(actions.size()<511,"meal event limit");
                held=Utensil533.pick(model,ware,snapshot().parts(),verb,Integer.parseInt(words[1]),Integer.parseInt(words[2]),Integer.parseInt(words[3]),
                        fields==5?Integer.parseInt(words[4]):31,grip);
                effect=switch(verb){case "pluck"->"箸でつまんだ";case "pierce"->"フォークで刺した";default->"スプーンですくった";};
                lowerTools();
                actions.add(command.strip());return;
            }
            if(verb.equals("lift")||verb.equals("twirl")){
                Craft59.check(words.length>=3,"麺と高さまたは巻き数を指定してください");
                var p=strand(words[1]);var grip=Noodles529.grip(model,p,words);
                model=Noodles529.hold(model,kind,p,grip,session.variation(),ware,legacy());
                forms.put(p.token(),"noodle");
                effect=grip.turns()>0?"フォークで巻いた · "+grip.turns()+"回":(grip.tool().equals("fork")?"フォーク":"箸")+"で持ち上げた";
            }else if(kind!=Kind.PLATE)throw new IllegalArgumentException("Shape food on a free plate");
            else if(verb.equals("equip")&&words.length==2){
                Craft59.check(Set.of("plate","pot","pan","knife","board","sieve","oven","sticks","ladle","spatula","tongs","whisk").contains(words[1]),"調理器具を選んでください");
                equipment=words[1];accessorySource=accessoryView=null;effect="表示器具を変更しました";
            }
            else if(verb.equals("washware")&&words.length==2){
                var target=Ware526.valueOf(words[1].toUpperCase(Locale.ROOT));
                Craft59.check(dirty.contains(target),"使用済みの器を選んでください");
                Craft59.check(target!=ware||snapshot().activeMg()==0,"中身を移すか食べ終えてから洗ってください");
                session.tick(200);
                dirty.remove(target);washes++;
                if(target==ware)model=ware.empty();
                effect="洗浄済み · 流水 100 ml / 10秒";
            }
            else if(verb.equals("replate")&&words.length==2){
                Craft59.check(snapshot().activeMg()>0&&model.grip==null,"食材を下ろしてから移してください");
                boolean automatic=words[1].equalsIgnoreCase("auto");
                var target=automatic?Ware526.choose(model,snapshot()):Ware526.valueOf(words[1].toUpperCase(Locale.ROOT));
                Craft59.check(snapshot().activeMg()<=target.capacityMl*1000L,"移し先の容量を超えています");
                Craft59.check(target==ware||!dirty.contains(target),"使用済みの移し先を洗ってください");
                var next=target.empty();
                for(var b:model.blocks)if(b.token()!=null||b.name().equals("skewer")){
                    for(int z=b.z();z<b.z()+b.d();z++)
                        Craft59.check(target.contains(b.x(),z)&&target.contains(b.x()+b.w()-1,z),"移し先の縁に重なります");
                    next.blocks.add(b);
                }
                session.capacity(target.capacityMl);
                if(target!=ware)dirty.add(ware);
                model=next;ware=target;autoWare=automatic&&target.radius>0;
                equipment="plate";
                effect="形を保って移し替えた · "+target.capacityMl+" ml";
            }
            else if(verb.equals("ware")&&words.length==2){
                Craft59.check(snapshot().activeMg()==0,"空の器で変更してください");
                boolean automatic=words[1].equalsIgnoreCase("auto");
                var next=automatic?Ware526.SAUCER:Ware526.valueOf(words[1].toUpperCase(Locale.ROOT));
                session.capacity(next.capacityMl);
                model=next.empty();ware=next;autoWare=automatic;
                equipment="plate";
                effect="容量 "+ware.capacityMl+" ml · 深さ "+ware.depth;
            }else if(verb.equals("settle")&&words.length==1){
                var grid=new ServingGrid(model,kind);
                if(model.grip!=null)grid.foldStrands(ware,model.grip);
                model=grid.model();
                effect="重力で落ち着かせた";
            }else if(verb.equals("variant")&&words.length==2){
                Craft59.check(actions.isEmpty(),"形の種は最初に指定してください");
                session.execute("variant "+words[1]);
                effect="形の種: "+session.variation();
            }else if(verb.equals("grab")){
                Craft59.check(words.length==2&&model.blocks.stream().anyMatch(b->words[1].equals(b.token())),"Expected one existing token");
                Craft59.check(surface.held==null,"先にトングを離してください");
                lowerTools();surface.held=words[1];effect="トングで掴んだ: "+words[1];
            }else if(verb.equals("release")){
                Craft59.check(words.length==1&&surface.held!=null,"トングで掴んだ食材を選択してください");
                effect="トングを離して置いた: "+surface.held;lowerTools();
            }else if(verb.equals("smoke")){
                String checkpoint=session.save();
                try{
                    var smoked=Smoke5272.apply(model,session,words,surface,ware);
                    model=smoked.model();
                    effect=smoked.effect();
                }catch(RuntimeException|AssertionError e){
                    try{session=CookingEngine.load(checkpoint);}
                    catch(Exception restore){throw new IllegalStateException("Could not roll back plate",restore);}
                    throw e;
                }
            }else if(Craft59.VERBS.contains(verb)){
                var job=new Craft59(model,session,words);
                if(job.wholeHeat)expanded=String.join(",",job.ids);
                if(verb.equals("skewer"))job.initialForms=forms;
                job.legacy=legacy();
                job.preAbsorption=actions.size()<preAbsorptionEvents;
                job.ware=ware;
                if(verb.equals("layout")||verb.equals("work"))job.cutSides=new HashMap<>(cutSides);
                surface.prepare(job);
                if(verb.equals("shred")){
                    var face=surface.faces.get(job.ids.getFirst());
                    job.across=face!=null&&face.across();
                }
                if(verb.equals("relax"))job.spring=springs.get(job.ids.getFirst());
                if(verb.equals("residual")&&!surface.heat.containsKey(job.ids.getFirst()))
                    throw new IllegalArgumentException("焼いた肉を選んでください");
                boolean changesSession=switch(verb){
                    case "section","divide","hollow","bake","pan","knife","grate","rollingpin","ladle","sieve","whisk","rest","soak","grain","stir","noodle","proof","bloom","simmer","fry",
                        "mash","tear","grind","knead","melt","flow","drip","batter","steam","boil","stretch","pull","contact","reduce","pizza","cascade","adhere","relax","loosen",
                        "impact","detach","hydrate","dry","squeeze","breach","pool","residual","bond","press",
                        "shred","trickle","handle","drop","lean","bath","stackpress","unwrap","rewrap",
                        "prep","vessel","dough","phase","reheat","process","season","anatomy","carve","arrange","natural" -> true;
                    default -> false;
                };
                String checkpoint=changesSession?session.save():null;
                try{
                    var next=job.run();
                    ware.checkFit(next);
                    surface.changed(job,next);
                    if(job.stroke!=null){stroke=job.stroke;strokeRevision=actions.size()+1;}
                    for(String id:job.pooled){
                        placements.remove(id);forms.remove(id);cutSides.remove(id);springs.remove(id);
                        surface.forget(id);surface.faces.remove(id);surface.heat.remove(id);
                    }
                    if(verb.equals("vessel")&&(ware.pan()||ware.metalPot()))
                        equipment=ware.pan()?"pan":"pot";
                    if(job.cutSides!=null)cutSides.putAll(job.cutSides);
                    if(verb.equals("process"))for(String token:job.ids){
                        forms.remove(token);cutSides.remove(token);
                        if(!token.equals(job.ids.getFirst()))placements.remove(token);
                    }
                    if(verb.equals("carve")){
                        for(String id:job.ids)cutSides.put(id,60);
                        for(String id:job.children.keySet())cutSides.put(id,60);
                    }else if((verb.equals("knife")||verb.equals("divide"))&&!job.children.isEmpty()){
                        String axis=job.cutAxis;
                        if(verb.equals("knife"))bladeAlongZ=axis.equals("x");
                        int positive=axis.equals("x")?16:axis.equals("z")?8:60,negative=axis.equals("x")?32:axis.equals("z")?4:60;
                        for(String id:job.ids){
                            String prior=id;
                            for(var e:job.children.entrySet())if(e.getValue().equals(id)){
                                cutSides.merge(prior,positive,(a,b)->a|b);prior=e.getKey();cutSides.put(prior,negative);
                            }
                        }
                    }
                    for(var e:job.children.entrySet()){
                        placements.put(e.getKey(),placements.getOrDefault(e.getValue(),"pour"));
                        if(forms.containsKey(e.getValue()))forms.put(e.getKey(),forms.get(e.getValue()));
                    }
                    if(!Set.of("divide","bake","pan","grain","soak","shed","ladle","sieve","bloom","simmer","fry","board","boil","steam","drip","batter","contact","reduce","balance","cascade","adhere","relax","hydrate","dry","detach","squeeze","breach","pool","residual","bond","trickle","handle","drop","lean","bath","stackpress","lot","prep","vessel","dough","phase","reheat","anatomy","season","process","carve","arrange","layout","work","top","heap","section","natural").contains(verb)){
                        String form=verb.equals("grip")?(job.args.length==0?"oval":job.args[0]):verb;
                        for(String id:job.ids){
                            if(verb.equals("unwrap"))forms.remove(id);
                            else forms.put(id,verb.equals("rewrap")?"wrap":form);
                        }
                    }
                    if(verb.equals("squeeze")||verb.equals("lean")||verb.equals("stackpress"))springs.clear();
                    else for(String id:job.ids)springs.remove(id);
                    if(job.spring!=null&&job.children.isEmpty())springs.put(job.ids.getFirst(),job.spring);
                    effect=job.effect;
                    model=next;
                    if(verb.equals("handle")){
                        lowerTools();lifted=job.liftToken;liftTool=job.liftTool;
                        if(job.ruptured)ruptures.set(actions.size());
                    }
                }catch(RuntimeException|AssertionError e){
                    if(checkpoint!=null)try{session=CookingEngine.load(checkpoint);}
                    catch(Exception restore){throw new IllegalStateException("Could not roll back plate",restore);}
                    throw e;
                }
            }else{
                boolean toss=verb.equals("toss"),weighted=toss&&words.length==3;
                CurryModel next;
                if(toss){
                    Craft59.check(words.length==2||words.length==3,"pan TOKEN toss [1..100]");
                    next=weighted?surface.toss(model,session,words):
                        PlateOps.apply(PlateOps.apply(model,new String[]{"flip",words[1]}),new String[]{"turn",words[1],"1"});
                }else next=PlateOps.apply(model,words);
                StringBuilder message=new StringBuilder();
                boolean enclosing=Set.of("wrap","fold","roll","stuff").contains(verb);
                if(enclosing&&!verb.equals("fold"))next=Material58.leak(next,session,words,message);
                ware.checkFit(next);
                boolean rotateMove=verb.equals("move")&&words.length==5&&Integer.parseInt(words[4])!=0;
                if(enclosing){
                    for(int i=1;i<words.length;i++)for(String token:words[i].split(","))forms.put(token,verb);
                }else if(verb.equals("flip")||verb.equals("turn")||toss||rotateMove){
                    int turns=weighted?surface.tossTurns:toss?1:verb.equals("turn")?Integer.parseInt(words[2]):rotateMove?Integer.parseInt(words[4]):0;
                    boolean flip=weighted?surface.tossFlipped:toss||verb.equals("flip");
                    var ids=Arrays.asList(words[1].split(","));
                    surface.turn(ids,flip,turns);
                    if(!cutSides.isEmpty())for(String id:ids)cutSides.computeIfPresent(id,(key,mask)->ServingGrid.orient(mask,flip,turns));
                }else if(next.blocks.equals(model.blocks))return;
                effect=weighted?surface.effect:toss?"振って返した":message.toString();
                model=next;
            }
            if(PlateOps.accepts(verb)&&!verb.equals("move")&&!verb.equals("turn"))
                for(int i=1;i<words.length;i++)for(String id:words[i].split(","))springs.remove(id);
            if(!original[0].equals("tongs")&&!verb.equals("handle"))lowerTools();
            if(original[0].equals("spatula")&&(verb.equals("flip")||verb.equals("peel"))){
                var field=surface.heat.get(words[1]);
                if(field!=null)field.release();
            }
            if(original[0].equals("spatula")&&verb.equals("flip")){
                spatulaToken=words[1];effect="フライ返しで裏返した: "+words[1];
            }
            accessorySource=null;
            String action=String.join(" ",original);
            actions.add(action);
            if(expanded!=null){
                original[1]=expanded;
                action=String.join(" ",original);
            }
            techniques.add(action);
        }
        public synchronized void apply(String line)throws Exception{apply(line,null);}
        private void apply(String line,Pour pour)throws Exception{
            String[] p=line.strip().split("\\s+");
            if(p[0].equals("lift")||p[0].equals("twirl")||p[0].equals("replate")||p[0].equals("ware")||p[0].equals("settle")||p[0].equals("variant")||p[0].equals("smoke")||PlateOps.accepts(p[0])||Craft59.VERBS.contains(p[0])||Plate512.tool(p[0]))shape(line);
            else if(Set.of("pluck","pierce","spoon","return","equip","washware").contains(p[0]))shape(line);
            else if(p[0].equals("carrytilt")){
                Craft59.check(p.length==3&&kind==Kind.PLATE&&model.grip==null,"carrytilt X Z");
                int x=Integer.parseInt(p[1]),z=Integer.parseInt(p[2]);
                Craft59.check(x>=-8&&x<=8&&z>=-8&&z<=8,"傾きは -8〜8 です");
                room();
                var next=Work5115.carry(model,ware,snapshot().parts(),surface.phase,x,z);
                ware.checkFit(next);
                model=next;
                lowerTools();
                effect=x==0&&z==0?"水平に戻した":"器を傾けた · "+x+","+z;
                actions.add("carrytilt "+x+" "+z);
            }
            else if(p[0].equals("harvest")&&(p.length==3||p.length==5)){
                var route=Supply594.direct(p[1]);
                Craft59.check(!dirty.contains(ware),"収穫物を置く前に器を洗ってください");
                double grams=Double.parseDouble(p[2]);
                int x=p.length==5?Integer.parseInt(p[3]):16,z=p.length==5?Integer.parseInt(p[4]):16;
                put(p[1].equals("water")?"pour":"layer",p[1],grams,x,z);
                actions.set(actions.size()-1,"harvest "+p[1]+" "+grams+" "+x+" "+z);
                effect=route.kind()+" · "+route.name()+" "+grams+" g";
            }
            else if(p[0].equals("dispatch")&&p.length==3)removePortion(p[1],Long.parseLong(p[2]));
            else if(p[0].equals("receive")&&p.length>=7&&p.length<=9)
                receive(p[1],p[4]+" "+p[5]+" "+p[6],Integer.parseInt(p[2]),Integer.parseInt(p[3]),pour,
                    p.length==8?Integer.parseInt(p[7]):0,p.length==9?Integer.parseInt(p[7]):0,p.length==9?Integer.parseInt(p[8]):0);
            else if(p[0].equals("swallow")&&p.length==1)swallow();
            else if(p[0].equals("slurp")&&p.length==3)slurp(p[1],Double.parseDouble(p[2]));
            else if(p.length==3&&p[0].equals("store")){
                room();
                int seconds=Integer.parseInt(p[2]);
                Craft59.check(seconds>0&&seconds<=604800,"保存は1秒〜7日です");
                String mode=switch(p[1]){
                    case "chill"->"冷蔵";case "freeze"->"冷凍";case "thaw"->"解凍";case "warm"->"保温";
                    case "room"->"常温";default->throw new IllegalArgumentException("store chill|freeze|thaw|warm|room SECONDS");
                };
                session.execute("store "+p[1]+" "+seconds);
                Curd5227.cool(model,session);
                surface.stored(snapshot(),seconds);
                for(var part:snapshot().parts())surface.ages.put(part.token(),Age587.update(age(part.token()),part,p[1],seconds));
                effect=mode+" · "+seconds+"秒"+Moisture5132.store(model,session,seconds);
                lowerTools();
                actions.add("store "+p[1]+" "+seconds);
                techniques.add(actions.getLast());
            }
            else if(p.length==9&&p[0].equals("transfer")){
                int height=Integer.parseInt(p[7]),degrees=Integer.parseInt(p[8]);
                Craft59.check(height>=1&&height<=24&&degrees>=0&&degrees<360,"高さは1〜24、向きは0〜359度です");
                Craft59.check(p[1].equals("pour")||p[1].equals("slide"),"transfer pour|slide VESSEL TOKEN GRAMS X Z HEIGHT DEGREES");
                place(p[1].equals("pour")?"pour":"layer",p[2],p[3],Double.parseDouble(p[4]),
                    Integer.parseInt(p[5]),Integer.parseInt(p[6]),height,degrees);
            }
            else if(p.length==7&&p[0].equals("take"))
                take(p[1],p[2],p[3],Double.parseDouble(p[4]),Integer.parseInt(p[5]),Integer.parseInt(p[6]));
            else if((p.length==3||p.length==5)&&Set.of("scoop","pour","layer").contains(p[0]))
                put(p[0],p[1],Double.parseDouble(p[2]),p.length==3?16:Integer.parseInt(p[3]),p.length==3?16:Integer.parseInt(p[4]));
            else if(p.length==3&&p[0].equals("eat"))eat(p[1],Double.parseDouble(p[2]));
            else if(p.length==4){
                int x=Integer.parseInt(p[1]),z=Integer.parseInt(p[2]),r=Integer.parseInt(p[3]);
                switch(p[0]){
                    case "bite" -> bite(x,z,r);
                    case "gnaw" -> gnaw(x,z,r);
                    case "mix" -> mix(x,z,r);
                    default -> throw new IllegalArgumentException("bad action");
                }
            }else throw new IllegalArgumentException("Expected bite/mix X Z R or eat SELECTOR GRAMS");
        }
        public synchronized byte[] save()throws IOException{
            var bytes=new ByteArrayOutputStream();
            var out=new DataOutputStream(bytes);
            out.writeInt(0x4d454154);
            out.writeInt(initial.length);
            out.write(initial);
            if(actions.size()>legacyEvents){
                boolean old=actions.size()<=preAbsorptionEvents;
                out.writeShort(old?5239:5279); // Outside the valid 0..512 range of unversioned logs.
                out.writeShort(legacyEvents);
                if(!old)out.writeShort(preAbsorptionEvents);
            }
            out.writeShort(actions.size());
            for(String action:actions)out.writeUTF(action);
            return bytes.toByteArray();
        }
        public static Meal load(byte[] data)throws Exception{return resume(data,null);}

        // Consumes a detached client buffer. Never pass a visible meal or reuse the buffer after an error.
        static Meal resume(byte[] data,Meal spare)throws Exception{
            var in=new DataInputStream(new ByteArrayInputStream(data));
            if(in.readInt()!=0x4d454154)throw new IOException("bad meal header");
            int len=in.readInt();
            if(len<1||len>4*1024*1024||len>in.available()-2)throw new IOException("bad session size");
            boolean reuse=spare!=null&&len==spare.initial.length&&Arrays.equals(data,8,8+len,spare.initial,0,len);
            if(reuse)in.skipNBytes(len);
            var meal=reuse?spare:new Meal(in.readNBytes(len));
            int legacy,preAbsorption;
            int count=in.readUnsignedShort();
            if(count==5239||count==5279){
                boolean old=count==5239;
                legacy=in.readUnsignedShort();
                int boundary=old?0:in.readUnsignedShort();
                count=in.readUnsignedShort();
                preAbsorption=old?count:boundary;
                if(legacy>=count||legacy>preAbsorption||!old&&boundary>=count)
                    throw new IOException("invalid meal event boundary");
            }else preAbsorption=legacy=count;
            if(count>512)throw new IOException("too many meal events");
            int start=meal.actions.size();
            if(reuse&&(start>count||meal.legacyEvents!=legacy||meal.preAbsorptionEvents!=preAbsorption))return load(data);
            meal.legacyEvents=legacy;
            meal.preAbsorptionEvents=preAbsorption;
            for(int i=0;i<start;i++)if(!meal.actions.get(i).equals(in.readUTF()))return load(data);
            Pour pour=null;
            for(int i=start;i<count;i++){
                String line=in.readUTF();
                // A consecutive transfer group shares a mutable donor during replay.
                if(i==start&&i>0&&line.startsWith("receive ")&&meal.actions.get(i-1).startsWith("receive "))return load(data);
                if(line.startsWith("receive ")){
                    if(pour==null)pour=new Pour();
                }else pour=null;
                meal.apply(line,pour);
                if(meal.revision()!=i+1||!meal.actions.get(i).equals(line))throw new IOException("invalid meal event");
            }
            if(in.available()!=0)throw new IOException("trailing data");
            return meal;
        }
    }
    public static String render(CookingEngine.Snapshot frame,byte[] atlas){
        if(frame.activeMg()==0)throw new IllegalArgumentException("Empty serving");
        return draw(frame,kind(frame)).project(atlas);
    }
    static Meal script(List<String> lines,boolean verbose)throws Exception{
        var s=CookingEngine.open();
        Meal meal=null;
        for(String raw:lines){
            String line=raw.split("#",2)[0].strip();
            if(line.isEmpty())continue;
            String op=line.split("\\s+",2)[0];
            if(line.equals("plate")&&meal==null){
                String plate="dish";
                var used=new HashSet<String>();
                for(var v:s.snapshot().station().vessels())used.add(v.name());
                for(int i=0;used.contains(plate);i++)plate="dish"+i;
                s.use(plate,"plate");
                meal=new Meal(s);
            }else if(meal!=null||Set.of("bite","eat","mix","scoop","pour","layer","take","transfer","lift","twirl","slurp").contains(op)){
                if(meal==null)meal=new Meal(s);
                meal.apply(line);
                if(verbose)System.out.println(line+" → "+meal.snapshot().activeMg()+" mg "+meal.effect());
            }else s.execute(line);
        }
        return meal==null?new Meal(s):meal;
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=2)throw new IllegalArgumentException("--fixed | SESSION.txt   OUTPUT.bbmodel");
        byte[] atlas=atlas();
        String json;
        if(args[0].equals("--fixed")){
            var model=new CurryModel();
            model.fixed();
            json=model.project(atlas);
        }
        else json=script(Files.readAllLines(Path.of(args[0])),true).render(atlas);
        Files.writeString(Path.of(args[1]),json,StandardOpenOption.CREATE_NEW);
    }
    private String project(byte[] atlas){return project(atlas,null,Map.of());}
    private String project(byte[] atlas,Texture521 textures,Map<String,Integer> cuts){
        cubes.clear();ids.clear();
        int[] masks=Display523.visibleFaces(blocks);
        // A planar cut exposes the end of the piece, not every stair-step in its outer skin.
        var bounds=new HashMap<String,int[]>();
        if(!cuts.isEmpty())for(var b:blocks)if(b.token!=null&&cuts.containsKey(b.token)){
            int[] box=bounds.computeIfAbsent(b.token,k->new int[]{32,32,0,0});
            box[0]=min(box[0],b.x);box[1]=min(box[1],b.z);
            box[2]=max(box[2],b.x+b.w);box[3]=max(box[3],b.z+b.d);
        }
        for(var b:blocks){
            int cut=b.token==null?0:cuts.getOrDefault(b.token,0);
            if(cut!=0&&cut!=60){
                int[] box=bounds.get(b.token);
                if(b.x!=box[0])cut&=~32;if(b.z!=box[1])cut&=~4;
                if(b.x+b.w!=box[2])cut&=~16;if(b.z+b.d!=box[3])cut&=~8;
            }
            emit(b,textures,masks[cubes.size()],cut);
        }
        var png=Base64.getEncoder().encodeToString(atlas);
        var extra=new StringBuilder();
        if(textures!=null)try{
            int i=0;
            for(byte[] page:textures.pages(atlas)){
                i++;
                extra.append(",{\"id\":\""+i+"\",\"name\":\"surface_"+i+".png\",\"width\":256,\"height\":256,\"uv_width\":16,\"uv_height\":16,\"internal\":true,\"source\":\"data:image/png;base64,")
                    .append(Base64.getEncoder().encodeToString(page)).append("\"}");
            }
        }catch(IOException ex){throw new UncheckedIOException(ex);}
        return """
            {"meta":{"format_version":"5.0","model_format":"java_block","box_uv":false},
             "name":"curry32","resolution":{"width":16,"height":16},
             "elements":[%s],"outliner":[%s],"textures":[{"id":"0","name":"serving.png","width":256,"height":256,"uv_width":16,"uv_height":16,"internal":true,"particle":true,"source":"data:image/png;base64,%s"}%s]}
            """.formatted(String.join(",",cubes),String.join(",",ids),png,extra);
    }
}
