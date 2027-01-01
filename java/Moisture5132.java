package cooking.engine;

import cooking.engine.CookingEngine.Part;
import cooking.engine.CookingEngine.Session;
import cooking.engine.CurryModel.Block;
import java.util.BitSet;
import static java.lang.Math.*;

/** Free juice leaves the portion; moisture returning to its own crust stays inside it. */
final class Moisture5132 {
    private Moisture5132() {}

    static void cut(Craft59 g){
        switch(g.op){
            case "knife" -> {if(g.args.length==0||g.args[0].equals("pound"))return;}
            case "section" -> {if(g.args.length!=3)return;}
            case "divide","carve" -> {}
            default -> {return;}
        }
        for(String id:g.ids){
            var p=g.part(id);
            if(p.main()||p.inputs().isEmpty()||!CookingEngine.meat(p.inputs().getFirst()))continue;
            // Carryover equalizes shell and centre, relieving pressure before the blade opens the tissue.
            var field=g.heat.get(id);
            double peak=field==null?p.tempC():field.hottestC();
            double hot=-expm1(-max(0,peak-35)/65.);
            if(hot==0)continue;
            if(g.op.equals("section")){
                var s=g.shape(id);
                int plane=g.number(1,1,31);
                boolean x=g.args[0].equals("x");
                if(x?plane<=s.x()||plane>=s.x()+s.w():plane<=s.z()||plane>=s.z()+s.d())continue;
            }
            double pressure=-expm1(-max(0,peak-(field==null?p.centerC():field.centerC()))/30.);
            long mg=round(p.waterMg()*hot*(.012+.055*pressure));
            if(mg>0)g.session.execute("exude "+id+" "+mg);
        }
    }

    static void rest(Craft59 g){
        if(g.op.equals("residual")){
            Part p=g.part(g.ids.getFirst());
            if(p.frySeconds()>0)g.effect+=humidity(g.session,g.cells,p,g.number(0,1,600));
        }else if(g.op.equals("knife")||g.op.equals("divide")||g.op.equals("section")||g.op.equals("carve")){
            for(var p:g.session.snapshot().parts())if(p.main())g.effect+=" · 肉汁 "+p.massMg()+" mg";
        }
    }

    static String store(CurryModel model,Session session,int seconds){
        ServingGrid grid=null;
        String effect="";
        for(var p:session.snapshot().parts())if(p.frySeconds()>0&&p.waterMg()>0){
            if(grid==null)grid=new ServingGrid(model,CurryModel.Kind.PLATE);
            effect+=humidity(session,grid.food,p,seconds);
        }
        if(!effect.isEmpty()){
            var wet=grid.model();model.blocks.clear();model.blocks.addAll(wet.blocks);
        }
        return effect;
    }

    private static String humidity(Session session,Block[] cells,Part p,int seconds){
        if(p.tempC()<0)return "";
        double dose=-expm1(-seconds*Material58.moisture(p)/150.);
        int dry=0,wet=0;
        double credit=.5;
        for(int i=3072;i<cells.length;i++)if(shell(cells[i],p.token())){
            dry++;credit+=dose;
            if(credit<1)continue;
            credit--;wet++;
            cells[i]=Contact511.surface(cells[i],59);
        }
        if(wet==0)return "";
        soften(session,p,dry,wet);
        return " · 衣の湿気戻り "+wet+" 面";
    }

    private static boolean shell(Block b,String id){return b!=null&&b.tile()==63&&id.equals(b.token());}

    static boolean fried(Craft59 g,Part p){
        if(p.frySeconds()<=0)return false;
        if(p.craft().coatMg()>0)return true;
        for(int i=3072;i<g.cells.length;i++)if(shell(g.cells[i],p.token()))return true;
        return false;
    }

    // Only the dry shell struck by liquid changes. No ray continues through to the other side.
    static void dip(Craft59 g,Part p,BitSet hit){
        int dry=0,wet=0;
        for(int i=3072;i<g.cells.length;i++)if(shell(g.cells[i],p.token())){
            dry++;
            if(hit.get(i)){
                g.cells[i]=Contact511.surface(g.cells[i],59);
                wet++;
            }
        }
        if(wet>0)soften(g.session,p,dry,wet);
    }

    private static void soften(Session session,Part p,int dry,int wet){
        session.execute("soften "+p.token()+" "+wet/(double)dry);
    }
}
