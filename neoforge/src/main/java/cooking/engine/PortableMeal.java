package cooking.engine;

import cooking.engine.CurryModel.Meal;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

final class PortableMeal extends Item {
    private static final String KEY="CookingMeal";
    PortableMeal(){super(new Properties().stacksTo(1));}

    static final class Dish extends BlockItem {
        Dish(){super(CookingMod.PLACED_DISH.get(),new Properties().stacksTo(1));}
        @Override public String getDescriptionId(){return "item.cooking_engine.serving_dish";}
        private static Meal placed(ItemStack stack)throws Exception{
            if(Freshness.spoiled(stack))throw new IllegalArgumentException("料理が傷んでいます");
            var meal=read(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY));
            // Once placed the footprint must not grow through another dish.
            if(meal.autoWare)meal.apply((meal.snapshot().activeMg()==0?"ware ":"replate ")+meal.ware().name());
            return meal;
        }

        @Override public InteractionResult useOn(UseOnContext context){
            if(context.getPlayer()!=null&&Freshness.spoiled(context.getItemInHand(),context.getPlayer()))return InteractionResult.FAIL;
            var state=context.getLevel().getBlockState(context.getClickedPos());
            var player=context.getPlayer();
            boolean pourGesture=player!=null&&player.isShiftKeyDown()&&context.getHand()==InteractionHand.MAIN_HAND
                    &&context.getClickedFace()==Direction.UP&&player.getOffhandItem().isEmpty()
                    &&context.getItemInHand().has(DataComponents.CUSTOM_DATA);
            if(state.is(CookingMod.TABLE.get())){
                if(player!=null&&player.isShiftKeyDown()&&context.getHand()==InteractionHand.MAIN_HAND
                        &&context.getItemInHand().has(DataComponents.CUSTOM_DATA)
                        &&context.getLevel().getBlockEntity(context.getClickedPos()) instanceof KitchenEntity kitchen&&!kitchen.bare){
                    int cell=kitchen.cell(context.getClickLocation());
                    if(!pourGesture||!Carry.beginPour(kitchen,player,cell))Carry.emptyInto(kitchen,player,cell);
                    return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
                }
                return put(context,true);
            }
            if(context.getClickedFace()!=Direction.UP)return InteractionResult.FAIL;
            if(state.getBlock() instanceof KitchenBlock){
                if(pourGesture&&context.getLevel().getBlockEntity(context.getClickedPos()) instanceof KitchenEntity root){
                    var kitchen=DishLayout.pick(root,context.getClickLocation());
                    if(Carry.beginPour(kitchen,player,kitchen.cell(context.getClickLocation())))
                        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
                }
                return InteractionResult.FAIL;
            }
            var level=context.getLevel();
            var pos=context.getClickedPos().above();
            if(!level.getBlockState(pos).is(CookingMod.PLACED_DISH.get()))return super.useOn(context);
            if(level.isClientSide)return InteractionResult.SUCCESS;
            if(player==null||!(level.getBlockEntity(pos) instanceof KitchenEntity root)||!root.allowed(player))return InteractionResult.FAIL;
            var stack=context.getItemInHand();
            try{
                var meal=placed(stack);
                int key=DishLayout.position(level,pos,context.getClickLocation(),meal.ware());
                root.addDish(key,meal);
                if(!player.isCreative()||stack.has(DataComponents.CUSTOM_DATA))stack.shrink(1);
                return InteractionResult.CONSUME;
            }catch(Exception e){
                player.displayClientMessage(Component.literal("置けません: "+e.getMessage()),true);
                return InteractionResult.FAIL;
            }
        }

