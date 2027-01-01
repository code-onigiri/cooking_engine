package cooking.engine;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/** Server presets use the same commands and assets as the Blockbench previews. */
public final class Menu54 {
    private Menu54() {}
    public static CurryModel.Meal meal(String kind)throws Exception {
        if("plate".equals(kind))return CurryModel.Meal.empty();
        if(!Set.of("curry","burger","ramen").contains(kind))throw new IllegalArgumentException("Unknown dish");
        var s=CookingEngine.open();
        try(var stream=Menu54.class.getResourceAsStream("/cooking/"+kind+".txt")){
            if(stream==null)throw new FileNotFoundException(kind);
            for(String line:new String(stream.readAllBytes(),StandardCharsets.UTF_8).lines().toList())
                if(!line.isBlank()&&!line.startsWith("#"))s.execute(line);
        }
        return new CurryModel.Meal(s);
    }
    public static SharedTable open(String kind)throws Exception {return new SharedTable(meal(kind));}
}
