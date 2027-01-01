package cooking.engine;

import java.util.*;
import cooking.engine.CookingEngine.Part;
import cooking.engine.CurryModel.Block;
import static java.lang.Math.*;

/** Hot cheese strings formed during separation, and their cold set. */
final class Curd5227 {
    private Curd5227() {}
    private static final double SET_C=43;
    private record Cell(int i,Block b,String token) {}
    private record Donor(int home,Block b,int seam) {}
    private record Piece(String token,List<Cell> cells,int offset) {
        Piece at(int newOffset){return new Piece(token,cells,newOffset);}
    }

    /** Relocate a little of the cut face into supported cheese strings. Volume is conserved exactly. */
    static void bridge(Craft59 g) {
        if(!g.op.equals("divide")&&!g.op.equals("tear")&&!g.op.equals("pull"))return;
        if(g.op.equals("divide")&&"radial".equals(g.cutAxis))return;
        String root=null;
        for(String id:g.ids)if(Material58.role(g.part(id),"cheese")){root=id;break;}
        if(root==null)return;
        var lineage=lineage(g,root);
        var cheese=new LinkedHashSet<String>();
        double melt=0;
        for(String token:lineage){
            var part=g.part(token);
            if(!Material58.role(part,"cheese"))continue;
            cheese.add(token);
            melt=max(melt,Body525.meltFraction(part));
        }
        var cells=cells(g,cheese);
        if(melt<.12)return;

        String axis=axis(g,cells);
        var pieces=pieces(cells,axis);
        if(pieces.size()<2)return;
        int desired=1+(int)round(melt*(g.op.equals("pull")?5:3));
        int[] offsets=null;
        for(int gap=desired;gap>=1&&offsets==null;gap--){
            offsets=offsets(g,pieces,axis,gap,1);
            if(offsets==null)offsets=offsets(g,pieces,axis,gap,-1);
        }
        if(offsets==null)return;
        var moved=new ArrayList<Piece>(pieces.size());
        for(int i=0;i<pieces.size();i++)moved.add(pieces.get(i).at(offsets[i]));

        var donors=donors(moved,axis);
        if(donors.isEmpty())return;
        var donorHomes=new HashSet<Integer>();
        for(var d:donors)donorHomes.add(d.home);
        // Clear only cells that move. Stationary pieces never change.
        for(var p:moved)for(var c:p.cells)if(p.offset!=0||donorHomes.contains(c.i))g.cells[c.i]=null;
        for(var p:moved)if(p.offset!=0){
            for(var c:p.cells){
                if(donorHomes.contains(c.i))continue;
                int x=Craft59.x(c.i)+(axis.equals("x")?p.offset:0),z=Craft59.z(c.i)+(axis.equals("z")?p.offset:0);
                g.cells[Craft59.at(x,Craft59.y(c.i),z)]=c.b;
            }
        }
        ground(g,cheese);

        var bySeam=new LinkedHashMap<Integer,List<Donor>>();
        for(var d:donors)bySeam.computeIfAbsent(d.seam,k->new ArrayList<>()).add(d);
        int strung=0;
        var placedDonors=new HashSet<Donor>();
        for(int seam=0;seam<moved.size()-1;seam++){
            var list=bySeam.getOrDefault(seam,List.of());
            if(list.isEmpty())continue;
            strung+=laySeam(g,moved.get(seam),moved.get(seam+1),axis,list,placedDonors);
        }
        for(var d:donors)if(!placedDonors.contains(d))replaceSupported(g,d);
        int preserved=0;
        for(int i=3072;i<g.cells.length;i++)if(g.cells[i]!=null&&cheese.contains(g.cells[i].token()))preserved++;
        Craft59.check(preserved==cells.size(),"チーズの形を保てません");
        if(strung>0){
            String texture=(melt>=.65?"長く":melt>=.3?"よく":"短く")+"糸を引いた";
            String note="チーズが"+texture;
            g.effect=g.effect.isEmpty()?note:g.effect+" · "+note;
        }
    }

