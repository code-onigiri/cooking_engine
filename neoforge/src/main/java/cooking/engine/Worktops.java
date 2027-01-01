package cooking.engine;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.registries.*;

final class Worktops {
    private static final Map<String,DeferredBlock<KitchenBlock>> blocks=new LinkedHashMap<>();
    private static final List<Ware526> TABLEWARE=Arrays.stream(Ware526.values()).filter(w->!w.pan()&&!w.metalPot()).toList();
    static List<Ware526> tableware(){return TABLEWARE;}
    static Ware526 nextTableware(Ware526 current){
        int next=TABLEWARE.indexOf(current)+1;
        return TABLEWARE.get(next%TABLEWARE.size());
    }
    static String wareKey(Ware526 ware){
        return "ware.cooking_engine."+ware.name().toLowerCase(Locale.ROOT);
    }
    static boolean clearForWare(CurryModel.Meal meal){
        return meal!=null&&meal.snapshot().activeMg()==0&&meal.sources().isEmpty()&&meal.dirtyWare().isEmpty()
            &&!meal.holding()&&meal.lifted()==null&&meal.gripped()==null;
    }
    static void register(DeferredRegister.Blocks registry){
        blocks.put("kitchen_table",CookingMod.TABLE);
        blocks.put("serving_dish",CookingMod.PLACED_DISH);
        for(String name:"cutting_board stove small_frying_pan frying_pan large_frying_pan wok small_pot saucepan stockpot large_pot clay_pot steamer griddle oven rice_cooker sink fridge rack cupboard mixer pasta_machine smokehouse".split(" ")){
            SoundType sound=switch(name){
                case "cutting_board","steamer","rack","cupboard" -> SoundType.WOOD;
                case "clay_pot" -> SoundType.DECORATED_POT;
                default -> SoundType.METAL;
            };
            boolean cabinet=name.equals("fridge")||name.equals("oven")||name.equals("cupboard");
            var properties=BlockBehaviour.Properties.of().strength(2).sound(sound).noOcclusion();
            DeferredBlock<KitchenBlock> block=registry.registerBlock(name,cabinet?CabinetBlock::new:KitchenBlock::new,
                    cabinet?properties.dynamicShape():properties);
            if(portable(name))CookingMod.ITEMS.registerSimpleBlockItem(block,new Item.Properties().stacksTo(1));
            else CookingMod.ITEMS.registerSimpleBlockItem(block);
            blocks.put(name,block);
        }
    }
    static void items(Consumer<ItemLike> add){blocks.values().forEach(b->add.accept(b.get()));}
    static Block[] all(){return blocks.values().stream().map(DeferredBlock::get).toArray(Block[]::new);}
    static KitchenBlock block(String id){return blocks.get(id).get();}
    static String id(BlockState state){
        return state.getBlock() instanceof KitchenBlock?BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath():"";
    }
    static int cell(BlockHitResult hit){
        if(hit.getDirection()!=Direction.UP)return 16+32*16;
        var pos=hit.getBlockPos();
        int x=Math.clamp((int)((hit.getLocation().x-pos.getX())*32),1,30);
        int z=Math.clamp((int)((hit.getLocation().z-pos.getZ())*32),1,30);
        return x+32*z;
    }
    static boolean hasFood(BlockState state){
        return switch(id(state)){case "","stove","sink","fridge","cupboard","rack" -> false; default -> true;};
    }
    static boolean pan(String id){return id.equals("frying_pan")||id.equals("small_frying_pan")||id.equals("large_frying_pan")||id.equals("wok");}
    static boolean portable(String id){return pan(id)||id.equals("cutting_board");}
    static boolean independent(String id){return id.equals("griddle")||id.equals("oven")||id.equals("rice_cooker");}
    static boolean unloadable(String id){
        return switch(id){
            case "mixer","pasta_machine","smokehouse","griddle","rice_cooker" -> true;
            default -> burner(id)||id.equals("cutting_board");
        };
    }
    static boolean burner(String id){
        return pan(id)||switch(id){case "small_pot","large_pot","saucepan","stockpot","clay_pot","steamer" -> true;default -> false;};
    }
    static Ware526 vessel(BlockState state){
        return switch(id(state)){
            case "frying_pan","wok" -> Ware526.PAN;
            case "small_frying_pan" -> Ware526.SMALL_PAN;
            case "large_frying_pan" -> Ware526.LARGE_PAN;
            case "small_pot" -> Ware526.SMALL_POT;
            case "large_pot" -> Ware526.LARGE_POT;
            case "saucepan","clay_pot","steamer","rice_cooker" -> Ware526.POT;
            case "stockpot" -> Ware526.STOCKPOT;
            case "mixer" -> Ware526.ROUND;
            case "pasta_machine","smokehouse" -> Ware526.TRAY;
            default -> Ware526.PLATE;
        };
    }
    static boolean hidePlate(BlockState state){return !state.is(CookingMod.TABLE.get())&&!state.is(CookingMod.PLACED_DISH.get());}
    static double offset(BlockState state){
        if(state.is(CookingMod.PLACED_DISH.get()))return -1;
        if(!hidePlate(state))return 0;
        int floor=switch(id(state)){
            case "cutting_board","small_frying_pan","frying_pan","large_frying_pan","griddle" -> 2;
            case "wok","saucepan","clay_pot","small_pot" -> 3;
            case "stockpot","large_pot","mixer" -> 4;
            case "pasta_machine","smokehouse" -> 10;
            case "steamer" -> 6;
            case "rice_cooker" -> 8;
            default -> 16;
        };
        return (floor-16)/16. - 3/32.;
    }
    private static final Map<Ware526,VoxelShape> dishes=new java.util.concurrent.ConcurrentHashMap<>();
    static VoxelShape dishShape(Ware526 ware){
        return dishes.computeIfAbsent(ware,w->{
            int x=16,z=16,top=0;
            for(var b:w.empty().blocks){
                x=Math.min(x,b.x());z=Math.min(z,b.z());top=Math.max(top,b.y()+b.h());
            }
            return Block.box(x*.5,0,z*.5,16-x*.5,top*.5,16-z*.5);
        });
    }
    private static final VoxelShape[] shapes=new VoxelShape[17];
    static VoxelShape shape(BlockState state){
        int height=switch(id(state)){
            case "cutting_board" -> 2;
            case "griddle" -> 4;
            case "small_frying_pan","frying_pan" -> 5;
            case "large_frying_pan" -> 7;
            case "small_pot" -> 9;
            case "large_pot" -> 14;
            case "wok" -> 7;
            case "saucepan","clay_pot" -> 9;
            case "steamer","rice_cooker","mixer","pasta_machine","smokehouse" -> 10;
            case "stockpot" -> 13;
            default -> 16;
        };
        if(shapes[height]==null)shapes[height]=Block.box(0,0,0,16,height,16);
        return shapes[height];
    }
    static boolean special(Player player,KitchenEntity kitchen){
        var state=kitchen.getBlockState();
        if(hasFood(state))return false;
        if(kitchen.allowed(player)){
            if(id(state).equals("stove")){
                if(player.getMainHandItem().isEmpty()||Appliance.controlHand(player)){
                    if(player.isShiftKeyDown())Appliance.power(kitchen,player);
                    else Appliance.toggle(kitchen,player);
                }
            }
            else kitchen.hygiene.use(kitchen,player);
        }
        return true;
    }
}
