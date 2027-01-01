package cooking.engine;

import java.util.*;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Rigid-cell response to a tipped plate: support-face stability, Coulomb-style sliding,
 * and quarter-turn toppling. Vertical settling itself remains in ServingGrid.
 * ponytail: toppling is quarter-turn only; partial-angle rests need continuous rigid bodies. */
final class Balance540 {
    private Balance540(){}
    private record Info(Bond556.Surface surface,double cellMass){}
    private record Face(int u,int y){}
    private record Component(BitSet bits,List<Integer> cells,double cx,double cy,double cz,
                             List<Face> faces,double friction,int minU,int maxU,double supportY){}

    static void apply(Craft59 g){
        g.syntax(1,64,2,2);
        int degrees=g.number(0,-75,75);
        String axis=g.args[1];
        check(axis.equals("x")||axis.equals("z"),"balance TOKENS DEGREES x|z");
        boolean axisX=axis.equals("x");
        int sign=degrees<0?-1:1;
        double tangent=tan(toRadians(abs(degrees)));
        var active=new HashSet<>(g.ids);

        var totals=new HashMap<String,Integer>();
        for(int i=3072;i<g.cells.length;i++)if(g.cells[i]!=null)totals.merge(g.cells[i].token(),1,Integer::sum);
        var info=new HashMap<String,Info>();
        for(String id:g.ids){
            int cells=totals.getOrDefault(id,0);
            check(cells>0,"No geometry for "+id);
            var p=g.part(id);
            info.put(id,new Info(Bond556.surface(p),p.massMg()/(double)cells));
        }

        var bodies=new HashMap<String,Bond556.Surface>();
        var seen=new BitSet(g.cells.length);
        int[] queue=new int[g.cells.length];
        var components=new ArrayList<Component>();
        for(int i=3072;i<g.cells.length;i++)
            if(g.cells[i]!=null&&active.contains(g.cells[i].token())&&!seen.get(i))
                components.add(component(g,i,active,info,bodies,seen,axisX,queue));
        check(!components.isEmpty(),"No geometry for selected ingredients");
        components.sort((a,b)->Double.compare(sign*(axisX?b.cx:b.cz),sign*(axisX?a.cx:a.cz)));

        int slid=0,toppled=0,held=0;
        for(Component c:components){
            if(c.faces.isEmpty()){held++;continue;}
            double center=axisX?c.cx:c.cz;
            double height=max(0,c.cy-c.supportY);
            double effective=center+sign*tangent*height;
            int tip=0;
            if(effective<c.minU+.02)tip=-1;
            else if(effective>c.maxU+1-.02)tip=1;
            boolean moved=false;
            if(tip!=0&&topple(g,c,axisX,tip)){
                toppled++;moved=true;
            }
            if(!moved&&tangent>c.friction+1e-9){
                int wanted=clamp((int)ceil((tangent-c.friction)*7),1,12);
                if(slide(g,c,axisX,sign,wanted)>0)slid++;
                else held++;
            }else if(!moved)held++;
        }
        g.effect="傾斜 "+degrees+"° · 滑動 "+slid+" / 転倒 "+toppled+(held>0?" / 静止 "+held:"");
    }

