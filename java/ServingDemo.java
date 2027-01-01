package cooking.engine;
import java.nio.file.*;
import java.util.List;

/** Run with -ea. Output directory must be new. */
public class ServingDemo {
    public static void main(String[] args)throws Exception {
        Path out=Files.createDirectory(Path.of(args[0]));
        byte[] atlas=CurryModel.atlas();
        for(String cut:List.of("slice 6 4","dice 8 15","roll 6 18","julienne 14 3","mince 36 2","wedge 5 18","grate 42 1")){
            String script="use plate plate\nadd jp06214 160\nslice p0 "+cut+"\n";
            String name=cut.split(" ")[0];
            Path file=Files.writeString(out.resolve(name+".txt"),script);
            CurryModel.main(new String[]{file.toString(),out.resolve(name+".bbmodel").toString()});
        }
        var s=CookingEngine.open();
        var recipe=Files.readString(Path.of("beef.txt"));
        for(String line:recipe.lines().toList())s.execute(line);
        var meal=new CurryModel.Meal(s);
        long initial=s.snapshot().activeMg(),total=0;
        assert meal.bite(0,0,1)==0;
        int[][] actions={{16,22,4},{9,21,5},{22,21,6},{15,15,5},{7,13,4},{24,13,5},{10,7,5},{19,7,5},{16,16,25}};
        for(int i=0;i<=actions.length;i++){
            if(i>0){
                var a=actions[i-1];
                long removed=meal.bite(a[0],a[1],a[2]);
                total+=removed;
                assert removed>0;
                assert meal.bite(a[0],a[1],a[2])==0;
                recipe+="bite "+a[0]+" "+a[1]+" "+a[2]+"\n";
            }
            var snap=meal.snapshot();
            assert snap.parkedMg()==total && snap.activeMg()+total==initial;
            assert snap.grossMg()==s.snapshot().grossMg();
            System.out.println(i+" "+snap.activeMg()+" mg");
            Files.writeString(out.resolve("step"+i+".txt"),recipe);
            Files.writeString(out.resolve("step"+i+".bbmodel"),meal.render(atlas));
        }
        assert total==initial && s.snapshot().activeMg()==initial;
    }
}
