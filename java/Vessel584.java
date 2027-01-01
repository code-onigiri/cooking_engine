package cooking.engine;

import static java.lang.Math.*;

/** Keep each physical pan on its own station so changing pans never transfers heat or residue. */
final class Vessel584 {
    record State(String material,int mm,boolean lid,double wallC,double contactC,double sticking,double carryoverC) {
        int tile(){
            return switch(material){
                case "iron" -> Tools539.DARK;
                case "steel" -> Tools539.STEEL;
                case "copper" -> Tools539.COPPER;
                case "clay" -> Tools539.CLAY;
                default -> throw new IllegalArgumentException("Unknown vessel material: "+material);
            };
        }
        // Three texels beneath the fixed serving plane, from sheet metal to heavy pottery.
        int thickness(){return mm<=3?1:mm<=7?2:3;}
    }

    static void apply(Craft59 g){
        g.syntax(1,1,5,5);
        String id=g.ids.getFirst(),metal=g.args[0];
        int mm=g.number(1,1,20),seconds=g.number(3,1,600),target=g.number(4,20,250);
        boolean lid=switch(g.args[2]){
            case "open" -> false;
            case "lid" -> true;
            default -> throw new IllegalArgumentException("Expected open or lid");
        };
        var session=g.session;
        var plate=session.snapshot().station();
        var raw=g.part(id);
        String name="vessel_"+metal+"_"+mm;
        boolean same=g.vessel!=null&&g.vessel.material().equals(metal)&&g.vessel.mm()==mm;
        if(same||plate.vessels().stream().anyMatch(v->v.name().equals(name))){
            var existing=session.use(name).station();
            Craft59.check(existing.device().equals("pan")&&existing.gear().material().equals(metal)
                &&existing.gear().mm()==mm&&session.snapshot().activeMg()==0,"指定の鍋には既に食材があります");
        }
        else{
            session.use(name,"pan");
            session.gear(metal,mm);
        }
        var pan=session.snapshot().station();
        if(pan.gear().lid()!=lid)session.lid(lid);
        session.move(plate.name(),id);
        boolean off=target==20;
        var cooked=session.cook(off?"rest":"sear",seconds,target,0).station();
        session.use(plate.name());
        session.move(name,"all");

        // Logarithmic mean of the wall's exponential approach to the set point.
        double start=pan.tempC(),end=cooked.tempC(),contact=end;
        if(start!=end&&end!=target)contact=target+(start-end)/log((target-start)/(target-end));
        double carry=off?g.part(id).centerC()-raw.centerC():0;
        double sticking=cooked.gear().sticking();
        g.vessel=new State(metal,mm,lid,end,contact,sticking,carry);
        g.effect=metal+" "+mm+"mm · "+(lid?"蓋あり":"蓋なし")+" · 鍋肌 "+round(end)+"℃ · 焦げ付き "+round(100*sticking)+"%"
            +(off?" · 余熱で中心 "+(carry>0?"+":"")+round(carry)+"℃":"");
    }

    /** Drive the existing face and voxel rendering with measured heat, not burner setting. */
    static Craft59 surface(Craft59 g){
        var surface=new Craft59(g.source,g.session,new String[]{"pan",g.ids.getFirst(),g.args[3],Long.toString(round(g.vessel.contactC()))});
        surface.ware=g.ware;
        return surface;
    }
}
