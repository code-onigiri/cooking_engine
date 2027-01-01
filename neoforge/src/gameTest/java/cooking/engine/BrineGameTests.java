package cooking.engine;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class BrineGameTests {
    @GameTest(template="kitchen")
    public static void seawaterSaltAndNigari(GameTestHelper h) {
        var level=h.getLevel();
        var recipes=level.getRecipeManager();
        var evaporation=(SmeltingRecipe)recipes.byKey(ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"seawater_evaporation"))
                .orElseThrow().value();
        var seawater=new ItemStack(Brine.seawater());
        var input=new SingleRecipeInput(seawater);
        h.assertTrue(evaporation.matches(input,level),"bottled seawater smelts");
        h.assertTrue(evaporation.assemble(input,level.registryAccess()).is(Brine.brine()),"evaporation yields brine");

        var pos=new net.minecraft.core.BlockPos(2,1,2);
        h.setBlock(pos,ProcessingBlock.block(SupplyGuide.Station.BATCH_KETTLE));
        var crystalizer=h.makeMockPlayer(GameType.SURVIVAL);
        crystalizer.setPos(h.absolutePos(pos).above().getCenter());
        crystalizer.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Brine.brine()));
        h.useBlock(pos,crystalizer);
        h.assertTrue(crystalizer.getMainHandItem().isEmpty(),"batch kettle accepts brine");
        h.useBlock(pos,crystalizer);
        ProcessingBlock.Bin bin=h.getBlockEntity(pos);
        var tag=bin.saveCustomOnly(level.registryAccess());
        h.assertTrue(tag.getString("Product").equals("salt"),"brine crystallizes in the batch kettle");
        tag.putLong("Ready",level.getGameTime()-1);
        bin.loadCustomOnly(tag,level.registryAccess());
        h.useBlock(pos,crystalizer);
        h.assertTrue(crystalizer.getInventory().countItem(Ingredients.item("salt"))==1,"crystallization yields salt");
        h.assertTrue(crystalizer.getInventory().countItem(Brine.NIGARI.get())==1,"crystallization leaves nigari");

        var biomes=level.registryAccess().lookupOrThrow(Registries.BIOME);
        h.assertTrue(Brine.ocean(biomes.getOrThrow(Biomes.OCEAN)),"ocean biomes allow seawater");
        h.assertFalse(Brine.ocean(biomes.getOrThrow(Biomes.PLAINS)), "ordinary water biomes do not allow seawater");

        h.setBlock(pos,Blocks.WATER);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(pos).above().getCenter());
        player.setXRot(90);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.GLASS_BOTTLE));
        var use=new PlayerInteractEvent.RightClickItem(player,InteractionHand.MAIN_HAND);
        NeoForge.EVENT_BUS.post(use);
        h.assertFalse(use.isCanceled(),"ordinary water remains available to vanilla bottles");
        var result=player.getMainHandItem().use(level,player,InteractionHand.MAIN_HAND);
        h.assertTrue(result.getObject().is(Items.POTION),"ordinary water still fills a water potion");
        h.succeed();
    }
}
