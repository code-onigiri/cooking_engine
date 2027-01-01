package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestBath546 {
    static int level(String steps) throws Exception {
        var meal=make(steps);
        var inside=new java.util.BitSet();var wet=new java.util.BitSet();int top=3;
        for(var b:meal.blocks()){
            if(b.name().equals("broth"))top=Math.max(top,b.y()+b.h());
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                int at=z*32+x;
                if(b.token()==null&&b.y()==1)inside.set(at);
                if(b.token()==null&&b.y()==3)inside.clear(at);
                if(b.token()!=null&&b.y()==3)wet.set(at);
            }
        }
        assert top>3&&!inside.isEmpty()&&inside.equals(wet):steps+" "+wet.cardinality()+" / "+inside.cardinality();
        // Removing soup or lifting noodles can leave a fractional top layer.
        int full=steps.contains(";eat ")||meal.blocks().stream().anyMatch(b->b.name().equals("broth_drip"))?top-1:top;
        for(int i=inside.nextSetBit(0);i>=0;i=inside.nextSetBit(i+1))for(int y=3;y<full;y++)
            assert TestPlateOps.at(meal,i%32,y,i/32)!=null:steps+" dry column "+i+" at "+y;
        return top;
    }
    public static void main(String[] args)throws Exception{
        for(String vessel:new String[]{"small","bowl","pot"}){
            String prefix="ware "+vessel+";";
            var ware=Ware526.valueOf(vessel.toUpperCase(java.util.Locale.ROOT));
            int layer=(int)Math.ceil((double)ware.capacityMl/ware.depth);
            assert level(prefix+"pour stock409 350 12 13")>level(prefix+"pour stock409 "+layer);
            assert volume(make(prefix+"pour stock409 "+(layer-10)),"p0")<ware.basin().cardinality();
            assert volume(make(prefix+"pour water 5"),"p0")<50;
        }
        String ramen="ware bowl;layer jp01048 115;pour stock409 355 11 12";
        level(ramen);level(ramen+";simmer p1,p0 90 95");level(ramen+";lift p0 13");
        level("ware bowl;pour stock409 355;layer jp01048 115");
        String soup="ware bowl;pour stock409 355";
        assert level(soup+";eat soup 200")<level(soup);
        assert Math.abs(volume(make(soup+";eat soup 200"),"p0")-volume(make(soup),"p0")*155./355)<=1;
        System.out.println("TestBath546 OK");
    }
}
