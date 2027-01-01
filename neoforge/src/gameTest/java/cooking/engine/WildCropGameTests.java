package cooking.engine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class WildCropGameTests {
    @GameTest(template="kitchen",skyAccess=true)
    public static void regionalHarvestAndRegrowth(GameTestHelper h){
        var pos=new BlockPos(2,1,2);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(h.absolutePos(pos).north().getCenter());
        var crops=java.util.Map.of("rye","rye_grain","black_pepper","peppercorn","water_dropwort","jp06117",
            "strawberry","jp07012","cumin","cumin_seed","turmeric","turmeric_root","soft_wheat","jp01013");
        crops.forEach((name,food)->{
            boolean wet=name.equals("water_dropwort");
            var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"crop_"+name);
            var crop=(CropBlock)net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(id);
            h.setBlock(pos.below(),wet?Blocks.MUD:Blocks.FARMLAND);
            h.setBlock(pos,crop.getStateForAge(6));
            h.useBlock(pos,player);
            h.assertBlockProperty(pos,CropBlock.AGE,6);
            crop.performBonemeal(h.getLevel(),h.getLevel().random,h.absolutePos(pos),h.getBlockState(pos));
            h.assertBlockProperty(pos,CropBlock.AGE,7);
            h.useBlock(pos,player);
            h.assertItemEntityPresent(Ingredients.item(food),pos,2);
            h.assertItemEntityPresent(crop.asItem(),pos,2);
            h.assertBlockProperty(pos,CropBlock.AGE,0);
            if(wet)h.assertTrue(h.getBlockState(pos).getFluidState().isSource(),"paddy remains flooded");
        });
        h.succeed();
    }

    @GameTest(template="kitchen",skyAccess=true)
    public static void wildHarvest(GameTestHelper h){
        var level=h.getLevel();
        var biomes=level.registryAccess().lookupOrThrow(Registries.BIOME);
        var pos=new BlockPos(2,1,2);
        var p=h.absolutePos(pos);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(p.above().getCenter());
        var seen=new java.util.HashSet<Block>();
        for(var key:java.util.List.of(Biomes.PLAINS,Biomes.TAIGA,Biomes.JUNGLE,Biomes.FOREST,Biomes.SWAMP)){
            var habitat=WildCrops.habitat(biomes.getOrThrow(key));
            boolean wet=habitat==WildCrops.Habitat.WET;
            for(var seed:habitat.seeds){
                var crop=(CropBlock)seed.get().getBlock();
                h.assertTrue(seen.add(crop),"duplicate wild crop "+crop);
                h.setBlock(pos.below(),wet?Blocks.MUD:Blocks.GRASS_BLOCK);
                h.setBlock(pos,Blocks.STONE);
                h.assertFalse(WildCrops.plant(level,p,crop,wet),"must not overwrite terrain");
                h.setBlock(pos,wet?Blocks.WATER:Blocks.AIR);
                h.assertTrue(WildCrops.plant(level,p,crop,wet)&&level.getBlockState(p).canSurvive(level,p),"wild plant "+seed.get());
                h.useBlock(pos,player);
                h.assertItemEntityPresent(seed.get(),pos,2);
                h.assertTrue(wet?level.getFluidState(p).isSource():level.isEmptyBlock(p),"wild harvest leaves bed intact");
            }
        }
        var registered=net.minecraft.core.registries.BuiltInRegistries.BLOCK.keySet().stream()
            .filter(k->k.getNamespace().equals(CookingMod.ID)&&k.getPath().startsWith("crop_")).count();
        h.assertTrue(seen.size()==registered&&seen.size()==111,"every registered crop must have a habitat, including the new grains and herbs");
        h.succeed();
    }
}
