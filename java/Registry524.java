package cooking.engine;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/** Server startup registry. Saves contain resolved base commands, not mutable pack lookups. */
public final class Registry524 {
    private record Food(String base,double mm,double temp){}
    private record Device(String base,int capacity,String gear,double mm){}
    private final Map<String,Food> foods=new TreeMap<>();
    private final Map<String,Device> devices=new TreeMap<>();

    public Registry524()throws Exception{CookingEngine.init();}
    public Registry524(Path directory)throws Exception{
        this();
        Path root=directory.resolve("data");
        try(var paths=Files.walk(root,4)){
            for(var it=paths.iterator();it.hasNext();){
                Path file=it.next(),rel=root.relativize(file);
                if(rel.getNameCount()!=4||!rel.getName(1).toString().equals("cooking_engine")||!file.toString().endsWith(".json"))continue;
                String kind=rel.getName(2).toString();
                if(!kind.equals("foods")&&!kind.equals("devices"))continue;
                if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)||Files.size(file)>16384||foods.size()+devices.size()>=4096)
                    throw new IOException("invalid pack entry: "+rel);
                String id=rel.getName(0)+":"+file.getFileName().toString().replaceFirst("\\.json$","");
                try{
                    var f=parse(Files.readString(file));String base=f.remove("base");
                    if(kind.equals("foods"))registerFood(id,base,decimal(f,"mm"),decimal(f,"temperature"));
                    else{
                        boolean fixed=f.containsKey("capacity");
                        int capacity=fixed?Integer.parseInt(f.remove("capacity")):0;
                        if(fixed&&capacity<50)throw new IllegalArgumentException("capacity must be at least 50 ml");
                        String gear=f.remove("gear");
                        registerDevice(id,base,capacity,gear,gear==null?0:decimal(f,"gear_mm"));
                    }
                    if(!f.isEmpty())throw new IllegalArgumentException("unknown fields: "+f.keySet());
                }catch(IllegalArgumentException e){throw new IOException(rel+": "+e.getMessage(),e);}
            }
        }
    }
    private static void check(String id,boolean valid){
        if(id==null||id.length()>128||!id.matches("[a-z0-9_.-]+:[a-z0-9_.-]+")||!valid)throw new IllegalArgumentException("invalid registration: "+id);
    }
    public void registerFood(String id,String base,double mm,double temp){
        check(id,base!=null&&CookingEngine.knownFood(base)&&mm>=0&&mm<=200&&temp>=0&&temp<=300&&!foods.containsKey(id));
        foods.put(id,new Food(base,mm,temp));
    }
    /** Zero capacity inherits the native default. Null gear keeps the default material. */
    public void registerDevice(String id,String base,int capacity,String gear,double mm){
        check(id,Station435.isDevice(base)&&(capacity==0||capacity>=50&&capacity<=100000)&&!devices.containsKey(id)
            &&(gear==null?mm==0:!base.equals("plate")&&!base.equals("board")&&Set.of("steel","iron","copper","clay").contains(gear)&&mm>=.5&&mm<=20));
        devices.put(id,new Device(base,capacity,gear,mm));
    }
    public String add(String key,double grams){
        if(key==null||!(grams>=.01&&grams<=100000))throw new IllegalArgumentException("invalid food or grams");
        var f=foods.get(key);
        if(f==null&&!CookingEngine.knownFood(key))throw new IllegalArgumentException("unknown food: "+key);
        return "add "+(f==null?key:f.base)+" "+CookingEngine.fmt(grams)+" "+(f==null?"20 "+CookingEngine.fmt(CookingEngine.defaultMM(key)):CookingEngine.fmt(f.temp)+" "+CookingEngine.fmt(f.mm));
    }
    public List<String> use(String vessel,String id){
        if(vessel==null||!vessel.matches("[A-Za-z][A-Za-z0-9_]{0,23}")||id==null)throw new IllegalArgumentException("器具名は英字から始まる英数字・_の24文字以内です");
        var d=devices.get(id);
        if(d==null&&!Station435.isDevice(id))throw new IllegalArgumentException("unknown device: "+id);
        var commands=new ArrayList<String>();commands.add("use "+vessel+" "+(d==null?id:d.base));
        if(d!=null&&d.gear!=null)commands.add("gear "+d.gear+" "+CookingEngine.fmt(d.mm));
        if(d!=null&&d.capacity>0)commands.add("capacity "+d.capacity);
        return List.copyOf(commands);
    }
    public List<String> foods(){return List.copyOf(foods.keySet());}
    public List<String> devices(){return List.copyOf(devices.keySet());}

    // Flat schema: identifier strings and JSON numbers only. Consume every delimiter.
    private static final Pattern FIELD=Pattern.compile("\\s*\"([a-z_]+)\"\\s*:\\s*(?:\"([A-Za-z0-9_]+)\"|(-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?))\\s*([,}])");
    private static Map<String,String> parse(String text){
        var f=new HashMap<String,String>();String s=text.strip();var m=FIELD.matcher(s);
        if(s.startsWith("{"))for(int pos=1;m.region(pos,s.length()).lookingAt();pos=m.end()){
            String k=m.group(1);boolean string=k.equals("base")||k.equals("gear");
            if(string!=(m.group(2)!=null)||f.put(k,m.group(string?2:3))!=null)break;
            if(m.group(4).equals("}")){if(m.end()==s.length())return f;break;}
        }
        throw new IllegalArgumentException("expected a flat JSON object");
    }
    private static double decimal(Map<String,String> f,String key){
        String value=f.remove(key);if(value==null)throw new IllegalArgumentException("missing "+key);
        return Double.parseDouble(value);
    }
}
