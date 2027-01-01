package cooking.engine;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

final class Cookbook extends Item {
    Cookbook(){super(new Properties().stacksTo(1));}

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand){
        if(level.isClientSide) KitchenClient.open(null);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }

    @Override public InteractionResult useOn(UseOnContext context){
        var level=context.getLevel();
        var pos=context.getClickedPos();
        if(level.isClientSide) KitchenClient.open(level.getBlockEntity(pos) instanceof KitchenEntity ? pos : null);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
