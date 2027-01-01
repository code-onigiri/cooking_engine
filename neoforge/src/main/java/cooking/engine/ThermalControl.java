package cooking.engine;

import net.minecraft.nbt.CompoundTag;

/** Persistent thermal state for one appliance block. Temperatures are Celsius. */
final class ThermalControl {
    static final int LOWER=0,BOTH=1,UPPER=2;
    static final int RICE_OFF=0,RICE_COOK=1,RICE_REST=2,RICE_WARM=3;

    private static final String MODE="ThermalMode",CAVITY="ThermalCavityC",BURNER="ThermalBurnerC",
        POWER="ThermalPower",PREHEAT="ThermalPreheat",BOOST="ThermalPreheatBoost",
        RICE_STAGE="ThermalRiceStage",RICE_TICKS="ThermalRiceTicks";

    private int mode=BOTH;
    private double cavityC=20,burnerC=20,preheatBoost;
    private int power=3;
    private boolean powerSeeded,powerTagged,preheating;
    private int riceStage=RICE_OFF,riceTicks;
    private boolean portable;

    int mode(){return mode;}
    void mode(int next){mode=Math.clamp(next,LOWER,UPPER);}
    double cavityC(){return cavityC;}
    double burnerC(){return burnerC;}
    int power(){return power;}
    boolean powerSeeded(){return powerSeeded;}
    void power(int next){power=Math.clamp(next,1,3);powerSeeded=true;powerTagged=true;}
    boolean preheating(){return preheating;}
    void preheating(boolean next){preheating=next;}
    double preheatBoost(){return preheatBoost;}
    int riceStage(){return riceStage;}
    void riceStage(int next){riceStage=Math.clamp(next,RICE_OFF,RICE_WARM);}
    int riceTicks(){return riceTicks;}
    void resetRice(int stage){riceStage(stage);riceTicks=0;}

    /** Convert hot cavity air into a short warm-up credit. It survives opening the door,
     * then decays naturally instead of depending on the preheat switch still being on. */
    void capturePreheat(int setpointC){
        double span=Math.max(1,setpointC-20);
        preheatBoost=Math.max(preheatBoost,25*Math.clamp((cavityC-20)/span,0,1));
    }

    /** Move accumulated cavity heat into the first bake and account for the cold load. */
    void beginBake(int setpointC){
        capturePreheat(setpointC);
        cavityC=Math.max(20,cavityC*.78+20*.22);
        preheating=false;
    }

    void save(CompoundTag tag){
        if(mode!=BOTH)tag.putInt(MODE,mode);
        if(Math.abs(cavityC-20)>.01)tag.putDouble(CAVITY,cavityC);
        if(!portable&&Math.abs(burnerC-20)>.01)tag.putDouble(BURNER,burnerC);
        if(power!=3)tag.putInt(POWER,power);
        if(preheating)tag.putBoolean(PREHEAT,true);
        if(preheatBoost>.01)tag.putDouble(BOOST,preheatBoost);
        if(riceStage!=RICE_OFF)tag.putInt(RICE_STAGE,riceStage);
        if(riceTicks!=0)tag.putInt(RICE_TICKS,riceTicks);
    }

    void load(CompoundTag tag){
        mode=tag.contains(MODE)?Math.clamp(tag.getInt(MODE),LOWER,UPPER):BOTH;
        cavityC=Math.clamp(tag.contains(CAVITY)?tag.getDouble(CAVITY):20,0,350);
        burnerC=Math.clamp(tag.contains(BURNER)?tag.getDouble(BURNER):20,0,350);
        powerTagged=tag.contains(POWER);
        power=powerTagged?Math.clamp(tag.getInt(POWER),1,3):3;
        powerSeeded=false;
        preheating=tag.getBoolean(PREHEAT);
        preheatBoost=Math.clamp(tag.getDouble(BOOST),0,30);
        riceStage=Math.clamp(tag.getInt(RICE_STAGE),RICE_OFF,RICE_WARM);
        riceTicks=Math.max(0,tag.getInt(RICE_TICKS));
    }

    private static double approach(double current,double target,double tau,double seconds){
        return target+(current-target)*Math.exp(-seconds/tau);
    }

    static double powerTarget(String vessel,int power){
        boolean pan=Worktops.pan(vessel)||vessel.equals("griddle");
        return switch(power){
            case 1 -> pan?125:110;
            case 2 -> pan?180:160;
            default -> pan?240:220;
        };
    }

    private static KitchenEntity above(KitchenEntity kitchen){
        return kitchen.getLevel().getBlockEntity(kitchen.getBlockPos().above()) instanceof KitchenEntity up?up:null;
    }

