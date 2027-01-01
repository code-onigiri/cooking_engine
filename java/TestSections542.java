package cooking.engine;

import java.io.ByteArrayInputStream;
import java.awt.image.BufferedImage;
import java.util.*;
import javax.imageio.ImageIO;
import static cooking.engine.TestCraft59.make;

/** Deterministic replay checks for world-space interior texture structure. */
public final class TestSections542 {
    private static final class Render {
        final CurryModel.Meal meal;final Texture521 texture;final List<byte[]> pages;final List<CurryModel.Block> blocks;
        private final Map<Integer,BufferedImage> decoded=new HashMap<>();
        Render(CurryModel.Meal meal,String script)throws Exception{
            this(meal,script,meal.blocks(),Map.of());
        }
        Render(CurryModel.Meal meal,String script,List<CurryModel.Block> blocks,Map<String,Plate512.Face> heat)throws Exception{
            this.meal=meal;this.blocks=blocks;
            texture=new Texture521(blocks,heat,meal.snapshot().parts(),Map.of(),List.of(script.split(";")),29,meal.qualitySurface().doughs,meal.qualitySurface().phase);
            pages=texture.pages(CurryModel.atlas());
        }
        BufferedImage image(int id)throws Exception{
            int local=id-64,page=local/64;
            return decoded.computeIfAbsent(page,k->{
                try{return ImageIO.read(new ByteArrayInputStream(pages.get(k)));}
                catch(java.io.IOException e){throw new IllegalStateException(e);}
            });
        }
        int rgb(int id,int x,int y)throws Exception{
            int local=(id-64)%64;
            return image(id).getRGB((local%8)*32+x,(local/8)*32+y);
        }
        double[] mean(int id,int cx,int cz,int radius)throws Exception{
            double[] out=new double[3];int n=0;
            for(int z=cz-radius;z<=cz+radius;z++)for(int x=cx-radius;x<=cx+radius;x++){
                if(x<0||x>31||z<0||z>31)continue;
                int rgb=rgb(id,x,z);out[0]+=rgb>>16&255;out[1]+=rgb>>8&255;out[2]+=rgb&255;n++;
            }
            for(int i=0;i<3;i++)out[i]/=n;return out;
        }
    }

    private static Render render(String script)throws Exception{
        return new Render(make(script),script);
    }
    private static int[] bounds(Render render,String token){
        int l=32,f=32,r=-1,k=-1;
        for(var b:render.meal.blocks())if(token.equals(b.token())){
            l=Math.min(l,b.x());f=Math.min(f,b.z());r=Math.max(r,b.x()+b.w()-1);k=Math.max(k,b.z()+b.d()-1);
        }
        if(r<0)throw new AssertionError("missing "+token);
        return new int[]{l,f,r,k};
    }
    private static int interior(Render render,String token){
        CurryModel.Block best=null;
        for(var b:render.blocks)if(token.equals(b.token())&&render.texture.interior(b)!=null&&(best==null||b.w()*b.h()*b.d()>best.w()*best.h()*best.d()))best=b;
        if(best==null)throw new AssertionError("missing interior "+token);
        return render.texture.interior(best)[0];
    }
    private static boolean inside(int x,int z,int[] bounds,double radius){
        double cx=(bounds[0]+bounds[2]+1)/2.,cz=(bounds[1]+bounds[3]+1)/2.;
        double rx=Math.max(.5,(bounds[2]-bounds[0]+1)/2.),rz=Math.max(.5,(bounds[3]-bounds[1]+1)/2.);
        double dx=(x+.5-cx)/rx,dz=(z+.5-cz)/rz;
        return dx*dx+dz*dz<radius;
    }
    private static double brightness(int rgb){return ((rgb>>16&255)+(rgb>>8&255)+(rgb&255))/3.;}
    private static double poreDensity(Render render,int id,int[] bounds)throws Exception{
        int inside=0,dark=0;
        for(int z=0;z<32;z++)for(int x=0;x<32;x++)if(inside(x,z,bounds,.78)){
            inside++;int rgb=render.rgb(id,x,z),r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;
            if(r<150&&g<115&&b<88)dark++;
        }
        return dark/(double)Math.max(1,inside);
    }

