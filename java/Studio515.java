package cooking.engine;

import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Local plate replay plus one shared live kitchen. */
final class Studio515 {
    private static final String HOST="127.0.0.1:8730";
    private static final int LIMIT=65536;
    private final byte[] atlas=CurryModel.atlas();
    private final Kitchen522 kitchen;
    private final byte[] catalog;
    private Studio515(Registry524 registry)throws Exception{
        kitchen=new Kitchen522(registry);
        var foods=new ArrayList<Map<String,String>>();
        for(var id:registry.foods())foods.add(Map.of("id",id,"name",id));
        for(var id:new TreeSet<>(CookingEngine.foodIds()))foods.add(Map.of("id",id,"name",Menu53.nameOf(id)));
        var devices=new ArrayList<>(List.of(Station435.DEVICES));devices.addAll(registry.devices());
        var methods=new HashMap<String,List<String>>();
        for(var d:Station435.DEVICES)methods.put(d,Arrays.stream(Device435.METHODS).filter(m->!m.equals("rest")&&Device435.supports(d,m)).toList());
        catalog=encode(Map.of("foods",foods,"devices",devices,"methods",methods));
    }
    static void start(Registry524 registry)throws Exception{
        var app=new Studio515(registry);
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",8730),16);
        server.createContext("/",app::handle);server.start();
        var clock=java.util.concurrent.Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().factory());
        clock.scheduleAtFixedRate(app.kitchen::pulse,1,1,java.util.concurrent.TimeUnit.SECONDS);
        System.out.println("台所  http://"+HOST+"/kitchen");
        System.out.println("3D実験場  http://"+HOST+"/");
    }
    private static void send(HttpExchange x,int status,String type,byte[] bytes)throws IOException{
        var h=x.getResponseHeaders();h.set("Content-Type",type+"; charset=utf-8");h.set("Cache-Control","no-store");
        h.set("X-Content-Type-Options","nosniff");h.set("X-Frame-Options","DENY");
        x.sendResponseHeaders(status,bytes.length);x.getResponseBody().write(bytes);
    }
    private static byte[] encode(Object value){
        var text=new StringBuilder();json(text,value);return text.toString().getBytes(UTF_8);
    }
    private void live(HttpExchange x,String path)throws IOException{
        String method=x.getRequestMethod(),query=x.getRequestURI().getRawQuery();
        String type="application/json";byte[] result;
        try{
            switch(method+" "+path){
                case "GET /kitchen/catalog" -> result=catalog;
                case "GET /kitchen/state" -> {
                    if(query!=null&&!query.matches("since=[0-9]+"))throw new IllegalArgumentException("invalid revision");
                    result=encode(kitchen.state(query==null?-1:Long.parseLong(query.substring(6))));
                }
                case "GET /kitchen/script" -> {type="text/plain";result=kitchen.script().getBytes(UTF_8);}
                case "GET /kitchen/save" -> {
                    x.getResponseHeaders().set("Content-Disposition","attachment; filename=kitchen.nbt");
                    type="application/octet-stream";result=kitchen.save();
                }
                case "POST /kitchen/action","POST /kitchen/load" -> {
                    boolean load=path.endsWith("/load");
                    int limit=load?4*1024*1024:1024;byte[] body=x.getRequestBody().readNBytes(limit+1);
                    if(body.length>limit){send(x,413,"text/plain","データが大きすぎます".getBytes(UTF_8));return;}
                    if(load){
                        if(query==null||!query.matches("revision=[0-9]+"))throw new IllegalArgumentException("invalid revision");
                        result=encode(kitchen.load(Long.parseLong(query.substring(9)),body));
                    }else{
                        var fields=new String(body,UTF_8).split(" ",4);
                        if(fields.length!=4)throw new IllegalArgumentException("PLAYER REV VESSEL COMMAND");
                        result=encode(kitchen.action(fields[0],Long.parseLong(fields[1]),fields[2],fields[3]));
                    }
                }
                default -> {send(x,404,"text/plain","Not found".getBytes(UTF_8));return;}
            }
        }catch(SharedKitchen.StaleRevisionException ex){
            send(x,409,"text/plain","台所が更新されました。残量を確認してもう一度操作してください。".getBytes(UTF_8));return;
        }catch(IllegalArgumentException|IOException ex){
            send(x,400,"text/plain",String.valueOf(ex.getMessage()).getBytes(UTF_8));return;
        }catch(Exception|AssertionError ex){
            ex.printStackTrace();send(x,500,"text/plain","調理操作に失敗しました".getBytes(UTF_8));return;
        }
        send(x,200,type,result);
    }
    private void handle(HttpExchange x)throws IOException{
        try(x){
            String path=x.getRequestURI().getPath(),origin=x.getRequestHeaders().getFirst("Origin");
            if(!HOST.equals(x.getRequestHeaders().getFirst("Host"))||origin!=null&&!origin.equals("http://"+HOST)){
                send(x,403,"text/plain","Local requests only".getBytes(UTF_8));return;
            }
            if(path.startsWith("/kitchen/")){live(x,path);return;}
            if(x.getRequestMethod().equals("GET")&&path.startsWith("/supply/")){
                send(x,200,"application/json",encode(Supply594.plan(path.substring(8))));
                return;
            }
            if(x.getRequestMethod().equals("GET")&&path.equals("/book")){
                send(x,200,"application/json",encode(Menu53.recipes().stream().map(r->Map.of(
                    "name",r.name(),"country",r.country(),"family",r.family(),"ingredients",Menu53.ingredients(r.script()),"script",r.script())).toList()));
                return;
            }
            if(path.equals("/scene")&&x.getRequestMethod().equals("POST")){
                byte[] body=x.getRequestBody().readNBytes(LIMIT+1);
                if(body.length>LIMIT){send(x,413,"text/plain","64 KiB 以下にしてください".getBytes(UTF_8));return;}
                String result;
                try{result=scene(new String(body,UTF_8),atlas);}
                catch(IllegalArgumentException|IllegalStateException ex){send(x,400,"text/plain",String.valueOf(ex.getMessage()).getBytes(UTF_8));return;}
                catch(Exception|AssertionError ex){ex.printStackTrace();send(x,500,"text/plain","計算に失敗しました。工程を確認してください。".getBytes(UTF_8));return;}
                send(x,200,"application/json",result.getBytes(UTF_8));return;
            }
            String file=switch(path){case "/"->"studio515.html";case "/kitchen"->"kitchen522.html";case "/kitchen522.js","/viewport515.js","/names.tsv","/world514.tsv","/world591.tsv","/presets588.tsv"->path.substring(1);default->null;};
            if(file==null||!x.getRequestMethod().equals("GET")){send(x,404,"text/plain","Not found".getBytes(UTF_8));return;}
            try(var in=Studio515.class.getResourceAsStream("/cooking/"+file)){
                send(x,200,file.endsWith("html")?"text/html":file.endsWith("js")?"text/javascript":"text/plain",in.readAllBytes());
            }
        }
    }
    static String scene(String request,byte[] atlas)throws Exception{
        var lines=request.lines().map(s->s.split("#",2)[0].strip()).filter(s->!s.isEmpty()).toList();
        int plate=lines.indexOf("plate");
        if(plate<0||lines.size()>132)throw new IllegalArgumentException("plate を含めて130行までです");
        var prefs=new LinkedHashMap<String,Double>();int start=0;
        if(lines.getFirst().startsWith("prefer ")){
            for(String word:lines.getFirst().substring(7).split(" +")){
                var pair=word.split("=",2);if(pair.length!=2||prefs.size()>=16)throw new IllegalArgumentException("好みは 味=0〜1 で指定してください");
                prefs.put(pair[0],Double.parseDouble(pair[1]));
            }
            start++;
        }
        var diner=lines.get(start).startsWith("diner ")?Diner520.load(lines.get(start++).substring(6)):new Diner520();
        if(lines.size()-start>130)throw new IllegalArgumentException("plate を含めて130行までです");
        CurryModel.Meal meal=null;double seconds=0,storage=0;
        for(int i=start;i<lines.size();i++){
            String line=lines.get(i);String[] w=line.split("\\s+");
            if(line.length()>512)throw new IllegalArgumentException("1行512文字までです");
            if(i<plate&&!Set.of("use","add","cook","slice","move","gear","lid","drain","flip","fiber","coat","rub","capacity","off","place","shape","knead","stock","coatfrom","assemble","bounded","tick","burn","portion","wait").contains(w[0]))
                throw new IllegalArgumentException("鍋の工程に使用できません: "+w[0]);
            int time=switch(w[0]){
                case "cook","soak","bake","bloom","simmer","fry","proof","rest","knead","rub","boil","steam","melt","flow","contact","reduce","cascade","adhere","relax","hydrate","dry","pool","breach","residual","bond"->2;
                case "trickle","bath","reheat"->2;
                case "vessel"->5;
                case "phase","season","process"->3;
                case "dough"->w.length>2&&w[2].equals("rise")?3:-1;
                case "pan"->w.length>2&&w[2].equals("sear")?3:-1;
                case "whisk"->3;
                case "stock"->1;
                default->-1;
            };
            if(i<plate&&w[0].equals("tick")&&w.length==2){
                seconds+=Integer.parseInt(w[1])/20.;
                if(seconds>7200)throw new IllegalArgumentException("合計7200秒までです");
            }
            if(i<plate&&w[0].equals("wait"))time=1;
            if(w[0].equals("washware")&&(seconds+=10)>7200)throw new IllegalArgumentException("作業時間は合計7200秒までです");
            if(w[0].equals("store")&&w.length==3){
                storage+=Integer.parseInt(w[2]);
                if(storage>604800)throw new IllegalArgumentException("保存は合計7日までです");
            }
            boolean standard=w[0].equals("process")&&w.length==3;
            if(standard||time>=0&&time<w.length){
                seconds+=standard?Process590.duration(w[2]):Double.parseDouble(w[time]);
                if(!Double.isFinite(seconds)||seconds>7200)throw new IllegalArgumentException("加熱・待機は合計7200秒までです");
            }
            try{
                if(i==plate){
                    meal=CurryModel.script(lines.subList(start,plate+1),false);meal.preferences(prefs);
                    diner.advance((int)meal.snapshot().clockSeconds());
                }
                if(i>plate){
                    double before=meal.snapshot().clockSeconds();
                    long rev=meal.revision();meal.apply(line);
                    if(meal.revision()==rev)throw new IllegalArgumentException("変化がありません。位置や対象を変えてください。");
                    if(meal.snapshot().parts().size()>128)throw new IllegalArgumentException("皿の上は128個までです");
                    diner.advance((int)(meal.snapshot().clockSeconds()-before));
                    if(Set.of("bite","eat","slurp","gnaw","swallow").contains(w[0]))meal.credit(diner);
                }
            }catch(IllegalArgumentException|IllegalStateException ex){throw new IllegalArgumentException((i-start+1)+"行目: "+ex.getMessage(),ex);}
        }
        var frame=meal.snapshot();var candidates=meal.candidates();
        var taste=frame.activeMg()>0?meal.palate():null;
        var finish=World514.finish(frame,taste);
        var dish=meal.identify(candidates,finish);
        var state=new LinkedHashMap<String,Object>();
        var discovery=meal.discover(dish,candidates);
        dish=CurryModel.Meal.named(dish,discovery);
        var readings=meal.readings();
        dish=CurryModel.Meal.specialize(dish,readings);
        state.put("readings",readings);
        state.put("biteDetail",meal.biteDetail());
        state.put("holding",meal.holding());
        state.put("equipment",meal.equipment());
        state.put("dirtyWare",meal.dirtyWare().stream().map(w->w.name().toLowerCase(Locale.ROOT)).toList());
        state.put("washWaterMl",meal.washWaterMl());
        state.put("gripped",meal.gripped());
        state.put("lifted",meal.lifted());
        state.put("pairing",diner.lastPairing());
        state.put("ware",meal.ware().name().toLowerCase(Locale.ROOT));
        state.put("capacity",meal.ware().capacityMl);
        state.put("autoWare",meal.autoWare);
        state.put("depth",meal.ware().depth);
        var audit=Audit553.inspect(meal);
        state.put("audit",audit);
        state.put("review",Audit553.review(meal));
        state.put("quality",Quality560.evaluate(meal,audit));
        state.put("boiloverMg",meal.boiloverMg());
        state.put("vaporMg",frame.vaporMg());
        var bodies=new LinkedHashMap<String,Body525>();
        var matter=new LinkedHashMap<String,Matter554>();
        for(var part:frame.parts()){
            bodies.put(part.token(),Body525.of(part));
            matter.put(part.token(),Matter554.of(part));
        }
        state.put("matter",matter);
        state.put("bodies",bodies);
        var strands=new LinkedHashMap<String,Noodles529.Profile>();
        for(var part:frame.parts())if(Noodles529.noodle(part))strands.put(part.token(),Noodles529.profile(part));
        state.put("strands",strands);
        state.put("discovery",discovery);
        state.put("appetite",diner.status());state.put("diner",diner.save());
        var viscosity=new LinkedHashMap<String,Double>();
        var surface=meal.qualitySurface();
        state.put("vessel",surface.vessel);
        var history=new LinkedHashMap<String,Object>();
        for(var part:frame.parts()){
            String id=part.token();
            if(Liquids511.liquid(part))viscosity.put(id,surface.phase.viscosity(part));
            var fields=new LinkedHashMap<String,Object>();
            var field=surface.heat.get(id);
            if(field!=null){
                fields.put("centerC",field.centerC());
                fields.put("coreSet",field.coreSet());
            }
            var phase=surface.phase;
            if(phase.emulsion(id)>0)fields.put("emulsion",phase.emulsion(id));
            if(phase.gel(id)>0)fields.put("gel",phase.gel(id));
            if(phase.sediment(id)>0)fields.put("sediment",phase.sediment(id));
            if(Liquids511.oil(part))fields.put("floating",phase.floatingOil(id));
            if(surface.lots.containsKey(id))fields.put("lot",surface.lots.get(id));
            if(surface.doughs.containsKey(id)){
                fields.put("dough",surface.doughs.get(id));
                fields.put("porosity",surface.doughs.get(id).porosity());
            }
            if(surface.ages.containsKey(id))fields.put("age",surface.ages.get(id));
            if(surface.season.containsKey(id))fields.put("season",surface.season.get(id));
            if(surface.preparations.containsKey(id))fields.put("prep",surface.preparations.get(id).stream().sorted().toList());
            if(!fields.isEmpty())history.put(id,fields);
        }
        state.put("history",history);
        state.put("viscosity",viscosity);
        state.put("tokens",meal.tokens());state.put("parts",frame.parts());state.put("sources",meal.sources());
        state.put("mass",frame.activeMg()/1000.);state.put("time",frame.clockSeconds());state.put("effect",meal.effect());
        state.put("dish",dish);state.put("candidates",candidates);state.put("bite",meal.lastBite());
        if(taste!=null){state.put("taste",taste);state.put("finish",finish);}
        StringBuilder result=new StringBuilder("{\"model\":").append(meal.render(atlas));
        state.forEach((k,v)->{result.append(",\"").append(k).append("\":");json(result,v);});
        return result.append('}').toString();
    }
    // Only engine records and their immutable value fields are serialized.
    private static void json(StringBuilder out,Object value){
        if(value==null||value instanceof Boolean||value instanceof Number){out.append(value instanceof Double n&&!Double.isFinite(n)?null:value);return;}
        if(value instanceof String s){
            out.append('"');for(int i=0;i<s.length();i++){
                char c=s.charAt(i);if(c=='"'||c=='\\')out.append('\\');
                if(c<' ')out.append(String.format("\\u%04x",(int)c));else out.append(c);
            }out.append('"');return;
        }
        if(value instanceof List<?> list){out.append('[');boolean comma=false;for(var item:list){if(comma)out.append(',');json(out,item);comma=true;}out.append(']');return;}
        out.append('{');boolean comma=false;
        if(value instanceof Map<?,?> map){
            for(var e:map.entrySet()){if(comma)out.append(',');json(out,e.getKey());out.append(':');json(out,e.getValue());comma=true;}
        }else for(var field:value.getClass().getRecordComponents()){
            if(comma)out.append(',');json(out,field.getName());out.append(':');comma=true;
            try{json(out,field.getAccessor().invoke(value));}catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
        }
        out.append('}');
    }
}
