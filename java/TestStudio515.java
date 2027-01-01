package cooking.engine;

public final class TestStudio515 {
    public static void main(String[] args)throws Exception{
        var atlas=CurryModel.atlas();
        String pot="use pot pot\nadd water 220\nadd soy 10\nadd chicken 90\ncook simmer 180 95 0.3\nplate\nscoop rice 120";
        var m=CurryModel.script(pot.lines().toList(),false);long gross=m.snapshot().grossMg();
        assert m.sources().size()==2;
        m.apply("take pour pot main 30 16 16");
        assert Math.abs(m.snapshot().activeMg()-150000)<10&&m.snapshot().grossMg()==gross;
        assert !m.dish().name().contains("炒め"):m.dish();
        m.bite(16,16,3);assert m.sources().stream().allMatch(p->p.vessel().equals("pot"));
        String state=Studio515.scene("prefer 甘味=0.3\n"+pot+"\ntake pour pot main 30 16 16\nbite 16 16 3",atlas);
        assert state.contains("data:image/png;base64,")&&state.contains("\"bite\":{")&&state.contains("\"sources\":[{");
        for(String s:new String[]{"use file pot\nstore 1 9000\nplate","plate\nlayer beef 20\nrest p0 7201","plate\nscoop rice -1","plate\nplate","prefer 甘味=NaN\nplate"}){
            try{Studio515.scene(s,atlas);throw new AssertionError(s);}catch(IllegalArgumentException ok){}
        }
        String limit="plate\nlayer oil 40\nlayer jp17073 3\nseason p0,p1 bloom 7200\nlayer jp01012 100";
        for(String op:new String[]{"process p2 mill","process p2 mill 15","season p0,p1 bloom 1"}){
            try{Studio515.scene(limit+"\n"+op,atlas);throw new AssertionError(op);}
            catch(IllegalArgumentException expected){assert expected.getMessage().contains("7200"):expected;}
        }
        var diced=CurryModel.script(java.util.List.of("use pan pan","add beef 60","slice p0 dice 3 10","cook sear 55 160 0.1","plate","take layer pan p0 10 16 16"),false);
        var piece=diced.snapshot().parts().getFirst();
        assert piece.cut().equals("dice")&&TestCraft59.volume(diced,piece.token())<=27;
        assert CurryModel.Meal.load(diced.save()).blocks().equals(diced.blocks());
        System.out.println("5.15: studio, limits, pot transfers and export OK");
    }
}
