package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;
import static cooking.engine.Craft59.*;
import static java.lang.Math.*;

/** A single blade plane across a stack. Only ingredients crossing it gain a child. */
final class Section5128 {
    static void apply(Craft59 g){
        if(g.args.length>0&&(g.args[0].equals("free")||g.args[0].equals("stroke"))){free(g);return;}
        g.syntax(1,64,3,3);
        boolean alongX=g.args[0].equals("x");
        check(alongX||g.args[0].equals("z"),"section TOKENS x|z POSITION GAP · section TOKENS free X Z ANGLE GAP");
        int plane=g.number(1,1,31),gap=g.number(2,1,8),stride=alongX?1:32;
        check(g.grid.skewerAxis==0,"串を外してから切ってください");
        var counts=new LinkedHashMap<String,int[]>();
        for(String id:g.ids)counts.put(id,new int[2]);
        var left=new BitSet();var right=new BitSet();
        for(int i=3072;i<g.cells.length;i++){
            var b=g.cells[i];if(b==null)continue;
            int[] n=counts.get(b.token());if(n==null)continue;
            int pos=alongX?x(i):z(i);
            if(pos<plane){left.set(i);n[0]++;}else{right.set(i);n[1]++;}
            if(pos==plane&&g.is(i-stride,b.token())){
                g.grid.expose(i-stride,alongX?4:3,b.token());
                g.grid.expose(i,alongX?5:2,b.token());
            }
        }
        check(counts.values().stream().anyMatch(n->n[0]>0&&n[1]>0),"刃が食材を横切る位置を選んでください");
        // Share the gap evenly when possible; allow the rim to constrain either half.
        int a=room(g,left,alongX,-1,gap),b=room(g,right,alongX,1,gap);
        check(a+b>=gap,"切り分ける余白がありません。間隔を狭めてください");
        int shift=Math.clamp(gap/2,gap-b,a);
        String plate=g.session.snapshot().station().name(),tray=g.temp("section");
        g.session.use(plate);
        var tokens=new HashMap<String,String>();
        for(var entry:counts.entrySet()){
            int[] n=entry.getValue();if(n[0]==0||n[1]==0)continue;
            String id=entry.getKey();
            check(!g.part(id).main(),"固形の具を選んでください");
            g.session.portion(id,tray,n[1]/(double)(n[0]+n[1]));
            String child=g.session.use(tray).parts().getFirst().token();
            g.session.use(plate);g.session.move(tray,child);
            tokens.put(id,child);g.children.put(child,id);
        }
        if(shift>0)for(int i=left.nextSetBit(0);i>=0;i=left.nextSetBit(i+1)){
            g.cells[i-shift*stride]=g.cells[i];g.cells[i]=null;
        }
        for(int i=right.length()-1;i>=0;i=right.previousSetBit(i-1)){
            var cell=g.cells[i];g.cells[i]=null;
            String child=tokens.get(cell.token());
            g.cells[i+(gap-shift)*stride]=child==null?cell:pixel(cell,child);
        }
        g.cutDx=alongX?gap:0;g.cutDz=alongX?0:gap;
        g.effect="切り分けた · "+tokens.size()+"層 / "+String.join(",",g.children.keySet());
    }

