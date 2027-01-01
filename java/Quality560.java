package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;

/** In-game finish of the current serving, independent of dish recognition. */
public record Quality560(int score,List<String> faults,List<String> advice) {
    public static Quality560 evaluate(CurryModel.Meal meal,List<String> audit){
        synchronized(meal){
            var frame=meal.snapshot();
            if(frame.activeMg()==0)return new Quality560(0,List.of("空の皿"),List.of("食材を盛り付けてください。"));
            var blocks=meal.qualityBlocks();
            var surface=meal.qualitySurface();
            var simmered=new HashSet<String>();
            var sheets=new HashSet<String>();
            boolean split=false;
            for(String action:meal.qualityActions()){
                if(action.startsWith("simmer ")||action.startsWith("boil ")){
                    String[] ids=action.split(" ",3)[1].split(",");
                    for(int i=1;i<ids.length;i++)simmered.add(ids[i]);
                }else if(action.startsWith("stretch "))sheets.add(action.split(" ",3)[1]);
                else if((action.startsWith("whisk ")||action.startsWith("phase "))&&action.contains(" emulsify ")){
                    String[] ids=action.split(" ",3)[1].split(",");
                    // A rest resets both phases' stability only after the emulsion breaks.
                    split|=separated(ids[0],surface,blocks)&&separated(ids[1],surface,blocks);
                }
            }
            boolean charred=frame.station().charred()>=.6, collapsed=false, raw=false, shed=false, over=false;
            for(var p:frame.parts()){
                var face=surface.faces.get(p.token());
                charred|=p.brown()>=60||face!=null&&Math.max(face.up(),face.down())>.8;
                collapsed|=p.breakdown()>=.65&&(p.brothMg()>0||simmered.contains(p.token()));
                var field=surface.heat.get(p.token());
                double center=field==null?p.centerC():field.centerC();
                double set=field==null?p.coreSet():field.coreSet();
                if(center<65&&set<.75&&p.inputs().stream().anyMatch(Quality560::needsHeat))raw=true;
                if(field!=null&&center>90&&set>.95)over=true;
                shed|=Boil5136.shedding(p.craft());
            }
            boolean torn=audit.stream().anyMatch(s->s.contains("露出"));
            for(var b:blocks)if(b.tile()==6&&b.name().equals("fond"))charred=true;
            for(String id:sheets)if(tornSheet(id,blocks))torn=true;
            var issues=new LinkedHashMap<String,String>();
            if(meal.boiloverMg()>0)issues.put("吹きこぼれ","大きな器に替えるか、沸く前に火力を落としてください。");
            if(shed)issues.put("衣の脱落","衣をしっかり押さえ、油の中で長く加熱しすぎないでください。");
            if(over)issues.put("火の通しすぎ","早めに火から下ろし、余熱で仕上げてください。");
            if(collapsed)issues.put("煮崩れ","煮込み時間を短くし、崩れやすい具は後から入れてください。");
            if(charred)issues.put("焦げ","火力を下げ、片面が焼けたら早めに返してください。");
            if(split)issues.put("乳化の分離","油と水分をもう一度長めに混ぜ、分離する前に盛り付けてください。");
            if(torn)issues.put("皮の破れ","一度に伸ばす幅を小さくし、具を減らして包み直してください。");
            if(raw)issues.put("加熱不足","厚い部分を薄くするか、弱火で中心まで加熱してください。");
            for(var p:frame.parts()){
                var a=meal.age(p.token());
                if(a.spoilage()>=.6)issues.put("腐敗","再加熱しても傷みは戻りません。食材を取り替えてください。");
                if(a.freezerBurn()>=.25)issues.put("冷凍焼け","次は冷凍期間を短くしてください。");
                if(a.drying()>=.55)issues.put("乾燥","保温時間を短くし、温め直す前に水分を補ってください。");
                if(a.oxidation()>=.5)issues.put("酸化","切ってから保存する時間を短くしてください。");
                if(Set.of("bone","shell").contains(p.product()))issues.put("骨・殻の残り","だしを取ったら骨や殻を取り除いてください。");
            }
            return new Quality560(issues.containsKey("腐敗")?0:Math.max(0,100-20*issues.size()),List.copyOf(issues.keySet()),List.copyOf(issues.values()));
        }
    }

    static boolean needsHeat(String key){
        return (CookingEngine.meat(key)&&!CookingEngine.hasRole(key,"ham")&&!CookingEngine.hasRole(key,"sausage")
            ||CookingEngine.hasRole(key,"flour")||CookingEngine.hasRole(key,"wheat"))&&!Menu53.nameOf(key).matches(".*(ゆで|焼き|蒸し|調理済み).*");
    }

    private static boolean separated(String id,Plate512 surface,List<Block> blocks){
        if(surface.phase.emulsion(id)>.04)return false;
        boolean present=false;
        for(var b:blocks)if(id.equals(b.token())){
            if(b.tile()==61)return false;
            present=true;
        }
        return present;
    }

    // A torn stretched sheet has a gap running through its entire footprint, even after a turn.
    private static boolean tornSheet(String id,List<Block> blocks){
        int[] rows=new int[32],cols=new int[32];
        for(var b:blocks)if(id.equals(b.token())){
            for(int z=b.z();z<b.z()+b.d();z++)rows[z]|=(-1>>>(32-b.w()))<<b.x();
            for(int x=b.x();x<b.x()+b.w();x++)cols[x]|=(-1>>>(32-b.d()))<<b.z();
        }
        return splitAcross(rows)||splitAcross(cols);
    }
    private static boolean splitAcross(int[] lines){
        boolean present=false;
        for(int line:lines)if(line!=0){
            int bits=line>>>Integer.numberOfTrailingZeros(line);
            if((bits&(bits+1))==0)return false;
            present=true;
        }
        return present;
    }
}
