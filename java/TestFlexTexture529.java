package cooking.engine;

import java.util.*;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;

public final class TestFlexTexture529 {
    public static void main(String[] args)throws Exception{
        var atlas=CurryModel.atlas();var colors=new HashSet<Integer>();
        for(String key:List.of("jp01039","jp01048","jp01128","jp01044","jp01064")){
            var meal=TestCraft59.make("layer "+key+" 80;lift p0 12");var blocks=meal.blocks();
            var texture=new Texture521(blocks,Map.of(),meal.snapshot().parts(),Map.of(),List.of(),29);
            var utensil=blocks.stream().filter(Noodles529::tool).findFirst().orElseThrow();
            assert texture.indices(utensil)==null;
            var food=blocks.stream().filter(b->"p0".equals(b.token())).findFirst().orElseThrow();
            int tile=texture.indices(food)[0]-64;
            var page=ImageIO.read(new ByteArrayInputStream(texture.pages(atlas).get(tile/64)));
            assert colors.add(page.getRGB(tile%8*32+16,tile%64/8*32+16)):key;
        }
        System.out.println("TestFlexTexture529 OK: five distinct noodle palettes");
    }
}
