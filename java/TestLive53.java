package cooking.engine;

public final class TestLive53 {
    public static void main(String[] args) throws Exception {
        var s=CookingEngine.open();
        s.use("out","plate");
        s.use("a","pan");
        s.add("beef",120,8,20);
        s.slice("p0","dice",3,6);
        s.place("p0",0,0);
        s.place("p1",1,0);
        s.place("p2",.1,0);
        s.burn("sear",180,0);
        var copy=CookingEngine.load(s.save());
        for (int i=0;i<20;i++) s.tick();
        assert s.snapshot().equals(copy.tick(20));
        assert Math.abs(s.snapshot().clockSeconds()-1)<1e-9;
        assert s.save().equals(copy.save());
        s.add("potato",60,65,10);
        s.place("p3",0,0);
        var hot=s.tick(200);
        var a=hot.parts().getFirst();
        assert a.waterMg()>0 && a.contactJ()>0 && a.cut().equals("dice");
        assert a.surfaceC()!=hot.parts().get(1).surfaceC();
        assert s.burn("sear",140).station().burner().targetC()==140;
        var serving=s.portion("p1","out",.45);
        assert serving.parkedMg()>0 && serving.grossMg()==180000;
        s.portion("p0","out",1);
        var loaded=SessionNbt.read(SessionNbt.write(s));
        assert loaded.tick(50).equals(s.tick(50));
        s.use("out");
        s.serve("plate");
        var plate=s.palate();
        assert plate.proteinG()>0 && plate.massG()==s.snapshot().activeMg()/1000.;
        assert !s.dish().name().isBlank();
        var pot=CookingEngine.open();
        pot.use("pot","pot");
        pot.capacity(200);
        pot.add("water",300,100);
        pot.burn("boil",100);
        var spill=pot.tick(1200);
        assert spill.station().spilledMg()>0 && spill.station().spilledMg()==spill.discardedMg() && spill.grossMg()==300000 : spill;
        var dry=CookingEngine.open();
        dry.use("p","pan");
        dry.add("beef",40,20,3);
        dry.burn("sear",240,0);
        var black=dry.tick(6000);
        assert black.station().charred()>0 && black.parts().stream()
            .anyMatch(p -> p.token().equals("p0") && p.brown()>0) : black;
        System.out.println("TestLive53 OK: tick, transfer, NBT, palate, spill, char");
    }
}