    /** A vertical blade plane through the centre of cell (X,Z), running at ANGLE degrees with dx=cos, dz=sin. */
    private static void free(Craft59 g){
        boolean stroke=g.args[0].equals("stroke");
        if(stroke)g.syntax(1,1,4,5);else g.syntax(1,64,5,5);
        int px=g.number(1,0,31),pz=g.number(2,0,31),gap=stroke?1:g.number(4,1,8);
        double degrees=Double.parseDouble(g.args[3]);
        check(Double.isFinite(degrees),"角度は有限の数値で指定してください");
        String style=stroke&&g.args.length==5?g.args[4]:"push";
        check(!stroke||Set.of("push","draw","chop").contains(style),"section TOKEN stroke X Z ANGLE [push|draw|chop]");
        check(g.grid.skewerAxis==0,"串を外してから切ってください");
        double theta=toRadians(degrees);
        double nx=sin(theta),nz=-cos(theta),tx=-nz,tz=nx;
        if(abs(nx)<1e-9)nx=0;if(abs(nz)<1e-9)nz=0;
        if(abs(tx)<1e-9)tx=0;if(abs(tz)<1e-9)tz=0;
        var counts=new LinkedHashMap<String,int[]>();
        var spans=new HashMap<String,double[]>();
        for(String id:g.ids){
            counts.put(id,new int[2]);
            spans.put(id,new double[]{Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.POSITIVE_INFINITY,Double.NEGATIVE_INFINITY});
        }
        var negative=new BitSet();var positive=new BitSet();
        for(int i=3072;i<g.cells.length;i++){
            var b=g.cells[i];if(b==null)continue;
            int[] n=counts.get(b.token());if(n==null)continue;
            double projection=x(i)*nx+z(i)*nz;
            double[] span=spans.get(b.token());
            span[0]=min(span[0],projection);span[1]=max(span[1],projection);
            if((x(i)-px)*nx+(z(i)-pz)*nz>1e-9){
                positive.set(i);n[1]++;
                span[2]=min(span[2],projection);span[3]=max(span[3],projection);
            }else{negative.set(i);n[0]++;}
        }
        check(counts.values().stream().anyMatch(n->n[0]>0&&n[1]>0),"刃が食材を横切る位置を選んでください");
        // Expose both faces of every stair-step boundary pair before the children are recolored.
        for(int i=positive.nextSetBit(0);i>=0;i=positive.nextSetBit(i+1)){
            String token=g.cells[i].token();
            if(x(i)>0&&negative.get(i-1)&&g.is(i-1,token)){g.grid.expose(i-1,4,token);g.grid.expose(i,5,token);}
            if(x(i)<31&&negative.get(i+1)&&g.is(i+1,token)){g.grid.expose(i,4,token);g.grid.expose(i+1,5,token);}
            if(z(i)>0&&negative.get(i-32)&&g.is(i-32,token)){g.grid.expose(i-32,3,token);g.grid.expose(i,2,token);}
            if(z(i)<31&&negative.get(i+32)&&g.is(i+32,token)){g.grid.expose(i,3,token);g.grid.expose(i+32,2,token);}
        }
        double rebound=0,lateral=0,scatter=0,travel=0,pressure=0;
        double normalTravel=gap,tangentTravel=0;
        if(stroke){
            var p=g.part(g.ids.getFirst());
            var body=Body525.of(p);
            var material=Matter554.of(p);
            int[] n=counts.get(p.token());
            double grams=p.massMg()*.001*n[1]/(n[0]+n[1]);
            double base=(1-body.hardness())*(.12+.23*body.elasticity());
            if(style.equals("push")){
                double kick=(body.hardness()+body.elasticity()+body.brittleness())*(1-body.adhesion());
                normalTravel=min(5,1+(int)round(2.4*kick/((.5+material.friction())*(1+grams/30))));
                rebound=base;
                pressure=.65;
                scatter=.35*body.brittleness()*(1-body.adhesion())*(1-.45*body.elasticity());
            }else if(style.equals("draw")){
                double grip=clamp(.45*material.friction()+.35*body.adhesion()+.25*material.viscosity(),0.,1.);
                double mobility=(1-body.hardness())*(1-.35*body.brittleness());
                tangentTravel=clamp(4*grip*(.25+.75*mobility)/(1+grams/120),0.,2.5);
                double fracture=clamp(.35+.65*body.brittleness()+.2*body.elasticity()-.35*body.adhesion(),0.,1.);
                normalTravel=clamp(1+1.4*fracture/sqrt(1+grams/40),1.,3.);
                rebound=clamp(base*(.45+.35*body.adhesion()+.2*material.viscosity()),0.,.35);
                travel=4;
                pressure=.35;
                scatter=.55*body.brittleness()*(1-body.adhesion())*(1-.45*body.elasticity())*(1-.35*material.viscosity());
            }else{
                double impact=clamp(.25+.85*body.brittleness()+.25*body.elasticity()-.45*body.adhesion()-.25*material.viscosity(),0.,1.);
                normalTravel=clamp(1+3.2*impact/((.65+material.friction())*sqrt(1+grams/35)),1.,5.);
                rebound=clamp(base*(1+1.1*material.plasticity()+.45*body.adhesion())*(1-.55*body.brittleness()),0.,.38);
                pressure=1;
                scatter=body.brittleness()*(1-body.adhesion())*(1-.45*body.elasticity())*(1-.35*material.viscosity());
            }
            scatter=clamp(scatter,0.,1.);
        }
        // Sweep the whole path: a slice must not jump over a thin strip of other food.
        int legacySteps=tangentTravel==0&&normalTravel==(int)normalTravel?(int)normalTravel:0;
        int[] shifted=sweep(g,positive,nx*normalTravel+tx*tangentTravel,nz*normalTravel+tz*tangentTravel,legacySteps);
        if(stroke&&style.equals("draw")&&tangentTravel>0){
            double opened=shifted[0]*nx+shifted[1]*nz;
            if(opened<.5){
                int[] straight=sweep(g,positive,nx*normalTravel,nz*normalTravel,0);
                if(abs(straight[0]*nx+straight[1]*nz)>abs(opened))shifted=straight;
            }
        }
        int sx=shifted[0],sz=shifted[1];
        check((sx!=0||sz!=0)&&(!stroke||sx*nx+sz*nz>.5),"切り分ける余白がありません。間隔を狭めてください");
        if(stroke){
            lateral=sx*tx+sz*tz;
            if(abs(lateral)<1e-6)lateral=0;
        }
        String plate=g.session.snapshot().station().name(),tray=g.temp("section");
        g.session.use(plate);
        var tokens=new HashMap<String,String>();
        for(var entry:counts.entrySet()){
            int[] n=entry.getValue();if(n[0]==0||n[1]==0)continue;
            String id=entry.getKey();
            check(!g.part(id).main(),"固形の具を選んでください");
            g.session.portion(id,tray,n[1]/(double)(n[0]+n[1]));
            String child=g.session.use(tray).parts().getFirst().token();
            g.session.use(plate);g.session.move(tray,child);
            double[] span=spans.get(id);
            double ratio=min(1,(span[3]-span[2]+1)/(span[1]-span[0]+1));
            if(ratio<1)g.session.execute("thin "+child+" "+ratio+" "+(.08*(1-ratio)));
            tokens.put(id,child);g.children.put(child,id);
        }
        var cargo=new ArrayList<Block>();
        for(int i=positive.nextSetBit(0);i>=0;i=positive.nextSetBit(i+1)){
            cargo.add(g.cells[i]);g.cells[i]=null;
        }
        int at=0;
        for(int i=positive.nextSetBit(0);i>=0;i=positive.nextSetBit(i+1)){
            var cell=cargo.get(at++);
            String child=tokens.get(cell.token());
            g.cells[i+sx+32*sz]=child==null?cell:pixel(cell,child);
        }
        g.cutDx=sx;g.cutDz=sz;
        boolean leaked=false;
        if(stroke){
            String parent=g.ids.getFirst(),child=tokens.get(parent);
            g.stroke=new Stroke(parent,child,px,pz,(float)nx,(float)nz,sx,sz,(float)rebound,style,(float)travel,(float)lateral,(float)pressure,(float)scatter);
            // A glancing stroke through albumen alone must leave the yolk sealed.
            if(Material58.role(g.part(parent),"egg")){
                boolean a=false,b=false;
                for(var cell:g.cells)if(cell!=null&&cell.tile()==24){
                    a|=parent.equals(cell.token());b|=child.equals(cell.token());
                }
                if(a&&b)leaked=Membrane561.openCore(g,parent,5)|Membrane561.openCore(g,child,5);
            }
        }
        g.effect="切り分けた · "+(int)round(degrees)+"° / "+tokens.size()+"層 / "+String.join(",",g.children.keySet())+(leaked?" · 黄身が流れ出た":"");
    }
    private static int[] sweep(Craft59 g,BitSet moving,double vx,double vz,int fixedSteps){
        int steps=fixedSteps>0?fixedSteps:max(1,(int)ceil(max(abs(vx),abs(vz)))),sx=0,sz=0;
        for(int m=1;m<=steps;m++){
            int dx=(int)round(vx*m/steps),dz=(int)round(vz*m/steps);
            if(dx==sx&&dz==sz)continue;
            if(!clear(g,moving,dx,dz))break;
            if(dx!=sx&&dz!=sz&&(!clear(g,moving,sx,dz)||!clear(g,moving,dx,sz)))break;
            sx=dx;sz=dz;
        }
        return new int[]{sx,sz};
    }
    private static boolean clear(Craft59 g,BitSet moving,int dx,int dz){
        for(int i=moving.nextSetBit(0);i>=0;i=moving.nextSetBit(i+1)){
            if(!g.ware.contains(x(i)+dx,z(i)+dz))return false;
            int j=i+dx+32*dz;
            if(g.cells[j]!=null&&!moving.get(j))return false;
        }
        return true;
    }

