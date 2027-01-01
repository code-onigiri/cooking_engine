package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;
import static cooking.engine.TestCut596.tissue;

public final class TestWork5115 {
    private static int bottom(Meal meal,String id){
        return meal.blocks().stream().filter(b->id.equals(b.token())).mapToInt(b->b.y()).min().orElseThrow();
    }
    private static int right(Meal meal,String id){
        return meal.blocks().stream().filter(b->id.equals(b.token())).mapToInt(b->b.x()+b.w()).max().orElseThrow();
    }
    public static void main(String[] args)throws Exception{
        String cut="layer jp07006 100;size p0 10 8 5;anatomy p0;carve p0 round 0 3";
        var before=make(cut);
        var turned=make(cut+";work p0,p1,p2,p3 place 12 16 1");
        assert turned.snapshot().equals(before.snapshot());
        int width=before.blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.x()+b.w()).max().orElseThrow()
            -before.blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.x()).min().orElseThrow();
        int front=turned.blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.z()).min().orElseThrow();
        int back=turned.blocks().stream().filter(b->b.token()!=null).mapToInt(b->b.z()+b.d()).max().orElseThrow();
        assert back-front==width&&front==16-width/2;
        for(String name:new String[]{"skin","seed","pulp"})assert tissue(turned,name)==tissue(before,name);
        reject(turned,"work p0,p1,p2,p3 place 0 0 0");reject(turned,"work p0 place 16 16 4");
        String stack="layer ham 80;size p0 6 8 3;work p0 place 16 16 0;layer ham 30;size p1 4 4 2;work p1 place 16 16 0";
        var onTop=make(stack);
        assert bottom(onTop,"p1")==6;
        var fallen=make(stack+";work p1 slide 24 16");
        assert bottom(fallen,"p1")==3&&right(fallen,"p1")==26;
        var blocked=make(stack+";work p1 slide 24 16;work p1 slide 7 16");
        assert right(blocked,"p1")==23&&volume(blocked,"p1")==volume(onTop,"p1");
        assert blocked.snapshot().activeMg()==110000;
        reject(blocked,"work p0 tilt 40 left");
        String tilt=" 40;size p0 4 4 2;work p0 tilt 35 right";
        var oil=make("layer oil"+tilt);var jam=make("layer jam"+tilt);
        assert right(oil,"p0")>right(jam,"p0")&&right(jam,"p0")>18;
        assert oil.snapshot().activeMg()==40000&&volume(oil,"p0")==volume(make("layer oil 40;size p0 4 4 2"),"p0");
        reject(oil,"work p0 tilt 76 front");reject(oil,"work p0 tilt 30 diagonal");
        String patch="layer oil 40;size p0 4 4 2";
        var cold=make(patch+";store chill 86400;work p0 tilt 35 right");
        assert right(cold,"p0")<right(oil,"p0")&&cold.snapshot().activeMg()==40000;
        String drop="layer water 40;size p0 4 4 1";
        assert make(drop+";work p0 tilt 1 right").blocks().equals(make(drop).blocks());
        assert right(make(drop+";work p0 tilt 20 right"),"p0")>right(oil,"p0");
        System.out.println("TestWork5115 OK");
    }
}
