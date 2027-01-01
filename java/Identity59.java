package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import cooking.engine.CookingEngine.Part;

/** Match current ingredient relationships, not a recipe name in the input. */
final class Identity59 {
    private Identity59() {}
    private static boolean overlaps(int a,int n,int b,int m){return a<b+m&&b<a+n;}
    private static boolean on(List<Block> blocks,String lower,String upper){
        for(Block a:blocks)if(lower.equals(a.token()))for(Block b:blocks)
            if(upper.equals(b.token())&&a.y()+a.h()==b.y()&&overlaps(a.x(),a.w(),b.x(),b.w())&&overlaps(a.z(),a.d(),b.z(),b.d()))return true;
        return false;
    }
    private static boolean contains(Part part,String family){return part.inputs().stream().anyMatch(k->CookingEngine.family(k).equals(family));}
    private static Dish53.Result result(String name,String family,String reason){
        return new Dish53.Result(name,family.equals("米料理")?"日本":null,family,"plated","成形済み",1,List.of(reason));
    }
    static Dish53.Result identify(CookingEngine.Session session,List<Block> blocks,Map<String,String> placements,Map<String,String> forms,Plate512 surface){
        var parts=session.snapshot().parts();
        if(parts.isEmpty())return new Dish53.Result("空の皿",null,"なし","empty","空",0,List.of());
        for(var rice:parts)if(Material58.role(rice,"rice")){
            String id=rice.token(),form=forms.getOrDefault(id,"");
            for(var sheet:parts)if(contains(sheet,"seaweed")&&form.equals("roll")&&form.equals(forms.get(sheet.token()))
                    &&on(blocks,sheet.token(),id)&&on(blocks,id,sheet.token()))
                return result("巻き寿司","米料理","巻いた海苔が米の上下に接しています");
            if(form.equals("triangle")||form.equals("barrel"))return result("おにぎり","米料理","米を三角形または俵形に握っています");
            for(var fish:parts)if(contains(fish,"fish")&&on(blocks,id,fish.token())){
                if(form.equals("oval"))return result("握り寿司","米料理","握った米の上に魚が接しています");
                if("scoop".equals(placements.get(id))&&form.isEmpty())return result("海鮮丼","米料理","盛った米の上に魚を載せています");
            }
        }
        for(var p:parts){
            String form=forms.getOrDefault(p.token(),"");
            if(form.equals("skewer")&&parts.stream().filter(q->form.equals(forms.get(q.token()))).count()>1)
                return result("串料理","串料理","複数の食材を串に刺しています");
            if(form.equals("hole")&&(Material58.role(p,"loaf")||Material58.role(p,"flour")))
                return result("リング状の生地","生地料理","穴を開けた生地です。加熱方法は未判定です");
            if(form.equals("ball")&&contains(p,"meat"))return result("肉団子","肉料理","肉を球状に成形しています");
            if(form.equals("wrap")&&Material58.role(p,"cabbage")&&parts.stream().anyMatch(q->contains(q,"meat")&&on(blocks,p.token(),q.token())&&on(blocks,q.token(),p.token())))
                return result("ロールキャベツ","包み料理","キャベツで肉を包んでいます");
        }
        if(blocks.stream().anyMatch(b->b.tile()==61))return result("乳化ソース","ソース","油相と水相が分散しています");
        if(blocks.stream().anyMatch(b->b.tile()==62))return result("泡立てた液体","泡","空気を抱き込んでいます");
        if(blocks.stream().anyMatch(b->b.tile()==60)){
            for(var p:parts)if(p.product().equals("dough")&&p.coreSet()>.6&&p.brown()>0)
                return result("パン","パン料理","発酵した生地の内部が固まり、表面に焼き色が付きました");
            return result("発酵生地","生地料理","発酵による膨張があります");
        }
        if(blocks.stream().anyMatch(b->b.tile()==59))return result("浸し料理","浸し料理","水分と調味料が下の食材に移っています");
        if(blocks.stream().anyMatch(b->b.tile()==58)){
            for(var p:parts)if(Material58.role(p,"loaf"))for(var q:parts)
                if(Material58.role(q,"cheese")&&on(blocks,p.token(),q.token()))return result("チーズトースト","パン料理","パンの上でチーズが溶けています");
            if(parts.stream().noneMatch(p->Material58.role(p,"cheese")))
                return result("溶かしバター","乳製品","バターが溶けています");
            return result("溶かしチーズ","乳製品","チーズが溶けています");
        }
        if(blocks.stream().anyMatch(b->b.tile()==56))return result("加熱卵","卵料理","卵が凝固しています");
        if(blocks.stream().anyMatch(b->b.tile()==57))return result("温野菜","野菜料理","野菜が加熱で軟化しています");
        for(var p:parts){
            var f=surface.faces.get(p.token());
            if(f!=null&&Math.max(f.up(),f.down())>0&&contains(p,"meat")&&p.massMg()*2>=session.snapshot().activeMg()){
                String state=Math.max(f.up(),f.down())>.8?"焦げ":Math.min(f.up(),f.down())>0?"両面焼き":"片面焼き";
                return new Dish53.Result("焼き肉",null,"肉料理","plated",state,1,List.of("表面と裏面の加熱履歴から判定。中心温度は別途確認してください"));
            }
            if("noodle".equals(forms.get(p.token())))return result("麺料理","麺料理","麺の成形・切り分けを確認しました");
        }
        var result=session.dish();
        if(placements.isEmpty()||!result.kind().equals("unknown"))return result;
        var names=parts.stream().sorted(Comparator.comparingLong(Part::massMg).reversed())
            .flatMap(p->p.inputs().stream()).filter(k->!k.equals("water")).map(Dish53::label).distinct().limit(3).toList();
        String name=names.isEmpty()?"水":String.join("と",names);
        boolean sauce=parts.stream().anyMatch(p->"pour".equals(placements.get(p.token())));
        boolean scoop=parts.stream().anyMatch(p->"scoop".equals(placements.get(p.token())));
        String method=sauce?"ソースがけ":scoop?"盛り合わせ":"重ね盛り";
        if(parts.size()>1)name+="の"+method;
        return new Dish53.Result(name,null,"創作料理","unknown","盛り付け済み",0,List.of("現在の食材と盛り方から命名しました。"));
    }
}
