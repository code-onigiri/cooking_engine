package cooking.engine;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.registries.DeferredItem;

final class Ingredients {
    private static final Map<String,DeferredItem<Item>> FOODS=new LinkedHashMap<>();
    private static final DeferredItem<Item> PORTION=CookingMod.ITEMS.registerSimpleItem("portion",new Item.Properties().stacksTo(64));
    private static final Map<Item,String> IDS=new IdentityHashMap<>();
    private static final List<String> PANTRY=new ArrayList<>();
    private static final Map<Item,String> VANILLA=Map.ofEntries(
        Map.entry(Items.WHEAT,"jp01012"),Map.entry(Items.POTATO,"potato"),Map.entry(Items.CARROT,"jp06214"),
        Map.entry(Items.BEETROOT,"jp06243"),Map.entry(Items.PUMPKIN,"jp06048"),Map.entry(Items.MELON_SLICE,"jp07077"),
        Map.entry(Items.APPLE,"jp07176"),Map.entry(Items.SALMON,"jp10134"),Map.entry(Items.COD,"jp10205"),
        Map.entry(Items.BEEF,"beef"),Map.entry(Items.PORKCHOP,"pork"),Map.entry(Items.CHICKEN,"chicken"),
        Map.entry(Items.EGG,"egg"),Map.entry(Items.WATER_BUCKET,"water"),Map.entry(Items.MILK_BUCKET,"milk"),
        Map.entry(Items.HONEY_BOTTLE,"jp03022"),Map.entry(Items.SUGAR,"sugar"),Map.entry(Items.DRIED_KELP,"kelp"));

