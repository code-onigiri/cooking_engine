package cooking.engine;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

final class Appliance {
    // One plate operation per loaded second, ten simulated minutes before automatic shutoff.
    private static final int CYCLE=60*20;
    private static final long STEAM_WATER_MG=50000;
    private static final long STEAM_WATER_CUTOFF_MG=5000;
    private static final int MAX_STEAMERS=3;

    static boolean steamPot(String id){
        return switch(id){case "small_pot","large_pot","stockpot","saucepan","clay_pot" -> true;default -> false;};
    }

    /** Zero-based steamer tray index. The boiler may be a steamer or any pot directly on the stove. */
    static int steamerTier(KitchenEntity kitchen){
        if(!Worktops.id(kitchen.getBlockState()).equals("steamer")||kitchen.getLevel()==null)return -1;
        var level=kitchen.getLevel();
        var pos=kitchen.getBlockPos().below();
        int tier=0;
        for(int depth=0;depth<=MAX_STEAMERS;depth++){
            var state=level.getBlockState(pos);
            String below=Worktops.id(state);
            if(state.is(Worktops.block("stove")))return tier;
            if(steamPot(below))return level.getBlockState(pos.below()).is(Worktops.block("stove"))?tier:-1;
            if(!below.equals("steamer"))return -1;
            tier++;
            if(tier>=MAX_STEAMERS)return -1;
            pos=pos.below();
        }
        return -1;
    }

    /** Boiler first is not included for a pot; steamer boilers are both boiler and first tray. */
    private static List<KitchenEntity> steamerTrays(KitchenEntity base){
        var trays=new ArrayList<KitchenEntity>();
        var level=base.getLevel();
        String id=Worktops.id(base.getBlockState());
        if(id.equals("steamer"))trays.add(base);
        for(int distance=1;trays.size()<MAX_STEAMERS&&level!=null;distance++){
            if(!(level.getBlockEntity(base.getBlockPos().above(distance)) instanceof KitchenEntity next))break;
            if(!Worktops.id(next.getBlockState()).equals("steamer"))break;
            trays.add(next);
        }
        return trays;
    }

    private static boolean steamSystemBase(KitchenEntity kitchen,String id){
        if(!id.equals("steamer")&&!steamPot(id)||kitchen.getLevel()==null)return false;
        if(!kitchen.getLevel().getBlockState(kitchen.getBlockPos().below()).is(Worktops.block("stove")))return false;
        return !steamerTrays(kitchen).isEmpty();
    }

    static int steamTemperature(int tier){
        return 100-10*Math.clamp(tier,0,MAX_STEAMERS-1);
    }

    private static KitchenEntity vesselAbove(KitchenEntity stove){
        return stove.getLevel()!=null&&stove.getLevel().getBlockEntity(stove.getBlockPos().above()) instanceof KitchenEntity vessel
                &&Worktops.burner(Worktops.id(vessel.getBlockState()))?vessel:null;
    }

    private static KitchenEntity stoveFor(KitchenEntity kitchen){
        var level=kitchen.getLevel();
        if(level==null)return null;
        if(Worktops.id(kitchen.getBlockState()).equals("stove"))return kitchen;
        if(!Worktops.burner(Worktops.id(kitchen.getBlockState())))return null;
        var pos=kitchen.getBlockPos().below();
        for(int depth=0;depth<MAX_STEAMERS&&level.getBlockEntity(pos) instanceof KitchenEntity below
                &&Worktops.id(below.getBlockState()).equals("steamer");depth++)pos=pos.below();
        if(steamPot(Worktops.id(level.getBlockState(pos))))pos=pos.below();
        return level.getBlockEntity(pos) instanceof KitchenEntity stove
                &&Worktops.id(stove.getBlockState()).equals("stove")?stove:null;
    }

    private static boolean supported(KitchenEntity kitchen,String id){
        if(Worktops.independent(id))return true;
        if(!Worktops.burner(id))return false;
        if(id.equals("steamer"))return steamerTier(kitchen)>=0;
        return stoveFor(kitchen)!=null;
    }

