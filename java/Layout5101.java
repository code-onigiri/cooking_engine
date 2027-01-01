package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** Rigid quarter-turns only: each tissue cell has exactly one destination. */
final class Layout5101 {
    // Face indices are +Y,-Y,-Z,+Z,+X,-X. Opposites differ in the low bit.
    private static int coord(int i,int face){
        return switch(face){case 0->y(i);case 1->31-y(i);case 2->31-z(i);case 3->z(i);case 4->x(i);default->31-x(i);};
    }
    private record Frame(int right,int up,int back){
        Frame turn(){return new Frame(back^1,up,right);}
        int mask(int old){
            int result=0;
            for(int f=0;f<6;f++){
                int axis=f<2?up:f<4?back^1:right;
                if((old&(1<<(axis^(f&1))))!=0)result|=1<<f;
            }
            return result;
        }
    }
    private static final Frame[] FACES={new Frame(4,0,3),new Frame(4,1,2),new Frame(1,4,3),
        new Frame(0,5,3),new Frame(4,3,1),new Frame(4,2,0)};

    private record Piece(Shape shape,int[] pos,Block[] food,int w,int d){}

    private static Piece lift(Craft59 g,String id,String mode,SplittableRandom random){
        check(!g.grid.pierced(id),"串から外してから並べてください");
        var part=g.part(id);
        check(!Liquids511.liquid(part)||part.coreSet()>=.65,"固形の食材を選んでください");
        var s=g.shape(id);
        int[] pos=new int[s.volume()];Block[] food=new Block[pos.length];int n=0;
        for(int i=3072;i<g.cells.length;i++)if(g.is(i,id)){
            check(y(i)==31||g.cells[i+1024]==null||g.ids.contains(g.cells[i+1024].token()),"上の具を先に取り出してください");
            pos[n]=i;food[n++]=g.cells[i];g.cells[i]=null;
        }
        // Largest actual contact patch whose support polygon contains the mass centre.
        Frame best=null;int area=0;
        double[] angles=new double[4*min(n,1024)];
        faces:for(var f:FACES){
            int base=32,contacts=0;double cx=0,cz=0;
            for(int i:pos){
                int h=coord(i,f.up);
                if(h<base){base=h;contacts=0;}
                if(h==base)contacts++;
                cx+=coord(i,f.right)+.5;cz+=coord(i,f.back)+.5;
            }
            if(contacts<=area)continue;
            cx/=n;cz/=n;int k=0;
            for(int i:pos)if(coord(i,f.up)==base){
                double dx=coord(i,f.right)-cx,dz=coord(i,f.back)-cz;
                for(int a=0;a<=1;a++)for(int b=0;b<=1;b++)
                    if(dx+a!=0||dz+b!=0)angles[k++]=atan2(dz+b,dx+a);
            }
            Arrays.sort(angles,0,k);
            if(angles[k-1]-angles[0]<=PI)continue;
            for(int j=1;j<k;j++)if(angles[j]-angles[j-1]>=PI)continue faces;
            best=f;area=contacts;
        }
        check(best!=null,"安定して置ける面がありません: "+id);
        int[] span={s.h(),s.d(),s.w()};
        boolean lengthwise=switch(mode){
            case "row","fan","overlap","stagger","lean" -> true;
            default -> false;
        };
        int turns=mode.equals("scatter")?random.nextInt(4):lengthwise&&span[best.right/2]>span[best.back/2]?1:0;
        for(int t=0;t<turns;t++)best=best.turn();
        if(mode.equals("lean"))best=new Frame(best.right,best.back,best.up^1);
        int l=32,b=32,f=32;
        for(int j=0;j<n;j++){
            int i=pos[j],u=coord(i,best.right),v=coord(i,best.up),w=coord(i,best.back);
            l=min(l,u);b=min(b,v);f=min(f,w);pos[j]=at(u,v,w);
        }
        int origin=at(l,b,f);
        for(int j=0;j<n;j++)pos[j]-=origin;
        Integer mask=g.cutSides.get(id);
        if(mask!=null)g.cutSides.put(id,best.mask(mask));
        return new Piece(s,pos,food,span[best.right/2],span[best.back/2]);
    }

