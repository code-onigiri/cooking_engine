package cooking.engine;

import java.util.*;
import cooking.engine.Craft59.Shape;
import static java.lang.Math.*;

/** Cutting and hand-tool geometry for plated food. */
final class Knife510 {
    private Knife510() {}

    static void apply(Craft59 g) {
        String id=g.ids.getFirst();
        switch(g.op) {
            case "knife" -> knife(g,id);
            case "board" -> board(g,id);
            case "grate" -> grate(g,id);
            case "rollingpin" -> rollingpin(g,id);
            case "piping" -> piping(g,id);
            default -> throw new IllegalArgumentException(g.op);
        }
    }

    // Separate one layer onto a clear, level cutting surface before slicing it.
    private static void board(Craft59 g,String id){
        g.syntax(1,1,2,2);
        int cx=g.number(0,1,30),cz=g.number(1,1,30);
        var s=g.shape(id);
        int dx=cx-s.cx(),dz=cz-s.cz();
        Craft59.check(dx!=0||dz!=0||s.y()!=3,"既にその位置にあります");
        var source=new CurryModel.Block[s.w()*s.d()*s.h()];
        int n=0;
        for(int x=s.x();x<s.x()+s.w();x++)for(int z=s.z();z<s.z()+s.d();z++)
            for(int y=s.y();y<s.y()+s.h();y++){
                int i=Craft59.at(x,y,z);
                if(g.is(i,id)){
                    Craft59.check(y==31||g.cells[i+1024]==null||g.is(i+1024,id),"上の具を先に取り出してください");
                    source[n]=g.cells[i];g.cells[i]=null;
                }
                n++;
            }
        n=0;
        for(int x=cx-s.w()/2;x<cx-s.w()/2+s.w();x++)for(int z=cz-s.d()/2;z<cz-s.d()/2+s.d();z++){
            Craft59.check(g.top(x,z)==3,"まな板の上に空きがありません");
            for(int y=3;y<3+s.h();y++){
                var b=source[n++];if(b!=null)g.put(x,y,z,b);
            }
        }
        g.effect="まな板に取り出した · "+s.w()+" × "+s.d();
    }

