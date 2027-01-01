package cooking.engine;

import static cooking.engine.TestCraft59.make;

public class TestStrands511 {
    public static void main(String[] args)throws Exception {
        var cut=make("layer jp01039 60;noodle p0 cut 4");
        assert cut.snapshot().parts().size()==4;
        assert cut.snapshot().activeMg()==60000;
        assert cut.blocks().stream().filter(b->b.token()!=null).count()>=4;
        assert cut.effect().contains("4本");

        var tangled=make("layer jp01039 45;noodle p0 tangle 3");
        assert tangled.blocks().stream().filter(b->"p0".equals(b.token())).count()>1;
        assert tangled.snapshot().activeMg()==45000;
        assert tangled.effect().contains("絡め");

        var stretched=make("layer jp01039 50;size p0 8 4 1;noodle p0 stretch 12");
        assert stretched.snapshot().parts().size()==1&&stretched.effect().contains("伸ばした");
        var broken=make("layer jp01041 50;size p0 4 4 1;noodle p0 stretch 12");
        assert broken.snapshot().parts().size()==2;
        assert broken.snapshot().activeMg()==50000;
        assert broken.effect().contains("切れた");

        var proof=make("layer loaf 50;proof p0 1800 32");
        assert proof.snapshot().clockSeconds()==1800;
        assert proof.blocks().stream().anyMatch(b->b.tile()==60);
        assert proof.snapshot().activeMg()==50000;
        var cold=make("layer loaf 50;proof p0 1800 5");
        assert TestCraft59.volume(proof,"p0")>TestCraft59.volume(cold,"p0");
        assert cold.blocks().stream().noneMatch(b->b.tile()==60);

        String dough="ware bowl;layer flour 70;layer wheat 30;pour water 45;layer salt 5;knead p0,p1,p2,p3 1;dough p0 work 60;dough p0 rest 1800 20;rollingpin p0 1;dough p0 fold 1;noodle p0 width 3";
        var hand=make(dough);
        long raw=hand.snapshot().parts().stream().filter(Noodles529::noodle).mapToLong(p->p.massMg()).sum();
        assert raw==150000&&hand.snapshot().parts().stream().filter(Noodles529::noodle).allMatch(Noodles529::handCut);
        hand.apply("pour water 350");
        String bath=hand.snapshot().parts().stream().filter(Craft59::plainWater).findFirst().orElseThrow().token();
        hand.apply("boil "+bath+",all 180 100");
        var strands=hand.snapshot().parts().stream().filter(Noodles529::noodle).toList();
        assert strands.stream().mapToLong(p->p.massMg()).sum()>raw;
        for(var p:strands){
            var profile=Noodles529.profile(p);
            assert Noodles529.handCut(p)&&profile.thickness()==3&&profile.swell()>0&&profile.relax()>0;
        }
        String token=strands.getFirst().token();
        long beforeLoosen=hand.snapshot().activeMg();
        hand.apply("loosen "+token+" 65");
        assert hand.snapshot().activeMg()==beforeLoosen&&hand.effect().contains("ほぐした");
        hand.apply("lift "+token+" 10 chopsticks");
        assert hand.blocks().stream().anyMatch(b->b.name().equals("chopsticks"));
        System.out.println("TestStrands511 OK");
    }
}
