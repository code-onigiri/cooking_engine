package cooking.engine;

import static cooking.engine.TestCraft59.*;

public final class TestFracture554 {
    public static void main(String[] args)throws Exception{
        String cracker="layer jp15058 25;size p0 8 6 1";
        var intact=make(cracker+";impact p0 1");
        assert intact.snapshot().parts().size()==1;
        reject(intact,"impact p0 0");reject(intact,"impact p0 101");
        var cracked=make(cracker+";impact p0 20");
        assert cracked.blocks().stream().anyMatch(b->b.name().equals("crack"));
        assert cracked.snapshot().parts().size()==1&&cracked.snapshot().activeMg()==25000;
        var crumbs=make(cracker+";impact p0 100");
        assert crumbs.snapshot().parts().size()>=4&&crumbs.snapshot().activeMg()==25000;
        assert crumbs.snapshot().parts().stream().mapToInt(p->volume(crumbs,p.token())).sum()==volume(intact,"p0");
        String base="layer loaf 50;size p0 2 4 5;layer ",rest=" 40;size p1 14 4 2;relax p1 120";
        var broken=make(base+"tofu"+rest);
        assert broken.snapshot().activeMg()==90000&&broken.snapshot().parts().size()==4;
        assert broken.snapshot().clockSeconds()==120;
        assert broken.blocks().stream().filter(b->"p1".equals(b.token())).allMatch(b->b.y()>=8);
        for(var p:broken.snapshot().parts())if(!p.token().equals("p0")&&!p.token().equals("p1")){
            assert broken.blocks().stream().anyMatch(b->p.token().equals(b.token())&&b.y()==3);
        }
        assert make(base+"loaf"+rest).snapshot().parts().size()==2;
        assert make(base.replace("2 4 5","14 4 5")+"tofu"+rest).snapshot().parts().size()==2;
        System.out.println("TestFracture554 OK");
    }
}