    private static void knife(Craft59 g,String id) {
        g.syntax(1,24,1,5);
        String cut=g.args[0];
        boolean press=cut.equals("presscut");
        if(press){
            g.check(g.ids.size()==1,"Press-cut one ingredient at a time");
            cut="cut";
        }
        g.check(!cut.equals("pound")||g.ids.size()==1,"Pound one ingredient at a time");
        g.check(Set.of("cut","chop","shave","pound","carve").contains(cut),
                "knife TOKEN cut|presscut|chop|shave|pound|carve [number]");
        Shape s=g.shape(id);
        if(cut.equals("pound")){pound(g,id,s,g.args.length==2?g.number(1,1,12):3);return;}
        int end=g.args.length;
        String axis=null;
        if(cut.equals("cut")&&end>=3&&(g.args[end-1].equals("x")||g.args[end-1].equals("z")))axis=g.args[--end];
        if(press)g.check(end==4,"knife TOKEN presscut N blade FORCE [x|z]");
        int n;
        if(end>=3){
            g.check(end==4,"knife TOKEN cut N [blade FORCE] [x|z]");
            n=g.number(1,2,64);
            String blade=g.args[2];var part=g.part(id);var body=Body525.of(part);
            double leverage=switch(blade){
                case "chef" -> 1;
                case "bread" -> Material58.role(part,"bread")||Material58.role(part,"loaf")?1.3:.72;
                case "cleaver" -> 1.2;
                default -> throw new IllegalArgumentException("Expected chef|bread|cleaver");
            };
            int force=g.number(3,1,100);
            double required=100*(body.hardness()*.62+body.brittleness()*.18+body.adhesion()*.08)/leverage;
            if(force<required)throw new IllegalArgumentException("Cut failed · needs force "+(int)ceil(required));
            if(force>required*2.2&&body.brittleness()>.65)throw new IllegalArgumentException("Cut failed · brittle food fractured");
            if(press){
                double strain=(force-required)*leverage*.006*(1-body.hardness())*(1-body.elasticity());
                indent(g,id,s,n,"z".equals(axis),strain);
            }
        }else n=end>=2?g.number(1,2,64):switch(cut){case "chop"->8;case "shave"->6;default->4;};
        String physical=switch(cut){case "chop"->"mince";case "shave"->"julienne";case "carve"->"wedge";default->"slice";};
        String divideAxis=axis!=null?axis:switch(cut){case "carve"->"radial";case "shave"->"z";default->"x";};
        g.divide(n,divideAxis,physical);
        if(cut.equals("cut")&&n==2){
            int dx=divideAxis.equals("z")?0:1,dz=divideAxis.equals("z")?1:0,shift=dx+32*dz;
            boolean room=true;
            for(int i=3072;i<g.cells.length;i++)if(g.cells[i]!=null&&g.children.containsKey(g.cells[i].token())){
                int target=i+shift;
                if(!Plating.inner(Craft59.x(i)+dx,Craft59.z(i)+dz)||target>=g.cells.length
                        ||g.cells[target]!=null&&!g.children.containsKey(g.cells[target].token())){room=false;break;}
            }
            if(room){
                g.cutDx=dx;g.cutDz=dz;
                for(int i=g.cells.length-1;i>=3072;i--)if(g.cells[i]!=null&&g.children.containsKey(g.cells[i].token())){
                    g.cells[i+shift]=g.cells[i];g.cells[i]=null;
                }
            }
        }
        g.effect=switch(cut){case "shave"->"薄切り";case "chop"->"刻み";case "carve"->"飾り切り";default->press?"押し切り":"切断";}+" "+n+" / "+g.effect;
        if(cut.equals("cut")&&g.ids.size()==1&&Material58.role(g.part(id),"egg")){
            String result=g.effect;
            var slices=new ArrayList<>(g.children.keySet());slices.add(id);
            boolean leaked=false;
            for(String piece:slices)leaked|=Membrane561.openCore(g,piece,5);
            if(leaked)g.effect=result+" · 黄身が流れ出た";
        }
    }

    // Compress only the columns touching a blade face, leaving a shoulder on each slice.
    private static void indent(Craft59 g,String id,Shape s,int n,boolean zAxis,double strain){
        int span=zAxis?s.d():s.w();
        g.check(n<=span,"刃を入れる幅が足りません");
        int removed=0;
        for(int x=s.x();x<s.x()+s.w();x++)for(int z=s.z();z<s.z()+s.d();z++){
            int pos=zAxis?z-s.z():x-s.x(),slice=pos*n/span;
            if((pos==0||(pos-1)*n/span==slice)&&(pos==span-1||(pos+1)*n/span==slice))continue;
            int hi=s.y()+s.h()-1;
            while(hi>=s.y()&&!g.is(Craft59.at(x,hi,z),id))hi--;
            int lo=hi;
            while(lo>s.y()&&g.is(Craft59.at(x,lo-1,z),id))lo--;
            int depth=min(hi-lo,(int)round((hi-lo+1)*strain));
            for(int j=0;j<depth;j++)g.cells[Craft59.at(x,hi-j,z)]=null;
            removed+=depth;
        }
        g.session.execute("thin "+id+" "+(1-removed/(double)s.volume())+" "+strain);
    }

    private static void pound(Craft59 g,String id,Shape s,int force){
        flatten(g,id,s,max(1,s.h()/force),1-exp(-force*.15));
        g.effect="打ち身 "+force;
    }

    private static void grate(Craft59 g,String id) {
        g.syntax(1,1,0,1);int n=g.args.length==0?16:g.number(0,2,64);Shape s=g.shape(id);
        Set<String> known=new HashSet<>();for(var p:g.session.snapshot().parts())known.add(p.token());
        var frame=g.session.slice(id,"grate",n,max(.1,g.part(id).mm()/n));
        List<String> pieces=new ArrayList<>();pieces.add(id);
        for(var p:frame.parts())if(!known.contains(p.token())){g.children.put(p.token(),id);pieces.add(p.token());}
        g.check(pieces.size()==n&&s.volume()>=n,"Could not grate food into requested pieces");
        g.clear(id);
        int side=(int)ceil(sqrt(n));
        for(int j=0;j<n;j++){
            int x=s.cx()-side+j%side*2,z=s.cz()-side+j/side*2;
            var b=Craft59.pixel(s.material(),pieces.get(j));
            for(int k=0;k<min(4,1+s.volume()/n/3);k++){
                int xx=x+k%2,zz=z+k/2;
                g.put(xx,g.top(xx,zz),zz,b);
            }
        }
        g.effect="すりおろし "+n;
    }