        @Override protected boolean placeBlock(BlockPlaceContext context,BlockState state){
            var level=context.getLevel();
            if(level.isClientSide)return super.placeBlock(context,state);
            Meal meal;
            int key;
            try{
                meal=placed(context.getItemInHand());
                key=DishLayout.position(level,context.getClickedPos(),context.getClickLocation(),meal.ware());
            }catch(Exception e){
                if(context.getPlayer()!=null)context.getPlayer().displayClientMessage(Component.literal("置けません: "+e.getMessage()),true);
                return false;
            }
            if(!super.placeBlock(context,state))return false;
            var kitchen=(KitchenEntity)level.getBlockEntity(context.getClickedPos());
            kitchen.centre=key;
            kitchen.replace(kitchen.shared().withMeal(meal));
            return true;
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(!stack.has(DataComponents.CUSTOM_DATA))return InteractionResultHolder.pass(stack);
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        @Override public int getUseDuration(ItemStack stack,LivingEntity user){return 72000;}
        @Override public UseAnim getUseAnimation(ItemStack stack){return UseAnim.NONE;}
        @Override public void inventoryTick(ItemStack stack,Level level,net.minecraft.world.entity.Entity holder,int slot,boolean selected){
            if(level.isClientSide||!(holder instanceof net.minecraft.server.level.ServerPlayer player)
                    ||player.tickCount%10!=0||!stack.has(DataComponents.CUSTOM_DATA)
                    ||(!selected&&player.getOffhandItem()!=stack))return;
            boolean tilting=player.getUseItem()==stack;
            if(Carry.pouring(player,stack))return;
            if(!tilting&&!player.isSprinting())return;
            double yaw=Math.toRadians(player.getYRot());
            double dx=tilting?-Math.sin(yaw):player.getX()-player.xo;
            double dz=tilting? Math.cos(yaw):player.getZ()-player.zo;
            double length=Math.hypot(dx,dz);
            if(length<.01)return;
            double scale=tilting?Math.clamp(player.getXRot()/6.,-8.,8.):2;
            int x=(int)Math.round(scale*dx/length),z=(int)Math.round(scale*dz/length);
            if(x!=0||z!=0)tilt(stack,player,x,z);
        }
        private static final java.util.Set<java.util.UUID> moving=new java.util.HashSet<>();
        private static void tilt(ItemStack stack,net.minecraft.server.level.ServerPlayer player,int x,int z){
            var data=stack.get(DataComponents.CUSTOM_DATA);
            var id=player.getUUID();
            if(!moving.add(id))return;
            var server=player.server;
            java.util.concurrent.CompletableFuture.supplyAsync(()->{
                try{
                    var meal=read(data);
                    // Passive movement must leave room for servings in the 512-event meal log.
                    if(meal.revision()>=256||meal.snapshot().activeMg()==0)return null;
                    var before=meal.blocks();
                    meal.apply("carrytilt "+x+" "+z);
                    if(before.equals(meal.blocks()))return null;
                    var bytes=meal.save();
                    return bytes.length<=256*1024?bytes:null;
                }catch(Exception e){
                    com.mojang.logging.LogUtils.getLogger().debug("Cannot tilt carried meal",e);
                    return null;
                }
            },net.minecraft.Util.backgroundExecutor()).whenCompleteAsync((bytes,error)->{
                moving.remove(id);
                if(error!=null)com.mojang.logging.LogUtils.getLogger().error("Meal tilt failed",error);
                if(bytes!=null&&(player.getMainHandItem()==stack||player.getOffhandItem()==stack)
                        &&stack.get(DataComponents.CUSTOM_DATA)==data)
                    CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putByteArray(KEY,bytes));
            },server);
        }
    }

    static Meal read(CustomData data)throws Exception{
        if(data.isEmpty())return Meal.empty();
        return Meal.load(data.copyTag().getByteArray(KEY));
    }
    static void write(ItemStack stack,Meal meal)throws java.io.IOException{
        write(stack,meal.save());
    }
    private static void write(ItemStack stack,byte[] bytes){
        Craft59.check(bytes.length<=256*1024,"調理履歴が長すぎます");
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putByteArray(KEY,bytes));
    }
    static ItemStack pack(Meal meal,boolean plate)throws java.io.IOException{
        var label=Component.translatable(Worktops.wareKey(meal.ware()));
        if(meal.snapshot().activeMg()>0){
            var name=SupplyGuide.translated(meal.dish().name());
            label=plate?label.append(" ・ ").append(name):name;
        }
        var stack=pack(meal.save(),plate,label);
        if(meal.snapshot().activeMg()==0)CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.remove("cooking_engine:edible"));
        return stack;
    }
    static ItemStack pack(byte[] bytes,boolean plate,Component label){
        var stack=new ItemStack(plate?CookingMod.DISH.get():CookingMod.HAND_FOOD.get());
        stack.set(DataComponents.ITEM_NAME,label);
        Craft59.check(bytes.length<=256*1024,"調理履歴が長すぎます");
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{
            t.putByteArray(KEY,bytes);
            t.putBoolean("cooking_engine:edible",true);
        });
        return stack;
    }
    private static boolean handheld(Meal meal){
        var blocks=meal.qualityBlocks();
        for(var part:meal.snapshot().parts()){
            if(!Liquids511.needsSpoon(part,blocks))continue;
            // A filling above a bread layer travels with it; a pool on the plate does not.
            if(blocks.stream().anyMatch(b->part.token().equals(b.token())&&b.y()==3))return false;
        }
        return blocks.stream().noneMatch(b->b.loose()||b.name().equals("broth"));
    }
    static void lift(KitchenEntity kitchen,Player player,boolean plate){
        if(!kitchen.allowed(player)||!player.getMainHandItem().isEmpty())return;
        try{
            var table=kitchen.shared();var meal=table.meal();
            Craft59.check(!meal.holding()&&meal.gripped()==null&&meal.lifted()==null&&meal.sources().isEmpty(),"道具の中身や取り分け元を先に片付けてください");
            if(!plate){
                Craft59.check(meal.snapshot().activeMg()>0&&handheld(meal),"汁物やばらばらの具は、側面をShift＋右クリックして器ごと持ってください");
                Craft59.check(meal.dirtyWare().isEmpty(),"使用済みの器を先に洗ってください");
            }
            var stack=pack(meal,plate);
            if(plate&&kitchen.getBlockState().is(CookingMod.PLACED_DISH.get())){
                if(!kitchen.removeDish())return;
            }else{
                var empty=Meal.empty();
                if(!plate&&meal.ware()!=Ware526.PLATE)empty.apply("ware "+meal.ware().name().toLowerCase(Locale.ROOT));
                kitchen.bare=plate;
                kitchen.replace(table.withMeal(empty));
            }
            player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            player.getCooldowns().addCooldown(stack.getItem(),8);
        }catch(Exception e){player.displayClientMessage(Component.literal("持ち上げられません: "+e.getMessage()),true);}
    }
    @Override public InteractionResult useOn(UseOnContext context){return put(context,false);}
    private static InteractionResult put(UseOnContext context,boolean plate){
        var level=context.getLevel();var player=context.getPlayer();
        if(player==null||!(level.getBlockEntity(context.getClickedPos()) instanceof KitchenEntity kitchen)
                ||Worktops.hidePlate(kitchen.getBlockState()))return InteractionResult.PASS;
        kitchen=DishLayout.pick(kitchen,context.getClickLocation());
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!kitchen.canAccess(player))return InteractionResult.FAIL;
        try{
            var table=kitchen.shared();var original=table.meal();
            Craft59.check(Worktops.clearForWare(original),"空のきれいな調理台に置いてください");
            Craft59.check(plate||!kitchen.bare,"先に器を置いてください");
            var stack=context.getItemInHand();
            Craft59.check(!Freshness.spoiled(stack,player),"料理が傷んでいます");
            var meal=read(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY));
            if(!plate&&(meal.ware()!=original.ware()||meal.autoWare))meal.apply("replate "+original.ware().name().toLowerCase(Locale.ROOT));
            var returned=plate&&!kitchen.bare?pack(original,true):ItemStack.EMPTY;
            kitchen.bare=false;
            kitchen.replace(table.withMeal(meal));
            player.setItemInHand(context.getHand(),returned);
            if(!returned.isEmpty())player.getCooldowns().addCooldown(returned.getItem(),8);
            return InteractionResult.CONSUME;
        }catch(Exception e){
            player.displayClientMessage(Component.literal("置けません: "+e.getMessage()),true);
            return InteractionResult.FAIL;
        }
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        var stack=player.getItemInHand(hand);
        if(!stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(KEY))return InteractionResultHolder.pass(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }
    @Override public UseAnim getUseAnimation(ItemStack stack){return UseAnim.EAT;}
    @Override public int getUseDuration(ItemStack stack,LivingEntity user){return 18;}
    @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity user){
        if(level.isClientSide||!(user instanceof Player player))return stack;
        try{
            Freshness.update(stack,player,1);
            if(Freshness.spoiled(stack)){
                player.displayClientMessage(SupplyGuide.translated("料理が傷んでいます"),true);
                return stack;
            }
            var meal=read(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY));
            for(var part:meal.snapshot().parts())Craft59.check(part.tempC()>=0,"器に戻して解凍してください");
            var bite=new SharedTable(meal);
            // Work inward from the near edge; the centre can already be empty.
            var edge=meal.qualityBlocks().stream().filter(b->b.token()!=null)
                    .min(java.util.Comparator.comparingInt(CurryModel.Block::z)).orElseThrow();
            var result=bite.gnaw(player.getStringUUID(),0,edge.x()+edge.w()/2,edge.z(),5);
            Craft59.check(result.removedMg()>0,"食べられる部分がありません");
            long left=meal.snapshot().activeMg();
            if(left>0)write(stack,meal);
            KitchenEntity.feed(player,result.delta().kcal());
            player.displayClientMessage(Component.literal(left==0?"完食":"残り "+Math.ceilDiv(left,1000L)+" g"),true);
            if(left==0)return ItemStack.EMPTY;
        }catch(Exception e){player.displayClientMessage(Component.literal("食べられません: "+e.getMessage()),true);}
        return stack;
    }
}