    private static String blocked(CurryModel.Meal meal,CookingEngine.Snapshot frame,boolean allowEmpty){
        if(meal.holding()||meal.lifted()!=null)return "持ち上げた食材を戻してください";
        if(meal.dirtyWare().contains(meal.ware()))return "先に器を洗ってください";
        if(frame.parts().isEmpty())return allowEmpty?null:"鍋やフライパンに食材を入れてください";
        if(frame.parts().size()>Craft59.HEAT_LIMIT)return "具材が多すぎます。別の器に取り分けてください";
        // Leave room in both replay logs for serving the food, eating and washing up.
        if(meal.revision()>=448||frame.index()>=CookingEngine.MAX_COMMANDS-192)
            return "調理履歴が上限に近いため、別の器に取り分けてください";
        return null;
    }

    static boolean controlHand(Player player){
        return player.getMainHandItem().is(Items.FLINT_AND_STEEL)||player.getMainHandItem().is(Items.FIRE_CHARGE)
            ||player.getOffhandItem().is(Items.FLINT_AND_STEEL)||player.getOffhandItem().is(Items.FIRE_CHARGE);
    }

    static boolean power(KitchenEntity kitchen,Player player){
        if(!kitchen.allowed(player))return false;
        var stove=stoveFor(kitchen);
        if(stove==null)return false;
        stove.thermal.power(stove.thermal.power()%3+1);
        stove.heatPower=stove.thermal.power();
        var vessel=vesselAbove(stove);
        if(vessel!=null){
            vessel.heatPower=stove.thermal.power();
            vessel.sync();
        }
        stove.sync();
        player.displayClientMessage(Component.translatable("message.cooking_engine.heat_power",stove.thermal.power()),true);
        return true;
    }

    private static void stopOne(KitchenEntity kitchen,int residual){
        kitchen.cookTicks=0;
        kitchen.heating=false;
        kitchen.residualTicks=residual;
        kitchen.thermal.preheating(false);
        kitchen.thermal.resetRice(ThermalControl.RICE_OFF);
        kitchen.sync();
    }

    private static void startOne(KitchenEntity kitchen){
        kitchen.cookTicks=0;
        kitchen.residualTicks=0;
        kitchen.heating=true;
        kitchen.sync();
    }

    private static long freeWaterMg(CookingEngine.Snapshot frame){
        long water=0;
        for(var p:frame.parts())if(Liquids511.liquid(p)&&!Liquids511.oil(p)&&p.waterMg()>.45*p.massMg())water+=p.waterMg();
        return water;
    }

    private static CookingEngine.Part waterBath(CookingEngine.Snapshot frame){
        CookingEngine.Part bath=null;
        for(var p:frame.parts())if(Liquids511.liquid(p)&&!Liquids511.oil(p)&&p.waterMg()>.45*p.massMg()
                &&(bath==null||p.waterMg()>bath.waterMg()))bath=p;
        return bath;
    }

    private static boolean inputIs(CookingEngine.Part part,String role){
        return role.equals(part.product())||!part.inputs().isEmpty()&&CookingEngine.hasRole(part.inputs().getFirst(),role);
    }

    private static long grainMg(CookingEngine.Snapshot frame){
        long grain=0;
        for(var p:frame.parts())if(inputIs(p,"grain")&&!Liquids511.liquid(p))grain+=p.massMg();
        return grain;
    }

    private static long cookedRiceMg(CookingEngine.Snapshot frame){
        long rice=0;
        for(var p:frame.parts())if(inputIs(p,"rice")&&!Liquids511.liquid(p))rice+=p.massMg();
        return rice;
    }

    private static String riceProblem(CookingEngine.Snapshot frame){
        long grain=grainMg(frame);
        if(grain==0)return null;
        long water=freeWaterMg(frame);
        double ratio=water/(double)grain;
        if(ratio<1||ratio>1.6)return "米と水の比率を1:1〜1:1.6にしてください";
        return null;
    }