    private static void rollingpin(Craft59 g,String id) {
        g.syntax(1,1,1,1);int thickness=g.number(0,1,12);Shape s=g.shape(id);
        g.check(thickness<=s.h(),"Rolling cannot thicken the food");
        flatten(g,id,s,thickness,.04);
        g.effect="麺棒で厚さ"+g.shape(id).h();
    }
    private static void flatten(Craft59 g,String id,Shape s,int h,double damage){
        var state=g.dough;
        int w,d;
        while(true){
            // A roller vents gas, but cannot push a sheet through the rim.
            double volume=s.volume();
            if(state!=null&&h<s.h())volume*=(1+state.gas()*h/s.h())/(1+state.gas());
            int area=(int)ceil(volume/h);
            // Reshape the occupied volume, not the empty corners of a round, risen lump.
            w=min(26,(int)ceil(sqrt(area*(double)s.w()/s.d())));
            if(state==null)w=max(w,s.w());
            d=(area+w-1)/w;
            if(state==null)d=max(d,s.d());
            int x=s.cx()-w/2,z=s.cz()-d/2;
            if(state==null||h>=s.h()||g.ware.contains(x,z)&&g.ware.contains(x+w-1,z)
                &&g.ware.contains(x,z+d-1)&&g.ware.contains(x+w-1,z+d-1))break;
            h++;
        }
        if(state!=null&&h<s.h())g.dough=new Dough585.State(state.strength(),state.gas()*h/s.h(),state.layers());
        g.clear(id);
        for(int z=0;z<d;z++)for(int x=0;x<w;x++)for(int j=0;j<h;j++)
            g.put(s.cx()-w/2+x,s.y()+j,s.cz()-d/2+z,s.material());
        g.session.execute("thin "+id+" "+(h/(double)s.h())+" "+damage);
    }

    private static void piping(Craft59 g,String id) {
        g.syntax(1,1,3,64);int width=g.number(0,1,8);
        g.check(g.args.length>=3,"piping TOKEN WIDTH x,z x,z ...");
        int points=g.args.length-1;int[] xs=new int[points],zs=new int[points];
        for(int p=0;p<points;p++){
            String[] xy=g.args[p+1].split(",",-1);
            g.check(xy.length==2,"Expected x,z point");xs[p]=Integer.parseInt(xy[0]);zs[p]=Integer.parseInt(xy[1]);
            g.check(xs[p]>=2&&xs[p]<=29&&zs[p]>=4&&zs[p]<=27,"Piping point outside plate");
        }
        Shape s=g.shape(id);g.clear(id);Set<Long> path=new LinkedHashSet<>();
        for(int p=1;p<points;p++){
            int steps=max(abs(xs[p]-xs[p-1]),abs(zs[p]-zs[p-1]));
            for(int k=0;k<=steps;k++){
                int x=steps==0?xs[p]:round(xs[p-1]+(xs[p]-xs[p-1])*k/(float)steps);
                int z=steps==0?zs[p]:round(zs[p-1]+(zs[p]-zs[p-1])*k/(float)steps);
                for(int dx=0;dx<width;dx++)for(int dz=0;dz<width;dz++){
                    int a=x+dx-width/2,b=z+dz-width/2;
                    if(Plating.inner(a,b))path.add(((long)a<<32)|(b&0xffffffffL));
                }
            }
        }
        g.check(!path.isEmpty(),"Piping path is outside plate");
        for(long pos:path){int x=(int)(pos>>32),z=(int)pos;g.put(x,g.top(x,z),z,s.material());}
        g.effect="絞り出し "+points+"点";
    }
}
