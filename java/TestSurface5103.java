package cooking.engine;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.*;
import javax.imageio.ImageIO;
import static cooking.engine.TestCraft59.make;

/** Sample generated 32px tiles, including the cut faces of individually labelled tissues. */
public final class TestSurface5103 {
    private record Color(int r,int g,int b){}
    private static BufferedImage render(String script,String tissue,int tile,boolean cut,double heat,boolean across)throws Exception{
        var meal=make(script);
        var block=new CurryModel.Block(tissue,tile,8,4,8,16,6,16,"p0");
        var texture=new Texture521(List.of(block),Map.of("p0",new Plate512.Face(heat,0,across)),
            meal.snapshot().parts(),Map.of(),List.of(),29);
        int id=(cut?texture.interior(block):texture.indices(block))[0];
        var image=ImageIO.read(new ByteArrayInputStream(texture.pages(CurryModel.atlas()).getFirst()));
        return image.getSubimage(id%8*32,id%64/8*32,32,32);
    }
    private static Color sample(String food,String tissue,int tile,boolean cut,double heat)throws Exception{
        var image=render("layer "+food+" 90",tissue,tile,cut,heat,false);
        int r=0,g=0,b=0;
        for(int y=8;y<24;y++)for(int x=8;x<24;x++){
            int rgb=image.getRGB(x,y);
            r+=rgb>>16&255;g+=rgb>>8&255;b+=rgb&255;
        }
        return new Color(r/256,g/256,b/256);
    }
    private static int contrast(BufferedImage tile,int dx,int dy){
        int sum=0;
        for(int y=8;y<23;y++)for(int x=8;x<23;x++)
            sum+=Math.abs((tile.getRGB(x,y)>>8&255)-(tile.getRGB(x+dx,y+dy)>>8&255));
        return sum;
    }
    public static void main(String[] args)throws Exception{
        var salmon=sample("jp10134","fiber",46,true,0);
        var raw=render("layer jp06214 90","pulp",7,true,0,false);
        var seared=render("layer jp06214 90","pulp",7,true,1,false);
        assert raw.getRGB(16,16)==seared.getRGB(16,16):"searing the outside must not toast the root core";
        assert (seared.getRGB(8,16)>>16&255)<(raw.getRGB(8,16)>>16&255):"cut edge should retain the sear";
        var tuna=sample("jp10253","fiber",46,true,0);
        var cod=sample("jp10205","fiber",46,true,0);
        assert salmon.r>tuna.r+40&&cod.b>salmon.b+50;
        var back=sample("jp10154","skin",40,false,0);
        var belly=sample("jp10154","skin",56,false,0);
        assert back.b>back.r+30&&belly.g>back.g+70;
        var skin=sample("thigh","skin",56,false,0);
        assert skin.g>sample("thigh","fiber",12,false,0).g+20;
        assert skin.g>sample("thigh","skin",56,false,.7).g+60;
        assert sample("belly","fat",41,true,0).b>sample("beef","fat",41,true,0).b+20;
        assert sample("jp06214","core",24,true,0).g>sample("jp06214","pulp",7,true,0).g+40;
        assert sample("jp06061","vein",11,true,0).r>sample("jp06061","leaf",20,true,0).r+70;
        for(String fruit:List.of("jp07006","jp07176")){
            var pulp=sample(fruit,"pulp",38,true,0);
            assert pulp.g>sample(fruit,"seed",40,true,0).g+70;
            assert pulp.g>sample(fruit,"skin",20,false,0).g+70;
        }
        var along=render("layer beef 90","fiber",4,true,0,false);
        var across=render("layer beef 90","fiber",4,true,0,true);
        assert contrast(along,0,1)>contrast(along,1,0);
        assert contrast(across,1,0)>contrast(across,0,1);
        assert sample("jp10134","fat",41,true,0).g>salmon.g+55;
        var seeds=render("layer jp07176 90","seed",24,true,0,false);
        assert contrast(seeds,1,0)>225*18:"apple seeds need distinct pockets";
        String coat="layer fish 60;size p0 14 5 3;layer flour 20;batter p1,p0 85;pour oil 40";
        var wet=render(coat,"coat",63,false,0,false);
        var fried=render(coat+";fry p2,p0,p1 60 170","coat",63,false,0,false);
        assert contrast(fried,0,1)>contrast(wet,0,1)*1.5:"fried blisters should stand out from wet batter";
        var fresh=render("layer thigh 90","skin",56,false,0,false);
        var hot=render("layer thigh 90","skin",56,false,.48,false);
        assert contrast(hot,1,0)>contrast(fresh,1,0)*1.3:"skin wrinkles deepen with heat";
        System.out.println("TestSurface5103 OK");
    }
}
