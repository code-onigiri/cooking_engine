package cooking.engine;

import java.io.*;
import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public class TestEgg5229 {
    private static CookingEngine.Part part(Meal m,String id){
        return m.snapshot().parts().stream().filter(p->id.equals(p.token())).findFirst().orElseThrow();
    }
    private static int tile(Meal m,String id,int tile){
        return m.blocks().stream().filter(b->id.equals(b.token())&&b.tile()==tile).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    private static int named(Meal m,String id,String name){
        return m.blocks().stream().filter(b->id.equals(b.token())&&name.equals(b.name())).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    private static double[] center(Meal m,String id){
        double x=0,z=0,n=0;
        for(var b:m.blocks())if(id.equals(b.token())){
            int v=b.w()*b.h()*b.d();x+=v*(b.x()+b.w()/2.);z+=v*(b.z()+b.d()/2.);n+=v;
        }
        return new double[]{x/n,z/n};
    }
    private static Meal legacyMeal(String... lines)throws Exception{
        var in=new DataInputStream(new ByteArrayInputStream(Meal.empty().save()));
        in.readInt();int len=in.readInt();byte[] initial=in.readNBytes(len);
        var bytes=new ByteArrayOutputStream();
        var out=new DataOutputStream(bytes);
        out.writeInt(0x4d454154);out.writeInt(len);out.write(initial);
        out.writeShort(lines.length);
        for(String line:lines)out.writeUTF(line);
        return Meal.load(bytes.toByteArray());
    }

    public static void main(String[] args)throws Exception{
        String egg55="layer egg 55";
        var raw=make(egg55);
        int rawVolume=volume(raw,"p0"),rawYolk=tile(raw,"p0",24),rawWhite=tile(raw,"p0",23);
        int shellCells=(int)Math.round(rawVolume*.10);
        assert rawYolk>0&&rawWhite>0&&part(raw,"p0").product().isEmpty()&&part(raw,"p0").inputs().equals(java.util.List.of("egg"));

        var anatomy=make(egg55+";anatomy p0");
        assert anatomy.snapshot().activeMg()==55000&&volume(anatomy,"p0")==rawVolume;
        assert named(anatomy,"p0","shell")==shellCells;
        assert named(anatomy,"p0","yolk")==rawYolk;
        assert named(anatomy,"p0","white")==rawVolume-rawYolk-shellCells;

        for(int grams:new int[]{10,55,100}){
            var sized=make("layer egg "+grams+";prep p0 crack");
            assert part(sized,"p0").massMg()==grams*900&&part(sized,"p1").massMg()==grams*100;
            assert sized.snapshot().activeMg()==grams*1000L&&sized.snapshot().grossMg()==grams*1000L;
        }
        var cracked=make(egg55+";prep p0 crack");
        assert part(cracked,"p1").product().equals("shell")&&part(cracked,"p1").massMg()==5500;
        assert part(cracked,"p0").massMg()==49500;
        assert volume(cracked,"p1")==shellCells&&volume(cracked,"p0")+volume(cracked,"p1")==rawVolume;
        assert tile(cracked,"p0",24)==rawYolk&&tile(cracked,"p1",56)==shellCells;
        var inspected=make(egg55+";anatomy p0;prep p0 crack");
        assert part(inspected,"p1").massMg()==5500&&volume(inspected,"p1")==shellCells&&tile(inspected,"p0",24)==rawYolk;
        var moved=make(egg55+";prep p0 crack;move p1 24 20");
        assert volume(moved,"p1")==shellCells&&part(moved,"p1").massMg()==5500;
        var parked=make(egg55+";prep p0 crack;prep p1 aside");
        assert parked.snapshot().activeMg()==49500&&parked.snapshot().parkedMg()==5500&&parked.snapshot().grossMg()==55000;
        reject(cracked,"prep p0 crack");reject(cracked,"prep p1 crack");reject(cracked,"prep p1 separate");
        reject(make("layer egg 55;divide p0 2 x"),"prep p0 crack");
        var legacy=legacyMeal("layer egg 55.0 16 16","prep p0 crack");
        assert part(legacy,"p1").product().equals("shell")&&part(legacy,"p1").massMg()==5405;
        assert part(legacy,"p0").massMg()==49595&&legacy.snapshot().activeMg()==55000;
        var migrated=Meal.load(legacy.save());
        assert part(migrated,"p1").massMg()==5405&&part(migrated,"p0").massMg()==49595;
        var newCrack=legacyMeal("layer egg 55.0 16 16");
        newCrack.apply("prep p0 crack");
        assert part(newCrack,"p1").massMg()==5500&&part(newCrack,"p0").massMg()==49500;

        var separated=make(egg55+";prep p0 crack;prep p0 separate");
        assert separated.snapshot().activeMg()==55000&&separated.snapshot().grossMg()==55000;
        assert part(separated,"p0").product().equals("white")&&part(separated,"p0").inputs().equals(java.util.List.of("white"));
        assert part(separated,"p2").product().equals("yolk")&&part(separated,"p2").inputs().equals(java.util.List.of("yolk"));
        assert part(separated,"p0").massMg()==32670&&part(separated,"p2").massMg()==16830;
        assert volume(separated,"p0")+volume(separated,"p1")+volume(separated,"p2")==rawVolume;
        assert tile(separated,"p0",23)>0&&tile(separated,"p0",24)==0&&tile(separated,"p0",41)==0;
        assert tile(separated,"p2",24)==rawYolk&&tile(separated,"p2",23)==0;
        var whiteCenter=center(separated,"p0");var yolkCenter=center(separated,"p2");
        assert Math.hypot(whiteCenter[0]-yolkCenter[0],whiteCenter[1]-yolkCenter[1])>5;
        assert part(cracked,"p0").waterMg()==part(separated,"p0").waterMg()+part(separated,"p2").waterMg();
        assert part(separated,"p0").waterMg()/(double)part(separated,"p0").massMg()>
               part(separated,"p2").waterMg()/(double)part(separated,"p2").massMg();
        reject(make(egg55),"prep p0 separate");
        reject(separated,"prep p0 separate");reject(separated,"prep p2 separate");
        var warmSplit=make(egg55+";prep p0 crack;pan p0 sear 45 140;prep p0 separate");
        String warmYolk=warmSplit.snapshot().parts().stream().filter(p->p.product().equals("yolk")).findFirst().orElseThrow().token();
        assert tile(warmSplit,warmYolk,24)+tile(warmSplit,warmYolk,41)==rawYolk;
        assert tile(warmSplit,"p0",24)==0&&tile(warmSplit,"p0",41)==0;

        var raw60=make("layer egg 60");
        int white60=tile(raw60,"p0",23),yolk60=tile(raw60,"p0",24);
        var cold=make("layer egg 60;pan p0 sear 30 140");
        assert tile(cold,"p0",56)==0&&tile(cold,"p0",41)==0;
        var warming=make("layer egg 60;pan p0 sear 45 140");
        assert tile(warming,"p0",56)>0&&tile(warming,"p0",56)<white60;
        assert tile(warming,"p0",24)+tile(warming,"p0",41)==yolk60;
        var soft=make("layer egg 60;pan p0 sear 60 140");
        assert soft.effect().contains("白身が凝固・黄身は半熟");
        assert tile(soft,"p0",23)==0&&tile(soft,"p0",56)==white60;
        assert tile(soft,"p0",24)>0&&tile(soft,"p0",41)>0&&tile(soft,"p0",24)+tile(soft,"p0",41)==yolk60;
        var hard=make("layer egg 60;pan p0 sear 75 140");
        assert !hard.effect().contains("黄身は半熟");
        assert tile(hard,"p0",24)==0&&tile(hard,"p0",41)==yolk60&&tile(hard,"p0",56)==white60;
        var simmered=make("pour water 300;layer egg 55;simmer p0,p1 120 100");
        assert tile(simmered,"p1",23)==0&&tile(simmered,"p1",24)==0&&tile(simmered,"p1",56)>0&&tile(simmered,"p1",41)>0;

        var splitHot=make(egg55+";prep p0 crack;prep p0 separate;pan p2 sear 60 140");
        assert tile(splitHot,"p2",24)==0&&tile(splitHot,"p2",41)>0;
        assert tile(splitHot,"p0",23)>0&&tile(splitHot,"p0",56)==0;
        var shellHot=make(egg55+";prep p0 crack;pan p1 sear 60 140");
        assert named(shellHot,"p1","shell")==shellCells&&tile(shellHot,"p1",41)==0;
        assert !shellHot.effect().contains("凝固");
        System.out.println("TestEgg5229 OK");
    }
}
