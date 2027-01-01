package cooking.engine;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

final class Fishery {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, "cooking_engine");
    private static final DeferredRegister.Items BUCKETS = DeferredRegister.createItems("cooking_engine");
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, "cooking_engine");

    static final List<Species> SPECIES = List.of(
            new Species("sea_mackerel", "jp10154", 1.0F),
            new Species("sea_carp", "jp10119", 1.25F),
            new Species("sea_tuna", "jp10253", 1.8F),
            new Species("river_ayu", "jp10021", 0.8F),
            new Species("river_char", "jp10065", 1.1F),
            new Species("river_trout", "jp10148", 1.35F),
            new Species("river_yamame", "jp10275", 0.95F),
            new Species("sea_sardine", "jp10047", .7F),
            new Species("sea_bream", "jp10192", 1.15F, .85F, 1.28F, 1),
            new Species("river_eel", "jp10067", 1.1F, .72F, .53F, 1.7F));

    static final class Species {
        final String name;
        final float size, width, height, length;
        final Supplier<EntityType<Fish>> type;
        final Supplier<MobBucketItem> bucket;
        final String food;

        Species(String name, String food, float size) {
            this(name,food,size,1,1,1);
        }

        Species(String name, String food, float size, float width, float height, float length) {
            this.width=width;
            this.height=height;
            this.length=length;
            this.name = name;
            this.food = food;
            this.size = size;
            type = TYPES.register(name, id -> EntityType.Builder.<Fish>of(
                    (t, level) -> new Fish(t, level, this), MobCategory.WATER_AMBIENT)
                    .sized(.5F * size * (width+length)/2, .3F * size * height).eyeHeight(.195F * size * height).clientTrackingRange(4).build(id.toString()));
            bucket = BUCKETS.register(name + "_bucket", () -> new MobBucketItem(type.get(), Fluids.WATER,
                    SoundEvents.BUCKET_EMPTY_FISH, new Item.Properties().stacksTo(1)
                    .component(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY)));
        }
    }

    static final class Fish extends Cod {
        private final Species species;

        Fish(EntityType<Fish> type, Level level, Species species) {
            super(type, level);
            this.species = species;
        }

        @Override public ItemStack getBucketItemStack() {
            return new ItemStack(species.bucket.get());
        }

        @Override protected void dropCustomDeathLoot(ServerLevel level, DamageSource damage, boolean playerKill) {
            super.dropCustomDeathLoot(level, damage, playerKill);
            spawnAtLocation(Ingredients.item(species.food));
        }
    }

    static void register(IEventBus bus) {
        TYPES.register(bus);
        BUCKETS.register(bus);
        MODIFIERS.register("sea_catch", () -> Catch.CODEC);
        MODIFIERS.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> {
            for (Species fish : SPECIES) event.put(fish.type.get(), AbstractFish.createAttributes().build());
        });
        bus.addListener((RegisterSpawnPlacementsEvent event) -> {
            for (Species fish : SPECIES) event.register(fish.type.get(), SpawnPlacementTypes.IN_WATER,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, WaterAnimal::checkSurfaceWaterAnimalSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });
    }

    static void items(Consumer<Item> add) {
        for (Species fish : SPECIES) add.accept(fish.bucket.get());
    }

    private static final String[] RIVER = {"jp10067", "jp10119", "jp10238", "jp10297", "jp10134",
            "jp10021", "jp10065", "jp10148", "jp10275"};
    private static final String[] FROZEN_RIVER = {"jp10134", "jp10065", "jp10148", "jp10275"};
    private static final String[] POND = {"jp10119", "jp10238", "jp10148", "jp10297"};
    private static final String[] SHORE = {"jp10281", "jp10292", "jp10306", "jp10313", "jp10427", "jp09039"};
    private static final String[] COAST = {"jp10003", "jp10391", "jp10044", "jp10047", "jp10154", "jp10158",
            "jp10171", "jp10173", "jp10188", "jp10192", "jp10241", "jp10404", "jp10396", "jp10205"};
    private static final String[] OFFSHORE = {"jp10085", "jp10086", "jp10252", "jp10253", "jp10255", "jp10169"};
    private static final String[] COLD = {"jp10100", "jp10199", "jp10234", "jp10246", "jp10272", "jp10144", "jp10205"};
    private static final String[] NIGHT = {"jp10321", "jp10327", "jp10328", "jp10467", "jp10335", "jp10352", "jp10361", "jp10345"};
    private static final String[] PEN = {"jp10144", "jp10146", "jp10193", "jp10450", "jp10329", "jp10415"};

    static String source(String id){
        if(Arrays.asList(RIVER).contains(id))return "川で釣る（凍っていない川）";
        if(Arrays.asList(SHORE).contains(id))return "海辺の浅瀬で釣る（水深3以下）";
        if(Arrays.asList(COAST).contains(id))return "温暖な海で釣る（水深4以上）";
        if(Arrays.asList(OFFSHORE).contains(id))return "深海で釣る（水深4以上）";
        if(Arrays.asList(COLD).contains(id))return "冷たい海で釣る（水深4以上）";
        if(Arrays.asList(NIGHT).contains(id))return "夜の海で釣る";
        if(Arrays.asList(PEN).contains(id))return "海の囲いの中で釣る（開けた水域以外）";
        return null;
    }

    private static String[] pool(ServerLevel level, FishingHook hook, RandomSource random) {
        BlockPos water = hook.blockPosition();
        if (!level.getFluidState(water).is(FluidTags.WATER)) water = water.below();
        if (!level.getFluidState(water).is(FluidTags.WATER)) return null;
        var biome = level.getBiome(water);
        if (biome.is(Biomes.FROZEN_RIVER)) return FROZEN_RIVER;
        if (biome.is(BiomeTags.IS_RIVER)) return RIVER;
        if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_BEACH) && !biome.is(Biomes.STONY_SHORE)) return POND;
        if (!hook.isOpenWaterFishing() && random.nextBoolean()) return PEN;
        if (level.isNight() && random.nextBoolean()) return NIGHT;
        for (int depth = 1; depth <= 3; depth++) {
            if (!level.getFluidState(water.below(depth)).is(FluidTags.WATER)) return SHORE;
        }
        if (biome.is(BiomeTags.IS_DEEP_OCEAN) && random.nextBoolean()) return OFFSHORE;
        if (biome.is(Biomes.COLD_OCEAN) || biome.is(Biomes.DEEP_COLD_OCEAN)
                || biome.is(Biomes.FROZEN_OCEAN) || biome.is(Biomes.DEEP_FROZEN_OCEAN)) return COLD;
        return COAST;
    }

    // ItemFishedEvent exposes a copy of the drops. Replace a fish in the loot roll itself.
    private static final class Catch extends LootModifier {
        static final MapCodec<Catch> CODEC = RecordCodecBuilder.mapCodec(b -> codecStart(b).apply(b, Catch::new));

        Catch(LootItemCondition[] conditions) { super(conditions); }

        @Override public MapCodec<Catch> codec() { return CODEC; }

        @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            if (!(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof FishingHook hook)) return loot;
            RandomSource random = context.getRandom();
            for (int i = 0; i < loot.size(); i++) {
                ItemStack stack = loot.get(i);
                if (!stack.is(Items.COD) && !stack.is(Items.SALMON)) continue;
                if (random.nextInt(4) == 0) break;
                String[] choices = pool(context.getLevel(), hook, random);
                if (choices != null) loot.set(i, new ItemStack(Ingredients.item(choices[random.nextInt(choices.length)]), stack.getCount()));
                break;
            }
            return loot;
        }
    }
}
