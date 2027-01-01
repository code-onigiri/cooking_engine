package cooking.engine;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Physical gestures for the existing portable pan BlockItems. Block interactions stay owned by KitchenBlock/Carry. */
final class HandPan {
    private static final String MODE="cooking_engine:pan_mode",SAVED="CookingTable";
    private static final String SCRAPE="副手にゴムべらを持ってこそげ取ってください";

    static void register(IEventBus bus){
        NeoForge.EVENT_BUS.addListener(HandPan::rightClick);
        NeoForge.EVENT_BUS.addListener(HandPan::tooltip);
    }

    private static boolean pan(ItemStack stack){
        return stack.getItem() instanceof BlockItem item&&item.getBlock() instanceof KitchenBlock
            &&Worktops.pan(Worktops.id(item.getBlock().defaultBlockState()));
    }

    private static PanOps.Gesture mode(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        int index=data==null?0:data.copyTag().getInt(MODE);
        return PanOps.Gesture.values()[Math.floorMod(index,PanOps.Gesture.values().length)];
    }

    private static void cycle(Player player,ItemStack stack){
        int next=(mode(stack).ordinal()+1)%PanOps.Gesture.values().length;
        var gesture=PanOps.Gesture.values()[next];
        if(!player.level().isClientSide){
            CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putInt(MODE,next));
            player.displayClientMessage(Component.literal("フライパン操作 ・ "+gesture.label()+"  "+(next+1)+"/"+PanOps.Gesture.values().length),true);
        }
    }

    private static int intensity(Player player){
        double travel=Math.hypot(player.getX()-player.xo,player.getZ()-player.zo);
        double turn=Math.abs(Mth.wrapDegrees(player.getYRot()-player.yRotO))+Math.abs(player.getXRot()-player.xRotO);
        int value=(int)Math.round(20+travel*190+turn*3.2+(player.isSprinting()?7:0));
        return Math.clamp(value,5,100);
    }

    private static int[] direction(Player player,boolean followFeet){
        double mx=player.getX()-player.xo,mz=player.getZ()-player.zo;
        double length=Math.hypot(mx,mz);
        if(followFeet&&length>.015)return new int[]{(int)Math.round(mx/length*4),(int)Math.round(mz/length*4)};
        double yaw=Math.toRadians(player.getYRot());
        return new int[]{(int)Math.round(-Math.sin(yaw)*4),(int)Math.round(Math.cos(yaw)*4)};
    }

    private static SharedTable table(ItemStack stack)throws Exception{
        var data=stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if(data==null||!data.contains(SAVED))return null;
        return SharedTable.load(data.copyTag().getByteArray(SAVED));
    }

    private static void act(Player player,ItemStack stack,PanOps.Gesture gesture){
        try{
            var table=table(stack);
            Craft59.check(table!=null&&table.meal().snapshot().activeMg()>0,"フライパンは空です");
            int strength=intensity(player);
            boolean feet=gesture==PanOps.Gesture.SHAKE||gesture==PanOps.Gesture.JUMP;
            int[] direction=direction(player,feet);
            var staged=PanOps.copy(table.meal());
            var result=PanOps.apply(staged,gesture,direction[0],direction[1],strength);
            byte[] bytes=table.withMeal(staged).save();
            Craft59.check(bytes.length<=256*1024,"調理履歴が長すぎます");
            CustomData.update(DataComponents.BLOCK_ENTITY_DATA,stack,tag->tag.putByteArray(SAVED,bytes));
            motion(player,gesture,strength);
            String text=result.effect();
            if(result.spilledMg()>0)text+=" ・ こぼれ "+CookingEngine.fmt(result.spilledMg()/1000.)+" g";
            if(result.residueMg()>0)text+=" ・ 付着 "+CookingEngine.fmt(result.residueMg()/1000.)+" g ・ "+SCRAPE;
            player.displayClientMessage(Component.literal(text),true);
        }catch(Exception|AssertionError e){
            String reason=e.getMessage();
            player.displayClientMessage(Component.literal("フライパンを操作できません: "+(reason==null?"食材の状態を確認してください":reason)),true);
        }
    }

    private static void motion(Player player,PanOps.Gesture gesture,int intensity){
        String verb=switch(gesture){
            case SHAKE -> KitchenMotion.PAN_SHAKE;
            case TILT -> KitchenMotion.PAN_TILT;
            default -> KitchenMotion.PAN_FLICK;
        };
        KitchenMotion.pan(player,verb,intensity/100.);
    }

    private static void rightClick(PlayerInteractEvent.RightClickItem event){
        if(event.getHand()!=InteractionHand.MAIN_HAND)return;
        var player=event.getEntity();
        var stack=event.getItemStack();
        if(!pan(stack)||player.isSpectator())return;
        if(player.pick(player.blockInteractionRange(),1,false).getType()!=HitResult.Type.MISS)return;
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
        if(event.getLevel().isClientSide)return;
        if(player.getCooldowns().isOnCooldown(stack.getItem()))return;
        if(player.isShiftKeyDown())cycle(player,stack);
        else act(player,stack,mode(stack));
        player.getCooldowns().addCooldown(stack.getItem(),6);
    }

    private static void tooltip(ItemTooltipEvent event){
        var stack=event.getItemStack();
        if(!pan(stack))return;
        event.getToolTip().add(Component.literal("フライパン操作： "+mode(stack).label()).withColor(0xF5C577));
        event.getToolTip().add(SupplyGuide.translated("空中で右クリック：実行 / Shift+右クリック：操作変更").withColor(0xAAAAAA));
    }
}
