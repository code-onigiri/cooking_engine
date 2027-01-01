package cooking.engine;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

// Nine physical slots behind the cabinet door. The bottom three ride a pull-out
// drawer whose state lives here (never in the block state) so the renderer and
// the interaction logic agree. Contents ride the block entity tag, so breaking
// the block packs them into the dropped item exactly like the fridge.
final class Cupboard {
    private NonNullList<ItemStack> slots;
    private boolean drawer;

    boolean drawer(){return drawer;}
    boolean toggleDrawer(){return drawer=!drawer;}

    ItemStack item(int slot){
        return slots==null?ItemStack.EMPTY:slots.get(slot);
    }

    // Dishes and cooking tools only, no nested storage. Same exclusion as the
    // fridge: a container or a vessel holding a burner never fits on a shelf.
    static boolean storable(ItemStack stack){
        boolean dish=stack.is(CookingMod.DISH.get());
        boolean tool=stack.getItem() instanceof KitchenTools||stack.is(HandWork.item())||MeasureTools.isTool(stack);
        if(!dish&&!tool)return false;
        if(stack.has(DataComponents.CONTAINER)||stack.has(DataComponents.BUNDLE_CONTENTS))return false;
        var data=stack.get(DataComponents.BLOCK_ENTITY_DATA);
        return data==null||!data.contains("Items")&&!data.contains("Burners");
    }

    // Returns the motion to play, or null when only a hint was shown. Never
    // loses items: a merge only moves what fits, a mismatch never overwrites.
    String use(KitchenEntity kitchen,Player player,int slot){
        var held=player.getMainHandItem();
        var stored=item(slot);
        var label=SupplyGuide.translated(slot>=6?"引き出し":"棚").append(" #"+(slot+1)+" · ");
        if(held.isEmpty()){
            if(stored.isEmpty()){
                player.displayClientMessage(label.append(SupplyGuide.translated("空き · 食器か道具を持って収納")),true);
                return null;
            }
            slots.set(slot,ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND,stored);
            player.displayClientMessage(label.append(stored.getHoverName()).append(SupplyGuide.translated(" を取り出しました")),true);
            return "retrieve";
        }
        if(!storable(held)){
            player.displayClientMessage(label.append(SupplyGuide.translated("食器か調理道具のみ収納できます")),true);
            return null;
        }
        if(stored.isEmpty()){
            if(slots==null)slots=NonNullList.withSize(9,ItemStack.EMPTY);
            slots.set(slot,held);
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            player.displayClientMessage(label.append(SupplyGuide.translated("収納しました")),true);
            return "store";
        }
        if(ItemStack.isSameItemSameComponents(stored,held)&&stored.getCount()<stored.getMaxStackSize()){
            int move=Math.min(held.getCount(),stored.getMaxStackSize()-stored.getCount());
            stored.grow(move);
            held.shrink(move);
            player.displayClientMessage(label.append(SupplyGuide.translated("重ねました ×")).append(Integer.toString(stored.getCount())),true);
            return "store";
        }
        player.displayClientMessage(label.append(stored.getHoverName()).append(SupplyGuide.translated(" · 空手で取り出す")),true);
        return null;
    }

    void save(CompoundTag tag,HolderLookup.Provider provider){
        if(drawer)tag.putBoolean("CupboardDrawer",true);
        if(slots!=null&&slots.stream().anyMatch(s->!s.isEmpty())){
            var items=new CompoundTag();
            ContainerHelper.saveAllItems(items,slots,provider);
            tag.put("CupboardItems",items);
        }
    }

    void load(CompoundTag tag,HolderLookup.Provider provider){
        drawer=tag.getBoolean("CupboardDrawer");
        slots=null;
        if(tag.contains("CupboardItems")){
            slots=NonNullList.withSize(9,ItemStack.EMPTY);
            ContainerHelper.loadAllItems(tag.getCompound("CupboardItems"),slots,provider);
        }
    }
}
