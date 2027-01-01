package cooking.engine;

import java.io.ByteArrayInputStream;
import java.util.*;
import javax.imageio.ImageIO;
import static cooking.engine.TestCraft59.make;

public final class TestSurface577 {
    public static void main(String[] args)throws Exception{
        for(String material:List.of("beef","fish")){
            var meal=make("layer "+material+" 90");
            boolean fat=material.equals("beef");
            var layer=new CurryModel.Block("layer_layer",fat?41:40,8,5,8,16,1,16,"p0");
            var texture=new Texture521(List.of(layer),Map.of("p0",new Plate512.Face(0,.94,false)),
                meal.snapshot().parts(),Map.of(),List.of(),29);
            var page=ImageIO.read(new ByteArrayInputStream(texture.pages(CurryModel.atlas()).get(0)));
            int[] ids=texture.indices(layer);
            int cold=0,charred=0;
            for(int y=8;y<24;y++)for(int x=8;x<24;x++){
                int raw=page.getRGB((ids[0]%8)*32+x,y),hot=page.getRGB((ids[1]%8)*32+x,y);
                if(fat?(raw>>8&255)>185:(raw&255)>(raw>>16&255)+30)cold++;
                if((hot>>16&255)<90&&(hot>>8&255)<65)charred++;
            }
            assert cold>190:material+" lost its unheated fat or skin: "+cold;
            assert charred>100:material+" missing contact-side char: "+charred;
        }
        System.out.println("TestSurface577 OK");
    }
}
