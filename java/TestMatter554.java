package cooking.engine;

import static cooking.engine.TestCraft59.*;

public class TestMatter554 {
    private static CookingEngine.Part part(String recipe)throws Exception{return make(recipe).snapshot().parts().getFirst();}
    public static void main(String[] args)throws Exception{
        String press=";size p0 12 10 7;compress p0 85",rest=";relax p0 45";
        String loaf="layer loaf 75"+press,dough="layer flour 80;layer water 40;knead p0,p1 60"+press;
        var bread=make(loaf+rest);
        assert volume(bread,"p0")>volume(make(loaf+";relax p0 1"),"p0");
        assert bread.blocks().equals(make(loaf+";relax p0 5;relax p0 40").blocks());
        assert volume(make(dough+rest),"p0")<volume(bread,"p0");
        String egg="layer egg 60",leaf="layer jp06233 80;size p0 14 9 4",steam=";steam p0 140 100";
        assert Matter554.of(part(egg+steam)).modulus()>Matter554.of(part(egg)).modulus();
        assert Matter554.of(part(leaf+steam)).modulus()<Matter554.of(part(leaf)).modulus();
        assert volume(make(leaf+steam),"p0")<volume(make(leaf),"p0");
        String meat="layer beef 120;size p0 10 10 5";
        assert volume(make(meat+";pan p0 sear 160 220"),"p0")<volume(make(meat),"p0");
        String mochi="layer jp01117 70;size p0 9 8 4";
        assert Body525.of(part(mochi+steam)).stretch()>Body525.of(part(mochi)).stretch();
        var pulled=make(mochi+";pull p0 21");
        assert pulled.snapshot().activeMg()==70000&&pulled.blocks().stream().anyMatch(b->b.z()+b.d()>=26);
        System.out.println("TestMatter554 OK");
    }
}