    static void tick(KitchenEntity kitchen){
        var level=kitchen.getLevel();
        if(level==null||level.isClientSide||kitchen.isRemoved())return;
        var thermal=kitchen.thermal;
        String id=Worktops.id(kitchen.getBlockState());
        thermal.portable=Worktops.portable(id);
        if(id.equals("stove")){
            var vessel=above(kitchen);
            if(!thermal.powerSeeded){
                thermal.power=thermal.powerTagged?thermal.power:
                    vessel!=null&&Worktops.burner(Worktops.id(vessel.getBlockState()))?vessel.heatPower:kitchen.heatPower;
                thermal.powerSeeded=true;
            }
            kitchen.heatPower=thermal.power;
            if(vessel!=null&&Worktops.burner(Worktops.id(vessel.getBlockState())))vessel.heatPower=thermal.power;
        }else if(Worktops.burner(id)||Worktops.independent(id)&&!id.equals("oven")&&!id.equals("rice_cooker")){
            int power=kitchen.heatPower;
            var pos=kitchen.getBlockPos().below();
            for(int depth=0;depth<3&&level.getBlockEntity(pos) instanceof KitchenEntity below
                    &&Worktops.id(below.getBlockState()).equals("steamer");depth++)pos=pos.below();
            if(Appliance.steamPot(Worktops.id(level.getBlockState(pos))))pos=pos.below();
            if(level.getBlockEntity(pos) instanceof KitchenEntity stove
                    &&Worktops.id(stove.getBlockState()).equals("stove")&&stove.thermal.powerSeeded()){
                power=stove.thermal.power();
                kitchen.heatPower=power;
            }
            int tier=id.equals("steamer")?Appliance.steamerTier(kitchen):-1;
            double target=!kitchen.heating?20:tier>0?Appliance.steamTemperature(tier):powerTarget(id,power);
            thermal.burnerC=approach(thermal.burnerC,target,kitchen.heating?7:22,.5);
        }
        if(id.equals("oven")){
            double target=kitchen.heating?kitchen.ovenC:20;
            double tau=kitchen.thermal.mode==BOTH?34:42;
            thermal.cavityC=approach(thermal.cavityC,target,tau,.5);
            if(thermal.preheatBoost>0)thermal.preheatBoost=Math.max(0,thermal.preheatBoost-.08);
        }
        if(id.equals("rice_cooker")){
            if(kitchen.heating&&thermal.riceStage!=RICE_OFF){
                if(thermal.riceTicks<Integer.MAX_VALUE)thermal.riceTicks++;
                double target=thermal.riceStage==RICE_COOK?powerTarget(id,kitchen.heatPower):60;
                thermal.burnerC=approach(thermal.burnerC,target,7,.5);
            }else if(!kitchen.heating)thermal.resetRice(RICE_OFF);
        }
        if(!kitchen.heating&&thermal.preheating)thermal.preheating=false;
    }

    /** Short client-facing thermal status; blank when there is nothing useful to report. */
    String status(KitchenEntity kitchen){
        String id=Worktops.id(kitchen.getBlockState());
        if(id.equals("oven")){
            String element=SupplyGuide.local(mode==LOWER?"下火":mode==UPPER?"上火":"両火");
            if(!kitchen.heating&&cavityC<30)return "  ・ "+element;
            return "  ・ "+SupplyGuide.local("庫内 ")+Math.round(cavityC)+"℃ · "+element+(preheating?" · "+SupplyGuide.local("予熱中"):"");
        }
        if(id.equals("steamer")){
            int tier=Appliance.steamerTier(kitchen);
            if(!kitchen.heating||tier<0)return "";
            return "  ・ "+SupplyGuide.local("蒸気 ")+Appliance.steamTemperature(tier)+"℃ · "+(tier+1)+"/3"+SupplyGuide.local("段");
        }
        if(id.equals("rice_cooker")){
            return switch(riceStage){
                case RICE_COOK -> "  ・ "+SupplyGuide.local("炊飯中");
                case RICE_REST -> "  ・ "+SupplyGuide.local("蒸らし ")+Math.max(0,(600-riceTicks)/20)+SupplyGuide.local("秒");
                case RICE_WARM -> "  ・ "+SupplyGuide.local("保温 ")+Math.round(Math.max(20,Math.min(60,burnerC)))+"℃";
                default -> "";
            };
        }
        if(Worktops.burner(id)||id.equals("stove"))
            return kitchen.heating||burnerC>=30?"  ・ "+SupplyGuide.local("火口 ")+Math.round(burnerC)+"℃":"";
        return "";
    }
}