    static boolean toggle(KitchenEntity kitchen,Player player){
        if(!kitchen.allowed(player)||CabinetBlock.open(kitchen.getBlockState()))return false;
        var control=kitchen.getBlockPos();
        if(Worktops.id(kitchen.getBlockState()).equals("stove")){
            if(!(kitchen.getLevel().getBlockEntity(kitchen.getBlockPos().above()) instanceof KitchenEntity vessel)
                    ||!vessel.allowed(player)||!Worktops.burner(Worktops.id(vessel.getBlockState()))){
                player.displayClientMessage(SupplyGuide.translated("コンロの上に鍋やフライパンを置いてください"),true);
                return false;
            }
            kitchen=vessel;
        }else if(!Worktops.independent(Worktops.id(kitchen.getBlockState())))return false;
        String id=Worktops.id(kitchen.getBlockState());
        if(id.equals("steamer")&&steamerTier(kitchen)==0||steamPot(id)&&!steamerTrays(kitchen).isEmpty())
            return toggleSteamStack(kitchen,player,control);
        if(kitchen.heating){
            stopOne(kitchen,Worktops.burner(id)?2:0);
            KitchenMotion.play(player,control,"heat");
            player.displayClientMessage(SupplyGuide.translated("火を止めました"),true);
            return true;
        }
        if(!supported(kitchen,id)){
            player.displayClientMessage(SupplyGuide.translated("コンロの上に置いてください"),true);
            return false;
        }
        try{
            var meal=kitchen.meal();
            var frame=meal.snapshot();
            String reason=blocked(meal,frame,false);
            if(reason==null&&id.equals("rice_cooker"))reason=riceProblem(frame);
            if(reason!=null){
                player.displayClientMessage(SupplyGuide.translated(reason),true);
                return false;
            }
            if(id.equals("oven"))kitchen.thermal.beginBake(kitchen.ovenC);
            if(id.equals("rice_cooker")){
                long grain=grainMg(frame);
                int stage=grain>0?ThermalControl.RICE_COOK:cookedRiceMg(frame)>0?ThermalControl.RICE_WARM:ThermalControl.RICE_OFF;
                kitchen.thermal.resetRice(stage);
            }
        }catch(IllegalStateException e){
            player.displayClientMessage(Component.literal(e.getMessage()),true);
            return false;
        }
        startOne(kitchen);
        KitchenMotion.play(player,control,"heat");
        player.displayClientMessage(SupplyGuide.translated(id.equals("rice_cooker")&&kitchen.thermal.riceStage()==ThermalControl.RICE_WARM?"保温開始":"加熱開始"),true);
        return true;
    }

    private static boolean toggleSteamStack(KitchenEntity base,Player player,net.minecraft.core.BlockPos control){
        var trays=steamerTrays(base);
        boolean active=base.heating;
        for(var tier:trays)active|=tier.heating;
        if(active){
            stopOne(base,2);
            for(var tier:trays)if(tier!=base)stopOne(tier,1);
            KitchenMotion.play(player,control,"heat");
            player.displayClientMessage(SupplyGuide.translated("火を止めました"),true);
            return true;
        }
        var accepted=new ArrayList<KitchenEntity>();
        try{
            var meal=base.meal();
            var frame=meal.snapshot();
            String reason=blocked(meal,frame,false);
            if(reason==null&&freeWaterMg(frame)<STEAM_WATER_MG)reason="下段に50 ml以上の水を入れてください";
            if(reason!=null){
                player.displayClientMessage(SupplyGuide.translated(reason),true);
                return false;
            }
            accepted.add(base);
            for(int i=0;i<trays.size();i++){
                var tier=trays.get(i);
                if(tier==base)continue;
                meal=tier.meal();
                frame=meal.snapshot();
                if(frame.parts().isEmpty())continue;
                reason=blocked(meal,frame,false);
                if(reason!=null){
                    player.displayClientMessage(Component.literal((i+1)+"段目: "+reason),true);
                    return false;
                }
                accepted.add(tier);
            }
        }catch(IllegalStateException e){
            player.displayClientMessage(Component.literal(e.getMessage()),true);
            return false;
        }
        for(var tier:accepted)startOne(tier);
        KitchenMotion.play(player,control,"heat");
        player.displayClientMessage(SupplyGuide.translated("加熱開始"),true);
        return true;
    }

