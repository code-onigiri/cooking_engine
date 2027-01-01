package cooking.engine;

import java.io.*;
import java.util.*;

public class TestSupply594 {
    private static void reject(String rows,String detail)throws IOException{
        try(var in=new BufferedReader(new StringReader("header\n"+rows))){
            Supply594.read(in);
            throw new AssertionError("Accepted broken route: "+rows);
        }catch(IllegalStateException ex){assert ex.getMessage().contains(detail):ex;}
    }

    public static void main(String[] args)throws Exception{
        Supply594.audit();
        var steps=Supply594.plan("jp04040");
        var obtained=new HashSet<String>();
        for(var step:steps){
            assert obtained.containsAll(step.inputs()):step;
            obtained.addAll(step.direct());
            obtained.addAll(step.processed());
        }
        assert obtained.containsAll(List.of("jp04023","jp04024","jp04052","jp04051","salt","tofu","oil","jp04040")):steps;
        assert Supply594.plan("jp04051").equals(Supply594.plan("jp04052"));
        assert Supply594.plan("unlisted").isEmpty();
        String rice="加工品\t加工\tご飯\t炊飯\t\trice\t主食\tgrain\n";
        reject(rice,"grain");
        reject(rice+"加工品\t加工\t米\t乾燥\t\tgrain\t乾物\trice\n","Circular");
        reject(rice+rice,"duplicate");
        reject(rice.replace("grain",""),"Incomplete");
        var meal=TestCraft59.make("layer jp04040 30");
        TestCraft59.reject(meal,"layer unlisted 30");
    }
}
