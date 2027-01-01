package cooking.engine;

import java.io.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Shared catalog audit: legacy scripts identify dishes; only Studio scripts run serving physics. */
final class Audit588 {
    private int plates,steps,peak,maxSave;
    private int samples,intermediate,portions,swaps;
    private final java.awt.image.BufferedImage atlas;
    private Audit588()throws IOException{
        atlas=javax.imageio.ImageIO.read(new ByteArrayInputStream(CurryModel.atlas()));
    }
    private long near,middle,far;
    private String heaviest="";
    private final List<String> errors=new ArrayList<>();
    private final Set<String> names=new HashSet<>();

    static void run()throws Exception{
        var audit=new Audit588();
        Supply594.audit();
        Accuracy599.run();
        var catalog=CookingEngine.foodIds();
        for(var r:Menu53.recipes()){
            var ingredients=Menu53.ingredients(r.script());
            if(ingredients.isEmpty()||!catalog.containsAll(ingredients.keySet())||
                ingredients.values().stream().anyMatch(g->!Double.isFinite(g)||g<=0)||
                Menu53.methods(r.script()).isEmpty()||!r.script().lines().toList().getLast().startsWith("serve "))
                audit.errors.add(r.name()+": 食材・工程の登録に不備");
        }
        audit.heatSeries();
        audit.read("world514.tsv",true);
        audit.read("world591.tsv",true);
        audit.read("presets588.tsv",false);
        System.out.printf("識別 %d 品 / 物理再生 %d 例・%d 工程 / 最大 %d 直方体（%s） / 不一致 %d 件%n",
            Menu53.recipes().size(),audit.plates,audit.steps,audit.peak,audit.heaviest,audit.errors.size());
        System.out.printf("描画直方体の合計（近/中/遠）%d / %d / %d・最大の皿セーブ %,d bytes%n",
            audit.near,audit.middle,audit.far,audit.maxSave);
        System.out.printf("外観検査 %d 例 / 上面の色・透過 %d 点 / 食材量・配置・重なり%n",audit.plates,audit.samples);
        System.out.printf("途中状態 %,d 工程 / 分量変更 %d 例 / 食材交換 %d 例%n",audit.intermediate,audit.portions,audit.swaps);
        if(!audit.errors.isEmpty())throw new IllegalStateException(String.join("\n",audit.errors));
    }

    private void heatSeries()throws Exception{
        int count=0;
        double[] thin=new double[6];
        for(int h:new int[]{3,7}){
            double[] warm=new double[3];
            for(int temp:new int[]{150,230}){
                var meal=CurryModel.Meal.empty();
                meal.apply("layer beef 180");
                meal.apply("size p0 12 10 "+h);
                double last=20;
                for(int i=0;i<3;i++){
                    meal.apply("pan p0 sear 50 "+temp);
                    String label=h+"段 "+temp+"℃ "+(i+1)*50+"秒";
                    double center=meal.qualitySurface().heat.get("p0").centerC();
                    int index=temp==150?i:i+3;
                    if(!(center>last&&center<=temp)||temp==230&&center<=warm[i]||h==7&&center>=thin[index])
                        errors.add(label+": 中心温度の応答異常 "+center);
                    last=center;
                    if(temp==150)warm[i]=center;
                    if(h==3)thin[index]=center;
                    var restored=CurryModel.Meal.load(meal.save());
                    if(center!=restored.qualitySurface().heat.get("p0").centerC()||!meal.blocks().equals(restored.blocks())
                            ||meal.snapshot().grossMg()!=180000||!Audit553.inspect(meal).isEmpty())
                        errors.add(label+": 熱分布・形状・質量の再現失敗");
                    appearance(label,meal);
                    count++;
                }
            }
        }
        System.out.println("連続加熱 "+count+" 条件 / 厚さ・温度・経過時間と保存復元");
    }

    private void read(String file,boolean named)throws Exception{
        try(var in=new BufferedReader(new InputStreamReader(Audit588.class.getResourceAsStream("/cooking/"+file),UTF_8))){
            for(String line;(line=in.readLine())!=null;){
                var row=line.split("\t",2);
                if(!names.add(row[0]))errors.add("調理例の名前が重複: "+row[0]);
                try{
                    inspect(row[0],row[1],named);
                    if(named)variants(row[0],row[1]);
                }
                catch(Exception|AssertionError ex){errors.add(row[0]+": "+ex);}
            }
        }
    }

    // Vary one input at a time and replay the remaining steps, not just a recolored final model.
    private void variants(String name,String script){
        String[] lines=script.split(";");
        boolean amount=false;
        for(int i=lines.length-1;i>=0;i--){
            String[] words=lines[i].split(" ");
            if(!words[0].equals("layer")&&!words[0].equals("pour")&&!words[0].equals("scoop"))continue;
            if(!amount){
                String original=words[2];
                double grams=Double.parseDouble(original);
                words[2]=Long.toString(Math.round(grams+Math.max(1,grams*.1)));
                variation(name+" 分量増",lines,i,words);
                words[2]=original;
                amount=true;portions++;
            }
            String other=switch(words[1]){
                case "beef","chicken" -> "pork";
                case "pork" -> "beef";
                case "jp10134" -> "fish";
                case "jp01048" -> "jp01039";
                case "jp06245" -> "jp06247";
                case "jp06247" -> "jp06245";
                case "leek" -> "chive";
                case "stock409" -> "water";
                case "jp01213" -> "loaf";
                case "jp11176" -> "ham";
                default -> null;
            };
            if(other!=null){
                words[1]=other;
                variation(name+" "+other+"に交換",lines,i,words);swaps++;
                break;
            }
        }
    }
    private void variation(String label,String[] lines,int i,String[] words){
        try{
            var meal=CurryModel.Meal.empty();
            for(int j=0;j<lines.length;j++)meal.apply(i==j?String.join(" ",words):lines[j]);
            var errorsHere=Audit553.inspect(meal);
            if(!errorsHere.isEmpty())errors.add(label+": "+errorsHere);
            else appearance(label,meal);
        }catch(Exception|AssertionError ex){errors.add(label+": "+ex);}
    }

