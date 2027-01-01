package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Meal;
import cooking.engine.CurryModel.Block;
import static cooking.engine.TestCraft59.*;

/** Heat-driven contraction, rendered fat and asymmetric curling of meat. */
public final class TestProtein5225 {
    static Heat565 field(Meal m){return m.qualitySurface().heat.get("p0");}

    // Lowest occupied y per (x,z) column of p0, packed as x*32+z -> base y.
    static Map<Integer,Integer> bases(Meal m,String token){
        var map=new HashMap<Integer,Integer>();
        for(var b:m.blocks())if(token.equals(b.token()))
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)
                map.merge(x*32+z,b.y(),Math::min);
        return map;
    }
    static int count(Meal m,String token,String name){
        return m.blocks().stream().filter(b->token.equals(b.token())&&b.name().equals(name))
            .mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    static int liftedColumns(Map<Integer,Integer> before,Map<Integer,Integer> after){
        int n=0;
        for(var e:after.entrySet()){
            int base=before.getOrDefault(e.getKey(),3);
            if(e.getValue()>base)n++;
        }
        return n;
    }
    static int maxLift(Map<Integer,Integer> before,Map<Integer,Integer> after){
        int best=0;
        for(var e:after.entrySet()){
            int base=before.getOrDefault(e.getKey(),3);
            best=Math.max(best,e.getValue()-base);
        }
        return best;
    }

    public static void main(String[] args)throws Exception{
        String steak="layer beef 180;size p0 12 10 7";
        var raw=make(steak);

        // One-sided hard sear: the piece contracts and the perimeter cups upward, unevenly.
        var hot=make(steak+";pan p0 sear 140 230");
        assert hot.effect().contains("収縮"):hot.effect();
        assert hot.effect().contains("反り返った"):hot.effect();
        assert volume(hot,"p0")<volume(raw,"p0"):"contraction removes volume";
        int oneSided=liftedColumns(bases(raw,"p0"),bases(hot,"p0"));
        assert oneSided>0:"perimeter columns lift";
        int maxOne=maxLift(bases(raw,"p0"),bases(hot,"p0"));
        // Curling is asymmetric: some columns rise while others stay on the plate.
        assert bases(hot,"p0").values().stream().anyMatch(y->y==3):"center stays down";
        assert bases(hot,"p0").values().stream().anyMatch(y->y>3):"edges cup upward";

        // Even cooking on both faces sets them alike: the cupping drive largely disappears.
        var even=make(steak+";pan p0 sear 70 230;pan p0 flip;pan p0 sear 70 230");
        int evenLifted=liftedColumns(bases(raw,"p0"),bases(even,"p0"));
        assert evenLifted<oneSided:"even cook cups less: "+evenLifted+" vs "+oneSided;

        // Marbling renders out of an anatomied piece and the fat cells melt away.
        var fattyRaw=make(steak+";anatomy p0");
        int fatBefore=count(fattyRaw,"p0","fat");
        assert fatBefore>0:"anatomy lays marbling";
        var fatty=make(steak+";anatomy p0;pan p0 sear 140 230");
        assert fatty.effect().contains("脂が滲んだ"):fatty.effect();
        assert count(fatty,"p0","fat")<fatBefore:"rendered fat cells drain";
        assert field(fatty).renderedFat()>0:"rendered fat tracked in the field";

        // Rendered fat reaching the pan lubricates it: the fatty piece sticks less.
        var plain=make(steak+";pan p0 sear 140 230");
        assert field(fatty).sticking()<field(plain).sticking():
            field(fatty).sticking()+" vs "+field(plain).sticking();

        // Stuck meat stays flat: scorching without oil welds it to the pan before release.
        var stuck=make(steak+";pan p0 sear 200 300");
        assert field(stuck).sticking()>.5:"weld develops: "+field(stuck).sticking();
        int stuckLift=maxLift(bases(raw,"p0"),bases(stuck,"p0"));
        assert stuckLift<maxOne:"sticking holds the edges down: "+stuckLift+" vs "+maxOne;

        // A thin cut under a brutal sear never loses a whole column or leaves the plate.
        var thin=make("layer beef 180;size p0 12 10 2;pan p0 sear 600 300");
        assert volume(thin,"p0")>0:"piece survives";
        assert thin.blocks().stream().filter(b->"p0".equals(b.token())).allMatch(b->b.y()>=3&&b.y()+b.h()<=32);
        // No gaps inside columns: every column is contiguous from its base.
        var columns=new HashMap<Integer,List<Integer>>();
        for(var b:thin.blocks())if("p0".equals(b.token()))
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)for(int y=b.y();y<b.y()+b.h();y++)
                columns.computeIfAbsent(x*32+z,k->new ArrayList<>()).add(y);
        for(var c:columns.values()){
            c.sort(null);
            for(int i=1;i<c.size();i++)assert c.get(i)==c.get(i-1)+1:"column contiguous";
        }

        // Oven baking contracts and cups through the same heat-driven path.
        var baked=make(steak+";bake p0 240 200");
        assert volume(baked,"p0")<volume(raw,"p0"):"oven contraction";
        assert baked.effect().contains("収縮"):baked.effect();

        // Geometry rests without further cooking; the crust survives the residual pass.
        var rested=make(steak+";pan p0 sear 140 230;residual p0 180");
        assert volume(rested,"p0")==volume(hot,"p0"):"rest does not contract further";

        System.out.println("TestProtein5225 OK");
    }
}
