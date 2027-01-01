package cooking.engine;

import static cooking.engine.TestCraft59.*;

/** Free-angle knife cuts: target+angle planes, diagonals, unequal pieces, repeat cuts, mass and replay. */
public final class TestFreeCut5203 {
    private static final String BASE="layer tofu 80;size p0 8 8 3;move p0 16 16";

    public static void main(String[] args)throws Exception{
        // Axis-aligned cut at angle 90, off-centre: 3 columns stay, 5 columns are pushed 2 cells +x.
        var axial=make(BASE+";section p0 free 14 16 90 2");
        assert axial.snapshot().activeMg()==80000&&axial.snapshot().parts().size()==2;
        var whole=make(BASE);
        for(var p:axial.snapshot().parts()){
            long expected=Math.round(80000*volume(axial,p.token())/(double)volume(whole,"p0"));
            assert Math.abs(p.massMg()-expected)<=2:p.token()+" "+p.massMg()+" != "+expected;
        }
        String child=axial.snapshot().parts().stream().map(CookingEngine.Part::token).filter(t->!t.equals("p0")).findFirst().orElseThrow();
        assert volume(axial,"p0")<volume(axial,child):"off-centre cut must be unequal";
        double sourceMm=whole.snapshot().parts().getFirst().mm();
        var axialParts=axial.snapshot().parts();
        assert axialParts.stream().filter(p->p.token().equals("p0")).findFirst().orElseThrow().mm()==sourceMm:"the remaining piece keeps its thickness";
        assert axialParts.stream().filter(p->p.token().equals(child)).findFirst().orElseThrow().mm()<sourceMm:"the severed side uses its geometric thickness";
        assert "p0".equals(TestPlateOps.at(axial,12,3,16))&&"p0".equals(TestPlateOps.at(axial,14,3,16));
        assert TestPlateOps.at(axial,15,3,16)==null&&TestPlateOps.at(axial,16,3,16)==null:"gap opens along the normal";
        assert child.equals(TestPlateOps.at(axial,17,3,16))&&child.equals(TestPlateOps.at(axial,21,3,16));

        // Angle 0 splits along z: rows z<14 are positive and pushed -z.
        var flat=make(BASE+";section p0 free 16 14 0 2");
        assert flat.snapshot().activeMg()==80000&&flat.snapshot().parts().size()==2;
        String top=flat.snapshot().parts().stream().map(CookingEngine.Part::token).filter(t->!t.equals("p0")).findFirst().orElseThrow();
        assert top.equals(TestPlateOps.at(flat,16,3,10))&&top.equals(TestPlateOps.at(flat,16,3,11));
        assert TestPlateOps.at(flat,16,3,12)==null&&TestPlateOps.at(flat,16,3,13)==null;
        assert "p0".equals(TestPlateOps.at(flat,16,3,14))&&"p0".equals(TestPlateOps.at(flat,16,3,19));

        // Diagonal 45° through the centre: a triangular half shifts (+1,-1).
        var diagonal=make(BASE+";section p0 free 16 16 45 2");
        assert diagonal.snapshot().activeMg()==80000&&diagonal.snapshot().parts().size()==2;
        String half=diagonal.snapshot().parts().stream().map(CookingEngine.Part::token).filter(t->!t.equals("p0")).findFirst().orElseThrow();
        assert half.equals(TestPlateOps.at(diagonal,18,3,12)):"cell x>z moves with the positive side";
        assert "p0".equals(TestPlateOps.at(diagonal,12,3,16)):"cell x<=z stays";
        assert volume(diagonal,"p0")==60&&volume(diagonal,half)==48:"diagonal splits the diamond x<=z from x>z exactly";

        // Cut faces are exposed on both sides of a diagonal boundary and survive replay.
        assert diagonal.blocks().stream().anyMatch(b->b.name().startsWith("bite_")&&half.equals(b.token()));
        assert diagonal.blocks().stream().anyMatch(b->b.name().startsWith("bite_")&&"p0".equals(b.token()));

        // Repeat: the child piece is cut again at another angle. Mass is exact throughout.
        var repeat=make(BASE+";section p0 free 14 16 90 2;section p1 free 19 14 0 1");
        assert repeat.snapshot().activeMg()==80000&&repeat.snapshot().parts().size()==3:"repeat cuts keep mass and add pieces";
        var again=make(BASE+";section p0 free 16 16 45 2;section p1 free 17 14 135 1");
        assert again.snapshot().activeMg()==80000&&again.snapshot().parts().size()==3:"diagonal cut followed by another diagonal";

        // A narrow repeated stroke produces a thinner piece than a wide stroke; both preserve exact mass.
        var thin=make(BASE+";section p0 free 18 16 90 2;section p0 free 16 16 90 1");
        var thick=make(BASE+";section p0 free 18 16 90 2;section p0 free 14 16 90 1");
        assert thin.snapshot().activeMg()==80000&&thick.snapshot().activeMg()==80000;
        double thinTip=thin.snapshot().parts().stream().filter(p->p.token().equals("p2")).mapToDouble(CookingEngine.Part::mm).findFirst().orElseThrow();
        double thickTip=thick.snapshot().parts().stream().filter(p->p.token().equals("p2")).mapToDouble(CookingEngine.Part::mm).findFirst().orElseThrow();
        assert thinTip<thickTip:"cut spacing controls thin and thick slices";

        // Every orientation preserves mass and splits the piece, including non-cardinal angles.
        for(int deg:new int[]{0,30,45,60,90,120,135,150,180,210,225,240,270,300,315,330,7,163,359}){
            var m=make(BASE+";section p0 free 16 16 "+deg+" 2");
            assert m.snapshot().activeMg()==80000:"mass at "+deg+"°";
            assert m.snapshot().parts().size()==2:"pieces at "+deg+"°";
        }

        // Massive stacked cut across two ingredients at a diagonal, like the axial form.
        var stack=make("layer tofu 80;size p0 8 8 3;move p0 16 16;layer ham 24;size p1 8 8 1;move p1 16 16;section all free 16 16 45 3");
        assert stack.snapshot().activeMg()==104000&&stack.snapshot().parts().size()==4;

        // The old axial syntax is untouched.
        var legacy=make(BASE+";section p0 x 14 2");
        assert legacy.snapshot().activeMg()==80000&&legacy.snapshot().parts().size()==2;

        var edge=make(BASE);
        reject(edge,"section p0 free 4 4 0 1");
        reject(edge,"section p0 free 16 16 NaN 1");
        reject(edge,"section p0 free 16 16 45 0");
        reject(edge,"section p0 free 16 16");
        reject(make(BASE+";layer ham 24;size p1 8 8 1;move p1 24 16"),"section p0 free 16 16 90 1");
        System.out.println("TestFreeCut5203 OK: target+angle cuts, diagonals, unequal pieces, repeat, mass, cut sides, replay");
    }
}
