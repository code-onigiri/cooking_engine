package cooking.engine;

import java.util.*;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Split the actual plated portion; the first ingredient remains the source of extractives. */
final class Prep583 {
    static void apply(Craft59 g){
        g.syntax(1,1,1,1);
        String id=g.ids.getFirst(),op=g.args[0];
        var p=g.part(id);
        if(op.equals("aside")){
            String plate=g.session.snapshot().station().name(),tray=g.temp("aside");
            g.session.move(plate,id);g.session.use(plate);g.clear(id);
            g.effect="取り分けた · "+tray+" / "+id;
            return;
        }
        check(!p.main()&&!p.inputs().isEmpty()&&p.tempC()>=0,"解凍した食材を選んでください");
        String key=p.inputs().getFirst(),family=CookingEngine.family(key);
        boolean fish=family.equals("fish"),muscle=fish||family.equals("meat");
        boolean produce=family.equals("tuber")||family.equals("vegetable")||family.equals("fruit");
        var done=new HashSet<>(g.preparations.getOrDefault(id,Set.of()));
        check(!done.contains(op)&&Collections.disjoint(done,Set.of("bone","skin","shell","seed","rinse"))
            &&!Set.of("bone","skin","shell","seed","fat").contains(p.product()),"下処理済みです");
        boolean boneIn=!done.contains("debone")&&!done.contains("fillet");
        check(switch(op){
            case "wash" -> produce||fish||CookingEngine.hasRole(key,"rice");
            case "peel" -> produce||fish||done.contains("anatomy")&&CookingEngine.hasRole(key,"chicken");
            case "depit","deseed" -> op.equals(Anatomy589.seedOp(key));
            case "debone" -> muscle&&boneIn;
            case "fillet" -> fish&&boneIn;
            case "trim" -> muscle&&g.session.fatMg(id)>0;
            case "score" -> muscle;
            case "crack" -> g.legacy?CookingEngine.hasRole(key,"egg")&&p.coreSet()<.82
                :Egg5229.whole(p)&&p.cut().equals("none")&&p.coreSet()<.82;
            case "separate" -> Egg5229.whole(p)&&done.contains("crack")&&Egg5229.raw(p);
            default -> false;
        },"この食材には使えない下処理です");
        boolean seed=op.equals("depit")||op.equals("deseed");
        boolean trim=op.equals("trim");
        if((seed||trim)&&done.add("anatomy"))Anatomy589.build(g,id,done);
        var s=g.shape(id);
        done.add(op);
        var state=Set.copyOf(done);
        g.preparations.put(id,state);
        if(op.equals("score")){
            score(g,id,s);
            return;
        }
        if(op.equals("crack")&&!g.legacy){
            Egg5229.crack(g,id,s);
            return;
        }
        if(op.equals("separate")){
            Egg5229.separate(g,id,s);
            return;
        }
        boolean fillet=op.equals("fillet"),bone=fillet||op.equals("debone"),wash=op.equals("wash");
        String product=bone?"bone":trim?"fat":seed?"seed":op.equals("peel")?"skin":"shell";
        boolean tissue=done.contains("anatomy")&&!wash;
        boolean across=s.w()<s.d();
        int mid=across?s.cx():s.cz();
        var removed=new BitSet();
        int limit=max(1,(int)round(s.volume()*(wash?.005:.10))),n=0;
        // A longitudinal cut isolates the spine. Peeling and cracking take only exposed rim cells.
        for(int i=g.cells.length-1;i>=3072;i--)if(g.is(i,id)){
            if(tissue){
                if(g.cells[i].name().equals(product)){removed.set(i);n++;}
                continue;
            }
            if(!fillet&&g.is(i+1024,id))continue;
            if(bone){
                if((across?x(i):z(i))!=mid)continue;
            }else if(!wash){
                if(g.is(i-1,id)&&g.is(i+1,id)&&g.is(i-32,id)&&g.is(i+32,id))continue;
                if(op.equals("crack")&&g.cells[i].tile()==24)continue;
            }
            removed.set(i);
            n++;
            if(!fillet&&n>=limit)break;
        }
        if(trim)check(n>0,"切り分けられる脂身がありません");
        check(n>0&&n<s.volume(),"分けられる大きさが必要です");
        int tile=tissue?g.cells[removed.nextSetBit(0)].tile():bone?23:product.equals("shell")?56:s.material().tile();
        String plate=g.session.snapshot().station().name(),tray=g.temp(wash?"rinse":"core");
        g.session.use(plate);
        // Sub-voxel surface residue can weigh less than a whole cell of flesh.
        g.session.portion(id,tray,wash?min(.005,n/(double)s.volume()):n/(double)s.volume());
        for(int i=removed.nextSetBit(0);i>=0;i=removed.nextSetBit(i+1))g.cells[i]=null;
        if(wash){
            String residue=g.session.use(tray).parts().getFirst().token();
            g.preparations.put(residue,Set.of("rinse"));
            g.session.use(plate);
            g.session.waitSeconds(10);
            g.effect="洗浄 · 洗いかす "+tray;
            return;
        }
        String child=bringBack(g,plate,tray,id);
        if(trim)g.session.execute("enrich "+child+" "+id+" fat 0.85");
        g.session.execute("byproduct "+child+" "+product);
        g.preparations.put(child,Set.of(product));
        int w=min(n,bone?10:6),d=min(4,(n+w-1)/w);
        int[] site=g.space(w,d);
        var scrap=new CurryModel.Block(product,tile,0,0,0,1,1,1,child);
        for(int i=0;i<n;i++)g.put(site[0]+i%w,3+i/(w*d),site[1]+i/w%d,scrap);
        if(fillet){
            int side=0;
            for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)&&(across?x(i):z(i))>mid)side++;
            check(side>0&&side<s.volume()-n,"背骨の両側に身が必要です");
            g.session.portion(id,tray,side/(double)(s.volume()-n));
            String other=bringBack(g,plate,tray,id);
            g.preparations.put(other,state);
            for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)&&(across?x(i):z(i))>mid)g.cells[i]=pixel(g.cells[i],other);
            g.effect="三枚おろし · 身 "+id+" / "+other+" · 中骨 "+child;
        }else g.effect=(bone?"骨抜き · 骨 ":trim?"脂身を切り分けた · 脂 ":seed?"種取り · 種 ":product.equals("skin")?"皮むき · 皮 ":"殻割り · 殻 ")+child;
    }

    static String bringBack(Craft59 g,String plate,String tray,String id){
        String child=g.session.use(tray).parts().getFirst().token();
        g.session.use(plate);g.session.move(tray,child);
        g.children.put(child,id);
        return child;
    }

    private static void score(Craft59 g,String id,Shape s){
        // Open transverse grooves by pushing the surface up into the adjacent lip.
        int cuts=0,step=s.w()>=s.d()?1:32;
        for(int i=g.cells.length-1;i>=3072;i--)if(g.is(i,id)&&!g.is(i+1024,id)){
            int along=step==1?x(i)-s.x():z(i)-s.z();
            if(along%3!=1||!g.is(i+step,id)||y(i)==31||g.cells[i+1024]!=null||g.cells[i+step+1024]!=null)continue;
            g.cells[i+step+1024]=g.cells[i];g.cells[i]=null;cuts++;
        }
        check(cuts>0,"筋切りできる面を上に向けてください");
        g.effect="筋切り · "+cuts+" マス";
    }
}
