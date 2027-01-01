package cooking.engine;

import java.util.*;
import static cooking.engine.TestCraft59.*;

public final class TestPlate512 {
    public static void main(String[] args)throws Exception{
        var meat=make("layer beef 120;grain p0 across;pan p0 sear 85 190;tongs p0 grab");
        assert meat.dish().stage().equals("片面焼き"):meat.dish();
        assert meat.snapshot().grossMg()==120000&&meat.snapshot().vaporMg()>0;
        var atlas=CurryModel.atlas();String first=meat.render(atlas);
        meat.apply("tongs held flip");assert !first.equals(meat.render(atlas));
        meat.apply("pan p0 sear 45 180");assert meat.dish().stage().equals("両面焼き");
        var t=new SharedTable(meat);var saved=SharedTable.load(t.save());
        assert saved.blocks().equals(t.blocks())&&saved.palate().equals(t.palate());
        var charred=make("layer beef 120;pan p0 sear 160 220;pan p0 flip");
        assert charred.dish().stage().equals("焦げ");
        assert charred.palate().taste().get("苦味")>meat.palate().taste().get("苦味");
        var moved=make("layer ham 40;size p0 10 6 2;tongs p0 grab;tongs held move 11 12;pan p0 toss");
        assert "p0".equals(TestPlateOps.at(moved,11,3,8));
        reject(moved,"pan p0 sear 0 300");reject(moved,"tongs p0 move 0 0");
        String toast="layer loaf 80;size p0 12 8 2";
        var folded=make(toast+";spatula p0 fold");
        assert volume(folded,"p0")==volume(make(toast),"p0")&&TestPlateOps.at(folded,17,6,16)!=null;
        var pressed=make("layer rice 80;size p0 10 8 5;spatula p0 press 80");
        assert pressed.blocks().stream().filter(b->"p0".equals(b.token())).allMatch(b->b.h()<5);
        var peeled=make("layer loaf 45;layer jam 15;spatula p1 scrape 100");
        assert peeled.effect().equals("剥離");
        var wet=make("layer loaf 60;pour ketchup 30;soak p1,p0 60");
        var bread=wet.snapshot().parts().stream().filter(p->p.token().equals("p0")).findFirst().orElseThrow();
        assert bread.massMg()>60000&&bread.waterMg()>24000&&bread.inputs().contains("ketchup")&&wet.snapshot().grossMg()==90000;
        assert wet.blocks().stream().anyMatch(b->b.tile()==59);
        var shed=make("layer chicken 80;layer crumb 15;dust p1,p0;shed p1 85");
        assert shed.blocks().stream().anyMatch(b->b.tile()==63&&b.y()==3)&&shed.snapshot().activeMg()==95000;
        var cheese=make("layer loaf 80;size p0 10 10 4;layer cheese 40;size p1 10 10 2;bake p1 90 180");
        assert cheese.dish().name().equals("チーズトースト"):cheese.dish();
        assert cheese.blocks().stream().anyMatch(b->b.tile()==58&&b.y()<7);
        cheese.apply("bake p1 30 160");
        assert cheese.dish().name().equals("チーズトースト");
        assert make("layer egg 50;pan p0 sear 90 160").blocks().stream().anyMatch(b->b.tile()==56);
        assert make("layer jp06061 70;bake p0 120 180").blocks().stream().anyMatch(b->b.tile()==57);
        var tomato=make("pour tomato 70;bake p0 120 190");
        assert tomato.blocks().stream().filter(b->"p0".equals(b.token())).allMatch(b->b.tile()==43);
        var thin=make("layer loaf 60;size p0 16 16 2;layer cheese 18;size p1 10 10 1;bake p1 120 190");
        assert volume(thin,"p1")<=100;
        var cross=make("layer loaf 50;layer ham 20;layer loaf 50;knife p0,p1,p2 cut 2");
        assert cross.snapshot().parts().size()==6&&cross.snapshot().grossMg()==120000;
        assert TestPlateOps.at(cross,16,3,16)==null&&TestPlateOps.at(cross,15,5,16)!=null;
        var left=make("layer loaf 70;bite 10 16 3");var right=make("layer loaf 70;bite 22 16 3");
        assert TestPlateOps.at(left,10,3,16)==null&&TestPlateOps.at(right,10,3,16)!=null;
        var mixed=make("layer rice 80;pour ketchup 25;mix 16 16 6");
        assert mixed.snapshot().grossMg()==105000&&mixed.revision()==3;
        var tiles=List.of(new Surface512.Tile(4,.42,true),new Surface512.Tile(4,.43,true),new Surface512.Tile(4,.42,false));
        var image=javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(Surface512.pages(atlas,tiles).getFirst()));
        int[] reference=image.getRGB(0,0,32,32,null,0,32);
        for(int i=1;i<=2;i++)assert !Arrays.equals(reference,image.getRGB(i*32,0,32,32,null,0,32));
        System.out.println("TestPlate512 OK: surface, heat, taste, transfer, tools, contacts and replay");
    }
}