    static boolean ovenElement(KitchenEntity kitchen,Player player,int element){
        if(!kitchen.allowed(player)||!Worktops.id(kitchen.getBlockState()).equals("oven")||element<ThermalControl.LOWER||element>ThermalControl.UPPER)return false;
        kitchen.thermal.mode(element);
        kitchen.sync();
        player.displayClientMessage(SupplyGuide.translated(switch(element){
            case ThermalControl.LOWER -> "オーブン下火";
            case ThermalControl.UPPER -> "オーブン上火";
            default -> "オーブン両火";
        }),true);
        return true;
    }

    static boolean preheat(KitchenEntity kitchen,Player player){
        if(!kitchen.allowed(player)||!Worktops.id(kitchen.getBlockState()).equals("oven")||CabinetBlock.open(kitchen.getBlockState()))return false;
        if(kitchen.thermal.preheating()){
            stopOne(kitchen,0);
            player.displayClientMessage(SupplyGuide.translated("予熱を止めました"),true);
            return true;
        }
        if(kitchen.heating){
            player.displayClientMessage(SupplyGuide.translated("加熱中です"),true);
            return false;
        }
        try{
            var meal=kitchen.meal();
            String reason=blocked(meal,meal.snapshot(),true);
            if(reason==null&&meal.snapshot().activeMg()!=0)reason="空の庫内で予熱してください";
            if(reason!=null){
                player.displayClientMessage(SupplyGuide.translated(reason),true);
                return false;
            }
        }catch(IllegalStateException e){
            player.displayClientMessage(Component.literal(e.getMessage()),true);
            return false;
        }
        kitchen.thermal.preheating(true);
        startOne(kitchen);
        KitchenMotion.play(player,kitchen.getBlockPos(),"heat");
        player.displayClientMessage(SupplyGuide.translated("オーブン予熱開始"),true);
        return true;
    }

    static void ovenDoorOpened(KitchenEntity kitchen){
        if(kitchen.heating||kitchen.thermal.preheating()){
            kitchen.shared();
            kitchen.thermal.capturePreheat(kitchen.ovenC);
            stopOne(kitchen,0);
        }
    }

    private static int limited(double celsius,int minimum,int maximum,boolean residual){
        int c=(int)Math.round(celsius);
        if(residual&&c<minimum)return 0;
        return Math.clamp(c,minimum,maximum);
    }

    private static double burnerC(KitchenEntity kitchen){
        return kitchen.thermal.burnerC();
    }

    private static String riceCommand(CookingEngine.Snapshot frame){
        return riceCommand(frame,95);
    }

    private static String riceCommand(CookingEngine.Snapshot frame,int temperature){
        var bath=waterBath(frame);
        return bath==null?null:"simmer "+bath.token()+",all 10 "+temperature;
    }

    private static String carryoverCommand(CookingEngine.Snapshot frame){
        CookingEngine.Part best=null;
        for(var p:frame.parts())if(p.inputs().stream().anyMatch(CookingEngine::meat)
                &&(best==null||p.massMg()>best.massMg()))best=p;
        return best==null?null:"residual "+best.token()+" 10";
    }

    private static String ovenCommand(KitchenEntity kitchen){
        int target=Math.clamp((int)Math.round(kitchen.thermal.cavityC()+kitchen.thermal.preheatBoost()),40,300);
        int step=Math.max(1,kitchen.cookTicks/20);
        boolean contact=switch(kitchen.thermal.mode()){
            case ThermalControl.LOWER -> step%3!=0;
            case ThermalControl.BOTH -> step%3==0;
            default -> false;
        };
        return (contact?"pan all sear 10 ":"bake all 10 ")+target;
    }

    private static String boilerCommand(KitchenEntity kitchen,CookingEngine.Snapshot frame){
        var water=waterBath(frame);
        if(water==null)return null;
        int temp=Math.clamp((int)Math.round(burnerC(kitchen)),90,145);
        return "reduce "+water.token()+" 10 "+temp;
    }

    private static boolean steamerBoiler(KitchenEntity kitchen,String id){
        return id.equals("steamer")&&kitchen.getLevel()!=null
            &&kitchen.getLevel().getBlockState(kitchen.getBlockPos().below()).is(Worktops.block("stove"));
    }

