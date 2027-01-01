package cooking.engine;

import java.util.BitSet;
import static cooking.engine.TestCraft59.*;

public final class TestBath576 {
    public static void main(String[] args)throws Exception{
        String base="ware bowl;pour stock409 260;layer potato 65 11 16;boil p0,p1 540 100;layer loaf 20 21 16;pour oil 8";
        var before=make(base);
        var settled=make(base+";bath p0,p1,p2,p3 1");
        assert settled.snapshot().activeMg()==before.snapshot().activeMg();
        assert settled.snapshot().clockSeconds()==before.snapshot().clockSeconds()+1;
        for(int n=0;n<4;n++)assert volume(settled,"p"+n)==volume(before,"p"+n);
        var occupied=new BitSet();
        var liquid=new BitSet();
        for(var b:settled.blocks())if(b.token()!=null)
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)for(int y=b.y();y<b.y()+b.h();y++){
                int i=Craft59.at(x,y,z);occupied.set(i);
                if(b.token().equals("p0"))liquid.set(i);
            }
        boolean afloat=false,bubbles=false;
        for(var b:settled.blocks())if(b.token()!=null)
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                int below=Craft59.at(x,b.y()-1,z);
                assert b.y()==3||occupied.get(below):b;
                if(b.token().equals("p1"))assert !liquid.get(below);
                if(b.token().equals("p2"))afloat|=liquid.get(below);
                if(b.token().equals("p3"))assert b.tile()==29&&liquid.get(below);
                if(b.tile()==62){bubbles=true;assert !occupied.get(below+2048);}
            }
        assert afloat&&bubbles;
        String mixed="ware bowl;pour stock409 260;pour oil 20;whisk p0,p1 emulsify 180";
        var fresh=make(mixed+";bath p0,p1 30");
        var rested=make(mixed+";bath p0,p1 600");
        assert fresh.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.tile()==61);
        assert rested.blocks().stream().filter(b->"p1".equals(b.token())).allMatch(b->b.tile()==29);
        assert fresh.snapshot().activeMg()==rested.snapshot().activeMg();
        for(String id:new String[]{"p0","p1"})assert volume(fresh,id)==volume(rested,id);
        reject(before,"bath p0,p1,p2 10");reject(before,"bath p1,p0,p2,p3 10");
        reject(make("pour water 100"),"bath p0 10");
        var bowl=make("ware bowl;pour stock409 300");
        int full=volume(bowl,"p0");
        for(int remaining=270;remaining>=0;remaining-=30){
            int prior=volume(bowl,"p0");
            assert bowl.eat("soup",30)==30000;
            int now=volume(bowl,"p0");
            assert now<prior&&Math.abs(now-full*remaining/300.)<=3:now;
            for(var b:bowl.blocks())if(b.token()!=null)
                assert b.y()+b.h()<=3+Math.ceilDiv(now,Ware526.BOWL.basin().cardinality());
        }
        assert bowl.blocks().equals(Ware526.BOWL.empty().blocks);
        System.out.println("TestBath576 OK");
    }
}
