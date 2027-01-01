package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public class TestAnatomy589 {
    private static int tissue(Meal m,String id,String name){
        return m.blocks().stream().filter(b->id.equals(b.token())&&name.equals(b.name())).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    private static CookingEngine.Part part(Meal m,String id){
        return m.snapshot().parts().stream().filter(p->id.equals(p.token())).findFirst().orElseThrow();
    }
    public static void main(String[] args)throws Exception{
        String avocado="layer jp07006 100;size p0 10 8 5;anatomy p0";
        var fruit=make(avocado);
        int pit=tissue(fruit,"p0","seed"),skin=tissue(fruit,"p0","skin"),pulp=tissue(fruit,"p0","pulp");
        assert pit>0&&skin>0&&pulp>0&&pit+skin+pulp==volume(fruit,"p0");
        reject(fruit,"anatomy p0");reject(fruit,"prep p0 deseed");
        var peeled=make(avocado+";prep p0 depit;prep p0 peel");
        assert peeled.snapshot().activeMg()==100000&&volume(peeled,"p0")==pulp;
        assert volume(peeled,"p1")==pit&&volume(peeled,"p2")==skin;
        assert part(peeled,"p1").product().equals("seed")&&part(peeled,"p2").product().equals("skin");
        assert Body525.of(part(peeled,"p1")).hardness()>Body525.of(part(peeled,"p0")).hardness();
        reject(peeled,"prep p0 depit");reject(peeled,"prep p1 peel");
        var split=make(avocado+";divide p0 2 x;prep p1 depit");
        assert tissue(split,"p0","seed")>0&&tissue(split,"p1","seed")==0;
        assert tissue(split,"p0","seed")+volume(split,"p2")==pit;
        var tomato=make("layer tomato 90;size p0 8 8 4;prep p0 deseed;prep p1 aside");
        assert tomato.snapshot().parkedMg()>0&&tomato.snapshot().grossMg()==90000;
        var fish=make("layer jp10134 90;size p0 12 8 4;anatomy p0;prep p0 fillet");
        assert tissue(fish,"p0","bone")==0&&tissue(fish,"p1","bone")>0&&tissue(fish,"p2","fiber")>0;
        String pork="layer belly 100 25 14;size p0 10 8 6;anatomy p0";
        var whole=make(pork);
        assert tissue(whole,"p0","fat")>0&&tissue(whole,"p0","fiber")>0;
        var trimmed=make(pork+";prep p0 trim");
        assert tissue(trimmed,"p0","fat")==0&&volume(trimmed,"p1")==tissue(whole,"p0","fat");
        assert part(trimmed,"p1").product().equals("fat")&&trimmed.snapshot().activeMg()==100000;
        assert Material58.moisture(part(trimmed,"p1"))<Material58.moisture(part(trimmed,"p0"));
        reject(trimmed,"prep p0 trim");reject(trimmed,"prep p1 trim");reject(trimmed,"anatomy p1");
        var before=Matter554.of(part(whole,"p0"));
        var after=Matter554.of(part(make(pork+";divide p0 2 x"),"p0"));
        assert after.tensile()<before.tensile()&&after.viscosity()>before.viscosity();
        reject(make("pour water 60"),"anatomy p0");reject(make("layer potato 80"),"prep p0 deseed");
        System.out.println("TestAnatomy589 OK");
    }
}
