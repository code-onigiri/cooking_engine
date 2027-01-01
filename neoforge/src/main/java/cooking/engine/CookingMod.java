package cooking.engine;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.*;

@Mod(CookingMod.ID)
public final class CookingMod {
    static final String ID="cooking_engine";
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ID);
    static final DeferredItem<Cookbook> BOOK=ITEMS.register("cookbook",Cookbook::new);
    static final DeferredBlock<KitchenBlock> PLACED_DISH=BLOCKS.registerBlock("serving_dish",KitchenBlock::new,
        BlockBehaviour.Properties.of().strength(.3F).sound(SoundType.DECORATED_POT).noOcclusion().dynamicShape().noLootTable());
    static final DeferredItem<PortableMeal.Dish> DISH=ITEMS.register("serving_dish",PortableMeal.Dish::new);
    static final DeferredItem<PortableMeal> HAND_FOOD=ITEMS.register("hand_food",PortableMeal::new);
    static final DeferredBlock<KitchenBlock> TABLE=BLOCKS.registerBlock("kitchen_table",KitchenBlock::new,
        BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.WOOD).noOcclusion());
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ID);
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<KitchenEntity>> ENTITY=ENTITIES.register("kitchen_table",
        ()->BlockEntityType.Builder.of(KitchenEntity::new,Worktops.all()).build(null));

    static void tools(java.util.function.Consumer<net.minecraft.world.level.ItemLike> add){
        KitchenTools.items(add);
        MeasureTools.items(add::accept);
        add.accept(HandWork.item());
    }

    public CookingMod(IEventBus bus){
        ITEMS.registerSimpleBlockItem(TABLE);
        Worktops.register(BLOCKS);
        KitchenTools.register();
        MeasureTools.register();
        HandWork.register();
        HandPan.register(bus);
        Carry.register();
        NoodleDrain.register();
        KitchenMotion.register(bus);
        Ingredients.register();
        Freshness.register(bus);
        Brine.register(bus);
        ProcessingEntity.register();
        ProcessingBlock.register(BLOCKS,ENTITIES);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        Farm.register(bus);
        Orchard.register(bus);
        Husbandry.register(bus);
        Fishery.register(bus);
        bus.addListener(KitchenNetwork::register);
        bus.addListener(Hygiene::register);
        DeferredRegister<CreativeModeTab> tabs=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
        tabs.register("kitchen",()->CreativeModeTab.builder().title(Component.translatable("itemGroup.cooking_engine"))
            .icon(()->TABLE.asItem().getDefaultInstance()).displayItems((params,out)->{
                Worktops.items(out::accept);
                ProcessingBlock.items(out::accept);
                Brine.items(out::accept);
                out.accept(BOOK.get());
                tools(out::accept);
                Farm.items(out::accept);
                Orchard.items(out::accept);
                Husbandry.items(out::accept);
                Fishery.items(out::accept);
                Ingredients.items(out::accept);
            }).build());
        tabs.register("prepared",()->CreativeModeTab.builder().title(Component.translatable("itemGroup.cooking_engine.prepared"))
            .icon(()->Ingredients.item("rice").getDefaultInstance())
            .displayItems((params,out)->PreparedFoods.items(out::accept)).build());
        tabs.register(bus);
    }
}
