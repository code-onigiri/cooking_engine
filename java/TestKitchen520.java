package cooking.engine;

import static cooking.engine.TestCraft59.*;

public final class TestKitchen520 {
    public static void main(String[] args)throws Exception{
        var board=make("layer loaf 50 20 16;layer cheese 15 20 16;board p1 8 16;knife p1 cut 2");
        assert board.snapshot().parts().size()==3 && board.snapshot().activeMg()==65000;
        assert board.blocks().stream().filter(b->"p1".equals(b.token())).allMatch(b->b.x()<14);
        reject(board,"board p1 20 16");
        var boiled=make("pour water 180;layer potato 50;boil p0,p1 120 100");
        assert boiled.snapshot().station().vessels().stream().anyMatch(v->v.device().equals("pot"));
        assert boiled.snapshot().parts().stream().anyMatch(p->p.token().equals("p1")&&p.tempC()>55&&p.inputs().contains("water"));
        assert boiled.snapshot().grossMg()==230000;
        reject(boiled,"boil p0,p1 60 70");
        var steamed=make("layer potato 50;steam p0 180 100");
        assert steamed.snapshot().station().vessels().stream().anyMatch(v->v.device().equals("steamer"));
        assert steamed.snapshot().parts().getFirst().tempC()>55;
        reject(steamed,"steam p0 60 140");
        var fresh=make("layer tofu 120;store freeze 43200");
        var chilled=make("layer tofu 120;store chill 43200");
        var old=make("layer tofu 120;store room 43200");
        assert fresh.palate().freshness()>chilled.palate().freshness()&&chilled.palate().freshness()>old.palate().freshness();
        assert old.palate().freshness()<.5;
        old.apply("knife p0 cut 2");old.apply("layer tofu 50");
        old.eat("p2",20);assert old.lastBite().freshness()==1;
        old.eat("p1",20);assert old.lastBite().freshness()<.5;
        reject(old,"store room 604801");
        var table=new SharedTable(make("layer rice 150;layer cheese 25"));
        table.eat("a",0,"rice",30);table.eat("a",1,"rice",30);table.eat("b",2,"cheese",15);
        var a=table.appetite("a");var b=table.appetite("b");
        assert a.bites()==2&&b.bites()==1&&a.fatigue()>b.fatigue();
        assert a.kcal()>0&&a.carbsG()>b.carbsG();
        table.store("a",3,"chill",3600);
        assert table.appetite("a").hunger()>a.hunger()&&table.appetite("b").fullness()<b.fullness();
        var loaded=SharedTable.load(table.save());
        assert loaded.appetite("a").equals(table.appetite("a"))&&loaded.appetite("b").equals(table.appetite("b"));
        var atlas=CurryModel.atlas();
        String saved=new Diner520().save();
        String request="diner "+saved+"\nplate\nlayer rice 150\neat rice 50";
        assert Studio515.scene(request,atlas).contains("\"bites\":1");
        for(var invalid:new String[]{"diner bad\nplate","plate\nlayer rice 60\nstore room 604800\nstore chill 1"}){
            try{Studio515.scene(invalid,atlas);throw new AssertionError(invalid);}catch(IllegalArgumentException ok){}
        }
        System.out.println("5.18–5.20: equipment, storage, separated appetite and replay OK");
    }
}
