package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestCook597 {
    public static void main(String[] args)throws Exception{
        String coated="layer fish 60;size p0 14 5 3;layer flour 20;batter p1,p0 85;pour oil 40";
        var raw=make(coated);
        var fried=make(coated+";fry p2,p0,p1 60 170");
        assert TestCoat549.shell(fried)>TestCoat549.shell(raw);
        assert volume(fried,"p2")==volume(raw,"p2");
        reject(raw,"fry p2,p0 60 100");
        String plain="pour oil 50;layer fish 50";
        var oil=make("pour oil 25;pour oil 25;layer fish 40;fry p0,all 30 155");
        assert oil.snapshot().parts().size()==2&&oil.snapshot().grossMg()==90000;
        assert oil.blocks().stream().noneMatch(b->"p1".equals(b.token()));
        oil.apply("fry p0,all 30 175");
        assert oil.snapshot().grossMg()==90000&&oil.snapshot().parts().stream().filter(Craft59::fryingOil).count()==1;
        assert volume(make(plain+";fry p0,p1 120 180"),"p1")==volume(make(plain),"p1");

        String pot="pour water 500;layer potato 65;size p1 6 6 5";
        var brief=make(pot+";simmer p0,p1 30 95");
        var stewed=make(pot+";simmer p0,p1 600 100;simmer p0,p1 600 100");
        assert !brief.effect().contains("煮崩れ");
        assert stewed.blocks().stream().anyMatch(b->"p1".equals(b.token())&&
                (b.x()<13||b.z()<13||b.x()+b.w()>19||b.z()+b.d()>19));
        assert stewed.snapshot().activeMg()+stewed.snapshot().vaporMg()==565000;
        reject(brief,"simmer p0,p1 601 95");

        String bath="pour water 500;layer ",shape=" 65;size p1 12 8 4",heat=";simmer p0,p1 600 100";
        var root=make(bath+"potato"+shape+heat);
        assert root.effect().contains("角が丸くなった"):root.effect();
        var beef=make(bath+"beef"+shape+heat);
        assert volume(beef,"p1")<12*8*4&&beef.snapshot().grossMg()==565000;
        var fish=make(bath+"fish"+shape+heat);
        var tofu=make(bath+"tofu"+shape+heat);
        assert fish.effect().contains("身がほぐれた"):fish.effect();
        assert tofu.effect().contains("亀裂"):tofu.effect();
        // Multiple flake seams depress more columns than a single gel fracture.
        assert valleys(fish)>valleys(tofu)&&valleys(tofu)>0;
        reject(tofu,"boil p0,p1 600 101");
    }

    private static int valleys(CurryModel.Meal m){
        int[] heights=new int[1024];
        for(var b:m.blocks())if("p1".equals(b.token()))
            for(int x=b.x();x<b.x()+b.w();x++)for(int z=b.z();z<b.z()+b.d();z++)
                heights[z*32+x]+=b.h();
        int n=0;
        for(int h:heights)if(h>0&&h<4)n++;
        return n;
    }
}
