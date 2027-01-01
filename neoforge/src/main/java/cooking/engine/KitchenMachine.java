package cooking.engine;

import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

/** Stateless-looking kitchen machines; settings live in the block entity and food in the meal ledger. */
final class KitchenMachine {
    private static final String[] MIXER={"挽く","混ぜる","乳化"};
    private static final int[] THICKNESS={1,2,3,4,6,8};
    private static final int[] WIDTH={1,2,3,4,6,8,10,12};
    private int mode;
    private int thickness=1,width=2;

    void save(CompoundTag tag) {
        if(mode!=0)tag.putInt("MachineMode",mode);
        if(thickness!=1)tag.putInt("MachineThickness",thickness);
        if(width!=2)tag.putInt("MachineWidth",width);
    }

    void load(CompoundTag tag) {
        mode=Math.floorMod(tag.getInt("MachineMode"),MIXER.length);
        thickness=tag.contains("MachineThickness")?Math.floorMod(tag.getInt("MachineThickness"),THICKNESS.length):1;
        width=tag.contains("MachineWidth")?Math.floorMod(tag.getInt("MachineWidth"),WIDTH.length):2;
    }

    String hint(KitchenEntity kitchen) {
        return switch(Worktops.id(kitchen.getBlockState())){
            case "mixer" -> "ミキサー · "+MIXER[mode]+" · Shift+右クリックで切替";
            case "pasta_machine" -> "パスタマシン · 厚さ"+THICKNESS[thickness]+" · 幅"+WIDTH[width]+" mm · 左:厚さ 右:幅";
            default -> "";
        };
    }

    boolean use(KitchenEntity kitchen,Player player,BlockHitResult hit) {
        String machine=Worktops.id(kitchen.getBlockState());
        boolean pasta=machine.equals("pasta_machine");
        if(!pasta&&!machine.equals("mixer"))return false;
        if(player.level().isClientSide)return true;
        if(!kitchen.allowed(player))return true;
        if(player.isShiftKeyDown()){
            if(pasta){
                if(left(kitchen,hit))thickness=(thickness+1)%THICKNESS.length;
                else width=(width+1)%WIDTH.length;
            }else mode=(mode+1)%MIXER.length;
            kitchen.sync();
            player.displayClientMessage(Component.literal(hint(kitchen)),true);
            return true;
        }
        if(pasta)pasta(kitchen,player,hit);
        else mixer(kitchen,player,hit);
        return true;
    }

    private boolean mixer(KitchenEntity kitchen,Player player,BlockHitResult hit) {
        var parts=kitchen.meal().snapshot().parts();
        if(parts.isEmpty())return refuse(player,"ミキサーに材料を入れてください");
        if(mode==0){
            String target=targetAt(kitchen,hit,p->!Liquids511.liquid(p));
            if(target==null)return refuse(player,"挽ける固形の材料を入れてください");
            return crank(kitchen,player,hit,"grind "+target+" 65","stir");
        }
        if(parts.size()<2)return refuse(player,mode==1?"混ぜる材料を2つ以上入れてください":"水と油の材料を入れてください");
        if(parts.size()>24)return refuse(player,"一度に入れる材料が多すぎます");
        String ids=parts.stream().map(CookingEngine.Part::token).collect(Collectors.joining(","));
        return mode==1?crank(kitchen,player,hit,"blend "+ids+" 70","stir")
            :crank(kitchen,player,hit,"phase "+ids+" emulsify 20","stir");
    }

    private boolean pasta(KitchenEntity kitchen,Player player,BlockHitResult hit) {
        if(kitchen.meal().snapshot().parts().isEmpty())return refuse(player,"パスタマシンに生地を入れてください");
        String target=targetAt(kitchen,hit,p->!Liquids511.liquid(p));
        if(target==null)return refuse(player,"生地か固形の材料を入れてください");
        int[] shape=shape(kitchen.meal(),target);
        if(shape[0]<=0)return refuse(player,"材料の形を読み取れません");
        int sheet=THICKNESS[thickness];
        if(shape[0]>sheet)return crank(kitchen,player,hit,"rollingpin "+target+" "+sheet,"roll");
        var part=kitchen.meal().snapshot().parts().stream().filter(p->p.token().equals(target)).findFirst().orElseThrow();
        if(Noodles529.noodle(part)||Material58.role(part,"flour")||Material58.role(part,"dough"))
            return crank(kitchen,player,hit,"noodle "+target+" width "+WIDTH[width],"cut");
        if(shape[1]<3)return refuse(player,"切る前に材料を薄く広げてください");
        int cutter=WIDTH[width];
        int count=Math.clamp((int)Math.round(shape[1]/(1+cutter*.42)),2,(shape[1]+1)/2);
        return crank(kitchen,player,hit,"knife "+target+" shave "+count,"cut");
    }

    private boolean crank(KitchenEntity kitchen,Player player,BlockHitResult hit,String command,String motion) {
        boolean done=kitchen.perform(player,kitchen.version(),command);
        if(done)KitchenMotion.play(player,kitchen,motion,kitchen.cell(hit));
        return done;
    }

    private static boolean refuse(Player player,String message) {
        player.displayClientMessage(Component.literal(message),true);
        return false;
    }

    private static int[] shape(CurryModel.Meal meal,String token) {
        int left=32,right=-1,front=32,back=-1,low=32,high=2;
        for(var b:meal.blocks())if(token.equals(b.token())){
            left=Math.min(left,b.x());right=Math.max(right,b.x()+b.w());
            front=Math.min(front,b.z());back=Math.max(back,b.z()+b.d());
            low=Math.min(low,b.y());high=Math.max(high,b.y()+b.h()-1);
        }
        return new int[]{high<low?0:high-low+1,right<0?0:back-front};
    }

    private static String targetAt(KitchenEntity kitchen,BlockHitResult hit,Predicate<CookingEngine.Part> accept) {
        var parts=kitchen.meal().snapshot().parts();
        var direct=FoodHit.at(kitchen,hit.getLocation());
        if(direct!=null)for(var p:parts)if(p.token().equals(direct.token())&&accept.test(p))return p.token();
        int cell=kitchen.cell(hit),cx=cell%32,cz=cell/32%32;
        String best=null;
        double nearest=Double.MAX_VALUE;
        long mass=0;
        for(var p:parts){
            if(!accept.test(p))continue;
            double distance=Double.MAX_VALUE;
            for(var b:kitchen.meal().blocks())if(p.token().equals(b.token())){
                double dx=cx<b.x()?b.x()-cx:cx>=b.x()+b.w()?cx-b.x()-b.w()+1:0;
                double dz=cz<b.z()?b.z()-cz:cz>=b.z()+b.d()?cz-b.z()-b.d()+1:0;
                distance=Math.min(distance,dx*dx+dz*dz);
            }
            if(distance==Double.MAX_VALUE)distance=1024;
            if(distance<nearest||distance==nearest&&p.massMg()>mass){
                best=p.token();nearest=distance;mass=p.massMg();
            }
        }
        return best;
    }

    private static boolean left(KitchenEntity kitchen,BlockHitResult hit) {
        Direction facing=kitchen.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        Direction left=facing.getClockWise();
        var pos=hit.getBlockPos();
        double x=hit.getLocation().x-pos.getX()-.5,z=hit.getLocation().z-pos.getZ()-.5;
        return x*left.getStepX()+z*left.getStepZ()>0;
    }
}
