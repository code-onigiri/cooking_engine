package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class OrchardGameTests {
    @GameTest(template="kitchen",skyAccess=true)
    public static void fruitRegrowsWithoutDestroyingNeighbours(GameTestHelper h){
        var base=new BlockPos(2,1,2);
        var level=h.getLevel();
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var shoot=(Orchard.Shoot)BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"lemon_sapling"));
        var pos=h.absolutePos(base);
        var fruit=base.above(2).north();
        h.setBlock(base.below(),Blocks.DIRT);
        h.setBlock(base,shoot);
        h.setBlock(fruit,Blocks.STONE);
        shoot.performBonemeal(level,level.random,pos,h.getBlockState(base));
        h.assertBlockPresent(shoot,base);
        h.assertBlockPresent(Blocks.STONE,fruit);
        h.setBlock(fruit,Blocks.AIR);
        shoot.performBonemeal(level,level.random,pos,h.getBlockState(base));
        h.assertBlockPresent(Blocks.ACACIA_LOG,base);
        var crown=(Orchard.Crown)h.getBlockState(fruit).getBlock();
        player.setPos(h.absolutePos(fruit).north().below().getCenter());
        for(int year=0;year<2;year++){
            for(int age=0;age<3;age++){
                h.useBlock(fruit,player);
                h.assertBlockProperty(fruit,BlockStateProperties.AGE_3,age);
                crown.performBonemeal(level,level.random,h.absolutePos(fruit),h.getBlockState(fruit));
            }
            h.useBlock(fruit,player);
            h.assertBlockProperty(fruit,BlockStateProperties.AGE_3,0);
            h.assertItemEntityPresent(Ingredients.item("jp07155"),fruit,2);
        }
        h.succeed();
    }

    @GameTest(template="kitchen")
    public static void interchangeableVegetables(GameTestHelper h){
        var level=h.getLevel();
        var recipes=level.getRecipeManager();
        for(var id:java.util.List.of("onion","tomato","grain","jp06061")){
            var crop=switch(id){case "grain" -> "rice";case "jp06061" -> "cabbage";default -> id;};
            var tag=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,ResourceLocation.fromNamespaceAndPath("c","crops/"+crop));
            h.assertTrue(Ingredients.sample(id).is(tag),"local ingredient usable in shared recipes: "+crop);
        }
        if(net.neoforged.fml.ModList.get().isLoaded("farmersdelight")){
            var onion=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("farmersdelight","onion"));
            var slice=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("farmersdelight","salmon_slice"));
            h.assertTrue(Ingredients.available(new ItemStack(slice))*2==Ingredients.available(new ItemStack(Items.SALMON)),"FD fillets conserve whole-fish mass");
            var rice=recipes.byKey(ResourceLocation.fromNamespaceAndPath("farmersdelight","cooking/cooked_rice")).orElseThrow();
            h.assertTrue(rice.value().getIngredients().getFirst().test(Ingredients.sample("grain")),"polished rice fits the actual FD pot");
            var pos=new BlockPos(2,1,2);
            h.setBlock(pos,Worktops.block("cutting_board"));
            var player=h.makeMockPlayer(GameType.SURVIVAL);
            player.setPos(h.absolutePos(pos).above().getCenter());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(onion));
            h.useBlock(pos,player);
            KitchenEntity board=h.getBlockEntity(pos);
            h.assertTrue(player.getMainHandItem().isEmpty()&&board.meal().snapshot().parts().getFirst().inputs().contains("onion"),"FD onion becomes one real portion");
        }
        h.succeed();
    }
}
