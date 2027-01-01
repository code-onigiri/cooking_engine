package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public class TestBond556 {
    private static int onPlate(Meal m){
        return m.blocks().stream().filter(b->"p1".equals(b.token())&&b.y()==3)
                .mapToInt(b->b.w()*b.d()).sum();
    }
    public static void main(String[] args)throws Exception{
        String base="layer loaf 60;size p0 8 8 2";
        String dry=base+";layer jp09004 5;size p1 6 6 1";
        String wet=dry+";layer water 5;size p2 6 6 1;soak p2,p1 120;move p2 8 16";
        var sheet=make(dry);
        var slipped=make(dry+";balance p1 55 x");
        assert slipped.blocks().stream().filter(b->"p1".equals(b.token())).mapToInt(b->b.x()).min().orElseThrow()>
                sheet.blocks().stream().filter(b->"p1".equals(b.token())).mapToInt(b->b.x()).min().orElseThrow();
        var sticky=make(wet);
        assert make(wet+";balance p1 55 x").blocks().equals(sticky.blocks());
        assert onPlate(make(dry+";detach p1,p0 40"))==volume(sheet,"p1");
        reject(sticky,"detach p1,p0 40");
        reject(sticky,"detach p0,p1 100");
        reject(sticky,"detach p1,p0 0");
        reject(sticky,"detach p1,p0 101");
        var released=make(wet+";detach p1,p0 100");
        assert onPlate(released)==volume(sticky,"p1")&&released.snapshot().activeMg()==70000;
        assert released.blocks().stream().filter(b->"p1".equals(b.token())).allMatch(b->b.tile()==25);
        reject(released,"detach p1,p0 100");
        String crumbs=base+";layer crumb 5;spread p1,p0";
        var peeled=make(crumbs+";detach p1,p0 15");
        int coating=volume(make(crumbs),"p1");
        assert onPlate(peeled)>0&&onPlate(peeled)<coating;
        assert volume(peeled,"p1")==coating&&peeled.snapshot().activeMg()==65000;
        for(String kind:new String[]{"ketchup","egg","cheese"}){
            String film=base+";layer "+kind+" 20;size p1 8 8 1";
            if(kind.equals("cheese")){
                reject(make(film),"detach p1,p0 30");
                film+=";bake p1 90 180";
            }
            var initial=make(film);
            reject(initial,"detach p1,p0 1");
            var part=make(film+";detach p1,p0 30");
            assert onPlate(part)>onPlate(initial)&&onPlate(part)<volume(initial,"p1"):kind;
            assert volume(part,"p1")==volume(initial,"p1")&&part.snapshot().parts().equals(initial.snapshot().parts());
        }
        var battered=make("layer fish 60;size p0 14 5 3;layer flour 20;batter p1,p0 50;detach p1,p0 20");
        assert onPlate(battered)>0&&onPlate(battered)<volume(battered,"p1");
        System.out.println("TestBond556 OK");
    }
}
