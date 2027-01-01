package cooking.engine;

import java.io.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class KitchenExamples {
    record Entry(String name,String script) {
        CurryModel.Meal prepare() throws Exception {
            var lines=Arrays.asList(script.split(";"));
            int start=lines.indexOf("plate")+1;
            var meal=start==0?CurryModel.Meal.empty():CurryModel.script(lines.subList(0,start),false);
            for(int i=start;i<lines.size();i++)meal.apply(lines.get(i));
            return meal;
        }
    }
    static final List<Entry> MEALS=load("world514","world591");
    private static final List<Entry> EXAMPLES=java.util.stream.Stream.concat(MEALS.stream(),load("presets588").stream()).toList();
    static List<Entry> all(){return EXAMPLES;}
    private static List<Entry> load(String... names){
        var entries=new ArrayList<Entry>();
        for(String name:names){
            var stream=KitchenExamples.class.getResourceAsStream("/cooking/"+name+".tsv");
            try(var in=new BufferedReader(new InputStreamReader(Objects.requireNonNull(stream),UTF_8))){
                for(String line;(line=in.readLine())!=null;){
                    if(line.isBlank()||line.startsWith("#"))continue;
                    String[] row=line.split("\t",2);
                    entries.add(new Entry(row[0],row[1]));
                }
            }catch(IOException e){throw new UncheckedIOException(e);}
        }
        return List.copyOf(entries);
    }
}
