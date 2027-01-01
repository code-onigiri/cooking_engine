package cooking.engine;

import cooking.engine.KitchenExamples.Entry;
import java.io.*;
import java.util.List;

/** Build-time companion to PreparedFoods. Each loose serving must transfer as one part. */
final class PreparedCatalog {
    private static final List<Entry> INGREDIENTS=List.of(
        new Entry("炊いたご飯","scoop rice 120"),
        // ham is raw pork leg in the engine; jp11176 is cured, cooked loin ham.
        new Entry("ロースハム","layer jp11176 25;size p0 12 9 1"),
        new Entry("ボンレスハム","layer jp11175 30;size p0 12 10 1"),
        new Entry("焼きベーコン","layer jp11315 25;size p0 14 5 1"),
        new Entry("ウインナー","layer jp11186 35;size p0 13 4 4"),
        new Entry("焼き豚","layer porkRoast 30;size p0 8 7 1"),
        new Entry("ゆで卵","layer jp12005 55"),
        new Entry("食パン","layer loaf 45;size p0 15 13 2"),
        new Entry("バンズ","layer jp01213 45;size p0 15 15 3"),
        new Entry("スライスチーズ","layer cheese 25;size p0 13 13 1"),
        new Entry("モッツァレラ","layer jp13056 30"),
        new Entry("木綿豆腐","layer jp04032 75"),
        new Entry("焼き豆腐","layer jp04038 75"),
        new Entry("ゆでうどん","layer jp01039 105"),
        new Entry("ゆでそば","layer jp01128 105"),
        new Entry("ゆで中華麺","layer jp01048 125"),
        new Entry("ゆでパスタ","layer jp01064 100"),
        new Entry("トマトスライス","layer tomato 25;size p0 12 10 1"),
        new Entry("レタスの葉","layer jp06312 12;size p0 14 14 1"),
        new Entry("焼きのり","layer jp09004 5;size p0 16 12 1"),
        new Entry("バター","layer butter 10"),
        new Entry("ケチャップ","pour ketchup 15"),
        new Entry("マヨネーズ","layer jp17042 10"),
        new Entry("リンゴジャム","layer jp07154 20"));

    public static void main(String[] args)throws Exception{
        try(var out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[0])))){
            out.writeInt(INGREDIENTS.size()+KitchenExamples.MEALS.size());
            for(var entry:INGREDIENTS)write(out,entry,false);
            for(var entry:KitchenExamples.MEALS)write(out,entry,true);
        }
    }
    private static void write(DataOutputStream out,Entry entry,boolean plate)throws Exception{
        var meal=entry.prepare();
        var snapshot=meal.snapshot();
        if(snapshot.activeMg()<=0||!plate&&snapshot.parts().size()!=1)
            throw new IllegalStateException("Invalid prepared serving: "+entry.name());
        byte[] data=meal.save();
        out.writeUTF(entry.name());
        out.writeBoolean(plate);
        out.writeInt(data.length);
        out.write(data);
    }
}
