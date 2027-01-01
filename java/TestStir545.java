package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestStir545 {
    static int boundaries(CurryModel.Meal m){
        String[] cells=new String[32*32*32];
        for(var b:m.blocks())for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)
            for(int x=b.x();x<b.x()+b.w();x++)cells[Craft59.at(x,y,z)]=b.token();
        int count=0;
        for(int i=3072;i<cells.length;i++)if(i%32!=0&&cells[i]!=null&&cells[i-1]!=null&&!cells[i].equals(cells[i-1]))count++;
        return count;
    }
    public static void main(String[] args)throws Exception{
        String base="scoop rice 100;layer egg 25;layer onion 15;pan p0,p1,p2 sear 60 170";
        var before=make(base);var mixed=make(base+";stir p0,p1,p2");
        assert before.snapshot().equals(mixed.snapshot());
        for(var p:mixed.snapshot().parts()){
            String id=p.token();
            assert volume(before,id)==volume(mixed,id);
            if(p.inputs().isEmpty())continue; // Condensate was not selected for stirring.
            assert mixed.blocks().stream().anyMatch(b->id.equals(b.token())&&b.y()==3);
            assert mixed.blocks().stream().anyMatch(b->id.equals(b.token())&&b.y()>3);
        }
        var dice=make("layer tofu 100;layer mince 30;pour soy 15;simmer p2,p0,p1 100 95;stir p0,p1,p2 2");
        // Greedy model compression can split a cube when a neighbour touches it.
        int pieces=0;
        for(int x=0;x<30;x++)for(int z=0;z<30;z++){
            boolean solid=true;
            for(int i=x;i<x+3&&solid;i++)for(int j=z;j<z+3&&solid;j++)for(int y=3;y<6;y++)
                if(!"p0".equals(TestPlateOps.at(dice,i,y,j)))solid=false;
            if(solid)pieces++;
        }
        assert pieces>=2;
        reject(mixed,"stir p0");reject(mixed,"stir p0,p1 0");
        String dough="layer flour 100;layer water 55;knead p0,p1 40;layer cocoa 20";
        var plain=make(dough);var marble=make(dough+";blend p0,p1 12");var fine=make(dough+";blend p0,p1 100");
        assert boundaries(marble)>boundaries(plain)&&boundaries(fine)>boundaries(marble);
        conserved(plain,marble);conserved(plain,fine);
        conserved(before,make(base+";blend p0,p1,p2 95"));
        String salad="layer potato 100;layer jp06065 25;layer jp17042 20";
        conserved(make(salad),make(salad+";blend p0,p1,p2 75"));
        var mapo=make("layer tofu 100;layer mince 30;pour soy 15;simmer p2,p0,p1 100 95;stir p0,p1,p2 2;blend p1,p2 85");
        conserved(dice,mapo);
        assert dice.blocks().stream().filter(b->"p0".equals(b.token())).toList()
            .equals(mapo.blocks().stream().filter(b->"p0".equals(b.token())).toList());
        reject(fine,"blend p0 50");reject(fine,"blend p0,p1");reject(fine,"blend p0,p1 0");reject(fine,"blend p0,p1 101");
    }
    static void conserved(CurryModel.Meal original,CurryModel.Meal blended){
        assert original.snapshot().equals(blended.snapshot());
        for(var part:original.snapshot().parts())assert volume(original,part.token())==volume(blended,part.token());
    }
}
