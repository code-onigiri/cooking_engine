package cooking.engine;

import java.util.List;

/** Checks every tool stays in the 32-grid and preserves the original food blocks. */
public final class TestTools539 {
    private TestTools539() {}

    public static void main(String[] args)throws Exception {
        CurryModel source = new CurryModel();
        source.porcelain();
        source.token = "food-token";
        source.box("food", 4, 13, 5, 13, 4, 3, 4);
        CurryModel.Block food = source.blocks.getLast();
        List<String> tools = List.of("pan", "pot", "board", "knife", "sieve", "oven",
            "ladle", "whisk", "sticks", "spatula", "tongs");
        int original=TestCraft59.volume(TestCraft59.make("layer beef 120;size p0 16 12 4"),"p0");
        for (String tool : tools) {
            CurryModel shown = Tools539.show(source, tool);
            var meal=TestCraft59.make("layer beef 120;size p0 16 12 4;equip "+tool);
            assert meal.snapshot().activeMg()==120000&&TestCraft59.volume(meal,"p0")==original;
            meal.apply("equip plate");assert meal.blocks().stream().noneMatch(b->b.name().startsWith("tool_"));
            assert shown.blocks.contains(food);
            assert shown.blocks.stream().filter(b -> b == food).count() == 1;
            assert shown.blocks.stream().noneMatch(b -> b.name().equals("foot") || b.name().equals("porcelain") || b.name().equals("cobalt") || b.name().equals("lip"));
            validate(shown);
            String head=switch(tool){
                case "ladle" -> "tool_bowl";
                case "whisk" -> "tool_wire";
                case "sticks" -> "tool_stick";
                case "spatula" -> "tool_spatula";
                case "tongs" -> "tool_jaw";
                default -> null;
            };
            if(head!=null)assert shown.blocks.stream().anyMatch(b->head.equals(b.name())):tool;
        }
        validate(Tools539.show(source,"knife",true));
        source.token=null;
        source.box("skewer",33,4,7,16,22,1,1);
        source.box("spoon",1,16,10,16,16,1,1);
        source.box("fork",1,16,13,16,1,12,1);
        source.box("chopsticks",1,18,13,16,1,12,1);
        for(String tool:tools){
            var view=Tools539.show(source,tool);
            assert view.blocks.containsAll(source.blocks.subList(source.blocks.indexOf(food),source.blocks.size()));
        }
        var tall=new CurryModel();
        tall.token="tower";
        tall.box("food",4,11,3,0,8,29,17);
        for(String tool:List.of("knife","ladle","whisk","sticks","spatula","tongs")){
            var view=Tools539.show(tall,tool);
            validate(view);
            assert view.blocks.stream().anyMatch(b->b.name().startsWith("tool_")&&b.y()>=3);
        }
        try {
            Tools539.show(source, "mallet");
            throw new AssertionError("unknown tool accepted");
        } catch (IllegalArgumentException expected) {
            // Expected.
        }
        System.out.println("TestTools539 OK");
    }

    static void validate(CurryModel shown){
        var added=shown.blocks.stream().filter(b->b.name().startsWith("tool_")).toList();
        assert !added.isEmpty();
        for(int i=0;i<added.size();i++){
            var a=added.get(i);
            assert a.token()==null;
            assert a.w()>0&&a.h()>0&&a.d()>0:a;
            assert a.x()>=0&&a.y()>=0&&a.z()>=0:a;
            assert a.x()+a.w()<=32&&a.y()+a.h()<=32&&a.z()+a.d()<=32:a;
            for(int j=i+1;j<added.size();j++)assert !overlap(a,added.get(j)):a+" / "+added.get(j);
            for(var b:shown.blocks)if(!b.name().startsWith("tool_"))assert !overlap(a,b):a+" / "+b;
        }
    }

    private static boolean overlap(CurryModel.Block a, CurryModel.Block b) {
        return a.x() < b.x()+b.w() && b.x() < a.x()+a.w()
            && a.y() < b.y()+b.h() && b.y() < a.y()+a.h()
            && a.z() < b.z()+b.d() && b.z() < a.z()+a.d();
    }
}