    private static void meat()throws Exception{
        var raw=render("layer beef 90");var cooked=render("layer beef 90;pan p0 sear 130 190");
        int rawId=interior(raw,"p0"),cookedId=interior(cooked,"p0");
        int[] rb=bounds(raw,"p0"),cb=bounds(cooked,"p0");
        double[] rare=raw.mean(rawId,(rb[0]+rb[2])/2,(rb[1]+rb[3])/2,1);
        double[] done=cooked.mean(cookedId,(cb[0]+cb[2])/2,(cb[1]+cb[3])/2,1);
        assert rare[0]-rare[1]>done[0]-done[1]+12:"raw center should stay distinctly redder";
        int cx=(cb[0]+cb[2])/2,cz=(cb[1]+cb[3])/2,edge=cb[2]-1;
        assert brightness(cooked.rgb(cookedId,cx,cz))>brightness(cooked.rgb(cookedId,edge,cz)):"cooked rim should be darker than the center";
    }

    private static void egg()throws Exception{
        String script="layer egg 50 11 19;pan p0 sear 90 160";
        var egg=render(script);
        int id=interior(egg,"p0");
        double[] center=egg.mean(id,11,19,1),atlas=egg.mean(id,16,16,1);
        assert center[2]+45<atlas[2]&&center[1]<atlas[1]:"yolk follows the off-center egg, not the atlas center";

        var cut=render(script+";knife p0 cut 2");
        var colors=new HashSet<Integer>();int tokens=0;
        for(var part:cut.meal.snapshot().parts())if(Material58.role(part,"egg")){
            colors.add(cut.rgb(interior(cut,part.token()),11,19));tokens++;
        }
        assert tokens>=2&&colors.size()==1:"knife children lost the common egg center: "+tokens+" pieces";
    }

    private static void bread()throws Exception{
        var plain=render("layer loaf 60");var proofed=render("layer loaf 60;proof p0 1800 32");
        double before=poreDensity(plain,interior(plain,"p0"),bounds(plain,"p0"));
        double after=poreDensity(proofed,interior(proofed,"p0"),bounds(proofed,"p0"));
        assert after>before*1.35+.015:"proofing should enlarge and multiply crumb pores: "+before+" -> "+after;

        var unbaked=proofed;
        var baked=render("layer loaf 60;proof p0 1800 32;bake p0 180 200");
        var rawBlock=unbaked.meal.blocks().stream().filter(b->"p0".equals(b.token())).max(Comparator.comparingInt(b->b.w()*b.h()*b.d())).orElseThrow();
        var bakedBlock=baked.meal.blocks().stream().filter(b->"p0".equals(b.token())).max(Comparator.comparingInt(b->b.w()*b.h()*b.d())).orElseThrow();
        int rawId=unbaked.texture.indices(rawBlock)[0],bakedId=baked.texture.indices(bakedBlock)[0];
        double rawMean=0,bakedMean=0,low=255,high=0;
        for(int z=0;z<32;z++)for(int x=0;x<32;x++){
            rawMean+=brightness(unbaked.rgb(rawId,x,z));
            double lum=brightness(baked.rgb(bakedId,x,z));bakedMean+=lum;low=Math.min(low,lum);high=Math.max(high,lum);
        }
        assert bakedMean<rawMean-5*1024:"bake should toast the crust";
        assert high-low>30:"bake tones should be visibly mottled";
    }

    private static void vegetables()throws Exception{
        var onion=render("layer onion 50");
        int onionId=interior(onion,"p0");int[] ob=bounds(onion,"p0");
        int z=(ob[1]+ob[3])/2;double low=255,high=0;
        for(int x=ob[0]+1;x<ob[2];x++){
            double lum=brightness(onion.rgb(onionId,x,z));low=Math.min(low,lum);high=Math.max(high,lum);
        }
        assert high-low>25:"onion needs readable concentric layers";

        var tomato=render("layer tomato 50");
        int tomatoId=interior(tomato,"p0");int[] tb=bounds(tomato,"p0");int seeds=0;
        for(int zz=0;zz<32;zz++)for(int x=0;x<32;x++)if(inside(x,zz,tb,.8)){
            int rgb=tomato.rgb(tomatoId,x,zz),r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;
            if(r>210&&g>145&&b<150)seeds++;
        }
        assert seeds>0:"tomato needs pale seeds in its locules";

        var carrot=render("layer jp06214 50");
        int carrotId=interior(carrot,"p0");int[] cb=bounds(carrot,"p0");
        int cx=(cb[0]+cb[2])/2,cz=(cb[1]+cb[3])/2;
        int mid=cx+Math.max(1,(cb[2]-cb[0]+1)/3);
        double[] core=carrot.mean(carrotId,cx,cz,1),flesh=carrot.mean(carrotId,mid,cz,1);
        assert core[0]+core[1]+core[2]>flesh[0]+flesh[1]+flesh[2]+20:"carrot core should contrast with the root flesh";
    }