    private static Component component(Craft59 g,int start,Set<String> active,Map<String,Info> info,
                                       Map<String,Bond556.Surface> bodies,BitSet seen,boolean axisX,int[] queue){
        var bits=new BitSet();
        var cells=new ArrayList<Integer>();
        int head=0,end=0;
        seen.set(start);queue[end++]=start;
        while(head<end){
            int i=queue[head++];bits.set(i);cells.add(i);
            String token=g.cells[i].token();
            end=join(g,i-1024,true,token,active,seen,queue,end);
            end=join(g,i+1024,true,token,active,seen,queue,end);
            if(x(i)>0)end=join(g,i-1,false,token,active,seen,queue,end);
            if(x(i)<31)end=join(g,i+1,false,token,active,seen,queue,end);
            if(z(i)>0)end=join(g,i-32,false,token,active,seen,queue,end);
            if(z(i)<31)end=join(g,i+32,false,token,active,seen,queue,end);
        }

        double mass=0,cx=0,cy=0,cz=0;
        for(int i:cells){
            double weight=info.get(g.cells[i].token()).cellMass();
            mass+=weight;cx+=(x(i)+.5)*weight;cy+=(y(i)+.5)*weight;cz+=(z(i)+.5)*weight;
        }
        cx/=mass;cy/=mass;cz/=mass;

        var faces=new ArrayList<Face>();
        double supportY=0,frictionSum=0,bond=0;
        int minU=32,maxU=-1;
        for(int i:cells){
            int below=i-1024;
            boolean plate=y(i)==3;
            if(!plate&&(below<0||g.cells[below]==null||bits.get(below)))continue;
            int u=axisX?x(i):z(i);
            var a=info.get(g.cells[i].token()).surface();
            if(plate)frictionSum+=a.friction();
            else{
                var b=bodies.computeIfAbsent(g.cells[below].token(),key->Bond556.surface(g.part(key)));
                frictionSum+=sqrt(a.friction()*b.friction());
                bond+=Bond556.strength(a,b);
            }
            faces.add(new Face(u,y(i)));
            supportY+=y(i);
            minU=min(minU,u);maxU=max(maxU,u);
        }
        double mu=faces.isEmpty()?0:frictionSum/faces.size()+bond/mass;
        if(!faces.isEmpty())supportY/=faces.size();
        return new Component(bits,cells,cx,cy,cz,faces,mu,minU,maxU,supportY);
    }

    private static int join(Craft59 g,int j,boolean vertical,String token,Set<String> active,BitSet seen,int[] queue,int end){
        if(j<0||j>=g.cells.length||seen.get(j)||g.cells[j]==null||!active.contains(g.cells[j].token()))return end;
        if(!vertical&&!g.cells[j].token().equals(token))return end;
        seen.set(j);queue[end]=j;return end+1;
    }

    private static int slide(Craft59 g,Component c,boolean axisX,int sign,int wanted){
        var moving=new ArrayList<CurryModel.Block>(c.cells.size());
        for(int i:c.cells){moving.add(g.cells[i]);g.cells[i]=null;}
        int clear=0;
        for(int step=1;step<=wanted;step++){
            boolean valid=true;
            for(int i:c.cells){
                int nx=x(i)+(axisX?sign*step:0),ny=y(i),nz=z(i)+(axisX?0:sign*step);
                if(!g.ware.contains(nx,nz)||ny<3||ny>31||g.cells[at(nx,ny,nz)]!=null){
                    valid=false;break;
                }
            }
            if(!valid)break;
            clear=step;
        }
        for(int k=0;k<c.cells.size();k++){
            int i=c.cells.get(k);
            int nx=x(i)+(axisX?sign*clear:0),nz=z(i)+(axisX?0:sign*clear);
            g.cells[at(nx,y(i),nz)]=moving.get(k);
        }
        return clear;
    }

    private static boolean topple(Craft59 g,Component c,boolean axisX,int sign){
        int edge=sign>0?c.maxU:c.minU;
        int hingeY=32;
        for(Face f:c.faces)if(f.u==edge)hingeY=min(hingeY,f.y);
        if(hingeY==32)return false;
        int hinge=sign>0?edge+1:-edge;
        int n=c.cells.size();
        int[] nx=new int[n],ny=new int[n],nz=new int[n],target=new int[n];
        int lowest=32;
        for(int k=0;k<n;k++){
            int i=c.cells.get(k),u=axisX?x(i):z(i);
            int s=sign>0?u:-u-1;
            int sp=hinge+y(i)-hingeY;
            int yp=hingeY+hinge-s-1;
            int up=sign>0?sp:-sp-1;
            nx[k]=axisX?up:x(i);ny[k]=yp;nz[k]=axisX?z(i):up;
            lowest=min(lowest,yp);
        }
        int lift=max(0,3-lowest);
        var used=new BitSet(g.cells.length);
        for(int k=0;k<n;k++){
            ny[k]+=lift;
            if(!g.ware.contains(nx[k],nz[k])||ny[k]<3||ny[k]>31)return false;
            target[k]=at(nx[k],ny[k],nz[k]);
            if(used.get(target[k]))return false;
            used.set(target[k]);
            if(!c.bits.get(target[k])&&g.cells[target[k]]!=null)return false;
        }
        var moving=new ArrayList<CurryModel.Block>(n);
        for(int i:c.cells){moving.add(g.cells[i]);g.cells[i]=null;}
        for(int k=0;k<n;k++)g.cells[target[k]]=moving.get(k);
        return true;
    }
}
