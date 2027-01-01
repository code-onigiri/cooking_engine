package cooking.engine;

import java.util.Locale;
import java.util.SplittableRandom;
import static java.lang.Math.*;

/** A lot changes apparent volume and profile, not the weighed portion. */
final class Lot582 {
    record Traits(double size,double ripeness,double fat,double freshness) {}

    static Traits apply(Craft59 g){
        g.syntax(1,1,1,1);
        String id=g.ids.getFirst();
        long seed=Long.parseLong(g.args[0]);
        var random=new SplittableRandom(seed);
        var traits=new Traits(random.nextDouble(.82,1.18),random.nextDouble(),random.nextDouble(),random.nextDouble());
        var s=g.shape(id);
        // Reciprocal axes vary the outline independently of the volume scale.
        double diameter=cbrt(6*s.volume()/PI)*traits.size();
        double aspect=random.nextDouble(.74,1.35),taper=random.nextDouble(-.22,.22);
        int w=max(1,(int)round(diameter*aspect)),d=max(1,(int)round(diameter/aspect));
        int h=max(1,(int)round(diameter));
        g.clear(id);
        for(int y=0;y<h;y++){
            double v=(2.*y+1-h)/h;
            double radius2=(1-v*v)*(1+taper*v);
            for(int z=0;z<d;z++)for(int x=0;x<w;x++){
                double u=(2.*x+1-w)/w,r=(2.*z+1-d)/d;
                if(u*u+r*r<=radius2)g.put(s.cx()+x-w/2,s.y()+y,s.cz()+z-d/2,s.material());
            }
        }
        g.effect=String.format(Locale.ROOT,"個体 %d · 大きさ ×%.2f / 熟度 %.0f%% / 脂のり %.0f%% / 鮮度 %.0f%%",
            seed,traits.size(),100*traits.ripeness(),100*traits.fat(),100*traits.freshness());
        return traits;
    }
}
