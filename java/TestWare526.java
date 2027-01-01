package cooking.engine;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import static cooking.engine.TestCraft59.*;

public final class TestWare526 {
    private static void act(Kitchen522 k,String op){k.action("cook",k.state(-1).revision(),"pot",op);}
    private static long pour(String food,int degrees)throws Exception{
        var k=new Kitchen522(new Registry524());
        act(k,"capacity 1000");act(k,"add "+food+" 300");
        var before=k.state(-1);
        for(int a:new int[]{0,5,121}){
            try{act(k,"tilt plate1 "+a);throw new AssertionError(a);}catch(IllegalArgumentException expected){}
            assert before.equals(k.state(-1));
        }
        act(k,"tilt plate1 "+degrees);
        var poured=k.state(-1).vessels();
        assert poured.stream().mapToLong(Kitchen522.Vessel::massMg).sum()==300000;
        byte[] good=k.save(),bad=good.clone();
        int digit=new String(bad,StandardCharsets.ISO_8859_1).indexOf("300");assert digit>0;bad[digit]='2';
        try{k.load(k.state(-1).revision(),bad);throw new AssertionError();}catch(IOException expected){}
        assert Arrays.equals(good,k.save());
        assert k.load(k.state(-1).revision(),good).vessels().equals(poured);
        return poured.stream().filter(v->v.name().equals("plate1")).findFirst().orElseThrow().massMg();
    }
    public static void main(String[] args)throws Exception{
        var shapes=new java.util.HashSet<java.util.List<CurryModel.Block>>();
        var capacities=new java.util.HashSet<Integer>();
        for(var w:java.util.EnumSet.range(Ware526.JAPANESE,Ware526.STOCKPOT)){
            var shell=w.empty().blocks;
            assert shapes.add(shell)&&capacities.add(w.capacityMl):w;
            var occupied=new java.util.BitSet();
            for(var b:shell){
                assert b.x()>=0&&b.z()>=0&&b.y()>=0&&b.x()+b.w()<=32&&b.z()+b.d()<=32&&b.y()+b.h()<=32:w;
                for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)for(int y=b.y();y<b.y()+b.h();y++){
                    int cell=x+32*z+1024*y;
                    assert !occupied.get(cell):w;
                    occupied.set(cell);
                }
            }
            assert w.contains(16,16)&&!w.contains(0,0);
            for(int c:w.basin().stream().toArray()){
                assert occupied.get(c+2048):w;
                for(int y=3;y<3+w.depth;y++)assert !occupied.get(c+1024*y):w;
            }
            var meal=make("ware "+w+";pour water 100");
            reject(meal,"pour water "+w.capacityMl);
        }
        for(var w:Ware526.values()){
            var floor=new java.util.BitSet();
            var walls=new java.util.BitSet();
            for(var b:w.empty().blocks)for(int z=b.z();z<b.z()+b.d();z++){
                if(b.y()<=2&&b.y()+b.h()>2)floor.set(32*z+b.x(),32*z+b.x()+b.w());
                if(b.y()+b.h()>3)walls.set(32*z+b.x(),32*z+b.x()+b.w());
            }
            floor.andNot(walls);
            for(int c=0;c<1024;c++)assert w.contains(c%32,c/32)==floor.get(c):w+" "+c;
            var outside=w.empty();
            outside.token="p0";
            outside.box("food",4,16,3,walls.nextSetBit(0)/32,1,1,1);
            try{w.checkFit(outside);throw new AssertionError("wall clipping "+w);}catch(IllegalArgumentException expected){}
            var m=make("ware "+w+";layer tofu 50;sculpt p0 ball 8");
            assert m.ware()==w;
            reject(m,"ware bowl");
        }
        var edge=make("ware tray;pour water 2 1 2;settle");
        assert edge.blocks().stream().anyMatch(b->b.token()!=null&&b.x()==1&&b.y()==3&&b.z()==2);
        reject(edge,"pour water 2 0 2");
        reject(edge,"replate plate");
        var tray=make("ware tray;scoop rice 450");reject(tray,"layer tofu 5");
        long water=pour("water",65),honey=pour("jp03022",65);
        assert honey>0&&honey<water&&water<pour("water",85):water+" / "+honey;
        System.out.println("TestWare526 OK: tableware, rollback, tilt, viscosity and checksum");
    }
}