    static void apply(Craft59 g){
        g.syntax(1,64,1,1);
        String mode=g.args[0];
        String label=switch(mode){
            case "flat"->"寝かせる";case "row"->"整列";case "scatter"->"散らす";
            case "fan"->"扇状";case "overlap"->"斜め重ね";case "stagger"->"雁行";
            case "lean"->"立てかけ";case "cluster"->"寄せ盛り";
            default->throw new IllegalArgumentException("layout TOKENS flat|row|scatter|fan|overlap|stagger|lean|cluster");
        };
        var random=new SplittableRandom(g.session.variation());
        var pieces=new ArrayList<Piece>();int width=0,depth=0;
        for(String id:g.ids){
            var p=lift(g,id,mode,random);pieces.add(p);
            width=max(width,p.w);depth=max(depth,p.d);
        }
        if(mode.equals("lean")){
            for(var p:pieces)brace(g,p);
            g.effect=label+" · "+pieces.size()+"点";return;
        }
        boolean layered=mode.equals("fan")||mode.equals("overlap")||mode.equals("stagger");
        boolean[] busy=layered?null:new boolean[1024];
        if(!layered){
            for(int c=0;c<1024;c++)busy[c]=!g.ware.contains(x(c),z(c));
            for(int i=3072;i<g.cells.length;i++)if(g.cells[i]!=null)busy[i%1024]=true;
        }
        int count=pieces.size(),cols=min(count,max(1,25/(width+1))),rows=ceilDiv(count,cols);
        if(mode.equals("cluster")){
            cols=(int)ceil(sqrt(count*depth/(double)width));
            rows=ceilDiv(count,cols);
        }
        for(int j=0;j<count;j++){
            var p=pieces.get(j);int cx=p.shape.cx(),cz=p.shape.cz();
            if(layered){
                double t=j-(count-1)*.5;
                int step=max(1,(width+1)/2);
                double slope=0;
                if(mode.equals("fan")){
                    double angle=count==1?0:t*1.5/(count-1);
                    double radius=max(depth*.95,(step+1)*(count-1)/1.5);
                    cx=16+(int)round(radius*sin(angle));
                    cz=16+(int)round(radius*(cos(angle)-.84));
                    slope=tan(angle);
                }else{
                    boolean stagger=mode.equals("stagger");
                    // Leave enough exposed width for the leading edge to reach the plate.
                    if(!stagger&&count>1)step=min(max(step,width*3/4),max(1,(26-width)/(count-1)));
                    cx=16+(int)round(t*step);
                    cz=16+(int)round(t*(stagger?max(2,depth/2):1));
                }
                stack(g,p,cx-p.w/2,cz-p.d/2,slope);
                continue;
            }
            if(mode.equals("row")||mode.equals("cluster")){
                int row=j/cols,len=min(cols,count-row*cols);
                int gap=mode.equals("cluster")?0:1;
                cx=16-(len-1)*(width+gap)/2+(j%cols)*(width+gap);
                cz=16-(rows-1)*(depth+gap)/2+row*(depth+gap);
            }else if(mode.equals("scatter")){
                cx=random.nextInt(6,26);cz=random.nextInt(6,26);
            }
            place(g,p,busy,cx,cz,!mode.equals("cluster"));
        }
        g.effect=label+" · "+count+"点";
    }

    // A thin slab may slope down across the previous slice. Keep irregular cuts rigid.
    private static void stack(Craft59 g,Piece p,int left,int front,double slope){
        int[] bed=new int[p.w];
        Arrays.fill(bed,3);
        byte[] contact=new byte[1024];
        for(int i:p.pos){
            int x=left+x(i)+(int)round((z(i)-(p.d-1)*.5)*slope),z=front+z(i);
            check(g.ware.contains(x,z),"器を広げるか、切り身を減らしてください");
            bed[x(i)]=max(bed[x(i)],g.top(x,z)-y(i));
            if(y(i)<2)contact[i%1024]|=1<<y(i);
        }
        // Only tilt columns with a full second layer so a one-cell step keeps face contact.
        int fall=1;
        for(int i:p.pos)if(contact[i%1024]!=3){fall=0;break;}
        for(int k=1;k<p.w;k++)bed[k]=max(bed[k],bed[k-1]-fall);
        for(int k=p.w-2;k>=0;k--)bed[k]=max(bed[k],bed[k+1]-fall);
        for(int j=0;j<p.pos.length;j++){
            int i=p.pos[j],x=left+x(i)+(int)round((z(i)-(p.d-1)*.5)*slope);
            g.put(x,y(i)+bed[x(i)],front+z(i),p.food[j]);
        }
    }

    // Bend the upright piece toward the back. Both the foot and a raised side must touch.
    private static void brace(Craft59 g,Piece p){
        int shift=-1,score=Integer.MAX_VALUE;
        for(int front=1;front+p.d<=32;front++)next:for(int left=1;left+p.w<=32;left++){
            int cost=abs(left+p.w/2-p.shape.cx())+abs(front-p.shape.cz());
            if(cost>=score)continue;
            boolean supported=false;
            for(int i:p.pos){
                int x=left+x(i),z=front+z(i)-y(i)/3,y=3+y(i);
                if(y>=32||!g.ware.contains(x,z)||g.cells[at(x,y,z)]!=null)continue next;
                if(y>3&&z>0){
                    var b=g.cells[at(x,y,z-1)];
                    if(b!=null&&b.token()!=null&&!Liquids511.liquid(g.part(b.token())))supported=true;
                }
            }
            if(supported){score=cost;shift=at(left,3,front);}
        }
        check(shift>=0,"立てかける固形の具を先に置いてください");
        for(int j=0;j<p.pos.length;j++){
            int i=p.pos[j]+shift-32*(y(p.pos[j])/3);
            g.put(x(i),y(i),z(i),p.food[j]);
        }
    }

    private static void place(Craft59 g,Piece p,boolean[] busy,int cx,int cz,boolean gap){
        int best=Integer.MAX_VALUE,shift=-1;
        for(int z=0;z<=32-p.d;z++)next:for(int x=0;x<=32-p.w;x++){
            int dx=x+p.w/2-cx,dz=z+p.d/2-cz,score=dx*dx+dz*dz;
            if(score>=best)continue;
            int offset=x+32*z;
            for(int i:p.pos)if(busy[offset+i%1024])continue next;
            best=score;shift=offset;
        }
        check(shift>=0,"並べるための空きがありません。器を広げてください");
        for(int j=0;j<p.pos.length;j++){
            int i=p.pos[j]+shift+3072,c=i%1024;
            g.put(x(i),y(i),z(i),p.food[j]);
            busy[c]=true;
            if(gap)busy[c-1]=busy[c+1]=busy[c-32]=busy[c+32]=true;
        }
    }
}
