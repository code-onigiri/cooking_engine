package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Local changes act on the contacting cells, not the whole recipe. */
final class Contact511 {
    private Contact511(){}
    static Block surface(Block b,int tile){return new Block(b.name(),tile,0,0,0,1,1,1,b.token(),b.loose());}
    static void set(Craft59 g,String id,int tile,boolean wilt){
        var s=g.shape(id);
        if(tile==57&&Material58.role(g.part(id),"tomato")){
            tile=s.material().tile()==43?43:14;
            if(s.h()==1)wilt=false;
        }
        Block material=surface(s.material(),tile);
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            boolean thin=wilt&&(s.h()>1?y(i)-s.y()>=(s.h()+1)/2:s.w()>3&&x(i)==s.x()+s.w()-1);
            if(tile==56&&g.cells[i].tile()==24)continue;
            g.cells[i]=thin?null:material;
        }
    }
    static void melt(Craft59 g,String id,Shape s){
        int seconds=g.op.equals("adhere")?g.number(0,1,3600):0;
        boolean melted=s.material().tile()==58;
        if(melted&&seconds==0)return;
        var part=g.part(id);
        double flow=Material58.role(part,"cheese")?Body525.meltFraction(part):1;
        var cheese=surface(s.material(),58);
        var front=new BitSet();
        // Keep covered columns in place. Only exposed stacked layers can feed a thinner film.
        int spare=0;
        for(int x=s.x();x<s.x()+s.w();x++)for(int z=s.z();z<s.z()+s.d();z++){
            if(!g.ware.contains(x,z))continue;
            int i=at(x,g.top(x,z)-1,z);
            if(!g.is(i,id))continue;
            while(g.is(i-1024,id)&&g.cells[i].tile()!=58){
                g.cells[i]=null;i-=1024;spare++;
            }
            if(y(i)==3||g.cells[i-1024]!=null&&!g.is(i-1024,id))front.set(i);
        }
        set(g,id,58,false);
        // The retained sheet spends the same gram budget as new film and hanging drops.
        long mass=part.massMg();
        int retained=s.volume()-spare;
        if(!melted)spare=(int)(flow*clamp(mass/250-retained,0,s.volume()+spare));
        else spare=max(0,(int)min(mass/100-retained,mass*(-expm1(-seconds*flow/30.))/400));
        int[] sides={-1,1,-32,32};
        int reach=seconds>0?min(4,1+seconds/20):flow<.5?1:2;
        for(int r=0;r<reach&&spare>0;r++){
            var next=new BitSet();
            for(int i=front.nextSetBit(0);i>=0&&spare>0;i=front.nextSetBit(i+1)){
                for(int side:sides){
                    int j=i+side;
                    if(spare==0||!g.ware.contains(x(j),z(j)))continue;
                    boolean overhang=g.is(j,id);
                    if(!overhang&&g.cells[j]!=null||g.is(j-1024,id))continue;
                    int floor=y(j);
                    while(floor>3&&g.cells[at(x(j),floor-1,z(j))]==null)floor--;
                    if(overhang&&floor==y(j))continue;
                    int drop=y(j)-floor;
                    int run=floorMod(x(j)*13+z(j)*7+x(j)*z(j),11);
                    if(drop>1&&run>5*flow)continue;
                    int length=min(drop,1+(int)(flow*(1+run/2)));
                    int start=overhang?1:0;
                    if(spare<length+1-start)continue;
                    for(int n=start;n<=length;n++)g.cells[j-n*1024]=cheese;
                    spare-=length+1-start;
                    if(length==drop)next.set(j-length*1024);
                }
            }
            front=next;
        }
    }
    static void apply(Craft59 g){
        String id=g.ids.getFirst();Shape s=g.shape(id);
        switch(g.op){
            case "grain" -> {
                g.syntax(1,1,1,1);check(Set.of("along","across").contains(g.args[0]),"grain TOKEN along|across");
                check(g.part(id).inputs().stream().anyMatch(CookingEngine::meat),"Choose a cut of meat");
                g.session.execute("fiber "+id+" "+g.args[0]);g.effect=g.args[0].equals("along")?"繊維に沿う":"繊維を断つ";
            }
            case "foldover" -> {
                g.syntax(1,1,0,0);check(s.w()>=2,"Too narrow to fold");
                for(int i=g.cells.length-1;i>=3072;i--)if(g.is(i,id)&&x(i)<s.cx()){
                    int dest=s.x()+s.w()-1-(x(i)-s.x());
                    g.put(dest,g.top(dest,z(i)),z(i),g.cells[i]);g.cells[i]=null;
                }
                g.effect="ヘラで二つ折り";
            }
            case "shed" -> {
                g.syntax(1,1,1,1);int force=g.number(0,1,100);
                int bond=(int)round(60*Material58.adhesion(g.part(id)));check(force>bond,"Coating is still attached");
                int lost=0;
                for(int i=4096;i<g.cells.length;i++)if(g.is(i,id)&&g.cells[i-1024]!=null&&!g.is(i-1024,id)
                        &&floorMod(i*43,100)<force-bond){
                    int dx=x(i)-s.cx(),dz=z(i)-s.cz();int ax=abs(dx)>=abs(dz)?(dx<0?-1:1):0,az=ax!=0?0:dz<0?-1:1;
                    int x=x(i),z=z(i);
                    while(g.ware.contains(x,z)&&g.top(x,z)>3){x+=ax;z+=az;}
                    if(!g.ware.contains(x,z))continue;
                    g.put(x,3,z,surface(g.cells[i],63));g.cells[i]=null;lost++;
                }
                check(lost>0,"No loose coating above a base");g.effect="衣が剥がれた: "+lost;
            }
            case "soak" -> Coat549.apply(g);
        }
    }
}