    /** Melted cheese keeps the shape it cooled in; only its surface state becomes solid again. */
    static void cool(CurryModel model,CookingEngine.Session session) {
        var parts=new HashMap<String,Part>();
        for(var p:session.snapshot().parts())
            if(p.tempC()<SET_C&&Material58.role(p,"cheese"))parts.put(p.token(),p);
        if(parts.isEmpty())return;
        for(int i=0;i<model.blocks.size();i++){
            var b=model.blocks.get(i);
            var p=parts.get(b.token());
            if(p==null||b.tile()!=58)continue;
            model.blocks.set(i,new Block(b.name(),Plating.layerTile(p),b.x(),b.y(),b.z(),b.w(),b.h(),b.d(),b.token(),b.loose()));
        }
    }

    private static LinkedHashSet<String> lineage(Craft59 g,String root) {
        var out=new LinkedHashSet<String>();out.add(root);
        boolean changed=true;
        while(changed){
            changed=false;
            for(var e:g.children.entrySet())if(out.contains(e.getValue())&&out.add(e.getKey()))changed=true;
        }
        return out;
    }

    private static List<Cell> cells(Craft59 g,Set<String> lineage) {
        var out=new ArrayList<Cell>();
        for(int i=3072;i<g.cells.length;i++){
            var b=g.cells[i];
            if(b!=null&&lineage.contains(b.token()))out.add(new Cell(i,b,b.token()));
        }
        return out;
    }

    private static String axis(Craft59 g,List<Cell> cells) {
        if("x".equals(g.cutAxis)||"z".equals(g.cutAxis))return g.cutAxis;
        int x0=32,x1=0,z0=32,z1=0;
        for(var c:cells){
            x0=min(x0,Craft59.x(c.i));x1=max(x1,Craft59.x(c.i));
            z0=min(z0,Craft59.z(c.i));z1=max(z1,Craft59.z(c.i));
        }
        return x1-x0>=z1-z0?"x":"z";
    }

    private static List<Piece> pieces(List<Cell> cells,String axis) {
        var byToken=new LinkedHashMap<String,List<Cell>>();
        for(var c:cells)byToken.computeIfAbsent(c.token,k->new ArrayList<>()).add(c);
        var out=new ArrayList<Piece>();
        for(var e:byToken.entrySet())out.add(new Piece(e.getKey(),e.getValue(),0));
        out.sort(Comparator.comparingDouble(p->center(p.cells,axis)));
        return out;
    }

    private static int coord(int i,String axis){return axis.equals("x")?Craft59.x(i):Craft59.z(i);}
    private static int cross(int i,String axis){return axis.equals("x")?Craft59.z(i):Craft59.x(i);}
    private static int coord(Cell c,String axis,int offset){return coord(c.i,axis)+offset;}
    private static double center(List<Cell> cells,String axis) {
        double sum=0;for(var c:cells)sum+=coord(c.i,axis);return sum/cells.size();
    }
    private static int minCoord(List<Cell> cells,String axis,int offset) {
        int out=32;for(var c:cells)out=min(out,coord(c,axis,offset));return out;
    }
    private static int maxCoord(List<Cell> cells,String axis,int offset) {
        int out=0;for(var c:cells)out=max(out,coord(c,axis,offset));return out;
    }

