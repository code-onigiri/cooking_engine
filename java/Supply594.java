package cooking.engine;

import java.io.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** One renewable source or processing step per food. Inputs are prerequisites, not quantities. */
final class Supply594 {
    record Route(String source,String kind,String name,String method,List<String> direct,
                 List<String> processed,String use,List<String> inputs) {}

    private static BufferedReader open(String file){
        var in=Supply594.class.getResourceAsStream("/cooking/"+file);
        if(in==null)throw new IllegalStateException("missing /cooking/"+file);
        return new BufferedReader(new InputStreamReader(in,UTF_8));
    }

    private static List<String> keys(String field){
        return field.isEmpty()?List.of():List.of(field.split(",",-1));
    }

    private static Map<String,Route> load(){
        try(var in=open("survival.tsv")){
            return read(in);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }

    static Map<String,Route> read(BufferedReader in)throws IOException{
        Map<String,Route> routes=new LinkedHashMap<>();
        in.readLine();
        for(String line;(line=in.readLine())!=null;){
            var c=line.split("\t",-1);
            if(c.length!=8||c[0].isBlank()||c[1].isBlank()||c[2].isBlank()||c[3].isBlank()||c[6].isBlank()
                ||(c[4].isEmpty()&&c[5].isEmpty())||c[1].equals("加工")&&(c[7].isEmpty()||!c[4].isEmpty()))
                throw new IllegalStateException("Incomplete survival route: "+line);
            var route=new Route(c[0],c[1],c[2],c[3],keys(c[4]),keys(c[5]),c[6],keys(c[7]));
            for(var outputs:List.of(route.direct,route.processed))for(String id:outputs)
                if(id.isBlank()||routes.putIfAbsent(id,route)!=null)
                    throw new IllegalStateException("Invalid or duplicate supply: "+id+" ("+route.name+")");
        }
        if(routes.isEmpty())throw new IllegalStateException("empty survival.tsv");
        var done=new LinkedHashSet<Route>();
        var active=new LinkedHashSet<String>();
        for(String id:routes.keySet())visit(routes,id,active,done);
        return Collections.unmodifiableMap(routes);
    }

    private static void visit(Map<String,Route> routes,String id,Set<String> active,Set<Route> done){
        Route step=routes.get(id);
        if(step==null)throw new IllegalStateException("Missing supply: "+active+" → "+id);
        if(done.contains(step))return;
        if(!active.add(id))throw new IllegalStateException("Circular supply: "+active+" → "+id);
        for(String input:step.inputs)visit(routes,input,active,done);
        active.remove(id);
        done.add(step);
    }

    private static final Map<String,Route> ROUTES=load();
    private static final List<String> IDS=List.copyOf(ROUTES.keySet());
    static List<String> ids(){return IDS;}
    static Route direct(String id){
        var route=ROUTES.get(id);
        Craft59.check(route!=null&&route.direct().contains(id),"直接入手できる食材を選んでください。加工品は原料から作ります");
        return route;
    }

    /** Prerequisites first. A shared harvest or separation appears only once. */
    static List<Route> plan(String id){
        if(!ROUTES.containsKey(id))return List.of();
        var steps=new LinkedHashSet<Route>();
        visit(ROUTES,id,new LinkedHashSet<>(),steps);
        return List.copyOf(steps);
    }

    private static void require(String id,String dish){
        if(!ROUTES.containsKey(id))throw new IllegalStateException(dish+": no supply for "+id);
    }

    static void audit()throws Exception{
        CookingEngine.init();
        Set<String> roles=new HashSet<>();
        for(String id:IDS){
            if(!CookingEngine.knownFood(id))throw new IllegalStateException("Unknown survival food: "+id);
            roles.add(CookingEngine.role(id));
            roles.add("@"+CookingEngine.family(id));
        }
        for(var r:Menu53.recipes()){
            for(String id:Menu53.ingredients(r.script()).keySet())require(id,r.name());
            for(String term:(r.required()+" "+r.optional()).split("\\s+")){
                if(term.isEmpty()||term.equals("existing"))continue;
                for(String key:term.split(":",2)[0].split("\\|")){
                    if(key.startsWith("="))require(key.substring(1),r.name());
                    else if(!roles.contains(key))require(key.equals("chili")?"jp06172":key,r.name());
                }
            }
        }
        int presets=0;
        for(String file:List.of("world514.tsv","world591.tsv","presets588.tsv"))try(var in=open(file)){
            for(String line;(line=in.readLine())!=null;){
                String[] row=line.split("\t",2);
                for(String step:row[1].split(";")){
                    var w=step.strip().split("\\s+",3);
                    switch(w[0]){
                        case "add","layer","scoop","pour" -> require(w[1],row[0]);
                        case "harvest" -> direct(w[1]);
                    }
                }
                presets++;
            }
        }
        System.out.printf("入手経路 %d 食材 / 料理 %d 品・調理例 %d 件に不足なし%n",IDS.size(),Menu53.recipes().size(),presets);
    }
}
