package cooking.engine;

import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import static cooking.engine.TestCraft59.make;

public final class TestFinish597 {
    static BufferedImage tile(CurryModel.Meal m,String token,int base,boolean inside,boolean across,byte[] atlas)throws Exception{
        return tile(m,token,base,inside,across,atlas,0);
    }
    static BufferedImage tile(CurryModel.Meal m,String token,int base,boolean inside,boolean across,byte[] atlas,double heat)throws Exception{
        var block=new CurryModel.Block("layer_layer",base,8,3,8,16,7,16,token);
        var texture=new Texture521(List.of(block),Map.of(token,new Plate512.Face(heat,.62,across)),
            m.snapshot().parts(),Map.of(),List.of(),29,m.qualitySurface().doughs,m.qualitySurface().phase);
        int id=inside?texture.interior(block)[0]:texture.indices(block)[0];
        var page=ImageIO.read(new ByteArrayInputStream(texture.pages(atlas).getFirst()));
        return page.getSubimage(id%8*32,(id%64)/8*32,32,32);
    }
    static int mean(BufferedImage image,int channel){
        int sum=0;
        for(int y=8;y<24;y++)for(int x=8;x<24;x++)sum+=image.getRGB(x,y)>>channel&255;
        return sum/256;
    }
    public static void main(String[] args)throws Exception{
        var source=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<256;y++)for(int x=0;x<256;x++)source.setRGB(x,y,(x%4*85<<24)|0xfffce9);
        var out=new ByteArrayOutputStream();ImageIO.write(source,"png",out);byte[] atlas=out.toByteArray();
        var serving=CurryModel.atlas();
        for(String green:List.of("jp06072","jp06077","jp06276","jp06095","jp06239")){
            var soup=make("ware bowl;pour water 120;layer "+green+" 50;blend p0,p1 100");
            var blocks=soup.blocks();
            var palette=soup.palette(blocks);
            var b=blocks.stream().filter(it->"p0".equals(it.token())).findFirst().orElseThrow();
            int index=palette.indices(b)[0];
            var page=ImageIO.read(new ByteArrayInputStream(palette.pages(serving).get(index/64-1)));
            var greenSoup=page.getSubimage(index%8*32,(index%64)/8*32,32,32);
            assert mean(greenSoup,8)>mean(greenSoup,16)+20&&mean(greenSoup,24)>215:green;
        }
        var oil=make("pour oil 40");
        int waterAlpha=mean(tile(make("pour water 80"),"p0",45,false,false,serving),24);
        int oilAlpha=mean(tile(oil,"p0",29,false,false,serving),24);
        int stockAlpha=mean(tile(make("pour stock409 80"),"p0",45,false,false,serving),24);
        assert 0<waterAlpha&&waterAlpha<oilAlpha&&oilAlpha<stockAlpha&&stockAlpha<255;
        assert oil.render(serving).contains("\"opticalLayer\":3");
        assert !make("layer water 30;layer oil 40;whisk p0,p1 emulsify 10").render(serving).contains("\"opticalLayer\":");
        var tofu=tile(make("ware pot;pour water 500;layer tofu 65;size p1 12 8 4;simmer p0,p1 600 100"),"p1",57,false,false,serving);
        assert mean(tofu,0)>185&&mean(tofu,16)-mean(tofu,8)<25;
        String gel="ware pot;layer water 180;layer flour 12;phase p0,p1 thicken 240";
        var hot=tile(make(gel),"p0",59,false,false,serving);
        var cold=tile(make(gel+";store chill 1800"),"p0",59,false,false,serving);
        assert mean(hot,8)>170&&mean(hot,16)-mean(hot,8)<25;
        assert mean(cold,0)>mean(hot,0)+6&&mean(cold,24)>mean(hot,24)+8;
        String mix="ware pot;layer water 120;layer oil 25;phase p0,p1 emulsify ";
        var weak=tile(make(mix+"4"),"p1",61,false,false,serving);
        var creamy=tile(make(mix+"90"),"p1",61,false,false,serving);
        assert mean(creamy,0)>mean(weak,0)+35&&mean(creamy,8)>210;
        var milk=tile(make("pour milk 80"),"p0",42,false,false,serving);
        var foam=tile(make("layer cream 80;whisk p0 foam 65"),"p0",62,false,false,serving);
        assert mean(milk,24)>245&&mean(milk,0)>210&&mean(foam,0)>220;
        int bubbles=0;
        for(int y=8;y<24;y++)for(int x=8;x<24;x++)if((foam.getRGB(x,y)&255)<215)bubbles++;
        assert bubbles>10&&bubbles<100:bubbles;
        String onion="pour water 500;layer onion 65";
        var raw=make(onion);
        int base=raw.blocks().stream().filter(b->"p1".equals(b.token())).findFirst().orElseThrow().tile();
        var fresh=tile(raw,"p1",base,false,false,atlas);
        var cooked=make(onion+";simmer p0,p1 300 95");
        var soft=tile(cooked,"p1",base,false,false,atlas);
        assert !raw.render(atlas).contains("\"transmission\":");
        assert cooked.render(atlas).contains("\"transmission\":");
        assert mean(fresh,0)>mean(soft,0)+20;
        for(int x=0;x<32;x++)assert soft.getRGB(x,16)>>>24==x%4*85;
        for(String ingredient:List.of("tomato","jp06212","jp06191","onion","jp06245","jp06247","jp06061")){
            var veg=make("pour water 500;layer "+ingredient+" 65;simmer p0,p1 300 95");
            var flesh=tile(veg,"p1",57,false,false,serving);
            int r=mean(flesh,16),g=mean(flesh,8),b=mean(flesh,0);
            boolean natural=switch(ingredient){
                case "tomato","jp06247" -> r>g+70&&r>b+70;
                case "jp06212" -> r>g+70&&g>b+35;
                case "jp06191" -> b>g+15&&r>g+15;
                case "onion" -> r>=g&&g>170&&b>120;
                default -> g>r+15&&g>b+30;
            };
            assert natural:ingredient+" "+r+","+g+","+b;
            if(ingredient.equals("jp06191")){
                var cut=tile(veg,"p1",57,true,false,serving);
                var original=tile(veg,"p1",36,true,false,serving);
                assert Math.abs(mean(cut,8)-mean(original,8))<5;
                var seared=tile(veg,"p1",57,false,false,serving,.8);
                assert mean(seared,0)<b-20;
            }
        }
        String fish="layer fish 60;size p0 14 5 3;layer flour 20;batter p1,p0 85;pour oil 40";
        var wet=tile(make(fish),"p0",63,false,false,atlas);
        var fried=tile(make(fish+";fry p2,p0,p1 60 170"),"p0",63,false,false,atlas);
        assert mean(wet,0)>mean(fried,0)+25;
        assert mean(fried,16)>mean(fried,8)+35&&mean(fried,8)>mean(fried,0)+50;
        var steak=make("layer beef 180;size p0 12 10 7;pan p0 sear 140 230");
        var rare=tile(steak,"p0",48,true,false,atlas);
        var done=tile(steak,"p0",53,true,false,atlas);
        assert mean(rare,16)-mean(rare,8)>mean(done,16)-mean(done,8)+15;
        var along=tile(steak,"p0",53,false,false,atlas);
        var across=tile(steak,"p0",53,false,true,atlas);
        int marks=0;
        for(int y=8;y<24;y++)for(int x=8;x<24;x++)if((x+y/3)%7<2&&(y+x/3)%7>=2
                &&(along.getRGB(x,y)>>16&255)+15<(across.getRGB(x,y)>>16&255))marks++;
        assert marks>20:marks;
    }
}