    private static String command(KitchenEntity kitchen,String id,CookingEngine.Snapshot frame,boolean residual){
        var parts=frame.parts();
        CookingEngine.Part bath=null;
        boolean pan=Worktops.pan(id)||id.equals("griddle");
        boolean pot=!pan&&!id.equals("steamer")&&(Worktops.burner(id)||id.equals("rice_cooker"));
        double burner=burnerC(kitchen);
        int power=kitchen.heatPower;
        if(!residual&&steamPot(id)&&steamSystemBase(kitchen,id))return boilerCommand(kitchen,frame);
        if((pot||pan)&&parts.size()==1){
            var p=parts.getFirst();
            if(Liquids511.liquid(p)&&!Liquids511.oil(p)&&p.waterMg()>0&&!p.inputs().isEmpty()
                    &&!CookingEngine.family(p.inputs().getFirst()).equals("egg")&&!p.product().equals("batter")){
                int max=power==1?90:power==2?110:145;
                int temp=limited(Math.min(burner,max),90,max,residual);
                return temp==0?null:"reduce "+p.token()+" 10 "+temp;
            }
        }
        long oil=0;
        for(var p:parts){
            if(pan&&Craft59.fryingOil(p)){
                oil+=p.massMg();
                if(bath==null||p.massMg()>bath.massMg())bath=p;
            }else if(pot&&(Noodles529.broth(p)||Material58.role(p,"milk")&&Liquids511.liquid(p))
                    &&p.waterMg()>.45*p.massMg()&&(bath==null||p.massMg()>bath.massMg()))bath=p;
        }
        if(pan&&(oil==frame.activeMg()||oil*2<frame.activeMg()))bath=null;
        if(bath!=null){
            String tokens=bath.token()+",all";
            if(pan){
                int max=145+power*10;
                int temp=limited(Math.min(burner,max),145,max,residual);
                return temp==0?null:"fry "+tokens+" 10 "+temp;
            }
            boolean simmer=residual||id.equals("clay_pot")||power==1;
            int minimum=simmer?40:90;
            int maximum=simmer?Math.min(100,65+power*10):Math.min(100,70+power*10);
            int temp=limited(Math.min(burner,maximum),minimum,maximum,residual);
            return temp==0?null:(simmer?"simmer ":"boil ")+tokens+" 10 "+temp;
        }
        if(id.equals("oven"))return ovenCommand(kitchen);
        if(id.equals("steamer")){
            if(!residual&&steamerBoiler(kitchen,id)&&kitchen.cookTicks%40==20)return boilerCommand(kitchen,frame);
            int tier=Math.max(0,steamerTier(kitchen));
            int temp=limited(burner,60,steamTemperature(tier),residual);
            return temp==0?null:"steam all 10 "+temp;
        }
        if(id.equals("rice_cooker"))return residual?null:"steam all 10 100";
        int max=100+power*30;
        int temp=limited(Math.min(burner,max),residual?40:100,max,residual);
        return temp==0?null:"pan all sear 10 "+temp;
    }

    private static boolean storeStep(KitchenEntity kitchen,String mode){
        try{
            var table=kitchen.shared();
            table.store("appliance",table.revision(),mode,10);
            kitchen.sync();
            return true;
        }catch(Exception e){
            return false;
        }
    }

    private static void cutSteamStack(KitchenEntity base){
        stopOne(base,2);
        for(var tier:steamerTrays(base))if(tier!=base)stopOne(tier,1);
    }

    private static void fail(KitchenEntity kitchen){
        kitchen.heating=false;
        kitchen.cookTicks=0;
        kitchen.residualTicks=0;
        kitchen.thermal.preheating(false);
        kitchen.thermal.resetRice(ThermalControl.RICE_OFF);
        kitchen.sync();
    }