    private void appearance(String name,CurryModel.Meal meal){
        var blocks=meal.qualitySurface().display(meal.qualityBlocks());
        var top=new CurryModel.Block[1024];
        var present=new HashSet<String>();
        for(var b:blocks)if(b.token()!=null){
            present.add(b.token());
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                int i=x+z*32;
                if(top[i]==null||top[i].y()+top[i].h()<b.y()+b.h())top[i]=b;
            }
        }
        var pixels=new int[1024];
        meal.palette(blocks).sampleTop(atlas,top,pixels);
        var warm=new HashMap<String,int[]>();
        for(var p:meal.snapshot().parts()){
            if(!present.remove(p.token()))errors.add(name+": 残量があるのに形がありません "+p.token());
            if(p.inputs().isEmpty())continue;
            String key=p.inputs().getFirst();
            if(CookingEngine.hasRole(key,"tomato")||CookingEngine.hasRole(key,"carrot")||key.equals("jp06247"))
                warm.put(p.token(),new int[2]);
        }
        if(!present.isEmpty())errors.add(name+": 重さのない食材 "+present);
        for(int i=0;i<top.length;i++)if(top[i]!=null){
            samples++;
            int color=pixels[i];
            if((color>>>24)==0)throw new IllegalStateException("上面が完全に透明: "+top[i].token());
            var counts=warm.get(top[i].token());
            if(counts!=null){
                counts[0]++;
                if((color>>8&255)>(color>>16&255)+25)counts[1]++;
            }
        }
        warm.forEach((id,c)->{
            if(c[0]>=8&&c[1]*2>c[0])errors.add(name+": "+id+" の赤・橙色の上面が緑色です");
        });
    }

    private void inspect(String name,String script,boolean named)throws Exception{
        var lines=Arrays.asList(script.split(";"));
        int start=lines.indexOf("plate")+1;
        var meal=start==0?CurryModel.Meal.empty():CurryModel.script(lines.subList(0,start),false);
        long total=meal.snapshot().grossMg();
        plates++;
        for(int index=start;index<lines.size();index++){
            String line=lines.get(index);
            var w=line.split("\\s+");
            if(w[0].equals("layer")||w[0].equals("pour")||w[0].equals("scoop")||w[0].equals("harvest"))total+=Math.round(Double.parseDouble(w[2])*1000);
            long revision=meal.revision();
            meal.apply(line);steps++;
            if(meal.revision()==revision)throw new IllegalStateException("変化のない工程: "+line);
            var s=meal.snapshot();
            if(index+1<lines.size()){
                var issues=Audit553.inspect(meal);
                if(!issues.isEmpty())errors.add(name+" / "+line+": "+issues);
                else appearance(name+" / "+line,meal);
                intermediate++;
            }
            if(s.grossMg()!=total||s.parts().stream().mapToLong(CookingEngine.Part::massMg).sum()!=s.activeMg())
                throw new IllegalStateException(line+" 質量差 "+(s.grossMg()-total)+" mg");
            for(var p:s.parts())if(!Double.isFinite(p.tempC())||p.massMg()<=0||p.waterMg()>p.massMg())
                throw new IllegalStateException(line+" 物性異常 "+p.token());
        }
        var issues=Audit553.inspect(meal);
        var advice=Audit553.review(meal);
        if(!advice.isEmpty())System.out.println("形状の助言 "+name+": "+String.join(" / ",advice));
        if(!issues.isEmpty())errors.add(name+": "+issues);
        else appearance(name,meal);
        var bytes=meal.save();
        maxSave=Math.max(maxSave,bytes.length);
        var saved=CurryModel.Meal.load(bytes);
        var blocks=meal.blocks();
        if(!saved.snapshot().equals(meal.snapshot())||!saved.blocks().equals(blocks)
                ||meal.snapshot().activeMg()>0&&!saved.palate().equals(meal.palate())||!saved.dish().equals(meal.dish()))
            errors.add(name+": 保存・再生が不一致");
        if(named&&(meal.candidates().isEmpty()||!meal.candidates().getFirst().name().equals(name)||meal.candidates().getFirst().confidence()<.65))
            errors.add(name+": 盛り付けを識別できません "+meal.candidates().stream().limit(2).toList());
        if(blocks.size()>peak){peak=blocks.size();heaviest=name;}
        var mid=Display523.lod(blocks,16);
        var distant=Display523.lod(blocks,32);
        near+=blocks.size();middle+=mid.size();far+=distant.size();
        if(mid.size()>blocks.size()||distant.size()>blocks.size())errors.add(name+": 描画数が増加");
        if(!blocks.isEmpty()&&(mid.isEmpty()||distant.isEmpty()))errors.add(name+": 遠景で消失");
    }
}
