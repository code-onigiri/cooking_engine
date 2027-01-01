package cooking.engine;

import java.nio.charset.StandardCharsets;
import static cooking.engine.TestCraft59.*;

public class TestFold546 {
    private static void sealed(CurryModel.Meal meal,String... fillings){
        for(String id:fillings){
            assert volume(meal,id)>0;
            for(var b:meal.blocks())if(id.equals(b.token()))
                for(int x=b.x();x<b.x()+b.w();x++)for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)
                    for(int d:new int[]{-1,1}){
                        assert TestPlateOps.at(meal,x+d,y,z)!=null;
                        assert TestPlateOps.at(meal,x,y+d,z)!=null;
                        assert TestPlateOps.at(meal,x,y,z+d)!=null;
                    }
        }
    }
    public static void main(String[] args)throws Exception{
        String data;
        try(var in=TestFold546.class.getResourceAsStream("/cooking/world514.tsv")){
            data=new String(in.readAllBytes(),StandardCharsets.UTF_8);
        }
        String pasta=data.lines().filter(s->s.startsWith("ラビオリ\t")).findFirst().orElseThrow().split("\t")[1];
        sealed(make(pasta),"p1");
        for(String size:new String[]{"7 7","13 16","20 11"})
            sealed(make("layer flour 60;layer cheese 20;layer tomato 15;mould p0,p1,p2 sealed "+size),"p1","p2");
        for(String name:new String[]{"クレープ","オムレツ"}){
            String steps=data.lines().filter(s->s.startsWith(name+"\t")).findFirst().orElseThrow().split("\t")[1];
            var before=make(steps.substring(0,steps.lastIndexOf(';')));var folded=make(steps);
            assert before.snapshot().equals(folded.snapshot());
            boolean fan=name.equals("クレープ");
            if(!fan)sealed(folded,"p1","p2");
            int[] widths=new int[32];int back=32,front=0,peak=0;
            for(var b:folded.blocks())if("p0".equals(b.token())){
                if(b.y()==3)for(int z=b.z();z<b.z()+b.d();z++){
                    widths[z]+=b.w();back=Math.min(back,z);front=Math.max(front,z);
                }
                peak=Math.max(peak,b.y()+b.h()-3);
                assert b.tile()==(fan?61:58);
                if(b.y()>3)for(int x=b.x();x<b.x()+b.w();x++)for(int z=b.z();z<b.z()+b.d();z++)
                    assert TestPlateOps.at(folded,x,b.y()-1,z)!=null;
            }
            assert fan?widths[back]<widths[front-2]&&peak<=4:widths[back]>widths[front]&&peak>=6;
            for(var part:before.snapshot().parts())assert volume(folded,part.token())>0;
            reject(before,"pleat p0 fan");reject(before,"pleat p0,p1 roll");
        }
    }
}
