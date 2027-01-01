package cooking.engine;

import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import java.util.function.Consumer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

public final class Brine {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CookingMod.ID);
    public static final DeferredItem<Item> NIGARI = ITEMS.registerSimpleItem("nigari");
    private static final DeferredItem<Item> SEA_WATER = ITEMS.register("seawater", () -> new Item(new Item.Properties().stacksTo(1)));
    private static final DeferredItem<Item> BRINE = ITEMS.register("brine", () -> new Item(new Item.Properties()));

    private Brine() {}

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        NeoForge.EVENT_BUS.addListener(Brine::collect);
    }

    public static void items(Consumer<ItemLike> add) {
        add.accept(SEA_WATER.get());
        add.accept(BRINE.get());
        add.accept(NIGARI.get());
    }

    static Item seawater() { return SEA_WATER.get(); }
    static Item brine() { return BRINE.get(); }

    public static String source() {
        return "海でガラス瓶に汲んだ海水をかまどで煮詰め、加工釜で結晶を塩として取り出す（残液はにがり）";
    }

    static boolean ocean(Holder<Biome> biome) {
        return biome.is(BiomeTags.IS_OCEAN);
    }

    private static void collect(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        if (!event.getItemStack().is(Items.GLASS_BOTTLE)) return;
        BlockHitResult hit = Item.getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK || !level.mayInteract(player,hit.getBlockPos())
                || !level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)
                || !ocean(level.getBiome(hit.getBlockPos()))) return;
        if (!level.isClientSide) {
            player.setItemInHand(event.getHand(), ItemUtils.createFilledResult(event.getItemStack(), player,
                    new ItemStack(SEA_WATER.get())));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL,
                    SoundSource.NEUTRAL, 1, 1);
            level.gameEvent(player, GameEvent.FLUID_PICKUP, hit.getBlockPos());
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }
}
