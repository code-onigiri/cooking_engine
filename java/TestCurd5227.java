package cooking.engine;

import java.util.*;
import static cooking.engine.TestCraft59.make;
import static cooking.engine.TestCraft59.reject;

public class TestCurd5227 {
    private static Set<String> cheeseTokens(CurryModel.Meal meal) {
        var out=new HashSet<String>();
        for(var p:meal.snapshot().parts())if(Material58.role(p,"cheese"))out.add(p.token());
        return out;
    }
    private static int cheeseVolume(CurryModel.Meal meal) {
        var tokens=cheeseTokens(meal);
        return meal.blocks().stream().filter(b->tokens.contains(b.token())).mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    private static int cheeseSpan(CurryModel.Meal meal) {
        var tokens=cheeseTokens(meal);int lo=32,hi=-1;
        for(var b:meal.blocks())if(tokens.contains(b.token())){
            lo=Math.min(lo,b.z());hi=Math.max(hi,b.z()+b.d()-1);
        }
        return hi-lo+1;
    }
    private static int unsupportedCheese(CurryModel.Meal meal) {
        var tokens=cheeseTokens(meal);boolean[][][] occupied=new boolean[32][32][32];int bad=0;
        for(var b:meal.blocks())if(b.token()!=null)
            for(int x=b.x();x<b.x()+b.w();x++)for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)occupied[x][y][z]=true;
        for(var b:meal.blocks())if(tokens.contains(b.token()))
            for(int x=b.x();x<b.x()+b.w();x++)for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)
                if(y>3&&!occupied[x][y-1][z])bad++;
        return bad;
    }

    public static void main(String[] args)throws Exception {
        String size=";size p0 8 3 2";
        var warmBase=make("layer cheese 60;melt p0 180 55"+size);
        var hotBase=make("layer cheese 60;melt p0 180 70"+size);
        var warm=make("layer cheese 60;melt p0 180 55"+size+";pull p0 24");
        var hot=make("layer cheese 60;melt p0 180 70"+size+";pull p0 24");
        assert warm.effect().contains("チーズが短く糸を引いた"):warm.effect();
        assert hot.effect().contains("チーズが長く糸を引いた"):hot.effect();
        assert cheeseSpan(hot)>cheeseSpan(warm):cheeseSpan(hot)+" vs "+cheeseSpan(warm);
        assert cheeseVolume(warm)==cheeseVolume(warmBase)&&cheeseVolume(hot)==cheeseVolume(hotBase);
        assert warm.snapshot().activeMg()==60000&&hot.snapshot().activeMg()==60000;
        assert unsupportedCheese(warm)==0&&unsupportedCheese(hot)==0;
        int warmVolume=cheeseVolume(warm);warm.apply("settle");
        assert cheeseVolume(warm)==warmVolume:"bridged cheese must survive settling";
        var edgeBase=make("layer cheese 60 16 25;melt p0 180 70"+size);
        var edge=make("layer cheese 60 16 25;melt p0 180 70"+size+";pull p0 24");
        assert cheeseVolume(edge)==cheeseVolume(edgeBase)&&unsupportedCheese(edge)==0;

        var tornBase=make("layer cheese 60;melt p0 90 95"+size);
        var torn=make("layer cheese 60;melt p0 90 95"+size+";tear p0 2");
        assert torn.effect().contains("チーズが")&&torn.effect().contains("糸を引いた"):torn.effect();
        assert cheeseVolume(torn)==cheeseVolume(tornBase)&&unsupportedCheese(torn)==0;
        reject(make("layer cheese 60;size p0 8 3 2"),"tear p0 2");

        var dividedBase=make("layer cheese 60;melt p0 90 95"+size);
        var divided=make("layer cheese 60;melt p0 90 95"+size+";divide p0 2 z");
        assert divided.effect().contains("チーズが")&&divided.effect().contains("糸を引いた"):divided.effect();
        assert cheeseVolume(divided)==cheeseVolume(dividedBase)&&unsupportedCheese(divided)==0;
        assert divided.snapshot().activeMg()==60000;

        var cooled=make("layer cheese 60;melt p0 90 95"+size+";pull p0 24;store chill 3600");
        var cooledCheese=cheeseTokens(cooled);
        assert cooled.blocks().stream().filter(b->cooledCheese.contains(b.token())).noneMatch(b->b.tile()==58);
        assert cooled.blocks().stream().filter(b->cooledCheese.contains(b.token())).allMatch(b->b.tile()==19);
        assert cooled.snapshot().activeMg()==60000&&unsupportedCheese(cooled)==0;

        var butter=make("layer butter 50;melt p0 90 95;store chill 3600");
        assert butter.blocks().stream().anyMatch(b->b.tile()==58):"non-cheese melt state must not be rewritten";
        var loaf=make("layer loaf 60;size p0 8 3 2;divide p0 2 z");
        assert !loaf.effect().contains("チーズ")&&loaf.snapshot().activeMg()==60000;
        System.out.println("TestCurd5227 OK");
    }
}
