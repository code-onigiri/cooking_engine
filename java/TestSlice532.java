package cooking.engine;

import java.util.*;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import static cooking.engine.TestCraft59.make;

public class TestSlice532 {
    private static int color(String steps)throws Exception{
        var m=make(steps);var blocks=m.blocks();
        var t=new Texture521(blocks,Map.of(),m.snapshot().parts(),Map.of(),List.of(),17);
        var pages=t.pages(CurryModel.atlas());
        var food=blocks.stream().filter(b->"p0".equals(b.token())).toList();
        for(var b:food)assert t.interior(b)!=null:steps+" "+b;
        if(steps.contains("fry")){
            var coating=food.stream().max(Comparator.comparingInt(b->b.y()+b.h())).orElseThrow();
            int top=t.indices(coating)[0]-64;
            var page=ImageIO.read(new ByteArrayInputStream(pages.get(top/64)));
            int rgb=page.getRGB(top%8*32+16,top%64/8*32+16);
            assert (rgb>>16&255)>100:"fried coating was rendered black";
        }
        int id=t.interior(food.getFirst())[3]-64;
        var image=ImageIO.read(new ByteArrayInputStream(pages.get(id/64)));
        return image.getRGB(id%8*32+16,id%64/8*32+16);
    }
    public static void main(String[] args)throws Exception{
        int raw=color("layer beef 90"),cooked=color("layer beef 90;pan p0 sear 130 190");
        assert raw!=cooked;
        var colors=Set.of(raw,cooked,color("layer loaf 80;knife p0 cut 2"),color("layer tomato 80"),color("layer fish 60;layer flour 15;batter p1,p0 70;pour oil 45;fry p2,p0 90 175"));
        System.out.println("TestSlice532 OK: "+colors.size()+" distinct center pixels");
    }
}
