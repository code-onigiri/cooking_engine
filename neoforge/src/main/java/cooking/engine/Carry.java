package cooking.engine;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.CRC32C;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

final class Carry {
    private static final String KEY="cooking_engine:serving";

    static boolean loaded(ItemStack stack){
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(KEY);
    }
    static java.util.List<CurryModel.Block> heldBlocks(CustomData data){
        var tag=data.copyTag().getCompound(KEY);
        return CurryModel.Meal.parcelBlocks(tag.getString("Portion"));
    }
    static long heldMg(ItemStack stack){
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(KEY).getLong("Mass");
    }
    private static int checksum(String tool,String packet){
        var crc=new CRC32C();
        crc.update((tool+" "+packet).getBytes(StandardCharsets.UTF_8));
        return (int)crc.getValue();
    }
    private static long portion(String tool,CookingEngine.Part p,CurryModel.Meal meal,boolean small){
        boolean liquid=Liquids511.needsSpoon(p,meal.qualityBlocks());
        long limit=switch(tool){
            case "small_ladle","ladle","large_ladle" -> {
                Craft59.check(liquid,"お玉で汁を狙ってください");
                yield KitchenTools.ladleGrams(tool)*1000L;
            }
            case "rice_paddle" -> {
                Craft59.check(Material58.role(p,"rice")||Material58.role(p,"grain"),"しゃもじでご飯を狙ってください");
                yield 100000;
            }
            default -> {
                Craft59.check(!liquid,"固形の具を狙ってください。汁にはお玉を使います");
                yield tool.equals("strainer")?120000:p.massMg();
            }
        };
        if(small)limit=tool.equals("tongs")?30000:limit/2;
        return p.massMg()-limit<10?p.massMg():limit;
    }
    // Packaging converts plain raw strands to pantry units. Keep cooked and sauced meals intact.
    static void wrapNoodles(KitchenEntity kitchen,Player player){
        try{
            var table=kitchen.shared();var frame=table.snapshot();
            String key=null;
            for(var p:frame.parts()){
                Craft59.check(p.craft()!=null&&p.craft().blend()!=null&&Noodles529.noodle(p)&&p.coreSet()==0&&p.brothMg()==0,"生麺だけをまな板に置いてください");
                String next=switch(Noodles529.profile(p).type()){
                    case "うどん" -> "jp01038";case "中華麺" -> "jp01047";case "パスタ" -> "jp01149";
                    default -> throw new IllegalArgumentException("この麺はまな板のまま鍋に移してください");
                };
                Craft59.check(key==null||key.equals(next),"同じ種類の生麺を包んでください");key=next;
            }
            Craft59.check(key!=null&&frame.parkedMg()==0&&!table.meal().holding(),"まな板で切った生麺を包みます");
            int unit=Ingredients.grams(key)*1000,count=(int)(frame.activeMg()/unit),left=(int)(frame.activeMg()%unit);
            Craft59.check(left==0||left>=10,"端数が小さすぎます");
            var whole=new ItemStack(Ingredients.item(key),count);
            var remainder=left==0?ItemStack.EMPTY:Ingredients.portion(key,left);
            kitchen.replace(table.withMeal(CurryModel.Meal.empty()));
            if(!player.isCreative())player.getMainHandItem().shrink(1);
            if(count>0)player.getInventory().placeItemBackInInventory(whole);
            if(left>0)player.getInventory().placeItemBackInInventory(remainder);
        }catch(Exception e){player.displayClientMessage(Component.literal("包めません："+e.getMessage()),true);}
    }
    private static final String SCRAPE="副手にゴムべらを持ってこそげ取ってください";
    private static boolean scraping(Player player){return player.getOffhandItem().is(KitchenTools.item("rubber_spatula"))&&!loaded(player.getOffhandItem());}
    private static void poured(Player player,long moved,long film){
        var text=Component.translatable("message.cooking_engine.transferred",CookingEngine.fmt(moved/1000.));
        if(film!=0)text.append(Component.translatable("message.cooking_engine.film",CookingEngine.fmt(film/1000.)));
        player.displayClientMessage(text,true);
    }
    static int angle(Player player){return Math.clamp(Math.round(45+player.getXRot()/2),1,90);}

