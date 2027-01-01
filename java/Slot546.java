package cooking.engine;

import static java.lang.Math.*;

/** Split a roll along its long axis, seat a round filling and trace its crown. */
final class Slot546 {
    static void apply(Craft59 g){
        g.syntax(3,3,0,0);
        var roll=g.shape(g.ids.get(0));
        var filling=g.shape(g.ids.get(1)).material();
        var sauce=g.shape(g.ids.get(2)).material();
        boolean alongX=roll.w()>=roll.d();
        int half=clamp((max(roll.w(),roll.d())-1)/2,5,10);
        int width=clamp((min(roll.w(),roll.d())-1)/2,4,6);
        int bed=clamp(roll.h()/2,1,3);
        for(String id:g.ids)g.clear(id);
        for(int u=-half-2;u<=half+2;u++){
            int end=abs(u)-half;
            int stripe=abs((u+half)%4-2)-1;
            for(int v=-width;v<=width;v++){
                int x=roll.cx()+(alongX?u:v),z=roll.cz()+(alongX?v:u);
                int side=abs(v);
                // Keep the base uncut and round the outer shoulders toward both ends.
                if(end<=0 && side<=width-max(0,end+2)){
                    int height=side<=2?bed:bed+3-(side==width?2:side==3?1:0)-max(0,end+1);
                    for(int y=0;y<height;y++)g.put(x,roll.y()+y,z,roll.material());
                }
                int inset=max(0,end-1);
                if(side>2-inset)continue;
                int trim=inset+(side==2-inset?1:0);
                for(int y=trim;y<5-trim;y++)g.put(x,roll.y()+bed+y,z,filling);
                if(end<0 && v==stripe)g.put(x,roll.y()+bed+5,z,sauce);
            }
        }
        g.effect="縦に切り込みを入れ、具を挟んでソースをかけた";
    }
}
