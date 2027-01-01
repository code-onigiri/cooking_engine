package cooking.engine;

import static cooking.engine.TestCraft59.*;
import static cooking.engine.TestPlateOps.at;

public final class TestStroke5221 {
    private static int faces(CurryModel.Meal meal,String id){
        int mask=0;
        for(var b:meal.blocks())if(id.equals(b.token()))mask|=ServingGrid.biteMask(b.name());
        return mask;
    }
    private static int totalVolume(CurryModel.Meal meal){
        return meal.blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    private static boolean contained(CurryModel.Meal meal){
        for(var b:meal.blocks())if(b.token()!=null)
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)
                if(!Ware526.PLATE.contains(x,z))return false;
        return true;
    }
    private static int hot(CurryModel.Meal meal,String token){
        return meal.blocks().stream().filter(b->token.equals(b.token())&&b.tile()>=54).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    public static void main(String[] args)throws Exception{
        String root="layer potato 70;size p0 8 8 3;move p0 16 16";
        String cut=";section p0 stroke 17 16 90";
        var raw=make(root);
        var meal=make(root+cut);
        var stroke=meal.stroke();
        assert stroke.dx()>1&&stroke.dz()==0:stroke;
        assert stroke.closed(0)==1&&stroke.closed(1)==0;
        assert stroke.compression(18,16,.5f)>0&&stroke.compression(12,16,.5f)==0;
        assert stroke.compression(18,16,1)==0;
        assert volume(meal,"p0")+volume(meal,stroke.child())==volume(raw,"p0");
        assert meal.snapshot().activeMg()==70000;
        assert faces(meal,"p0")==16&&faces(meal,stroke.child())==32;
        var replay=CurryModel.Meal.load(meal.save());
        assert replay.stroke().equals(stroke)&&replay.blocks().equals(meal.blocks());
        var qualified=make(root+cut+" push");
        assert qualified.blocks().equals(meal.blocks())&&qualified.stroke().equals(stroke):"explicit push is the legacy stroke";
        reject(raw,"section p0 stroke 17 16 90 saw");

        // The three blade travels separate differently, preserve every voxel, and expose renderer parameters.
        var push=make(root+cut+" push");
        var draw=make(root+cut+" draw");
        var chop=make(root+cut+" chop");
        for(var styled:new CurryModel.Meal[]{push,draw,chop}){
            var s=styled.stroke();
            assert volume(styled,"p0")+volume(styled,s.child())==volume(raw,"p0");
            assert styled.snapshot().activeMg()==70000&&contained(styled);
            assert s.dx()*s.nx()+s.dz()*s.nz()>.5:"positive half opens along the blade normal";
        }
        assert push.stroke().style().equals("push")&&draw.stroke().style().equals("draw")&&chop.stroke().style().equals("chop");
        assert draw.stroke().travel()==4&&draw.stroke().lateral()>0&&draw.stroke().dz()>0;
        assert push.stroke().travel()==0&&chop.stroke().travel()==0;
        assert draw.stroke().pressure()<push.stroke().pressure()&&push.stroke().pressure()<chop.stroke().pressure();
        assert draw.stroke().softness()<push.stroke().softness()&&push.stroke().softness()<chop.stroke().softness();
        assert push.stroke().dx()!=draw.stroke().dx()||push.stroke().dz()!=draw.stroke().dz();
        assert push.stroke().dx()!=chop.stroke().dx()||push.stroke().dz()!=chop.stroke().dz();
        String bread="layer loaf 70;size p0 8 8 3;move p0 16 16";
        var drawnBread=make(bread+cut+" draw").stroke();
        var choppedBread=make(bread+cut+" chop").stroke();
        assert choppedBread.scatter()>drawnBread.scatter()&&drawnBread.scatter()>0:"impact throws more brittle crumbs than a draw stroke";

        // The rim truncates travel instead of clipping; with no cell at all the action rolls back.
        String edge="layer potato 40;size p0 6 6 3;move p0 26 16";
        var edgeRaw=make(edge);
        for(String style:new String[]{"push","draw"}){
            var rimmed=make(edge+";section p0 stroke 26 16 90 "+style);
            var s=rimmed.stroke();
            assert volume(rimmed,"p0")+volume(rimmed,s.child())==volume(edgeRaw,"p0")&&contained(rimmed);
            assert s.dx()==1:"the plate rim leaves only one separation cell for "+style;
        }
        reject(make("layer potato 40;size p0 6 6 3;move p0 27 16"),"section p0 stroke 27 16 90 push");

        // Heat and adhesion are material coefficients: hot sticky cheese compresses and drags more, scatters less.
        String cheese="layer cheese 70;size p0 8 8 3;move p0 16 16";
        for(String style:new String[]{"draw","chop"}){
            var cold=make(cheese+";section p0 stroke 16 16 270 "+style).stroke();
            String hotBase=cheese+";reheat p0 60 160";
            var before=make(hotBase);
            var heatedMeal=make(hotBase+";section p0 stroke 16 16 270 "+style);
            var heated=heatedMeal.stroke();
            assert volume(heatedMeal,"p0")+volume(heatedMeal,heated.child())==volume(before,"p0");
            assert heatedMeal.snapshot().activeMg()==70000;
            assert heated.softness()>cold.softness()&&heated.scatter()<=cold.scatter();
            if(style.equals("draw"))assert heated.lateral()>cold.lateral();
        }

        // A styled child can be cut again; replay reconstructs the second transient stroke exactly.
        var repeated=make(root+";section p0 stroke 17 16 90 draw;section p1 stroke 18 16 0 chop");
        assert repeated.snapshot().activeMg()==70000&&repeated.snapshot().parts().size()==3;
        assert repeated.stroke().parent().equals("p1")&&repeated.stroke().style().equals("chop");
        assert totalVolume(repeated)==volume(raw,"p0");
        var repeatedReplay=CurryModel.Meal.load(repeated.save());
        assert repeatedReplay.stroke().equals(repeated.stroke())&&repeatedReplay.blocks().equals(repeated.blocks());

        // Hot spots remain anchored, neither duplicated nor lost, through every stroke style.
        String steak="layer beef 180;size p0 12 10 7;pan p0 sear 140 230";
        var seared=make(steak);
        int hotBefore=hot(seared,"p0");
        for(String style:new String[]{"push","draw","chop"}){
            var sliced=make(steak+";section p0 stroke 16 16 35 "+style);
            var keys=sliced.qualitySurface().heat.keySet();
            assert keys.size()==2:style+" heat "+keys;
            assert keys.stream().mapToInt(k->hot(sliced,k)).sum()==hotBefore:style+" moved the hot zone";
        }

        // A soft yolk membrane still opens only when the stroke crosses it, in every style.
        String egg="layer egg 60;pan p0 sear 60 140";
        for(String style:new String[]{"push","draw","chop"}){
            var center=make(egg+";section p0 stroke 16 16 90 "+style);
            assert center.effect().contains("黄身")&&center.snapshot().grossMg()==60000;
        }
        meal.apply("move p0 10 16 1");
        assert meal.stroke()==null&&faces(meal,"p0")==8;
        meal.apply("flip p0");
        assert faces(meal,"p0")==4;
        var next=CurryModel.Meal.empty();
        long mg=meal.snapshot().parts().stream().filter(p->p.token().equals("p0")).findFirst().orElseThrow().massMg();
        next.receive("layer",meal.dispatch("p0",mg),16,16,1);
        assert faces(next,"p0")==16&&meal.snapshot().activeMg()+next.snapshot().activeMg()==70000;
        String obstacle=";layer loaf 10 21 16;size p1 1 10 3;move p1 21 16";
        var stopped=make(root+obstacle+";section p0 free 18 16 90 6");
        assert "p1".equals(at(stopped,21,3,16))&&"p2".equals(at(stopped,20,3,16));
        assert stopped.snapshot().activeMg()==80000;
        for(int sign:new int[]{-1,1}){
            var pair=make("layer loaf 30;size p0 3 3 2;move p0 13 16;layer loaf 30;size p1 3 3 2;move p1 16 16;carrytilt "+(8*sign)+" 0");
            int left=pair.blocks().stream().filter(b->"p0".equals(b.token())).mapToInt(CurryModel.Block::x).min().orElseThrow();
            int right=pair.blocks().stream().filter(b->"p1".equals(b.token())).mapToInt(CurryModel.Block::x).min().orElseThrow();
            assert right-left==3&&(left-12)*sign>0:left+" "+right;
        }
    }
}