    // The simulation commits once. Reconstruct the closed cut and compress only the blade contact strip.
    // style is push/draw/chop; travel and pressure are the canonical blade feed, while
    // lateral and scatter are the material response after the grid translation is known.
    record Stroke(String parent,String child,int x,int z,float nx,float nz,int dx,int dz,float softness,
                  String style,float travel,float lateral,float pressure,float scatter){
        float tangentX(){return -nz;}
        float tangentZ(){return nx;}
        float compression(float u,float v,float progress){
            float distance=abs((u-x-.5f)*nx+(v-z-.5f)*nz-.5f);
            float contact=max(0,1-distance/3);
            return softness*contact*contact*4*progress*(1-progress);
        }
        float closed(float progress){
            float t=clamp((progress-.38f)/.52f,0f,1f);
            return 1-t*t*(3-2*t);
        }
    }

    private static int room(Craft59 g,BitSet half,boolean alongX,int sign,int gap){
        for(int i=half.nextSetBit(0);i>=0;i=half.nextSetBit(i+1))for(int d=1;d<=gap;d++){
            int dx=alongX?d*sign:0,dz=alongX?0:d*sign,j=i+dx+32*dz;
            if(!g.ware.contains(x(i)+dx,z(i)+dz)||g.cells[j]!=null&&!half.get(j)){
                gap=d-1;break;
            }
        }
        return gap;
    }
}
