package cooking.engine;

import static cooking.engine.TestCraft59.*;
import static cooking.engine.TestCut596.tissue;

public final class TestLayout5101 {
    public static void main(String[] args)throws Exception{
        String slices="layer ham 80;size p0 8 6 4;carve p0 round 0 2";
        var original=make(slices);
        var flat=make(slices+";layout p0 flat");
        assert flat.blocks().stream().filter(b->"p0".equals(b.token())).allMatch(b->b.y()+b.h()<=5);
        assert volume(flat,"p0")==volume(original,"p0")&&volume(flat,"p0")>0;
        for(var b:original.blocks())if(b.token()!=null&&!b.token().equals("p0"))assert flat.blocks().contains(b);
        var row=make(slices+";layout all row");
        int previous=-1;
        for(var p:row.snapshot().parts()){
            int left=row.blocks().stream().filter(b->p.token().equals(b.token())).mapToInt(b->b.x()).min().orElseThrow();
            assert left>previous;previous=left;
            assert row.blocks().stream().filter(b->p.token().equals(b.token())).allMatch(b->b.z()>=13&&b.z()+b.d()<=19&&b.y()+b.h()<=5);
        }
        String mixed="layer jp07006 100;size p0 10 8 5;anatomy p0;carve p0 round 0 3";
        var cut=make(mixed);
        for(String mode:new String[]{"flat","row","scatter"}){
            var laid=make(mixed+";layout all "+mode);
            assert laid.snapshot().activeMg()==100000;
            for(var p:cut.snapshot().parts())assert volume(laid,p.token())==volume(cut,p.token());
            for(String name:new String[]{"skin","seed","pulp"})assert tissue(laid,name)==tissue(cut,name);
        }
        assert !make(slices+";layout all scatter").blocks().equals(row.blocks());
        var patterns=new java.util.HashSet<java.util.List<CurryModel.Block>>();
        for(String mode:new String[]{"fan","overlap","stagger","cluster"}){
            var meal=make(slices+";layout all "+mode);
            assert patterns.add(meal.blocks()):mode;
            assert Audit553.inspect(meal).isEmpty():mode;
            assert meal.snapshot().activeMg()==80000;
            for(var p:original.snapshot().parts())assert volume(meal,p.token())==volume(original,p.token());
            assert CurryModel.Meal.load(meal.save()).blocks().equals(meal.blocks());
        }
        String support="layer tofu 80;size p0 10 8 5;layer ham 20;size p1 8 5 2";
        var rest=make(support+";layout p1 lean");
        assert volume(rest,"p1")==volume(make(support),"p1")&&Audit553.inspect(rest).isEmpty();
        assert rest.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()+b.h()==11);
        reject(original,"layout all lean");
        reject(row,"layout p0,p0 row");reject(row,"layout p0 tilt");reject(row,"layout all flat extra");
        System.out.println("TestLayout5101 OK");
    }
}