    private record HeldMeal(CurryModel.Meal meal,SharedTable table){}
    private static HeldMeal heldMeal(ItemStack stack)throws Exception{
        var data=stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if(data!=null&&data.contains("CookingTable")){
            var table=SharedTable.load(data.copyTag().getByteArray("CookingTable"));
            return new HeldMeal(table.meal(),table);
        }
        return new HeldMeal(PortableMeal.read(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY)),null);
    }
    private static void writeHeld(Player player,ItemStack hand,HeldMeal held,CurryModel.Meal meal)throws Exception{
        writeHeld(player,hand,held,meal,false);
    }
    private static void writeHeld(Player player,ItemStack hand,HeldMeal held,CurryModel.Meal meal,boolean repack)throws Exception{
        if(held.table()!=null){
            var data=hand.get(DataComponents.BLOCK_ENTITY_DATA);
            Craft59.check(data!=null,"持っている器が変わりました");
            var tag=data.copyTag();
            tag.putByteArray("CookingTable",held.table().withMeal(meal).save());
            hand.set(DataComponents.BLOCK_ENTITY_DATA,CustomData.of(tag));
        }else if(repack||meal.snapshot().activeMg()==0)player.setItemInHand(InteractionHand.MAIN_HAND,PortableMeal.pack(meal,true));
        else PortableMeal.write(hand,meal);
    }

    static boolean continuousPourer(ItemStack stack){
        if(stack.is(CookingMod.DISH.get())&&stack.has(DataComponents.CUSTOM_DATA))return true;
        return stack.getItem() instanceof BlockItem item&&item.getBlock() instanceof KitchenBlock
            &&stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA,CustomData.EMPTY).contains("CookingTable");
    }

    /** scale is mg per tick at a fully open lip; threshold is the no-flow angle. */
    private static double[] pourCurve(CurryModel.Meal meal){
        var phases=Flow517.pourPhases(meal);
        if(phases.isEmpty())return null;
        long available=0;double viscous=0;
        for(var p:phases){
            long cap=Flow517.pourableMg(p);available+=cap;viscous+=cap*meal.qualitySurface().phase.viscosity(p);
        }
        viscous/=available;
        double speed=Math.max(.025,Math.pow(Math.max(0,(1-viscous)/(1-.08)),1.35));
        double fill=Math.min(1.,meal.snapshot().activeMg()/(meal.ware().capacityMl*1000.));
        double threshold=Math.toDegrees(Math.atan(1.5*(1-fill)));
        return new double[]{meal.ware().capacityMl*1000.*.35*speed/20,threshold};
    }
    private static final class Pouring{
        final BlockPos pos;final int dish,cell;final ItemStack stack;
        final KitchenEntity destination;
        double scale,threshold,pending;
        int degrees;
        long tick,commit,notice;
        Pouring(KitchenEntity kitchen,ItemStack stack,int cell,double[] curve,long now,int degrees){
            pos=kitchen.getBlockPos();dish=kitchen.centre;this.cell=cell;this.stack=stack;
            destination=kitchen;
            scale=curve[0];threshold=curve[1];tick=commit=notice=now;this.degrees=degrees;
        }
    }
    private static final Map<Player,Pouring> pours=new ConcurrentHashMap<>();

    private static boolean registered;
    static synchronized void register(){
        if(registered)return;
        registered=true;
        NeoForge.EVENT_BUS.addListener(Carry::rightClickBlock);
        NeoForge.EVENT_BUS.addListener(Carry::useStart);
        NeoForge.EVENT_BUS.addListener(Carry::useTick);
        NeoForge.EVENT_BUS.addListener(Carry::useStop);
        NeoForge.EVENT_BUS.addListener(Carry::playerTick);
        NeoForge.EVENT_BUS.addListener(Carry::logout);
    }

    private static KitchenEntity target(Player player,Pouring pour){
        var kitchen=pour.destination;
        var root=kitchen.root();
        if(kitchen.getLevel()!=player.level()||kitchen.isRemoved()||kitchen.centre!=pour.dish
                ||!player.level().hasChunkAt(pour.pos)||player.level().getBlockEntity(pour.pos)!=root)return null;
        if(!(player.pick(player.blockInteractionRange(),1,false) instanceof BlockHitResult hit)
                ||hit.getType()!=HitResult.Type.BLOCK||!hit.getBlockPos().equals(pour.pos)||hit.getDirection()!=Direction.UP)
            return null;
        var food=FoodHit.at(root,hit.getLocation());
        var now=food==null?DishLayout.pick(root,hit.getLocation()):food.dish();
        return now==kitchen?now:null;
    }
    private static double pourRate(Pouring pour,int degrees){
        if(degrees<=pour.threshold||pour.threshold>=90)return 0;
        double head=Math.min(1.,(degrees-pour.threshold)/(90-pour.threshold));
        return pour.scale*Math.pow(head,1.5);
    }

    static boolean pouring(Player player,ItemStack stack){
        if(player.level().isClientSide)return false;
        var pour=pours.get(player);
        return pour!=null&&pour.stack==stack;
    }
    static boolean beginPour(KitchenEntity kitchen,Player player,int cell){
        var stack=player.getMainHandItem();
        if(!continuousPourer(stack)||!player.isShiftKeyDown()||!player.getOffhandItem().isEmpty()||player.isUsingItem())return false;
        try{
            var meal=heldMeal(stack).meal();
            var curve=pourCurve(meal);
            if(curve==null)return false;
            if(player.level().isClientSide){
                player.startUsingItem(InteractionHand.MAIN_HAND);
                return true;
            }
            Craft59.check(kitchen.allowed(player)&&Worktops.hasFood(kitchen.getBlockState()),"注ぎ先に手が届きません");
            Craft59.check(!Freshness.spoiled(stack,player),"料理が傷んでいます");
            Craft59.check(!meal.holding()&&meal.gripped()==null&&meal.lifted()==null,"先に道具から食材を離してください");
            long space=kitchen.meal().ware().capacityMl*1000L-kitchen.meal().snapshot().activeMg();
            Craft59.check(space>=10,"器がいっぱいです");
            long now=player.level().getGameTime();
            pours.put(player,new Pouring(kitchen,stack,cell,curve,now,angle(player)));
            player.startUsingItem(InteractionHand.MAIN_HAND);
        }catch(Exception|AssertionError e){
            String reason=e.getMessage();
            player.displayClientMessage(Component.literal("注げません: "+(reason==null?"液体の状態を確認してください":reason)),true);
        }
        return true;
    }

    private static void rightClickBlock(PlayerInteractEvent.RightClickBlock event){
        if(event.getHand()!=InteractionHand.MAIN_HAND||event.getFace()!=Direction.UP)return;
        var player=event.getEntity();
        var stack=player.getMainHandItem();
        if(stack.is(CookingMod.DISH.get())||!player.isShiftKeyDown()||!player.getOffhandItem().isEmpty()
               ||!continuousPourer(stack))return;
        if(!(event.getLevel().getBlockEntity(event.getPos()) instanceof KitchenEntity root)
                ||!Worktops.hasFood(root.getBlockState()))return;
        var point=event.getHitVec().getLocation();
        var food=FoodHit.at(root,point);
        var kitchen=food==null?DishLayout.pick(root,point):food.dish();
        if(kitchen==null||!beginPour(kitchen,player,kitchen.cell(point)))return;
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    private static void useStart(LivingEntityUseItemEvent.Start event){
        if(event.getEntity() instanceof Player player&&!player.level().isClientSide){
            var pour=pours.get(player);
            if(pour!=null&&pour.stack==event.getItem()&&event.getDuration()<72000)event.setDuration(72000);
        }
    }

    private record PourStep(long moved,boolean sourceEmpty,boolean destinationFull,double[] curve){}
    private static PourStep commitPour(Player player,Pouring pour,long request)throws Exception{
        var kitchen=target(player,pour);
        Craft59.check(kitchen!=null&&kitchen.allowed(player),"注ぎ先から離れました");
        var hand=pour.stack;
        Craft59.check(player.getMainHandItem()==hand,"持っている器が変わりました");
        var held=heldMeal(hand);
        var source=held.meal();
        var table=kitchen.shared();
        long revision=table.revision();
        var dest=CurryModel.Meal.load(table.meal().save());
        long space=dest.ware().capacityMl*1000L-dest.snapshot().activeMg();
        Craft59.check(space>=10,"器がいっぱいです");
        request=Math.min(request,space);
        Craft59.check(request>=10,"注げる量が少なすぎます");
        long before=source.snapshot().activeMg()+dest.snapshot().activeMg();
        // Time and the player's changing lip angle are already integrated in pending.
        // The dose itself only chooses phases and allocates the requested mass, so use
        // the fully open lip here; otherwise a valid slow trickle below one 10 mg
        // tip-and-return dose could never commit.
        var amounts=Flow517.dose(source,90,request);
        var stream=new CurryModel.Meal.Pour();
        long moved=0;
        int bearing=Math.floorMod(Math.round(player.getYRot())+90,360);
        for(var entry:amounts.entrySet()){
            long amount=Math.min(entry.getValue(),space-moved);
            if(amount<10)continue;
            int impulse=Math.clamp(Math.round(pour.degrees*Math.min(1f,amount/45000f)/6),1,24);
            stream.move(source,dest,"pour",entry.getKey(),amount,pour.cell&31,pour.cell>>5&31,impulse,bearing);
            moved+=amount;
        }
        Craft59.check(moved>=10,"残りはゴムべらで移してください");
        Craft59.check(before==source.snapshot().activeMg()+dest.snapshot().activeMg(),"注いだ量が一致しません");
        Craft59.check(dest.save().length<=256*1024,"調理履歴が長すぎます");
        int sourceBytes=held.table()==null?source.save().length:held.table().withMeal(source).save().length;
        Craft59.check(sourceBytes<=256*1024,"手持ちの器の調理履歴が長すぎます");
        Craft59.check(kitchen.shared()==table&&table.revision()==revision&&player.getMainHandItem()==hand,
            "調理台か器が変わりました。選び直してください");
        writeHeld(player,hand,held,source);
        var top=dest.snapshot().parts().getLast();
        kitchen.lastTarget=top.token();kitchen.lastFood=top.inputs().isEmpty()?"":top.inputs().getFirst();
        kitchen.replace(table.withMeal(dest));
        KitchenMotion.play(player,kitchen,"pour",pour.cell);
        long active=source.snapshot().activeMg();
        return new PourStep(moved,active==0,dest.snapshot().activeMg()>=dest.ware().capacityMl*1000L-9,pourCurve(source));
    }

    private static void flushPour(Player player,Pouring pour){
        if(pour.pending<10)return;
        try{
            var step=commitPour(player,pour,(long)Math.floor(pour.pending));
            pour.pending=Math.max(0,pour.pending-step.moved());
        }catch(Exception|AssertionError e){
            String reason=e.getMessage();
            if(reason!=null)player.displayClientMessage(Component.literal("注ぎ止めました: "+reason),true);
        }
    }
    private static void endPour(Player player,Pouring pour,boolean flush,boolean stopItem){
        if(flush)flushPour(player,pour);
        pours.remove(player,pour);
        if(stopItem&&player.getUseItem()==pour.stack)player.stopUsingItem();
    }

    static void useTick(LivingEntityUseItemEvent.Tick event){
        if(!(event.getEntity() instanceof Player player)||player.level().isClientSide)return;
        var pour=pours.get(player);
        if(pour==null||pour.stack!=event.getItem())return;
        if(event.getHand()!=InteractionHand.MAIN_HAND||player.getMainHandItem()!=pour.stack||player.getUseItem()!=pour.stack){
            endPour(player,pour,false,false);return;
        }
        if(!player.isShiftKeyDown()){endPour(player,pour,true,true);return;}
        var kitchen=target(player,pour);
        if(kitchen==null||!kitchen.allowed(player)){endPour(player,pour,false,true);return;}
        long now=player.level().getGameTime();
        int degrees=angle(player);
        pour.degrees=Math.max(pour.degrees,degrees);
        long elapsed=Math.max(0,now-pour.tick);
        pour.pending+=pourRate(pour,degrees)*elapsed;
        pour.tick=now;
        long space=kitchen.meal().ware().capacityMl*1000L-kitchen.meal().snapshot().activeMg();
        if(space<10){endPour(player,pour,true,true);return;}
        if(pour.pending>=10&&(now-pour.commit>=10||pour.pending>=space)){
            try{
                var step=commitPour(player,pour,(long)Math.floor(pour.pending));
                pour.pending=Math.max(0,pour.pending-step.moved());
                pour.commit=now;pour.degrees=degrees;
                if(step.curve()!=null){pour.scale=step.curve()[0];pour.threshold=step.curve()[1];}
                if(now-pour.notice>=20){
                    pour.notice=now;
                    player.displayClientMessage(Component.literal(degrees+"° ・ 流量 "+Math.round(pourRate(pour,degrees)/5.)/10.+" g/s"),true);
                }
                if(step.sourceEmpty()||step.destinationFull()||step.curve()==null)endPour(player,pour,false,true);
            }catch(Exception|AssertionError e){
                String reason=e.getMessage();
                player.displayClientMessage(Component.literal("注ぎ止めました: "+(reason==null?"液体の状態を確認してください":reason)),true);
                endPour(player,pour,false,true);
            }
        }
    }
    static void useStop(LivingEntityUseItemEvent.Stop event){
        if(!(event.getEntity() instanceof Player player)||player.level().isClientSide)return;
        var pour=pours.get(player);
        if(pour!=null&&pour.stack==event.getItem())endPour(player,pour,true,false);
    }
    private static void playerTick(PlayerTickEvent.Post event){
        var player=event.getEntity();
        if(player.level().isClientSide)return;
        var pour=pours.get(player);
        if(pour!=null&&(player.getUseItem()!=pour.stack||player.getMainHandItem()!=pour.stack))
            endPour(player,pour,false,false);
    }
    private static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof Player player&&!player.level().isClientSide)pours.remove(player);
    }

    private static void decant(KitchenEntity kitchen,Player player,int cell,CurryModel.Meal source,SharedTable table,CurryModel.Meal dest)throws Exception{
        var hand=player.getMainHandItem();
        var held=heldMeal(hand);
        long revision=table.revision();
        var staged=CurryModel.Meal.load(source.save());
        var amounts=Flow517.dose(staged,angle(player),Math.round(MeasureTools.amount(player.getOffhandItem())*1000));
        long before=staged.snapshot().activeMg()+dest.snapshot().activeMg();
        long space=dest.ware().capacityMl*1000L-dest.snapshot().activeMg(),spilled=0,poured=0;
        Craft59.check(space>=10,"器がいっぱいです");
        var stream=new CurryModel.Meal.Pour();
        int count=0,bearing=Math.floorMod(Math.round(player.getYRot())+90,360);
        for(var entry:amounts.entrySet()){
            long amount=entry.getValue(),in=Math.min(space,amount);
            if(in<10)in=0;
            if(amount-in>0&&amount-in<10)amount=in;
            if(in>0){
                int impulse=Math.clamp(Math.round(angle(player)*Math.min(1f,in/45000f)/6),1,24);
                stream.move(staged,dest,"pour",entry.getKey(),in,cell&31,cell>>5&31,impulse,bearing);
                count++;
            }
            if(amount>in)staged.apply("dispatch "+entry.getKey()+" "+(amount-in));
            poured+=in;space-=in;spilled+=amount-in;
        }
        Craft59.check(before==staged.snapshot().activeMg()+dest.snapshot().activeMg()+spilled,"注いだ量が一致しません");
        Craft59.check(dest.save().length<=256*1024,"調理履歴が長すぎます");
        Craft59.check(kitchen.shared()==table&&table.revision()==revision&&player.getMainHandItem()==hand,
            "調理台か器が変わりました。選び直してください");
        table.withMeal(dest).save();
        writeHeld(player,hand,held,staged);
        var top=dest.snapshot().parts().getLast();
        kitchen.lastTarget=top.token();kitchen.lastFood=top.inputs().isEmpty()?"":top.inputs().getFirst();
        kitchen.replace(table.withMeal(dest));
        KitchenMotion.tip(player,kitchen,cell,false,count);
        String message=angle(player)+"° ・ "+CookingEngine.fmt(poured/1000.)+" g 注ぎました";
        if(spilled>0){
            message+=" ・ "+CookingEngine.fmt(spilled/1000.)+" g こぼれました";
            var pos=kitchen.getBlockPos();
            ((net.minecraft.server.level.ServerLevel)player.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH,
                pos.getX()+.5+kitchen.shiftX(),KitchenMotion.surface(player.level(),pos),pos.getZ()+.5+kitchen.shiftZ(),8,.22,.03,.22,.03);
        }
        player.displayClientMessage(Component.literal(message),true);
    }

    static void exchange(KitchenEntity kitchen,Player player,int cell){
        if(!kitchen.allowed(player))return;
        var hand=player.getMainHandItem();
        try{
            var dest=heldMeal(hand).meal();
            if(dest.snapshot().activeMg()>0){
                emptyInto(kitchen,player,cell);
                return;
            }
            Craft59.check(!dest.dirtyWare().contains(dest.ware()),"先に器を洗ってください");
            Craft59.check(!kitchen.heating&&kitchen.timerJobs.isEmpty(),"加熱・加工を終えてから移してください");
            var table=kitchen.shared();
            var source=CurryModel.Meal.load(table.meal().save());
            var snapshot=source.snapshot();
            Craft59.check(snapshot.activeMg()>0,"中身が空です");
            Craft59.check(!source.holding()&&source.gripped()==null&&source.lifted()==null,"先に道具から食材を離してください");
            var blocks=source.qualityBlocks();
            var pour=new CurryModel.Meal.Pour();
            for(var part:snapshot.parts()){
                boolean liquid=Liquids511.needsSpoon(part,blocks);
                pour.move(source,dest,liquid?"pour":"layer",part.token(),part.massMg(),16,16);
            }
            Craft59.check(source.snapshot().activeMg()==0&&dest.snapshot().activeMg()==snapshot.activeMg(),"移した重さが一致しません");
            var filled=PortableMeal.pack(dest,true);
            String preserved=kitchen.smoker.preservation(table.meal());
            if(!preserved.isEmpty())Freshness.preserve(filled,preserved);
            var next=table.withMeal(source);
            next.save();
            kitchen.lastFood=kitchen.lastTarget="";
            kitchen.replace(next);
            player.setItemInHand(InteractionHand.MAIN_HAND,filled);
            KitchenMotion.play(player,kitchen,"scoop",cell);
        }catch(Exception e){
            player.displayClientMessage(Component.translatable("message.cooking_engine.transfer_error",SupplyGuide.translated(String.valueOf(e.getMessage()))),true);
        }
    }

    // Slide each loose piece inward only as far as the lip requires. Keep all
    // voxels rigid; if even the centre fails, normal validation aborts the batch.
    private static int landing(Ware526 ware,java.util.List<CurryModel.Block> blocks,String token,int[] bounds,int x,int z){
        int steps=Math.max(Math.abs(16-x),Math.abs(16-z));
        attempt: for(int n=steps;n>0;n--){
            int cx=16+(x-16)*n/steps,cz=16+(z-16)*n/steps;
            if(!ware.contains(cx,cz))continue;
            if(bounds!=null){
                int dx=cx-(bounds[0]+bounds[1])/2,dz=cz-(bounds[2]+bounds[3])/2;
                for(var b:blocks)if(token.equals(b.token())){
                    for(int row=b.z()+dz;row<b.z()+dz+b.d();row++){
                        if(!ware.contains(b.x()+dx,row)||!ware.contains(b.x()+dx+b.w()-1,row))continue attempt;
                    }
                }
            }
            return cx+32*cz;
        }
        return 16+32*16;
    }

    static void emptyInto(KitchenEntity kitchen,Player player,int cell){
        if(!kitchen.allowed(player))return;
        var hand=player.getMainHandItem();
        try{
            Craft59.check(!Freshness.spoiled(hand,player),"料理が傷んでいます");
            boolean board=hand.is(Worktops.block("cutting_board").asItem());
            var held=heldMeal(hand);
            var original=held.meal();
            var meal=CurryModel.Meal.load(original.save());
            var contents=meal.snapshot();
            Craft59.check(contents.activeMg()>0,"中身が空です");
            Craft59.check(!meal.holding()&&meal.gripped()==null&&meal.lifted()==null,"先に道具から食材を離してください");
            var table=kitchen.shared();
            long revision=table.revision();
            var dest=CurryModel.Meal.load(table.meal().save());
            if(!board&&player.getOffhandItem().is(MeasureTools.item("measuring_cup"))){
                decant(kitchen,player,cell,meal,table,dest);
                return;
            }
            long expected=dest.snapshot().activeMg()+contents.activeMg();
            boolean scrape=board||scraping(player);
            long film=0;
            int count=0;
            var blocks=meal.qualityBlocks();
            var extents=new HashMap<String,int[]>();
            int minX=32,maxX=0,minZ=32,maxZ=0;
            for(var b:blocks)if(b.token()!=null){
                var e=extents.computeIfAbsent(b.token(),k->new int[]{32,0,32,0});
                e[0]=Math.min(e[0],b.x());e[1]=Math.max(e[1],b.x()+b.w());
                e[2]=Math.min(e[2],b.z());e[3]=Math.max(e[3],b.z()+b.d());
                minX=Math.min(minX,b.x());maxX=Math.max(maxX,b.x()+b.w());
                minZ=Math.min(minZ,b.z());maxZ=Math.max(maxZ,b.z()+b.d());
            }
            int centreX=(minX+maxX)/2,centreZ=(minZ+maxZ)/2,cx=cell%32,cz=cell/32;
            // Both meals are detached. Publish only after every solid and liquid fits.
            var pour=new CurryModel.Meal.Pour();
            for(var part:contents.parts()){
                boolean liquid=Liquids511.needsSpoon(part,blocks);
                long moved=scrape||!liquid?part.massMg():Flow517.pourableMg(part);
                film+=part.massMg()-moved;
                if(moved==0)continue;
                var e=extents.get(part.token());
                int x=e==null?cx:cx+(e[0]+e[1])/2-centreX,z=e==null?cz:cz+(e[2]+e[3])/2-centreZ;
                int drop=landing(dest.ware(),blocks,part.token(),liquid?null:e,x,z);
                pour.move(meal,dest,liquid?"pour":"layer",part.token(),moved,drop%32,drop/32);
                count++;
            }
            Craft59.check(contents.activeMg()>film,SCRAPE);
            Craft59.check(meal.snapshot().activeMg()==film&&dest.snapshot().activeMg()+film==expected,"移した食材の重さが一致しません");
            Craft59.check(dest.save().length<=256*1024,"調理履歴が長すぎます");
            Craft59.check(kitchen.shared()==table&&table.revision()==revision&&player.getMainHandItem()==hand,"調理台か器が変わりました。選び直してください");
            var next=table.withMeal(dest);
            next.save();
            writeHeld(player,hand,held,meal,true);
            var top=dest.snapshot().parts().getLast();
            kitchen.lastTarget=top.token();
            kitchen.lastFood=top.inputs().isEmpty()?"":top.inputs().getFirst();
            kitchen.replace(next);
            KitchenMotion.tip(player,kitchen,cell,board,count);
            poured(player,contents.activeMg()-film,film);
        }catch(Exception e){
            player.displayClientMessage(Component.translatable("message.cooking_engine.transfer_error",SupplyGuide.translated(String.valueOf(e.getMessage()))),true);
        }
    }
    static void servePan(KitchenEntity kitchen,Player player,int cell){
        var hand=player.getMainHandItem();
        try{
            var tag=hand.get(DataComponents.BLOCK_ENTITY_DATA).copyTag();
            Craft59.check(tag.contains("CookingTable"),"フライパンは空です");
            var source=SharedTable.load(tag.getByteArray("CookingTable"));
            var meal=source.meal();
            var parts=source.snapshot().parts();
            Craft59.check(!parts.isEmpty(),"フライパンは空です");
            // Heating can append several tiny condensate pools after the actual food.
            var blocks=meal.qualityBlocks();
            var part=parts.reversed().stream().filter(p->!Liquids511.needsSpoon(p,blocks))
                .findFirst().orElseGet(()->parts.stream().max(java.util.Comparator.comparingLong(CookingEngine.Part::massMg)).orElseThrow());
            boolean liquid=Liquids511.needsSpoon(part,blocks);
            var table=kitchen.shared();
            var dest=CurryModel.Meal.load(table.meal().save());
            long before=dest.snapshot().activeMg();
            long moved=liquid&&!part.inputs().isEmpty()&&!scraping(player)?Flow517.pourableMg(part):part.massMg();
            Craft59.check(moved>0,SCRAPE);
            long film=part.massMg()-moved;
            // Each heat step can leave a separate pool. A pan of only rendered
            // juices drains in one tilt, without scraping unrelated sauce or oil.
            if(liquid&&parts.size()>1&&parts.stream().allMatch(p->p.inputs().isEmpty()
                    &&Liquids511.needsSpoon(p,blocks))&&before+source.snapshot().activeMg()<=dest.ware().capacityMl*1000L){
                var pour=new CurryModel.Meal.Pour();
                moved=source.snapshot().activeMg();
                film=0;
                for(var p:parts)pour.move(meal,dest,"pour",p.token(),p.massMg(),cell%32,cell/32);
            }else dest.receive(liquid?"pour":"layer",meal.dispatch(part.token(),moved),cell%32,cell/32);
            Craft59.check(dest.snapshot().activeMg()==before+moved,"移した食材の重さが一致しません");
            Craft59.check(dest.save().length<=256*1024,"調理履歴が長すぎます");
            tag.putByteArray("CookingTable",source.save());
            var next=table.withMeal(dest);
            hand.set(DataComponents.BLOCK_ENTITY_DATA,CustomData.of(tag));
            kitchen.lastFood=part.inputs().isEmpty()?"":part.inputs().getFirst();
            kitchen.lastTarget=dest.snapshot().parts().getLast().token();
            kitchen.replace(next);
            KitchenMotion.play(player,kitchen,liquid?"pour":"place",cell);
            poured(player,moved,film);
        }catch(Exception e){
            player.displayClientMessage(Component.translatable("message.cooking_engine.transfer_error",SupplyGuide.translated(String.valueOf(e.getMessage()))),true);
        }
    }
    static boolean use(KitchenEntity kitchen,Player player,int x,int z,int height){
        return use(kitchen,player,x,z,height,null,KitchenTools.workingHand(player));
    }
    static boolean use(KitchenEntity kitchen,Player player,int x,int z,int height,String preferredToken,InteractionHand side){
        if(!kitchen.allowed(player)||kitchen.isRemoved()||!Worktops.hasFood(kitchen.getBlockState()))return false;
        var hand=player.getItemInHand(side);
        String tool=KitchenTools.id(hand);
        String action=switch(tool){
            case "small_ladle","ladle","large_ladle" -> "pour";
            case "rice_paddle" -> "scoop";
            case "tongs","strainer" -> "layer";
            default -> null;
        };
        if(action==null||hand.getCount()!=1)return false;
        try{
            ServingGrid.bounds(x,z,1);
            var table=kitchen.shared();
            long version=table.revision(),before=table.snapshot().activeMg();
            boolean deposit=loaded(hand);
            var serving=new CompoundTag();
            // Stage the whole operation before publishing either side on the server thread.
            var next=CurryModel.Meal.load(table.meal().save());
            long mg;
            if(deposit){
                var tag=hand.get(DataComponents.CUSTOM_DATA).copyTag().getCompound(KEY);
                String packet=tag.getString("Portion");
                mg=tag.getLong("Mass");
                Craft59.check(mg>0&&tag.getInt("Check")==checksum(tool,packet),"道具に載せた食材の記録が壊れています");
                next.receive(action,packet,x,z);
                Craft59.check(next.save().length<=256*1024,"取り分けの履歴が長すぎます。別の器を選んでください");
                Craft59.check(next.snapshot().activeMg()-before==mg,"移した食材の重さが一致しません");
            }else{
                String token=preferredToken==null?KitchenTools.target(next,x,z,height):preferredToken;
                var part=next.snapshot().parts().stream().filter(p->p.token().equals(token)).findFirst()
                    .orElseThrow(()->new IllegalArgumentException("取り分ける食材を狙ってください"));
                String packet=next.dispatch(token,portion(tool,part,next,KitchenTools.mode(hand)==1));
                mg=before-next.snapshot().activeMg();
                serving.putString("Portion",packet);
                if(!part.inputs().isEmpty())serving.putString("Food",part.inputs().getFirst());
                serving.putLong("Mass",mg);
                serving.putInt("Check",checksum(tool,packet));
            }
            Craft59.check(kitchen.shared()==table&&table.revision()==version&&player.getItemInHand(side)==hand,
                "調理台か道具が変わりました。選び直してください");
            kitchen.lastFood=deposit?hand.get(DataComponents.CUSTOM_DATA).copyTag().getCompound(KEY).getString("Food"):serving.getString("Food");
            CustomData.update(DataComponents.CUSTOM_DATA,hand,tag->{if(deposit)tag.remove(KEY);else tag.put(KEY,serving);});
            kitchen.lastTarget=deposit?next.snapshot().parts().getLast().token():"";
            kitchen.replace(table.withMeal(next));
            player.displayClientMessage(Component.literal(mg/1000.+(deposit?" g 移しました":" g 取り分けました。移し先の器を右クリック")),true);
            return true;
        }catch(Exception|AssertionError e){
            String reason=e.getMessage();
            player.displayClientMessage(Component.literal("取り分けできません: "+(reason==null?"量と位置を確認してください":reason)),true);
            return false;
        }
    }
}
