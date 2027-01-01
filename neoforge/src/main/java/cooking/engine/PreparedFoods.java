package cooking.engine;

import java.io.*;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

final class PreparedFoods {
    private static final String KEY="cooking_engine:prepared";

    static void items(Consumer<ItemStack> add){
        var resource=PreparedFoods.class.getResourceAsStream("/cooking/prepared.bin");
        try(var in=new DataInputStream(new BufferedInputStream(resource))){
            for(int n=in.readInt();n>0;n--){
                var label=SupplyGuide.translated(in.readUTF());
                boolean plate=in.readBoolean();
                byte[] data=new byte[in.readInt()];
                in.readFully(data);
                var stack=PortableMeal.pack(data,plate,label);
                if(!plate)CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putBoolean(KEY,true));
                add.accept(stack);
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    static boolean ingredient(ItemStack stack){
        return stack.is(CookingMod.HAND_FOOD.get())&&stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(KEY);
    }
    static void serve(KitchenEntity kitchen,Player player,int cell){
        var hand=player.getMainHandItem();
        try{
            Craft59.check(!Freshness.spoiled(hand,player),"料理が傷んでいます");
            // A bite may already have been taken. Transfer only the actual remaining portion.
            var source=PortableMeal.read(hand.get(DataComponents.CUSTOM_DATA));
            var parts=source.snapshot().parts();
            Craft59.check(parts.size()==1,"食材を一つずつ盛り付けてください");
            var part=parts.getFirst();
            boolean liquid=Liquids511.needsSpoon(part,source.qualityBlocks());
            var table=kitchen.shared();
            var dest=CurryModel.Meal.load(table.meal().save());
            long before=dest.snapshot().activeMg();
            dest.receive(liquid?"pour":"layer",source.dispatch(part.token(),part.massMg()),cell%32,cell/32);
            Craft59.check(dest.snapshot().activeMg()==before+part.massMg(),"移した食材の重さが一致しません");
            Craft59.check(dest.save().length<=256*1024,"調理履歴が長すぎます");
            kitchen.lastFood=part.inputs().isEmpty()?"":part.inputs().getFirst();
            kitchen.lastTarget=dest.snapshot().parts().getLast().token();
            kitchen.replace(table.withMeal(dest));
            if(!player.isCreative())hand.shrink(1);
            KitchenMotion.play(player,kitchen,liquid?"pour":"place",cell);
        }catch(Exception e){
            player.displayClientMessage(Component.literal("盛り付けできません: "+e.getMessage()),true);
        }
    }
}