    private static void tickRice(KitchenEntity kitchen){
        if(++kitchen.cookTicks%20!=0){
            kitchen.setChanged();
            return;
        }
        var thermal=kitchen.thermal;
        var frame=kitchen.shared().snapshot();
        if(blocked(kitchen.meal(),frame,false)==null){
            if(thermal.riceStage()==ThermalControl.RICE_COOK){
                long grain=grainMg(frame),water=freeWaterMg(frame);
                boolean absorbed=water<=Math.max(5000,grain*.12);
                if(thermal.riceTicks()>=480&&absorbed||thermal.riceTicks()>=1080){
                    thermal.resetRice(ThermalControl.RICE_REST);
                }else{
                    String line=riceCommand(frame);
                    if(line==null)thermal.resetRice(ThermalControl.RICE_REST);
                    else{
                        kitchen.heat(kitchen.shared(),line);
                        kitchen.setChanged();
                        return;
                    }
                }
            }
            if(thermal.riceStage()==ThermalControl.RICE_REST){
                String line=thermal.riceTicks()%40==20?riceCommand(frame,40):null;
                if(line!=null)kitchen.heat(kitchen.shared(),line);
                else if(!storeStep(kitchen,"warm")){
                    fail(kitchen);
                    return;
                }
                if(thermal.riceTicks()>=600)thermal.resetRice(ThermalControl.RICE_WARM);
                kitchen.setChanged();
                return;
            }
            if(thermal.riceStage()==ThermalControl.RICE_WARM){
                if(!storeStep(kitchen,"warm"))fail(kitchen);
                else kitchen.setChanged();
                return;
            }
        }
        fail(kitchen);
    }

    static void tick(KitchenEntity kitchen){
        if((!kitchen.heating&&kitchen.residualTicks<=0)||kitchen.getLevel().isClientSide)return;
        String id=Worktops.id(kitchen.getBlockState());
        if(!supported(kitchen,id)||CabinetBlock.open(kitchen.getBlockState())||kitchen.cookTicks<0){
            fail(kitchen);
            return;
        }
        if(kitchen.thermal.preheating()){
            if(++kitchen.cookTicks>=CYCLE)fail(kitchen);
            else if(kitchen.cookTicks%20==0)kitchen.sync();
            else kitchen.setChanged();
            return;
        }
        if(id.equals("rice_cooker")&&kitchen.thermal.riceStage()!=ThermalControl.RICE_OFF){
            tickRice(kitchen);
            return;
        }
        if(kitchen.heating&&kitchen.cookTicks>=CYCLE){
            fail(kitchen);
            return;
        }
        if(++kitchen.cookTicks%20!=0){
            kitchen.setChanged();
            return;
        }
        var table=kitchen.shared();
        var frame=table.snapshot();
        if(kitchen.heating&&steamSystemBase(kitchen,id)&&freeWaterMg(frame)<STEAM_WATER_CUTOFF_MG){
            cutSteamStack(kitchen);
            return;
        }
        if(blocked(table.meal(),frame,false)==null){
            String line=command(kitchen,id,frame,!kitchen.heating);
            if(line==null&&!kitchen.heating)line=carryoverCommand(frame);
            boolean stepped=line!=null;
            if(line!=null)kitchen.heat(table,line);
            else stepped=storeStep(kitchen,"room");
            if(stepped){
                if(kitchen.heating&&kitchen.cookTicks>=CYCLE){
                    kitchen.heating=false;
                    kitchen.cookTicks=0;
                }else if(!kitchen.heating&&--kitchen.residualTicks<=0){
                    kitchen.cookTicks=0;
                }
                kitchen.setChanged();
                return;
            }
        }
        fail(kitchen);
    }

    static String ambient(KitchenEntity kitchen){
        if(!kitchen.heating)return "";
        var meal=kitchen.meal();
        if(meal==null)return "";
        var frame=meal.snapshot();
        if(frame.parts().isEmpty())return kitchen.thermal.preheating()?"steam":"";
        for(var p:frame.parts())if(p.surfaceC()>=200||p.brown()>=.9)return "smoke";
        return switch(Worktops.id(kitchen.getBlockState())){
            case "steamer","rice_cooker","oven" -> "steam";
            case "saucepan","stockpot","clay_pot","small_pot","large_pot",
                 "small_frying_pan","frying_pan","large_frying_pan","wok","griddle" -> {
                for(var p:frame.parts())if(Noodles529.broth(p)||Material58.role(p,"milk"))
                    yield p.surfaceC()>=90?"boil":"steam";
                yield "fry";
            }
            default -> "";
        };
    }
}
