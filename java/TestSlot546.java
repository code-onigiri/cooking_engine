package cooking.engine;

import static cooking.engine.TestCraft59.*;
import static cooking.engine.TestPlateOps.at;

public class TestSlot546 {
    public static void main(String[] args)throws Exception{
        for(boolean alongX:new boolean[]{true,false}){
            String size=alongX?"17 11":"9 13";
            var meal=make("layer loaf 50;size p0 "+size+" 4;layer ham 45;pour ketchup 8;slot p0,p1,p2");
            assert meal.snapshot().grossMg()==103000;
            int half=alongX?8:6;
            var bread=meal.blocks().stream().filter(b->"p0".equals(b.token())).toList();
            int cx=bread.stream().mapToInt(b->b.x()).min().orElseThrow()+(alongX?half:4);
            int cz=bread.stream().mapToInt(b->b.z()).min().orElseThrow()+(alongX?5:half);
            assert "p0".equals(at(meal,cx,4,cz))&&"p1".equals(at(meal,cx,5,cz));
            for(int sign:new int[]{-1,1}){
                int tip=sign*(half+2);
                assert "p1".equals(at(meal,cx+(alongX?tip:0),7,cz+(alongX?0:tip)));
                assert "p0".equals(at(meal,cx+(alongX?0:3*sign),6,cz+(alongX?3*sign:0)));
            }
            assert volume(meal,"p2")==2*half-1;
            for(int u=1-half;u<half;u++){
                int v=Math.abs((u+half)%4-2)-1;
                int x=cx+(alongX?u:v),z=cz+(alongX?v:u);
                assert "p2".equals(at(meal,x,10,z))&&"p1".equals(at(meal,x,9,z));
            }
            reject(meal,"slot p0,p1");
            reject(meal,"slot p0,p1,p2 1");
        }
        System.out.println("TestSlot546 OK");
    }
}
