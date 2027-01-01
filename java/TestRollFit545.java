package cooking.engine;

import static cooking.engine.TestCraft59.make;
import static cooking.engine.TestPlateOps.at;

public class TestRollFit545 {
    public static void main(String[] args)throws Exception{
        var roll=make("layer jp09004 5;size p0 20 15 1;scoop rice 80;layer jp10134 25;roll p0 p1 p2");
        for(int y=3;y<11;y++)for(int x=12;x<20;x++){
            String cell=at(roll,x,y,16);
            assert (cell!=null)==(Math.hypot(x-15.5,y-6.5)<=4);
            if(cell!=null&&!cell.equals("p0"))assert at(roll,x-1,y,16)!=null&&at(roll,x+1,y,16)!=null;
        }
        var pocket=make("layer flour 40;size p0 15 12 1;layer mince 25;stuff p0 p1;pinch p0;pan p0,p1 sear 60 160");
        assert pocket.snapshot().grossMg()==65000;
        for(var b:pocket.blocks())if("p0".equals(b.token()))assert b.y()+b.h()<=9;
        for(int x=0;x<32;x++)for(int z=0;z<32;z++){
            boolean covered=false;
            for(int y=8;y>=3;y--){
                String token=at(pocket,x,y,z);
                if("p0".equals(token))covered=true;
                if("p1".equals(token))assert covered;
            }
        }
    }
}