    private static void layers()throws Exception{
        // Fix the cut dimensions so every layer occupies at least one texel.
        var block=new CurryModel.Block("slice",4,4,5,8,13,7,9,"p0");
        var beef=make("layer beef 90;knife p0 cut 2");
        var cold=new Render(beef,"",List.of(block),Map.of());
        var hot=new Render(beef,"",List.of(block),Map.of("p0",new Plate512.Face(1,0,false)));
        int id=cold.texture.interior(block)[3],seared=hot.texture.interior(block)[3];
        double top=brightness(cold.rgb(id,10,20)),middle=brightness(cold.rgb(id,10,23));
        assert top>middle+45:"fat cap belongs above the muscle";
        assert top-brightness(hot.rgb(seared,10,20))>40:"top heat should brown the cap";
        assert Math.abs(middle-brightness(hot.rgb(seared,10,23)))<15:"searing should spare the center";

        var fish=new Render(make("layer fish 90;knife p0 cut 2"),"",List.of(block),Map.of());
        int fillet=fish.texture.interior(block)[4];
        int skin=fish.rgb(fillet,12,26),flesh=fish.rgb(fillet,12,23);
        assert (skin&255)>(skin>>16&255)&&brightness(skin)+20<brightness(flesh):"skin should be a cool dark bottom layer";

        var lotus=new Render(make("layer jp06317 90"),"",List.of(block),Map.of());
        int root=lotus.texture.interior(block)[0];
        assert brightness(lotus.rgb(root,10,12))<100&&brightness(lotus.rgb(root,14,12))<100
            &&brightness(lotus.rgb(root,12,12))>160:"lotus channels should surround a solid partition";

        var split=make("layer jp06317 90;knife p0 cut 2");
        String child=split.snapshot().parts().stream().filter(p->!p.token().equals("p0")).findFirst().orElseThrow().token();
        var left=new CurryModel.Block("slice",4,4,5,8,7,7,9,"p0");
        var right=new CurryModel.Block("slice",4,11,5,8,13,7,9,child);
        var cut=new Render(split,"",List.of(left,right),Map.of());
        int east=cut.texture.interior(left)[4],west=cut.texture.interior(right)[5];
        assert brightness(cut.rgb(east,12,23))>160&&cut.rgb(east,12,23)==cut.rgb(west,12,23):
            "opposing off-center cuts should show the same partition, not the central channel";
    }

    private static void juices()throws Exception{
        var meal=render("layer beef 100;bake p0 180 190");
        var juice=meal.meal.blocks().stream().filter(b->b.name().equals("juices")).findFirst().orElseThrow();
        int id=meal.texture.indices(juice)[0],glints=0;double meanR=0,meanG=0,meanB=0;
        for(int z=0;z<32;z++)for(int x=0;x<32;x++){
            int rgb=meal.rgb(id,x,z),r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;
            meanR+=r;meanG+=g;meanB+=b;
            if(r>210&&g>135&&g<220&&b<130)glints++;
        }
        meanR/=1024;meanG/=1024;meanB/=1024;
        assert meanR>100&&meanR>meanG*1.35&&meanG>35&&meanG<125&&meanG>meanB*1.3&&meanB<90:"juices should be amber brown, not yellow: "+meanR+","+meanG+","+meanB;
        assert glints>2:"juices need sparse fat glints";
    }

    public static void main(String[] args)throws Exception{
        meat();egg();bread();vegetables();layers();juices();
        System.out.println("TestSections542 OK: doneness, egg centering, proof pores, vegetable anatomy, juices and crust tones");
    }
}
