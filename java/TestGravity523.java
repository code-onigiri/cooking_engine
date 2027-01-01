package cooking.engine;

import java.util.*;
import cooking.engine.CurryModel.Block;

/** Focused gravity, bridge, wrap and sauce-residue checks. */
public final class TestGravity523 {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void box(CurryModel m,String token,int x,int y,int z,int w,int h,int d){
        m.blocks.add(new Block("food",4,x,y,z,w,h,d,token));
    }
    private static Map<String,Integer> volumes(CurryModel m){return volumes(m.blocks);}
    private static Map<String,Integer> volumes(List<Block> blocks){
        var out=new HashMap<String,Integer>();
        for(Block b:blocks)if(b.token()!=null)out.merge(b.token(),b.w()*b.h()*b.d(),Integer::sum);
        return out;
    }
    private static void noOverlap(CurryModel m){noOverlap(m.blocks);}
    private static void noOverlap(List<Block> blocks){
        BitSet cells=new BitSet(32768);
        for(Block b:blocks)for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++){
            int i=Craft59.at(x,y,z);check(!cells.get(i),"overlap at "+x+","+y+","+z);cells.set(i);
        }
    }
    private static void loosePiecesRest(List<Block> blocks){
        Block[] cells=new Block[32768];boolean loose=false;
        for(Block b:blocks)if(b.token()!=null)for(int y=b.y();y<b.y()+b.h();y++)for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)
            cells[Craft59.at(x,y,z)]=b;
        for(Block b:blocks)if(b.token()!=null&&b.loose()){
            loose=true;
            for(int z=b.z();z<b.z()+b.d();z++)for(int x=b.x();x<b.x()+b.w();x++)
                check(b.y()==3||cells[Craft59.at(x,b.y()-1,z)]!=null,"loose piece levitates at "+x+","+b.y()+","+z);
        }
        check(loose,"heap did not produce loose pieces");
    }
    public static void main(String[] args)throws Exception{
        CurryModel input=new CurryModel();
        // A one-sided bridge remains supported; a detached piece settles to the plate floor.
        box(input,"bridge",5,3,5,1,1,1);box(input,"bridge",5,4,5,1,4,1);
        box(input,"bridge",6,7,5,3,1,1);
        box(input,"drop",13,9,13,2,2,2);
        // A hollow connected wrap should fall as a single shape, preserving its opening.
        box(input,"wrap",20,8,20,5,1,1);box(input,"wrap",20,8,23,5,1,1);
        box(input,"wrap",20,8,21,1,1,2);box(input,"wrap",24,8,21,1,1,2);
        box(input,"side",9,7,5,1,1,1);
        var settled=new ServingGrid(input,CurryModel.Kind.PLATE).model();
        check(settled.blocks.stream().anyMatch(b->"side".equals(b.token())&&b.y()==3),"side contact glued a falling piece");
        check(volumes(input).equals(volumes(settled)),"gravity changed token mass");noOverlap(settled);
        check(settled.blocks.stream().anyMatch(b->"drop".equals(b.token())&&b.y()==3),"unsupported stack did not land");
        check(settled.blocks.stream().filter(b->"bridge".equals(b.token())).mapToInt(b->b.y()+b.h()).max().orElse(0)==8,"supported bridge collapsed");
        check(settled.blocks.stream().filter(b->"wrap".equals(b.token())).mapToInt(Block::y).min().orElse(99)==3,"wrap did not settle intact");
        check(settled.blocks.stream().noneMatch(b->"wrap".equals(b.token())&&b.x()<=22&&22<b.x()+b.w()
            &&b.y()<=3&&3<b.y()+b.h()&&b.z()<=22&&22<b.z()+b.d()),"wrap opening was filled");

        var scattered=new CurryModel();
        scattered.blocks.add(new Block("food",4,6,3,5,1,1,1,"grain",true));
        scattered.blocks.add(new Block("food",4,6,4,5,1,1,1,"grain",true));
        scattered.blocks.add(new Block("food",4,5,4,5,1,1,1,"grain",true));
        var looseSettled=new ServingGrid(scattered,CurryModel.Kind.PLATE).model();
        check(volumes(scattered).equals(volumes(looseSettled)),"loose settling changed token mass");noOverlap(looseSettled);
        check(looseSettled.blocks.stream().anyMatch(b->"grain".equals(b.token())&&b.x()==5&&b.y()==3),"loose side contact held a falling piece");
        check(looseSettled.blocks.stream().anyMatch(b->"grain".equals(b.token())&&b.x()==6&&b.y()==4),"directly supported loose piece fell through its support");

        var stacked=Ware526.GLASS.empty();
        box(stacked,"base",14,3,16,1,8,1);
        box(stacked,"slice",14,11,16,4,1,1);
        box(stacked,"slice",19,11,16,1,1,1);
        var landed=ServingGrid.land(stacked);
        check(volumes(stacked).equals(volumes(landed)),"lost a detached piece");noOverlap(landed);
        check(landed.blocks.stream().anyMatch(b->"slice".equals(b.token())&&b.x()==19&&b.y()==3),"floating fragment");
        check(landed.blocks.stream().anyMatch(b->"slice".equals(b.token())&&b.y()==11&&b.w()==4),"unsupported bridge edge crushed");

        var kebab=Ware526.PLATE.empty();
        box(kebab,"thick",9,8,16,1,3,1);
        box(kebab,"thin",20,9,16,1,1,1);
        kebab.box("skewer",33,10,9,16,10,1,1);
        var lowered=new ServingGrid(kebab,CurryModel.Kind.PLATE).model();
        check(volumes(kebab).equals(volumes(lowered)),"lost skewered food");noOverlap(lowered);
        check(lowered.blocks.stream().anyMatch(b->"thick".equals(b.token())&&b.y()==3),"floating skewer");
        check(lowered.blocks.stream().anyMatch(b->"thin".equals(b.token())&&b.y()==4),"pierced piece slid off");
        check(lowered.blocks.stream().anyMatch(b->b.name().equals("skewer")&&b.y()==4),"rod lost its axis");

        var glass=Ware526.GLASS.empty();
        box(glass,"stray",8,20,16,1,1,1);
        try{new ServingGrid(glass,CurryModel.Kind.PLATE).model();throw new AssertionError("fell through glass wall");}
        catch(IllegalArgumentException expected){}
        var collision=Ware526.BOWL.empty();
        box(collision,"a",16,3,16,2,2,2);box(collision,"b",17,4,17,2,2,2);
        try{ServingGrid.land(collision);throw new AssertionError("overlap silently discarded food");}
        catch(IllegalArgumentException expected){}
        for(int y:new int[]{2,32}){
            var clipped=Ware526.POT.empty();box(clipped,"bad",16,y,16,1,1,1);
            try{Ware526.POT.checkFit(clipped);throw new AssertionError("clipped at "+y);}
            catch(IllegalArgumentException expected){}
        }
        CurryModel before=new CurryModel();box(before,"sauce",4,5,4,12,2,12);
        ServingGrid after=new ServingGrid(new CurryModel(),CurryModel.Kind.PLATE);
        after.residue(before.blocks,Set.of("sauce"));
        var stained=after.model();
        check(stained.blocks.stream().anyMatch(b->b.token()==null&&b.name().equals("stain")),"eaten sauce left no plate residue");
        noOverlap(stained);

        var pile=CurryModel.Meal.empty();
        pile.shape("variant 123");
        pile.apply("layer potato 80");
        pile.apply("layer jp06214 70");
        pile.apply("knife p0,p1 chop");
        pile.apply("heap all 8 -70");
        var mass=volumes(pile.blocks());
        pile.shape("flip p0,p1,p2,p3,p4,p5,p6,p7,p8,p9,p10,p11,p12,p13,p14,p15");
        check(mass.equals(volumes(pile.blocks())),"flipping a chopped heap changed token mass");
        noOverlap(pile.blocks());
        loosePiecesRest(pile.blocks());
        System.out.println("TestGravity523 OK");
    }
}
