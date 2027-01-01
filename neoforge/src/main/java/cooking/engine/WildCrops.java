package cooking.engine;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

final class WildCrops extends Feature<NoneFeatureConfiguration> {
    static final List<DeferredItem<ItemNameBlockItem>> starters=new ArrayList<>();
    enum Habitat {
        FIELD("平原・草地"), FOREST("森林"), COOL("タイガ・山地"), WARM("サバンナ・ジャングル"), WET("川・沼地");
        final String label;
        final List<DeferredItem<ItemNameBlockItem>> seeds=new ArrayList<>();
        Habitat(String label){this.label=label;}
    }
    static String add(String crop,DeferredItem<ItemNameBlockItem> seed,boolean paddy){
        switch(crop){case "onion","tomato","soybean","sesame","hard_wheat","chili","garlic","ginger" -> starters.add(seed);}
        var habitat=paddy?Habitat.WET:switch(crop){
            case "ashitaba","udo","mugwort","gooseberry","raspberry","blueberry","sansho","sage" -> Habitat.FOREST;
            case "buckwheat","oats","rye","kohlrabi","garland_chrysanthemum","broccoli","rhubarb","red_leaf_lettuce" -> Habitat.COOL;
            case "amaranth","saltwort","malabar_spinach","dent_corn","cherry_tomato","yellow_watermelon","black_pepper","cumin","turmeric" -> Habitat.WARM;
            case "ginger","garlic","shiso","parsley","basil","cilantro","myoga","mitsuba","chive","burdock","horikawa_burdock","lily_bulb","yam","asparagus","endive","chicory","arugula" -> Habitat.FOREST;
            case "cabbage","napa_cabbage","leek","daikon","spinach","komatsuna","cauliflower","kale","turnip","celery","mizuna","fava_bean","mustard","radicchio","green_pea","snap_pea" -> Habitat.COOL;
            case "chili","sesame","eggplant","american_eggplant","green_pepper","yellow_pepper","red_pepper","corn","sweet_potato","bitter_melon","muskmelon","melon","winter_melon","manganji_pepper","shishito","peanut","okra","taro","cowpea","lima_bean","mung_bean" -> Habitat.WARM;
            default -> Habitat.FIELD;
        };
        habitat.seeds.add(seed);
        return habitat.label;
    }
    static Habitat habitat(Holder<Biome> biome){
        if(biome.is(BiomeTags.IS_RIVER)||biome.is(Biomes.SWAMP)||biome.is(Biomes.MANGROVE_SWAMP))return Habitat.WET;
        if(biome.is(BiomeTags.IS_TAIGA)||biome.is(BiomeTags.IS_MOUNTAIN))return Habitat.COOL;
        if(biome.is(BiomeTags.IS_FOREST))return Habitat.FOREST;
        if(biome.is(BiomeTags.IS_SAVANNA)||biome.is(BiomeTags.IS_JUNGLE))return Habitat.WARM;
        if(biome.is(Biomes.PLAINS)||biome.is(Biomes.SUNFLOWER_PLAINS)||biome.is(Biomes.MEADOW))return Habitat.FIELD;
        return null;
    }
    static void register(IEventBus bus){
        DeferredRegister<Feature<?>> features=DeferredRegister.create(Registries.FEATURE,CookingMod.ID);
        features.register("wild_crops",WildCrops::new);
        features.register(bus);
    }
    private WildCrops(){super(NoneFeatureConfiguration.CODEC);}
    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var level=ctx.level();
        var habitat=habitat(level.getBiome(ctx.origin()));
        if(habitat==null)return false;
        var rng=ctx.random();
        if(habitat!=Habitat.WET&&rng.nextInt(5)==0){
            var base=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,ctx.origin());
            if(Orchard.wild(level,base,habitat,rng))return true;
        }
        var crop=(CropBlock)habitat.seeds.get(rng.nextInt(habitat.seeds.size())).get().getBlock();
        int count=0;
        for(int i=0;i<12&&count<4;i++){
            var pos=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    ctx.origin().offset(rng.nextInt(9)-4,0,rng.nextInt(9)-4));
            if(habitat==Habitat.WET)pos=pos.below();
            if(habitat(level.getBiome(pos))==habitat&&plant(level,pos,crop,habitat==Habitat.WET))count++;
        }
        return count>0;
    }
    static boolean plant(LevelAccessor level,BlockPos pos,CropBlock crop,boolean paddy){
        var here=level.getBlockState(pos);
        var bed=level.getBlockState(pos.below());
        if(paddy){
            if(!here.is(Blocks.WATER)||!here.getFluidState().isSource()||!level.isEmptyBlock(pos.above())
                    ||!(bed.is(Blocks.DIRT)||bed.is(Blocks.MUD)||bed.is(Blocks.CLAY)))return false;
        }else if(!bed.is(Blocks.GRASS_BLOCK)||!(here.isAir()||here.is(Blocks.SHORT_GRASS)))return false;
        return level.setBlock(pos,crop.getStateForAge(crop.getMaxAge()),Block.UPDATE_CLIENTS);
    }
}
