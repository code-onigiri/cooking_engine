package cooking.engine;

import static java.lang.Math.*;

/** Bend a rolled sheet along a parabola, exposing fat at the seams. */
final class Arc546 {
    static void apply(Craft59 g){
        g.syntax(2,2,0,0);
        var sheet=g.shape(g.ids.getFirst());
        var fat=g.shape(g.ids.getLast());
        int span=clamp((int)round(cbrt(3.*(sheet.volume()+fat.volume()))),8,11);
        int cx=(sheet.cx()+fat.cx())/2,cz=(sheet.cz()+fat.cz())/2;
        for(String id:g.ids)g.clear(id);
        for(int dx=-span;dx<=span;dx++){
            double t=abs(dx)/(double)span;
            int axis=cz-span/3+(int)round((span-1)*t*t);
            int radius=1+(int)round((span/3.-1)*(1-t*t));
            for(int dz=-radius;dz<=radius;dz++){
                int x=cx+dx,z=axis+dz;
                boolean seam=(abs(dx)+(dz>1?1:0))%3==1;
                int height=max(1,2*radius+1-abs(dz)-(seam?2:0));
                int base=g.top(x,z);
                for(int y=0;y<height;y++){
                    boolean layer=y==1&&height>=4 || seam&&y==height-1&&y>0;
                    g.put(x,base+y,z,layer?fat.material():sheet.material());
                }
            }
        }
        g.effect="層を巻いて三日月形に成形した";
    }
}
