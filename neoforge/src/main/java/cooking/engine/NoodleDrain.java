package cooking.engine;

import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Straining and loosening noodles in a pot. Broth either stays in the pot or is discarded at a sink. */
final class NoodleDrain {
    private NoodleDrain() {}
    static void register(){NeoForge.EVENT_BUS.addListener(NoodleDrain::rightClick);}

    private static CookingEngine.Part noodleAt(CurryModel.Meal meal,String token,int x,int z){
        CookingEngine.Part hit=null;
        for(var p:meal.snapshot().parts())if(p.token().equals(token)&&Noodles529.noodle(p))hit=p;
        if(hit!=null)return hit;
        String contained=null,nearby=null;
        int top=-1;
        long distance=Long.MAX_VALUE;
        for(var b:meal.qualityBlocks()){
            if(b.token()==null)continue;
            CookingEngine.Part strand=null;
            for(var p:meal.snapshot().parts())if(p.token().equals(b.token())&&Noodles529.noodle(p)){strand=p;break;}
            if(strand==null)continue;
            boolean contains=x>=b.x()&&x<b.x()+b.w()&&z>=b.z()&&z<b.z()+b.d();
            if(contains){
                if(b.y()+b.h()>top){top=b.y()+b.h();contained=strand.token();}
            }else{
                long dx=x-(b.x()+b.w()/2),dz=z-(b.z()+b.d()/2),d2=dx*dx+dz*dz;
                if(d2<distance){distance=d2;nearby=strand.token();}
            }
        }
        String choice=contained==null?nearby:contained;
        return meal.snapshot().parts().stream()
            .filter(p->Noodles529.noodle(p)&&(choice==null||p.token().equals(choice)))
            .max(Comparator.comparingLong(CookingEngine.Part::massMg)).orElse(null);
    }

    private static boolean pot(KitchenEntity kitchen){
        String id=Worktops.id(kitchen.getBlockState());
        return Worktops.burner(id)&&!Worktops.pan(id);
    }

    private static boolean sinkBeside(KitchenEntity kitchen){
        for(var direction:Direction.Plane.HORIZONTAL){
            if(kitchen.getLevel().getBlockState(kitchen.getBlockPos().relative(direction)).is(Worktops.block("sink")))return true;
            if(kitchen.getLevel().getBlockState(kitchen.getBlockPos().below().relative(direction)).is(Worktops.block("sink")))return true;
        }
        return false;
    }

    static boolean scoop(KitchenEntity kitchen,Player player,int x,int z,int height,CookingEngine.Part part){
        return Carry.use(kitchen,player,x,z,height,part.token(),KitchenTools.workingHand(player));
    }

    static void drain(KitchenEntity kitchen,Player player)throws Exception{
        Craft59.check(sinkBeside(kitchen),"隣にシンクを置いてください");
        var table=kitchen.shared();
        long revision=table.revision(),before=table.snapshot().activeMg();
        var liquid=new ArrayList<CookingEngine.Part>();
        for(var p:table.snapshot().parts())if(Noodles529.broth(p))liquid.add(p);
        Craft59.check(!liquid.isEmpty(),"湯切りする汁がありません");
        var next=CurryModel.Meal.load(table.meal().save());
        long drained=0;
        for(var p:liquid){
            drained+=p.massMg();
            next.dispatch(p.token(),p.massMg());
        }
        Craft59.check(next.snapshot().activeMg()+drained==before,"汁の重さが一致しません");
        Craft59.check(kitchen.shared()==table&&table.revision()==revision,"調理台が変わりました。選び直してください");
        kitchen.lastTarget="";
        kitchen.replace(table.withMeal(next));
        player.displayClientMessage(Component.literal(drained/1000.+" g の汁をシンクに流しました"),true);
    }

    private static void rightClick(PlayerInteractEvent.RightClickBlock event){
        if(event.getHand()!=InteractionHand.MAIN_HAND||event.getFace()!=Direction.UP)return;
        if(!(event.getLevel().getBlockEntity(event.getPos()) instanceof KitchenEntity root)||!pot(root))return;
        var player=event.getEntity();
        var hand=KitchenTools.workingHand(player);
        var stack=player.getItemInHand(hand);
        String tool=KitchenTools.id(stack);
        if(!tool.equals("strainer")&&!tool.equals("chopsticks_cook"))return;
        var point=event.getHitVec().getLocation();
        var food=FoodHit.at(root,point);
        var kitchen=food==null?DishLayout.pick(root,point):food.dish();
        if(kitchen==null||!pot(kitchen)||kitchen.meal()==null)return;
        int local=food==null?kitchen.cell(point):food.cell();
        int x=local&31,z=local>>5&31;
        String token=food==null?KitchenTools.target(kitchen.meal(),x,z):food.token();
        var noodle=noodleAt(kitchen.meal(),token,x,z);
        if(noodle==null)return;
        boolean shifted=player.isShiftKeyDown()&&!KitchenTools.dual(player);
        boolean loosen=tool.equals("chopsticks_cook")&&shifted;
        boolean drain=tool.equals("strainer")&&shifted&&!Carry.loaded(stack);
        boolean scoop=tool.equals("strainer")&&!shifted&&!Carry.loaded(stack);
        if(!loosen&&!drain&&!scoop)return;
        var level=event.getLevel();
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
        if(level.isClientSide)return;
        if(!kitchen.allowed(player)||player.getCooldowns().isOnCooldown(stack.getItem()))return;
        try{
            boolean done;
            if(loosen){
                done=kitchen.perform(player,kitchen.version(),"loosen "+noodle.token()+" 65");
                if(done)KitchenMotion.play(player,kitchen,"stir",local);
            }else{
                if(drain){drain(kitchen,player);done=true;}
                else done=scoop(kitchen,player,x,z,food==null?31:food.y(),noodle);
                if(done)KitchenMotion.play(player,kitchen,"drain",local,hand);
            }
            if(done){
                player.getCooldowns().addCooldown(stack.getItem(),12);
                Hygiene.soil(stack);
            }
        }catch(Exception|AssertionError e){
            player.displayClientMessage(Component.literal("麺を湯切りできません: "+e.getMessage()),true);
        }
    }
}
