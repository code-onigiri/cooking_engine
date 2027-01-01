package cooking.engine;

import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Fold the first sheet around the remaining portions, in selection order. */
final class Fold546 {
    static void apply(Craft59 g){
        g.syntax(2,24,1,1);
        boolean fan=g.args[0].equals("fan");
        check(fan||g.args[0].equals("pocket"),"pleat SHEET,FILLING,... fan|pocket");
        String id=g.ids.getFirst();var sheet=g.shape(id);var p=g.part(id);
        check(p.contactJ()>0||p.surfaceC()>=40||p.coreSet()>0,"Heat the sheet first");
        check(min(sheet.w(),sheet.d())>=6&&sheet.h()*2<=min(sheet.w(),sheet.d()),"Choose a broad thin sheet");
        Block skin=sheet.material();
        if(Material58.role(p,"egg"))skin=Contact511.surface(skin,58);
        else if(Material58.role(p,"flour"))skin=Contact511.surface(skin,61);
        var fillings=new Block[g.ids.size()-1];
        long mass=0;
        for(int i=0;i<fillings.length;i++){
            String key=g.ids.get(i+1);fillings[i]=g.shape(key).material();mass+=g.part(key).massMg();
        }
        for(String key:g.ids)g.clear(key);
        int r=clamp(max(sheet.w(),sheet.d())/2+(fan?1:0),5,10);
        int depth=fan?r+4:r;
        int cx=sheet.cx(),cz=sheet.cz()-depth/2;
        int[] inside=new int[(2*r+1)*(depth+1)*5];int count=0;
        var drops=new java.util.ArrayList<Block>();
        for(int dz=0;dz<=depth;dz++)for(int dx=-r;dx<=r;dx++){
            int x=cx+dx,z=cz+dz;
            double u=dx/(double)r,v=dz/(double)depth;
            // A circular sector with a diagonal overlapping flap, or a half ellipse with a straight hinge.
            double curve=fan?u*u*.52+v*v:u*u+v*v;
            if(curve>1.04||fan&&abs(u)>v*1.25+.08)continue;
            int h=fan?(u>v*.43?4:3):2+(int)round(5*sqrt(max(0,1-curve))*sin(.55+v*2.45));
            int floor=at(x,3,z);
            if(g.cells[floor]!=null&&g.cells[floor].tile()==45){
                drops.add(g.cells[floor]);g.cells[floor]=null;
            }
            check(g.top(x,z)==3,"Clear space under the fold");
            for(int j=0;j<h;j++){
                g.put(x,3+j,z,skin);
                if(j>0&&j<h-1&&dz>0&&(fan?abs(u)<v*1.15:curve<.9))inside[count++]=at(x,3+j,z);
            }
        }
        if(!fan){
            int kept=0;
            for(int i=0;i<count;i++)if(g.insideSkin(inside[i],skin,true))inside[kept++]=inside[i];
            count=kept;
        }
        for(int ring=1;!drops.isEmpty()&&ring<32;ring++)
            for(int z=0;z<32&&!drops.isEmpty();z++)for(int x=0;x<32&&!drops.isEmpty();x++)
                if(max(abs(x-cx),abs(z-sheet.cz()))==ring&&g.ware.contains(x,z)&&g.top(x,z)==3)
                    g.put(x,3,z,drops.removeLast());
        check(drops.isEmpty(),"No space for pan juices");
        check(count>=fillings.length,"Too many fillings for the sheet");
        int start=0;long used=0;
        for(int i=0;i<fillings.length;i++){
            used+=g.part(g.ids.get(i+1)).massMg();
            int end=clamp((int)(used*count/mass),start+1,count-(fillings.length-i-1));
            while(start<end)g.cells[inside[start++]]=fillings[i];
        }
        g.effect=fan?"扇形に折り重ねた":"半月形に包んだ";
    }
}
