package cooking.engine;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.*;
import javax.imageio.ImageIO;

/** Small deterministic check for per-face texture allocation and ingredient detail. */
public final class TestTexture521 {
    public static void main(String[] args)throws Exception{
        var image=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<256;y++)for(int x=0;x<256;x++)image.setRGB(x,y,0xffb97842);
        var bytes=new ByteArrayOutputStream();ImageIO.write(image,"png",bytes);byte[] atlas=bytes.toByteArray();
        var part=new CookingEngine.Part("p0","pan",true,80000,120,150,90,24,"beef",List.of("beef"),null,0,0,0,.2,"sliced",0,0,0,.4,5000,0,0);
        var block=new CurryModel.Block("beef",4,1,2,3,4,3,2,"p0");
        var texture=new Texture521(List.of(block),Map.of("p0",new Plate512.Face(.7,.3,true)),List.of(part),Map.of("p0","cut"),List.of("knife p0 cut"),17);
        int[] ids=texture.indices(block);
        assert ids!=null&&ids.length==6;
        assert Arrays.stream(ids).allMatch(id->id>=64);
        assert Arrays.stream(ids).distinct().count()>1;
        var pages=texture.pages(atlas);
        assert pages.size()==1;
        var rendered=ImageIO.read(new java.io.ByteArrayInputStream(pages.getFirst()));
        assert rendered.getWidth()==256&&rendered.getHeight()==256;
        assert rendered.getRGB((ids[0]-64)%8*32+16,(ids[0]-64)/8*32+16)!=rendered.getRGB((ids[1]-64)%8*32+16,(ids[1]-64)/8*32+16);
        // The atlas may contain transparent pixels on the skin. A freshly cut interior must be solid.
        var clear=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        var meal=TestCraft59.make("layer beef 100;section p0 stroke 16 16 90");
        var pieces=meal.blocks();
        var palette=meal.palette(pieces);
        var planes=palette.images(clear);
        var slice=pieces.stream().filter(b->ServingGrid.biteMask(b.name())!=0).findFirst().orElseThrow();
        for(int face:palette.interior(slice)){
            var page=planes.get(face/64-1);
            for(int y=0;y<32;y++)for(int x=0;x<32;x++)
                assert page.getRGB(face%8*32+x,face%64/8*32+y)>>>24==255:"hole in section "+face;
        }
        System.out.println("TestTexture521 OK");
    }
}