    static void register(){
        for(String id:Supply594.ids()){
            var route=Supply594.plan(id).getLast();
            FOODS.put(id,CookingMod.ITEMS.register("food_"+id.toLowerCase(Locale.ROOT),()->{
                Item food=new Item(new Item.Properties());
                IDS.put(food,id);
                return food;
            }));
            // Pantry goods include pressed oils, dried spices, minerals and fruit not grown as field crops.
            if(!route.kind().equals("加工")&&!id.equals("salt")&&!id.equals("oil")&&!VANILLA.containsValue(id)
                    &&(!route.direct().contains(id)||!Set.of("追加畑","追加水田","追加水産","追加畜産","バニラ畜産").contains(route.kind())))PANTRY.add(id);
        }
        NeoForge.EVENT_BUS.addListener(Ingredients::trade);
    }
    static boolean traded(String id){return PANTRY.contains(id);}
    static Item vanilla(String id){
        for(var pair:VANILLA.entrySet())if(pair.getValue().equals(id))return pair.getKey();
        return null;
    }
    static String whole(ItemStack stack){
        if(stack.is(PORTION.get())||Freshness.frozen(stack))return null;
        if(stack.is(Brine.NIGARI.get()))return "nigari";
        return id(stack);
    }
    static Item item(String id){return FOODS.get(id).get();}
    static ItemStack sample(String id){
        var item=FOODS.get(id);
        return item==null?ItemStack.EMPTY:new ItemStack(item.get());
    }
    static String id(ItemStack stack){
        return stack.isEmpty()||Freshness.spoiled(stack)?null:rawId(stack);
    }
    static String rawId(ItemStack stack){
        if(stack.isEmpty())return null;
        if(!stack.is(PORTION.get())){
            var item=stack.getItem();
            String key=IDS.getOrDefault(item,VANILLA.get(item));
            if(key!=null)return key;
            var name=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            if(!name.getNamespace().equals("farmersdelight"))return null;
            return switch(name.getPath()){
                case "onion","tomato" -> name.getPath();
                case "cabbage","cabbage_leaf" -> "jp06061";
                case "rice" -> "grain";
                case "rice_panicle" -> "jp01080";
                case "raw_pasta" -> "jp01149";
                case "minced_beef" -> "mince";
                case "bacon" -> "belly";
                case "chicken_cuts" -> "chicken";
                case "cod_slice" -> "jp10205";
                case "salmon_slice" -> "jp10134";
                default -> null;
            };
        }
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        String key=data.getString("Food");
        int mg=data.getInt("Mass");
        return FOODS.containsKey(key)&&mg>=10&&mg<grams(key)*1000?key:null;
    }
    static double available(ItemStack stack){
        String key=id(stack);
        if(key==null)return 0;
        if(stack.is(PORTION.get()))return stack.get(DataComponents.CUSTOM_DATA).copyTag().getInt("Mass")/1000.;
        var name=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        if(name.getNamespace().equals("farmersdelight"))return switch(name.getPath()){
            case "cabbage_leaf","salmon_slice","cod_slice","chicken_cuts","minced_beef","bacon" -> grams(key)/2.;
            default -> grams(key);
        };
        return grams(key);
    }
    static double measure(ItemStack stack,double grams){
        long mg=Math.round(grams*1000),unit=Math.round(available(stack)*1000);
        long left=unit>0?Math.floorMod(-mg,unit):0;
        if(mg<10||mg>unit*stack.getCount()||left>0&&left<10)
            throw new IllegalArgumentException("手持ちの量と残量を確認してください（最小 0.01 g）");
        return mg/1000.;
    }
    static void consume(Player player,double grams){
        if(player.isCreative())return;
        ItemStack stack=player.getMainHandItem();
        String key=id(stack);
        long unit=Math.round(available(stack)*1000),mg=Math.round(grams*1000);
        int count=(int)Math.ceilDiv(mg,unit);
        int left=(int)(count*unit-mg);
        Item container=stack.is(Items.WATER_BUCKET)||stack.is(Items.MILK_BUCKET)?Items.BUCKET:
            stack.is(Items.HONEY_BOTTLE)||stack.is(item("jp13052"))||stack.is(item("jp13003"))?Items.GLASS_BOTTLE:null;
        var freshness=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY);
        stack.shrink(count);
        if(left>0){
            // A partial unit must not work as a whole ingredient in a crafting grid.
            var rest=portion(key,left);
            CustomData.update(DataComponents.CUSTOM_DATA,rest,tag->{
                for(String name:List.of(Freshness.AT,Freshness.LIFE,Freshness.METHOD,Freshness.COLD,Freshness.FROZEN))
                    if(freshness.contains(name))tag.put(name,freshness.getUnsafe().get(name).copy());
            });
            if(stack.isEmpty())player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,rest);
            else player.getInventory().placeItemBackInInventory(rest);
        }
        if(container!=null)player.getInventory().placeItemBackInInventory(new ItemStack(container,count));
    }
    static ItemStack portion(String key,int mg){
        var stack=new ItemStack(PORTION.get());
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->{tag.putString("Food",key);tag.putInt("Mass",mg);});
        stack.set(DataComponents.CUSTOM_NAME,Component.translatableWithFallback("item.cooking_engine.food_"+key.toLowerCase(Locale.ROOT),Dish53.label(key)).append(" · "+mg/1000.+" g"));
        return stack;
    }
    static void items(Consumer<Item> add){FOODS.values().forEach(v->add.accept(v.get()));}
    static int grams(String id){
        return switch(id){
            case "water" -> 1000;
            case "milk","jp13003","jp13052" -> 250;
            case "jp06048" -> 300;
            case "jp01012","jp01080","jp01151","oil","jp03022" -> 40;
            case "potato" -> 140;
            case "egg","jp12004","jp12005" -> 55;
            case "jp12002" -> 10;
            case "jp11207" -> 85;
            case "jp06072","jp06077","jp06276" -> 25;
            case "jp03003","jp03011" -> 40;
            case "white","jp12014","jp12015","grain","jp01083" -> 35;
            case "yolk","jp12011","cream","jp13014" -> 20;
            case "jp01161","jp14003" -> 5;
            case "skim" -> 230;
            case "jp09004","jp09017","jp14018","butter","jp14017" -> 10;
            case "salt","sugar","kelp","jp09003" -> 10;
            default -> switch(CookingEngine.family(id)){
                case "meat" -> 150;
                case "fish" -> 120;
                case "seasoning","spice" -> 5;
                case "vegetable" -> 90;
                default -> 100;
            };
        };
    }
    private static void trade(VillagerTradesEvent event){
        if(event.getType()!=VillagerProfession.FARMER)return;
        for(int level=1;level<=5;level++)event.getTrades().get(level).add((villager,random)->{
            String id=PANTRY.get(random.nextInt(PANTRY.size()));
            return new MerchantOffer(new ItemCost(Items.EMERALD,1),new ItemStack(item(id),4),12,3,.05F);
        });
    }
}
