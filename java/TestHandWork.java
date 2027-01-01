package cooking.engine;

import static cooking.engine.TestCraft59.make;

/** Replay coverage for aimed hand movement and the filled forms reached by the glove. */
public final class TestHandWork {
    private static int[] span(CurryModel.Meal meal,String token){
        int x0=32,x1=-1,z0=32,z1=-1;
        for(var b:meal.blocks())if(token.equals(b.token())){
            x0=Math.min(x0,b.x());x1=Math.max(x1,b.x()+b.w());
            z0=Math.min(z0,b.z());z1=Math.max(z1,b.z()+b.d());
        }
        return new int[]{x0,x1,z0,z1};
    }

    public static void main(String[] args)throws Exception{
        var aligned=make("layer beef 60;size p0 8 5 3;align p0 11 13");
        var s=span(aligned,"p0");
        assert Math.abs((s[0]+s[1])/2.-12)<=.5&&Math.abs((s[2]+s[3])/2.-12)<=.5;
        assert aligned.snapshot().activeMg()==60000;

        var vertical=make("layer beef 60;size p0 5 8 3;align p0 10 10");
        s=span(vertical,"p0");
        assert s[1]-s[0]>=s[3]-s[2]:"align makes the long axis horizontal";
        assert vertical.snapshot().activeMg()==60000;
        TestCraft59.reject(vertical,"align p0 1");
        TestCraft59.reject(vertical,"align p9 12 12");

        String filled="layer flour 40;size p0 10 10 1;layer mince 25;stuff p0 p1";
        assert TestCraft59.volume(make(filled+";crimp p0 pleat"),"p1")>0;
        assert TestCraft59.volume(make(filled+";crimp p0 twist"),"p1")>0;
        assert TestCraft59.volume(make("layer flour 60;layer cheese 20;mould p0,p1 sealed 12 12"),"p1")>0;
        assert TestCraft59.volume(make("layer flour 80;size p0 15 10 2;layer butter 30;fold p0 p1;crescent p0,p1"),"p1")>0;
    }
}
