package cooking.engine;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** UTF-8 command-line consumer of the standalone library. */
public final class Kitchen53 {
    private Kitchen53() {}

    public static void main(String[] args) throws Exception {
        if(args.length==1&&args[0].equals("--audit")){Audit588.run();return;}
        if(args.length>=1&&args.length<=2&&args[0].equals("--studio")){
            Studio515.start(args.length==2?new Registry524(Path.of(args[1])):new Registry524());
            return;
        }
        var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        if (args.length==1&&args[0].equals("--plate")) {
            var meal=CurryModel.script(input.lines().toList(),true);
            System.out.println(meal.snapshot());
            System.out.println(meal.dish());
            System.out.println(meal.candidates());
            System.out.println(meal.readings());
            if(meal.snapshot().activeMg()>0){
                var taste=meal.palate();
                System.out.println(taste);
                System.out.println(World514.finish(meal.snapshot(),taste));
            }
            if(meal.lastBite()!=null)System.out.println("一口: "+meal.biteDetail()+" "+meal.lastBite());
            return;
        }
        if (args.length == 1 && args[0].equals("--identify")) {
            String script = String.join("\n", input.lines().toList());
            if (script.isBlank()) throw new IllegalArgumentException("識別する工程がありません");
            System.out.println(Dish53.identify(script));
            return;
        }
        if (args.length == 2 && args[0].equals("--recipe")) {
            var recipe = Menu53.recipes().stream().filter(r -> r.name().equals(args[1])).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("未登録の料理: " + args[1]));
            System.out.println(recipe.script());
            return;
        }
        if (args.length <= 2 && args.length > 0 && args[0].equals("--list")) {
            var rows = args.length == 1 ? Menu53.recipes() : Menu53.search(args[1]);
            for (var row : rows) System.out.println(row.country() + "\t" + row.name());
            return;
        }
        Path load = null, save = null;
        for (int i=0; i<args.length; i+=2) {
            if (i+1<args.length && args[i].equals("--load")) load=Path.of(args[i+1]);
            else if (i+1<args.length && args[i].equals("--save")) save=Path.of(args[i+1]);
            else throw new IllegalArgumentException("--list [検索語] | --recipe 料理名 | --identify | [--load in.nbt] [--save out.nbt]");
        }
        var session = load == null ? CookingEngine.open() : SessionNbt.read(Files.readAllBytes(load));
        for (String line; (line=input.readLine())!=null;) {
            line = line.split("#",2)[0].strip();
            if (!line.isEmpty()) session.execute(line);
        }
        var snap = session.snapshot();
        System.out.println(snap);
        if (snap.activeMg()>0) {
            System.out.println(session.dish());
            System.out.println(session.palate());
        }
        if (save != null) Files.write(save, SessionNbt.write(session), StandardOpenOption.CREATE_NEW);
    }
}
