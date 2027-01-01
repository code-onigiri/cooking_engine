package cooking.engine;

import java.util.List;
import static cooking.engine.TestCraft59.*;

/** Differential viscosity: oil/broth/sauce residue, wetting, spreading and coating (5.207). */
public final class TestViscosity5207 {
    private static double absorbed(String effect){
        if(!effect.contains("染み込み"))return 0;
        return Double.parseDouble(effect.split("·")[1].replace("g","").strip());
    }
    public static void main(String[] args)throws Exception{
        // residueMg: thin broth and water drain clean, oil and viscous sauces leave an absolute film.
        var water=make("layer water 40").snapshot().parts().getFirst();
        var ketchup=make("layer ketchup 40").snapshot().parts().getFirst();
        var honey=make("layer jp03022 40").snapshot().parts().getFirst();
        var oil=make("layer oil 40").snapshot().parts().getFirst();
        var rice=make("scoop rice 40").snapshot().parts().getFirst();
        assert Flow517.residueMg(water)==0&&Flow517.pourableMg(water)==water.massMg();
        assert Flow517.residueMg(rice)==0:"solids never carry a pour film";
        for(var p:List.of(ketchup,honey,oil)){
            long film=Flow517.residueMg(p);
            assert film>0&&film<=p.massMg():"film inside mass for "+p.product();
        }
        assert Flow517.residueMg(honey)>Flow517.residueMg(ketchup):"thicker sauce clings harder";
        // The film is absolute: a smaller portion of the same sauce carries the same floor.
        var small=make("layer ketchup 20").snapshot().parts().getFirst();
        assert Flow517.residueMg(small)==Flow517.residueMg(ketchup):"residue never scales with mass";
        assert Flow517.kind(oil).equals("oil")&&Flow517.kind(water).equals("broth")&&Flow517.kind(ketchup).equals("sauce");
        assert Flow517.wetting(water)>Flow517.wetting(ketchup)&&Flow517.wetting(ketchup)>Flow517.wetting(oil);

        // Watery pot liquor pours out gram-exact; nothing clings.
        String pot="use pot pot;add water 220;add soy 10;plate";
        var broth=CurryModel.script(List.of(pot.split(";")),false);
        long activeBefore=broth.snapshot().activeMg();
        broth.apply("transfer pour pot main 50 12 16 12 0");
        assert broth.snapshot().activeMg()-activeBefore==50000:"broth transfers exactly";
        assert !broth.effect().contains("付着"):"no residue note for thin liquor";

        // Viscous sauce clips at the film floor; the residue stays parked in the pot.
        String syrup="use pot pot;add ketchup 60;plate";
        var thick=CurryModel.script(List.of(syrup.split(";")),false);
        var part=make("layer ketchup 60").snapshot().parts().getFirst();
        long film=Flow517.residueMg(part),mass=part.massMg(),movable=Flow517.pourableMg(part);
        assert movable==mass-film&&mass==60000;
        long gross=thick.snapshot().grossMg(),active=thick.snapshot().activeMg();
        thick.apply("transfer pour pot main 55 12 16 12 0");
        assert thick.snapshot().activeMg()-active==movable:"pour stops at the film floor";
        assert thick.snapshot().grossMg()==gross:"mass conserved, residue parked not destroyed";
        assert thick.effect().contains("付着残り"):"player is told about the film: "+thick.effect();
        assert CurryModel.Meal.load(thick.save()).snapshot().equals(thick.snapshot()):"replay stable";

        // Once only the film remains, pouring refuses and scooping clears the vessel completely.
        assert thick.snapshot().parkedMg()==film:"exactly the film is left";
        reject(thick,"transfer pour pot main 5 12 16 12 0");
        long beforeScoop=thick.snapshot().activeMg();
        thick.apply("take scoop pot main "+(film/1000.)+" 16 16");
        assert thick.snapshot().activeMg()-beforeScoop==film&&thick.snapshot().parkedMg()==0:"scraping recovers the film";
        assert thick.snapshot().grossMg()==gross;

        // Absorption is differential: broth soaks rice deeply, viscous sauce mostly stays on top.
        var brothy=make("scoop rice 80;pour water 30");
        var saucy=make("scoop rice 80;pour ketchup 30");
        assert absorbed(brothy.effect())>absorbed(saucy.effect()):"broth wicks in, sauce coats";
        assert absorbed(brothy.effect())>0;

        // Streams wet the solids they pass over; mass and volume are unchanged by the sheen.
        var dry=make("layer beef 60;size p0 14 14 2;pour water 40");
        var ran=make("layer beef 60;size p0 14 14 2;pour water 40;trickle p1 10 0");
        long coated=ran.blocks().stream().filter(b->"p0".equals(b.token())&&b.tile()==59).count();
        long before=ran.blocks().stream().filter(b->"p0".equals(b.token())&&b.tile()==59).count();
        assert coated>before||ran.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.tile()==59)
            :"passing stream coats the beef";
        assert !dry.blocks().stream().anyMatch(b->"p0".equals(b.token())&&b.tile()==59):"control stays dry";
        assert volume(ran,"p1")==volume(dry,"p1")&&ran.snapshot().activeMg()==dry.snapshot().activeMg();

        // Oil sheets further than a viscous sauce over the same impulse.
        var oily=make("pour oil 45 16 16;trickle p0 8 0");
        var pasty=make("pour jam 45 16 16;trickle p0 8 0");
        assert TestCascade541.centerX(oily,"p0")>TestCascade541.centerX(pasty,"p0");
        assert oily.snapshot().activeMg()==45000&&pasty.snapshot().activeMg()==45000;
        System.out.println("TestViscosity5207 OK");
    }
}
