package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public class TestDough585 {
    public static void main(String[] args)throws Exception{
        String base="layer flour 100;layer water 55;knead p0,p1 40;size p0 12 8 2;dough p0 work 65;dough p0 fold 2";
        var folded=make(base);
        assert folded.effect().contains("4層");
        assert folded.blocks().stream().filter(b->"p0".equals(b.token())).map(b->b.x()).distinct().count()>1;
        var risen=make(base+";dough p0 rise 1800");
        assert volume(risen,"p0")>volume(folded,"p0");
        assert risen.blocks().stream().anyMatch(b->b.tile()==60);
        var baked=make(base+";proof p0 1800 30;bake p0 180 200");
        for(var b:folded.blocks())if("p0".equals(b.token()))
            for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
                assert "p0".equals(TestPlateOps.at(risen,x,y,z));
                assert "p0".equals(TestPlateOps.at(baked,x,y,z));
            }
        assert baked.snapshot().grossMg()==155000;
        var loaded=Meal.load(risen.save());
        loaded.apply("dough p0 stretch 40");
        var stretched=make(base+";dough p0 rise 1800;dough p0 stretch 40");
        assert loaded.blocks().equals(stretched.blocks())&&loaded.effect().equals(stretched.effect());
        assert stretched.snapshot().activeMg()==155000&&stretched.snapshot().parts().size()==1;

        String bread="layer loaf 80;size p0 10 6 2;";
        String proof=";size p0 10 6 2;proof p0 1800 32";
        var weakRise=make(bread+"dough p0 work 1"+proof);
        var strongRise=make(bread+"dough p0 work 100"+proof);
        assert volume(strongRise,"p0")>volume(weakRise,"p0");
        var torn=make(bread+"dough p0 stretch 70");
        assert torn.snapshot().parts().size()==2&&torn.snapshot().activeMg()==80000;
        var strong=Meal.load(make(bread+"dough p0 work 100").save());
        strong.apply("dough p0 stretch 70");
        assert strong.snapshot().parts().size()==1&&strong.snapshot().activeMg()==80000;
        var rested=make("layer flour 100;layer water 55;knead p0,p1 40;size p0 12 8 2;dough p0 work 65;proof p0 60 20");
        assert rested.snapshot().clockSeconds()==60;
        var thin=make("layer jp01039 50;size p0 12 8 1;noodle p0 cut 12");
        assert thin.snapshot().parts().size()==12&&thin.snapshot().activeMg()==50000;
        rested.apply("noodle p0 cut 4");
        assert rested.snapshot().parts().stream().allMatch(Noodles529::noodle);
        var noodle=make("layer jp01039 50;size p0 8 4 1;dough p0 work 75");
        var before=noodle.snapshot().parts().getFirst();
        int left=noodle.blocks().stream().filter(b->"p0".equals(b.token())).mapToInt(CurryModel.Block::x).min().orElseThrow();
        noodle.apply("dough p0 stretch 20");
        assert noodle.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.x()<left);
        assert noodle.snapshot().parts().getFirst().mm()<before.mm()&&noodle.snapshot().activeMg()==50000;
        reject(noodle,"dough p0 rise 1800");
        reject(folded,"dough p0 fold 5");
        reject(folded,"dough p0 work 0");
        reject(make("layer beef 80"),"dough p0 work 60");
        String rest=";dough p0 work 60;dough p0 rest 1800 20;rollingpin p0 1;dough p0 fold 1;noodle p0 width ";
        String udon="ware bowl;layer flour 70;layer wheat 30;pour water 45;layer salt 5;knead p0,p1,p2,p3 1";
        var mixed=make(udon);
        var blend=mixed.snapshot().parts().getFirst().craft().blend();
        assert Math.abs(blend.protein()-.0971)<.0001&&blend.hydration()==.45;
        var chilled=make(udon+";dough p0 rest 1800 4");
        var room=make(udon+";dough p0 rest 1800 24");
        assert chilled.snapshot().parts().getFirst().tempC()<room.snapshot().parts().getFirst().tempC();
        assert room.snapshot().clockSeconds()==1800&&room.qualitySurface().doughs.get("p0").gas()==0;
        var wide=make(udon+rest+3);
        assert wide.snapshot().activeMg()==150000&&wide.dish().name().equals("うどん"):wide.dish();
        assert wide.candidates().getFirst().name().equals(wide.dish().name());
        var row=wide.blocks().stream().filter(b->b.token()!=null).toList();
        var first=row.getFirst();
        assert row.stream().anyMatch(b->!b.token().equals(first.token()));
        for(var a:row)for(var b:row)if(!a.token().equals(b.token()))
            assert a.x()+a.w()<b.x()||b.x()+b.w()<a.x()||a.z()+a.d()<b.z()||b.z()+b.d()<a.z():"uncut-looking sheet";
        assert wide.dish().stage().contains("加熱途中");
        var chinese=make("layer wheat 100;layer salt 1;layer kansui 1;pour water 35;knead p0,p1,p2,p3 1"+rest+2);
        assert chinese.dish().name().equals("中華麺")&&chinese.dish().stage().contains("加熱途中");
        chinese.apply("pour stock409 250");
        assert chinese.dish().name().equals("ラーメン"):chinese.dish();
        String stock=chinese.snapshot().parts().stream().filter(p->p.inputs().contains("stock409")).findFirst().orElseThrow().token();
        chinese.apply("boil "+stock+",all 180 100");
        assert Meal.load(chinese.save()).dish().name().equals("ラーメン"):chinese.dish();
        wide.apply("pour water 350");
        String bath=wide.snapshot().parts().stream().filter(Craft59::plainWater).findFirst().orElseThrow().token();
        wide.apply("boil "+bath+",all 180 100");
        assert wide.dish().name().equals("うどん")&&wide.snapshot().grossMg()==500000:wide.dish();
        for(var p:Meal.load(wide.save()).snapshot().parts())if(!Craft59.plainWater(p))
            assert Noodles529.profile(p).thickness()==3&&p.craft().blend().equals(blend);
        assert make(udon+rest+1).dish().name().equals("そうめん");
        assert make("layer semolina 100;layer egg 50;knead p1,p0 1"+rest+6).dish().name().equals("パスタ");
        reject(mixed,"noodle p0 width 13");reject(mixed,"dough p0 rest 7201 20");
        System.out.println("TestDough585 OK: folding, proof, elastic recoil, tearing and replay");
    }
}
