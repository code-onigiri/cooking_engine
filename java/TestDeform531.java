package cooking.engine;

import static cooking.engine.TestCraft59.make;
import static cooking.engine.TestCraft59.volume;

public final class TestDeform531 {
    public static void main(String[] args) throws Exception {
        String flexScript="layer flour 100;layer water 40;knead p0,p1 60;size p0 8 4 8;flex p0 x 4";
        var flex=make(flexScript);
        assert flex.snapshot().grossMg()==140000;
        assert volume(flex,"p0")==volume(make(flexScript.substring(0,flexScript.lastIndexOf(';'))),"p0");
        assert flex.blocks().equals(make(flexScript).blocks());

        var compressed=make("layer loaf 80;size p0 8 6 3;compress p0 80");
        assert compressed.snapshot().grossMg()==80000;
        assert volume(compressed,"p0")<volume(make("layer loaf 80;size p0 8 6 3"),"p0");

        var torn=make("layer loaf 80;size p0 12 5 2;tear p0 3");
        assert torn.snapshot().parts().size()==3&&torn.snapshot().grossMg()==80000;

        var loaded=make("layer tofu 300;size p0 2 2 5;layer loaf 100;load p0");
        assert loaded.snapshot().activeMg()==400000&&volume(loaded,"p0")==4;
        System.out.println("TestDeform531 OK");
    }
}
