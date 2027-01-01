package cooking.engine;

import static cooking.engine.TestCraft59.*;
import cooking.engine.CurryModel.Meal;

public class TestBalance540 {
    private static double center(Meal m,String token,boolean xaxis){
        double sum=0,volume=0;
        for(var b:m.blocks())if(token.equals(b.token())){
            double v=b.w()*b.h()*b.d();
            sum+=(xaxis?b.x()+b.w()/2.:b.z()+b.d()/2.)*v;volume+=v;
        }
        assert volume>0:token;
        return sum/volume;
    }
    private static int spanX(Meal m){
        int lo=32,hi=0;
        for(var b:m.blocks())if(b.token()!=null){lo=Math.min(lo,b.x());hi=Math.max(hi,b.x()+b.w());}
        return hi-lo;
    }
    private static int spanY(Meal m){
        int lo=32,hi=0;
        for(var b:m.blocks())if(b.token()!=null){lo=Math.min(lo,b.y());hi=Math.max(hi,b.y()+b.h());}
        return hi-lo;
    }
    private static void sameGeometryMass(Meal before,Meal after,String... tokens){
        assert before.snapshot().activeMg()==after.snapshot().activeMg();
        for(String token:tokens)assert volume(before,token)==volume(after,token):token;
    }
    public static void main(String[] args)throws Exception{
        String sliding="layer loaf 60;size p0 6 6 2;move p0 12 16";
        var flat=make(sliding);
        var shallow=make(sliding+";balance p0 8 x");
        assert center(shallow,"p0",true)==center(flat,"p0",true):"static friction did not hold";
        var steep=make(sliding+";balance p0 60 x");
        assert center(steep,"p0",true)>center(flat,"p0",true)+1:"slope did not slide +x";
        sameGeometryMass(flat,steep,"p0");
        var backward=make(sliding+";balance p0 -60 z");
        assert center(backward,"p0",false)<center(flat,"p0",false)-1:"negative z slope did not slide";
        sameGeometryMass(flat,backward,"p0");

        String topOnly="layer loaf 60;size p0 6 6 2;layer ham 20;size p1 3 3 1";
        var stacked=make(topOnly);var slipped=make(topOnly+";balance p1 60 x");
        assert center(slipped,"p1",true)>center(stacked,"p1",true)+1:"selected top did not slide on its support face";
        sameGeometryMass(stacked,slipped,"p0","p1");

        String tower="layer loaf 30;size p0 4 4 1;layer ham 90;size p1 4 4 6";
        var upright=make(tower);
        var toppled=make(tower+";balance all 60 x");
        assert spanX(toppled)>spanX(upright)&&spanY(toppled)<spanY(upright):"tall stack did not topple";
        sameGeometryMass(upright,toppled,"p0","p1");

        String lightOffset="layer loaf 80;size p0 4 4 1;move p0 12 16;layer ham 20;size p1 4 4 4;move p1 15 16";
        String heavyOffset="layer loaf 20;size p0 4 4 1;move p0 12 16;layer ham 80;size p1 4 4 4;move p1 15 16";
        var lightBefore=make(lightOffset);var lightAfter=make(lightOffset+";balance all 0 x");
        assert lightAfter.blocks().equals(lightBefore.blocks()):"light offset mass should remain inside its support";
        var heavyBefore=make(heavyOffset);var heavyAfter=make(heavyOffset+";balance all 0 x");
        assert center(heavyAfter,"p1",true)>center(heavyBefore,"p1",true)+1:"heavy offset mass did not topple";
        sameGeometryMass(heavyBefore,heavyAfter,"p0","p1");

        String crowded="layer loaf 60;size p0 5 5 2;move p0 12 16;layer ham 30;size p1 4 4 2;move p1 19 16";
        var separate=make(crowded);var blocked=make(crowded+";balance p0 60 x");
        double blockedX=center(blocked,"p0",true);
        assert blockedX>center(separate,"p0",true)+.5&&blockedX<16:"sliding was not stopped by the obstacle";
        sameGeometryMass(separate,blocked,"p0","p1");
        String rim="layer loaf 50;size p0 4 4 2;move p0 26 16";
        var rimBefore=make(rim);var rimAfter=make(rim+";balance p0 75 x");
        assert rimAfter.blocks().stream().filter(b->"p0".equals(b.token())).allMatch(b->b.x()>=0&&b.x()+b.w()<=30):"food crossed the plate rim";
        sameGeometryMass(rimBefore,rimAfter,"p0");

        var valid=make("layer loaf 40");
        reject(valid,"balance p0 76 x");
        reject(valid,"balance p0 -76 x");
        reject(valid,"balance p0 20 y");
        reject(valid,"balance p0 20");
        System.out.println("TestBalance540 OK");
    }
}
