package cooking.engine;

import static cooking.engine.TestCraft59.*;
import cooking.engine.CurryModel.Meal;

public final class TestTopping5120 {
    private static double center(Meal meal){
        double sum=0;
        for(var b:meal.blocks())if("p1".equals(b.token()))sum+=(b.x()+b.w()*.5)*b.w()*b.h()*b.d();
        return sum/volume(meal,"p1");
    }
    public static void main(String[] args)throws Exception{
        String base="layer loaf 90;size p0 16 14 3;layer cheese ";
        String scatter=";top p1,p0 scatter 0;bake p1 120 190";
        int prior=0;
        for(int grams:new int[]{5,30,100}){
            var melted=make(base+grams+scatter);
            var bread=new java.util.BitSet();
            var cheese=new java.util.BitSet();
            for(var b:melted.blocks())if("p0".equals(b.token())||"p1".equals(b.token()))
                for(int z=b.z();z<b.z()+b.d();z++)
                    (b.token().equals("p0")?bread:cheese).set(z*32+b.x(),z*32+b.x()+b.w());
            cheese.and(bread);
            int covered=cheese.cardinality();
            assert covered>prior&&covered<=grams*4:grams+" g: "+covered;
            assert melted.snapshot().grossMg()==(90+grams)*1000;
            prior=covered;
        }
        assert prior>=200:prior;
        String dust=base+"15;top p1,p0 sprinkle ";
        var left=make(dust+"-100");var right=make(dust+"100");
        assert center(left)+5<center(right);
        assert volume(left,"p1")==volume(right,"p1");
        var torn=make("variant 67;"+base+"24;top p1,p0 tear");
        assert torn.blocks().stream().anyMatch(b->"p1".equals(b.token())&&b.y()+b.h()>7);
        reject(torn,"top p1,p0 scatter 101");reject(torn,"top p1,p0 pour");
        reject(make("layer loaf 50;pour water 20"),"top p1,p0 sprinkle");
        var hidden=make("layer ham 30;size p0 4 4 1;layer loaf 80;size p1 10 10 3;layer cheese 10");
        reject(hidden,"top p2,p0 tear");
        String rice="scoop rice 120",heap=";heap p0 7 0";
        var mound=make(rice+heap);
        assert volume(mound,"p0")==volume(make(rice),"p0");
        assert mound.snapshot().grossMg()==120000;
        assert !mound.blocks().equals(make("variant 67;"+rice+heap).blocks());
        int peak=0;
        for(var b:mound.blocks())if("p0".equals(b.token())){
            peak=Math.max(peak,b.y()+b.h()-3);
            if(b.y()>3)for(int x=b.x();x<b.x()+b.w();x++)for(int z=b.z();z<b.z()+b.d();z++)
                assert "p0".equals(TestPlateOps.at(mound,x,b.y()-1,z));
        }
        assert peak>=5&&peak<=7:peak;
        String mixed=rice+";layer onion 30",pile=mixed+";heap p0,p1 8 ";
        var before=make(mixed);
        var west=make(pile+"-100");
        var east=make(pile+"100");
        assert center(west)+5<center(east);
        for(String token:new String[]{"p0","p1"}){
            assert volume(west,token)==volume(before,token);
            assert volume(east,token)==volume(before,token);
        }
        String tofu="layer tofu 50;size p0 4 4 4";
        var steep=make(tofu+";heap p0 12 0");
        assert steep.effect().contains("崩れ")&&volume(steep,"p0")==volume(make(tofu),"p0");
        reject(mound,"heap p0 13 0");
        reject(mound,"heap p0 7 -101");
        reject(make("pour water 20"),"heap p0 7 0");
        System.out.println("TestTopping5120 OK");
    }
}