    /** Cumulative signed offsets which open the requested empty seams, or null when the plate blocks them. */
    private static int[] offsets(Craft59 g,List<Piece> pieces,String axis,int gap,int direction) {
        int[] offsets=new int[pieces.size()];
        if(direction>0){
            for(int i=1;i<pieces.size();i++){
                int back=maxCoord(pieces.get(i-1).cells,axis,offsets[i-1]);
                int front=minCoord(pieces.get(i).cells,axis,0)+offsets[i-1];
                int empty=max(0,front-back-1);
                offsets[i]=offsets[i-1]+max(0,gap-empty);
            }
        }else{
            for(int i=pieces.size()-2;i>=0;i--){
                int front=minCoord(pieces.get(i+1).cells,axis,offsets[i+1]);
                int back=maxCoord(pieces.get(i).cells,axis,offsets[i+1]);
                int empty=max(0,front-back-1);
                offsets[i]=offsets[i+1]-max(0,gap-empty);
            }
        }
        boolean still=true;for(int offset:offsets)if(offset!=0)still=false;
        if(still)return offsets;
        var cheese=new HashSet<Integer>();
        for(var p:pieces)for(var c:p.cells)cheese.add(c.i);
        var finalPositions=new HashSet<Integer>();
        for(int i=0;i<pieces.size();i++){
            if(offsets[i]==0)continue;
            for(var c:pieces.get(i).cells){
                int x=Craft59.x(c.i)+(axis.equals("x")?offsets[i]:0);
                int z=Craft59.z(c.i)+(axis.equals("z")?offsets[i]:0);
                if(x<0||x>=32||z<0||z>=32||!g.ware.contains(x,z))return null;
                int dest=Craft59.at(x,Craft59.y(c.i),z);
                if(dest<3072||dest>=g.cells.length||!finalPositions.add(dest))return null;
                if(g.cells[dest]!=null&&!cheese.contains(dest))return null;
            }
        }
        return offsets;
    }

    private static List<Donor> donors(List<Piece> pieces,String axis) {
        int total=pieces.stream().mapToInt(p->p.cells.size()).sum();
        int budget=max(2,total/4);
        var counts=new HashMap<String,Integer>();
        for(var p:pieces)counts.put(p.token,p.cells.size());
        var chosen=new HashMap<String,Integer>();
        var out=new ArrayList<Donor>();
        for(int seam=0;seam<pieces.size()-1&&out.size()<budget;seam++){
            var left=pieces.get(seam);var right=pieces.get(seam+1);
            int boundary=(maxCoord(left.cells,axis,left.offset)+minCoord(right.cells,axis,right.offset))/2;
            int lanes=max(1,crossOverlap(left,right,axis));
            int strands=clamp(lanes/3,2,4);
            int empty=max(1,minCoord(right.cells,axis,right.offset)-maxCoord(left.cells,axis,left.offset)-1);
            int seamBudget=max(1,budget/(pieces.size()-1));
            int target=min(strands*empty,min(seamBudget,budget-out.size()));
            var near=new ArrayList<Cell>();
            near.addAll(left.cells);near.addAll(right.cells);
            int axisCenter=boundary;
            var pieceOffset=new HashMap<Integer,Integer>();
            for(var c:left.cells)pieceOffset.put(c.i,left.offset);
            for(var c:right.cells)pieceOffset.put(c.i,right.offset);
            near.sort(Comparator.comparingInt(c->abs(coord(c.i,axis)+pieceOffset.get(c.i)-axisCenter)*100
                    +abs(cross(c.i,axis)-crossCenter(left,right,axis))*7-Craft59.y(c.i)));
            int taken=0;
            for(var c:near){
                if(taken>=target||out.size()>=budget)break;
                boolean duplicate=false;
                for(var d:out)if(d.home==c.i){duplicate=true;break;}
                if(duplicate)continue;
                int used=chosen.getOrDefault(c.token,0),count=counts.get(c.token);
                if(used>=count-1)continue;
                chosen.put(c.token,used+1);
                out.add(new Donor(c.i,c.b,seam));taken++;
            }
        }
        return out;
    }

    private static int crossCenter(Piece a,Piece b,String axis) {
        int lo=32,hi=0;
        for(var c:a.cells){lo=min(lo,cross(c.i,axis));hi=max(hi,cross(c.i,axis));}
        for(var c:b.cells){lo=min(lo,cross(c.i,axis));hi=max(hi,cross(c.i,axis));}
        return (lo+hi)/2;
    }
    private static int crossOverlap(Piece a,Piece b,String axis) {
        int al=32,ah=0,bl=32,bh=0;
        for(var c:a.cells){al=min(al,cross(c.i,axis));ah=max(ah,cross(c.i,axis));}
        for(var c:b.cells){bl=min(bl,cross(c.i,axis));bh=max(bh,cross(c.i,axis));}
        return max(0,min(ah,bh)-max(al,bl)+1);
    }

