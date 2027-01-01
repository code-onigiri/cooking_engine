package cooking.engine;

/** Executable assertions for hand-held pan gestures. */
public final class TestPanOps {
    private static CurryModel.Meal pan(String script)throws Exception{
        var meal=CurryModel.Meal.empty();
        meal.apply("ware pan");
        for(String line:script.split(";"))if(!line.isBlank())meal.apply(line.strip());
        return meal;
    }
    private static double centreX(CurryModel.Meal meal,String token){
        double cells=0,sum=0;
        for(var b:meal.qualityBlocks())if(token.equals(b.token())){
            double volume=b.w()*b.h()*b.d();
            cells+=volume;sum+=volume*(b.x()+b.w()/2.);
        }
        return sum/cells;
    }
    private static long mass(CurryModel.Meal meal){
        return meal.snapshot().activeMg();
    }
    private static void rejects(CurryModel.Meal meal,PanOps.Gesture gesture,int x,int z,int intensity){
        try{
            PanOps.apply(meal,gesture,x,z,intensity);
            throw new AssertionError("accepted "+gesture);
        }catch(IllegalArgumentException e){
            if(e.getMessage()==null)throw new AssertionError("empty rejection");
        }catch(Exception e){throw new AssertionError(e);}
    }

    public static void main(String[] args)throws Exception{
        var gentle=pan("scoop rice 120;size p0 12 10 3");
        var hard=pan("scoop rice 120;size p0 12 10 3");
        double start=centreX(gentle,"p0");
        var soft=PanOps.apply(gentle,PanOps.Gesture.SHAKE,1,0,25);
        var strong=PanOps.apply(hard,PanOps.Gesture.SHAKE,1,0,95);
        assert mass(gentle)==120000&&mass(hard)==120000;
        assert Math.abs(centreX(gentle,"p0")-start)<Math.abs(centreX(hard,"p0")-start)+.01:
            "strong shake moves farther "+centreX(gentle,"p0")+"/"+centreX(hard,"p0")+" from "+start;
        assert soft.spilledMg()==0&&strong.spilledMg()==0;

        var pooled=pan("pour oil 70;layer potato 90 18 16;size p1 7 7 3");
        double oilStart=centreX(pooled,"p0");
        var tilted=PanOps.apply(pooled,PanOps.Gesture.TILT,1,0,70);
        assert centreX(pooled,"p0")>oilStart:"oil pools downwind";
        assert mass(pooled)+tilted.spilledMg()==160000:"tilt conserves or accounts for mass";

        var rimOil=pan("pour oil 50 24 16");
        long oilBefore=mass(rimOil);
        var spilledOil=PanOps.apply(rimOil,PanOps.Gesture.TILT,1,0,100);
        assert spilledOil.spilledMg()>0&&mass(rimOil)+spilledOil.spilledMg()==oilBefore:
            "hard tilt spills only the oil that crosses the rim";
        assert spilledOil.residueMg()>0:"oil film remains for scraping";

        var light=pan("layer beef 70;size p0 10 8 3");
        var heavy=pan("layer beef 180;size p0 15 11 4");
        var lightResult=PanOps.apply(light,PanOps.Gesture.FLIP,1,0,72);
        var heavyResult=PanOps.apply(heavy,PanOps.Gesture.FLIP,1,0,72);
        assert lightResult.flipped():"light piece turns at moderate intensity";
        assert !heavyResult.flipped():"heavy piece resists the same flick";
        assert mass(light)==70000&&mass(heavy)==180000;

        var sheet=pan("layer egg 90;size p0 15 12 2;pan p0 sear 75 145");
        rejects(sheet,PanOps.Gesture.FOLD,0,0,20);
        var folded=PanOps.apply(sheet,PanOps.Gesture.FOLD,0,0,92);
        assert folded.spilledMg()==0&&mass(sheet)==90000;
        int left=32,right=-1;for(var b:sheet.qualityBlocks())if("p0".equals(b.token())){
            left=Math.min(left,b.x());right=Math.max(right,b.x()+b.w());
        }
        assert right-left<7:"fold narrows the sheet to "+(right-left);
        var saved=CurryModel.Meal.load(sheet.save());
        assert mass(saved)==90000&&saved.qualityBlocks().equals(sheet.qualityBlocks()):"folded pan meal survives replay";

        var rim=pan("layer beef 18 24 16;size p0 3 3 1");
        var jumped=PanOps.apply(rim,PanOps.Gesture.JUMP,1,0,100);
        assert jumped.spilledMg()==18000&&mass(rim)==0:"hard rim flick spills the light piece";
        System.out.println("TestPanOps OK: shake/tilt/flip/fold/jump");
    }
}
