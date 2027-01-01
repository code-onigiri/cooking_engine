package cooking.engine;

import java.util.*;

public final class TestPlateOps {
    static String at(CurryModel.Meal m,int x,int y,int z){
        for(var b:m.blocks())if(x>=b.x()&&x<b.x()+b.w()&&y>=b.y()&&y<b.y()+b.h()&&z>=b.z()&&z<b.z()+b.d())return b.token();
        return null;
    }
    static void rejected(CurryModel.Meal m,String command)throws Exception{
        var before=m.blocks();byte[] saved=m.save();
        try{m.shape(command);throw new AssertionError(command);}catch(IllegalArgumentException expected){}
        assert m.blocks().equals(before)&&Arrays.equals(saved,m.save());
    }
    public static void main(String[] args)throws Exception{
        var m=CurryModel.Meal.empty();m.apply("layer loaf 50");
        m.shape("size p0 10 6 4");m.shape("move p0 10 12");
        assert "p0".equals(at(m,5,6,12))&&at(m,5,7,12)==null&&at(m,5,6,9)==null;
        m.shape("turn p0 1");assert at(m,5,6,12)==null&&"p0".equals(at(m,10,6,7));
        m.shape("turn p0 -1");m.shape("flatten p0 2");
        assert "p0".equals(at(m,4,4,12))&&at(m,10,5,12)==null;
        m.shape("size p0 8 8");assert m.snapshot().activeMg()==50000;
        m.apply("layer egg 25 10 12");m.shape("flip p0,p1");
        assert "p1".equals(at(m,10,3,12));
        for(String cmd:List.of("size p0 0 3","size p0 999 5","size p0 10 10 30","move p0 0 0","turn p0 0","turn p0 4","roll p0","wrap p1 p1","stuff p0 p88","flatten p0 -1","flip p1 2","eat all 75"))rejected(m,cmd);
        var shapes=new HashSet<List<CurryModel.Block>>();
        var spun=CurryModel.Meal.empty();
        spun.apply("layer beef 50");spun.shape("size p0 8 5 3");spun.shape("move p0 20 12 1");
        assert "p0".equals(at(spun,20,3,8))&&"p0".equals(at(spun,20,3,15));
        assert at(spun,23,3,15)==null&&at(spun,22,3,16)==null:"move rotates atomically at the destination";
        assert CurryModel.Meal.load(spun.save()).blocks().equals(spun.blocks());

        var donor=CurryModel.Meal.empty();
        donor.apply("layer beef 50");donor.shape("size p0 8 5 3");
        var dest=CurryModel.Meal.empty();
        String packet=donor.dispatch("p0",50000);
        dest.receive("layer",packet,20,12,1);
        assert "p0".equals(at(dest,20,3,8))&&"p0".equals(at(dest,20,3,15));
        assert at(dest,23,3,15)==null&&at(dest,22,3,16)==null:"rotated transfer keeps its destination orientation";
        assert CurryModel.Meal.load(dest.save()).blocks().equals(dest.blocks()):"rotated transfer survives replay";
        assert donor.snapshot().activeMg()==0&&dest.snapshot().activeMg()==50000;

        for(String form:List.of("roll","stuff","wrap","fold")){
            var dish=CurryModel.Meal.empty();
            for(String line:List.of("layer jp09004 5","size p0 18 14 1","layer rice 80","layer egg 18"))dish.apply(line);
            long mass=dish.snapshot().activeMg();var table=new SharedTable(dish);
            var result=table.shape("A",0,form+" p0 p1 p2");
            assert result.revision()==1&&result.removedMg()==0&&table.intake("A").massMg()==0;
            assert shapes.add(dish.blocks())&&dish.snapshot().activeMg()==mass;
            assert "p0".equals(at(dish,16,3,16));
            int top=dish.blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.y()+b.h()).max().orElseThrow();
            if(form.equals("stuff"))assert at(dish,16,top-1,16)==null;
            if(form.equals("wrap"))assert "p0".equals(at(dish,16,top-1,16));
            if(form.equals("roll"))assert "p2".equals(at(dish,16,7,22));
            if(form.equals("fold"))assert "p1".equals(at(dish,19,4,16));
            try{table.shape("B",0,"turn p0 1");throw new AssertionError();}catch(SharedTable.StaleRevisionException expected){}
            table.shape("B",1,"turn p0,p1,p2 1");
            var loaded=SharedTable.load(table.save());assert loaded.blocks().equals(table.blocks());
            long bite=loaded.bite("B",loaded.revision(),16,16,2).removedMg();
            assert bite>0&&bite<mass&&loaded.snapshot().activeMg()+bite==mass;
            assert loaded.eat("A",loaded.revision(),"all",1000).removedMg()==mass-bite;
            assert loaded.snapshot().activeMg()==0;
        }
        System.out.println("TestPlateOps OK");
    }
}