    /** Lay donors directly on the plate or on food underneath. Supported cells do not float or vanish in settle. */
    private static int laySeam(Craft59 g,Piece left,Piece right,String axis,List<Donor> donors,Set<Donor> placed) {
        int back=maxCoord(left.cells,axis,left.offset),front=minCoord(right.cells,axis,right.offset);
        int span=front-back-1;
        if(span<1)return 0;
        int lanes=max(1,crossOverlap(left,right,axis));
        int strands=clamp(lanes/3,2,4);
        int per=max(1,(int)ceil(donors.size()/(double)strands));
        int al=32,ah=0,bl=32,bh=0;
        for(var c:left.cells){al=min(al,cross(c.i,axis));ah=max(ah,cross(c.i,axis));}
        for(var c:right.cells){bl=min(bl,cross(c.i,axis));bh=max(bh,cross(c.i,axis));}
        int lo=max(al,bl),hi=min(ah,bh);
        if(lo>hi){lo=min(al,bl);hi=max(ah,bh);}
        int done=0;
        for(int n=0;n<donors.size();n++){
            var donor=donors.get(n);
            int strand=min(strands-1,n/per),step=n%per;
            double t=per==1?.5:step/(double)(per-1);
            int at=back+1+(int)round(t*(span-1));
            int lane=lo+(int)round((strand+1)*(hi-lo+1)/(strands+1.));
            boolean put=false;
            for(int drift:new int[]{0,1,-1,2,-2}){
                int x=axis.equals("x")?at:lane+drift,z=axis.equals("x")?lane+drift:at;
                if(x<0||x>=32||z<0||z>=32||!g.ware.contains(x,z))continue;
                int y=floorY(g,x,z);
                if(y<32&&g.cells[Craft59.at(x,y,z)]==null){
                    g.cells[Craft59.at(x,y,z)]=donor.b;put=true;break;
                }
            }
            if(put){placed.add(donor);done++;}
        }
        return done;
    }

    private static int floorY(Craft59 g,int x,int z) {
        for(int y=31;y>=3;y--)if(g.cells[Craft59.at(x,y,z)]!=null)return y+1;
        return 3;
    }

    /** Melted cheese is plastic: a horizontally separated overhang slumps until every cell is supported. */
    private static void ground(Craft59 g,Set<String> tokens) {
        if(tokens.isEmpty())return;
        for(int y=4;y<32;y++)for(int z=0;z<32;z++)for(int x=0;x<32;x++){
            int i=Craft59.at(x,y,z);
            var b=g.cells[i];
            if(b==null||!tokens.contains(b.token()))continue;
            int down=i;
            while(down>=4096&&g.cells[down-1024]==null)down-=1024;
            if(down!=i){g.cells[down]=b;g.cells[i]=null;}
        }
    }

    /** Return an unused donor to a supported empty cell near its origin rather than dropping mass geometry. */
    private static void replaceSupported(Craft59 g,Donor donor) {
        int cx=Craft59.x(donor.home),cz=Craft59.z(donor.home);
        for(int r=0;r<=3;r++)for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
            if(max(abs(dx),abs(dz))!=r)continue;
            int x=cx+dx,z=cz+dz;
            if(x<0||x>=32||z<0||z>=32||!g.ware.contains(x,z))continue;
            int y=floorY(g,x,z);
            if(y<32&&g.cells[Craft59.at(x,y,z)]==null){
                g.cells[Craft59.at(x,y,z)]=donor.b;return;
            }
        }
        for(int z=0;z<32;z++)for(int x=0;x<32;x++)if(g.ware.contains(x,z)){
            int y=floorY(g,x,z);
            if(y<32&&g.cells[Craft59.at(x,y,z)]==null){
                g.cells[Craft59.at(x,y,z)]=donor.b;return;
            }
        }
    }
}
