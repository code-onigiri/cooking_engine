package cooking.engine;

import cooking.engine.CurryModel.Meal;
import static cooking.engine.TestCraft59.*;

public final class TestHeat217 {
    static Heat565 field(Meal m,String id){return m.qualitySurface().heat.get(id);}
    static int hot(Meal m,String token,int tile){
        return m.blocks().stream().filter(b->token.equals(b.token())&&b.tile()>=tile)
            .mapToInt(b->b.w()*b.h()*b.d()).sum();
    }
    public static void main(String[] args)throws Exception{
        String steak="layer beef 180;size p0 12 10 7;pan p0 sear 140 230";
        // A proper sear releases the protein bond: the pan flip still works.
        var flipped=make("layer beef 180;size p0 12 10 7;pan p0 sear 70 230;pan p0 flip");
        assert field(flipped,"p0")!=null;

        // Scorching welds the piece to the metal. The pan cannot flip it; the spatula peels it free.
        var welded=make("layer beef 180;size p0 12 10 7;pan p0 sear 300 280");
        assert field(welded,"p0").sticking()>=.5:field(welded,"p0").sticking();
        reject(welded,"pan p0 flip");
        reject(welded,"pan p0 toss 80");
        welded.apply("spatula p0 flip");
        assert field(welded,"p0").sticking()<.5;
        welded.apply("pan p0 flip");
        assert field(welded,"p0")!=null;

        // Hot spots stay anchored through axial section cuts on either axis.
        var hot=make(steak);
        int hotBefore=hot(hot,"p0",54);
        for(String axis:new String[]{"x","z"}){
            var cut=make(steak+";section p0 "+axis+" 15 5");
            var keyed=cut.qualitySurface().heat.keySet();
            assert keyed.size()==2:axis+" "+keyed;
            int hotAfter=keyed.stream().mapToInt(k->hot(cut,k,54)).sum();
            assert hotAfter>0&&hotAfter<=hotBefore:axis+" hot zone lost or duplicated "+hotAfter;
        }
        // Diagonal and free cuts: the hot zone follows the half that held the pan centre.
        var zcut=make(steak+";section p0 free 16 13 0 5");
        assert zcut.qualitySurface().heat.size()==2;
        assert hot(zcut,"p0",54)>0:"hot zone should stay in the centre half";
        String child=zcut.qualitySurface().heat.keySet().stream().filter(k->!k.equals("p0")).findFirst().orElseThrow();
        // The child's underside keeps the radial gradient: hottest in the pan centre, cooler at the rims.
        int childHot=hot(zcut,child,54);
        assert childHot>0&&childHot<hot(zcut,"p0",54):"child gradient anchored, hotspot not duplicated";
        boolean gradient=zcut.blocks().stream().anyMatch(b->child.equals(b.token())&&b.tile()<54&&b.tile()>=48);
        assert gradient:"child keeps its radial browning gradient";
        var diagonal=make(steak+";section p0 free 16 16 35 4");
        assert diagonal.qualitySurface().heat.size()==2;
        int hotDiagonal=diagonal.qualitySurface().heat.keySet().stream().mapToInt(k->hot(diagonal,k,52)).sum();
        assert hotDiagonal>0:"diagonal cut loses hot zone";
        for(int angle:new int[]{-90,-35,0,35,135,180}){
            var piece=make(steak+";section p0 free 16 16 "+angle+" 4");
            for(int tile:new int[]{49,52,54}){
                int after=piece.qualitySurface().heat.keySet().stream().mapToInt(k->hot(piece,k,tile)).sum();
                assert after==hot(hot,"p0",tile):angle+"°: changed heat area at "+tile+" from "+hot(hot,"p0",tile)+" to "+after;
            }
        }
        // Mass and geometry survive every cut.
        for(var m:new Meal[]{zcut,diagonal})assert m.snapshot().grossMg()==180000;
        System.out.println("TestHeat217 OK");
    }
}
