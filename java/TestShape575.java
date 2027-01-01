package cooking.engine;

import static cooking.engine.TestCraft59.make;
import static cooking.engine.TestGeometry544.extent;

public class TestShape575 {
    public static void main(String[] args)throws Exception{
        var bun=make("layer jp01213 55");
        assert extent(bun,"p0",16,16)>extent(bun,"p0",22,16);
        assert extent(bun,"p0",22,16)>extent(bun,"p0",23,16);
        var loaf=make("layer loaf 45");
        assert extent(loaf,"p0",8,9)==0 && extent(loaf,"p0",8,16)>0;
        var carrot=make("layer jp06214 55");
        assert extent(carrot,"p0",12,19)>0 && extent(carrot,"p0",20,19)==0;
        for(String food:new String[]{"beef","jp10134"}){
            var meal=make("layer "+food+" 150;size p0 12 8 4");
            int rim=food.equals("beef")?41:40;
            assert meal.blocks().stream().anyMatch(b->"p0".equals(b.token()) && b.tile()==rim && b.z()+b.d()==20);
            assert meal.blocks().stream().anyMatch(b->"p0".equals(b.token()) && b.tile()!=rim && b.y()+b.h()==7);
            assert extent(meal,"p0",10,16)>0 && extent(meal,"p0",21,16)>0;
            assert meal.snapshot().grossMg()==150000;
        }
        System.out.println("TestShape575 OK");
    }
}
