package cooking.engine;

import com.mojang.logging.LogUtils;
import java.io.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class KitchenEntity extends BlockEntity {
    // Cold histories can contain hundreds of heat steps. Leave Minecraft's
    // terrain workers free when a player enters a kitchen full of cookware.
    static final java.util.concurrent.Executor REPLAYS=new java.util.concurrent.ForkJoinPool(
            Math.clamp(Runtime.getRuntime().availableProcessors()/3,1,4));
    private SharedTable table;
    private KitchenEntity owner;
    KitchenEntity root(){return owner==null?this:owner;}
    List<KitchenEntity> others=List.of();
    int centre;
    double shiftX(){return DishLayout.x(centre);}
    double shiftZ(){return DishLayout.z(centre);}
    net.minecraft.world.phys.shapes.VoxelShape footprint(){
        var current=level!=null&&level.isClientSide?view:table==null?null:table.meal();
        return Worktops.dishShape(current==null?Ware526.PLATE:current.ware()).move(shiftX(),0,shiftZ());
    }
    static KitchenEntity at(net.minecraft.world.level.Level level,BlockPos pos,Player player){
        if(!(level.getBlockEntity(pos) instanceof KitchenEntity root))return null;
        if(root.others.isEmpty())return root;
        var hit=player.pick(player.blockInteractionRange(),1,false);
        return DishLayout.pick(root,hit.getLocation());
    }
    KitchenEntity byRevision(long expected){
        for(var dish:others)if(dish.version()==expected)return dish;
        return this;
    }
    int cell(net.minecraft.world.phys.Vec3 hit){
        int x=Math.clamp((int)((hit.x-worldPosition.getX()-shiftX())*32),1,30);
        int z=Math.clamp((int)((hit.z-worldPosition.getZ()-shiftZ())*32),1,30);
        return x+32*z;
    }
    int cell(net.minecraft.world.phys.BlockHitResult hit){
        return hit.getDirection()==Direction.UP?cell(hit.getLocation()):16+32*16;
    }
    private KitchenEntity child(){
        var dish=new KitchenEntity(worldPosition,getBlockState());
        dish.owner=this;
        if(level!=null)dish.setLevel(level);
        return dish;
    }
    @Override public void setLevel(net.minecraft.world.level.Level world){
        super.setLevel(world);
        for(var dish:others)dish.setLevel(world);
    }
    @Override public void setRemoved(){
        for(var dish:others)dish.setRemoved();
        super.setRemoved();
    }
    void addDish(int key,CurryModel.Meal meal){
        var dish=child();
        dish.centre=key;
        dish.table=dish.shared().withMeal(meal);
        if(others.isEmpty())others=new ArrayList<>();
        others.add(dish);
        sync();
    }
    boolean removeDish(){
        if(owner==null&&others.isEmpty())return level.removeBlock(worldPosition,false);
        var root=root();
        var removed=owner==null?others.getLast():this;
        if(owner==null){
            centre=removed.centre;
            table=removed.table;
            sentMeal=null;
            timerJobs.clear();
            timerJobs.addAll(removed.timerJobs);
            lastTarget=lastFood="";
            bladeUntil=-1;
        }
        root.others.remove(removed);
        removed.setRemoved();
        root.sync();
        return true;
    }
    private void saveLayout(CompoundTag tag,HolderLookup.Provider provider,boolean client){
        if(centre!=0)tag.putInt("DishCentre",centre);
        if(others.isEmpty())return;
        var list=new net.minecraft.nbt.ListTag();
        for(var dish:others)list.add(client?dish.getUpdateTag(provider):dish.saveCustomOnly(provider));
        tag.put("OtherDishes",list);
    }
    private void loadLayout(CompoundTag tag,HolderLookup.Provider provider){
        centre=tag.getInt("DishCentre");
        if(others.isEmpty()&&!tag.contains("OtherDishes"))return;
        var next=new ArrayList<KitchenEntity>();
        for(var entry:tag.getList("OtherDishes",10)){
            var data=(CompoundTag)entry;
            KitchenEntity dish=null;
            for(var old:others)if(old.centre==data.getInt("DishCentre")){dish=old;break;}
            if(dish==null)dish=child();
            dish.loadCustomOnly(data,provider);
            next.add(dish);
        }
        for(var old:others)if(!next.contains(old))old.setRemoved();
        others=next;
    }
    final Hygiene hygiene=new Hygiene();
    final Cupboard cupboard=new Cupboard();
    final ThermalControl thermal=new ThermalControl();
    final KitchenMachine machine=new KitchenMachine();
    final SmokeChamber smoker=new SmokeChamber();
    boolean heating;
    int heatPower=3,residualTicks;
    int ovenC=180;
    boolean ovenDish;
    private void saveAppliance(CompoundTag tag,HolderLookup.Provider provider){
        cupboard.save(tag,provider);
        thermal.save(tag);
        machine.save(tag);
        smoker.save(tag);
        if(ovenC!=180)tag.putInt("OvenC",ovenC);
        if(ovenDish)tag.putBoolean("OvenDish",true);
    }
    boolean bare;
    int cookTicks;
    String lastFood="",lastTarget="";
    int bladeActor,bladeCell;
    long bladeUntil=-1;
    private CurryModel.Meal view;
    FoodHit.Picks pickBoxes;
    final List<KitchenTimer.Job> timerJobs=new ArrayList<>();
    long thawScanRevision=-1;
    private java.util.concurrent.CompletableFuture<byte[]> heatStep;
    private byte[] beforeHeat;
    private String pendingHeat;

    void heat(SharedTable current,String command){
        // Chunk saves must not join a worker on the server thread. Journal the
        // committed table and exactly one outstanding action until publication.
        long revision=current.revision();
        cacheView(current,revision);
        try{beforeHeat=current.save();}
        catch(IOException e){throw new UncheckedIOException(e);}
        pendingHeat=command;
        heatStep=java.util.concurrent.CompletableFuture.supplyAsync(()->{
            try{
                current.shape("appliance",revision,command);
                return current.meal().save();
            }catch(IOException e){
                throw new UncheckedIOException(e);
            }catch(IllegalArgumentException|IllegalStateException e){
                LogUtils.getLogger().debug("Heating stopped",e);
                return null;
            }
        },net.minecraft.Util.backgroundExecutor());
    }
    private void finishHeat(){
        if(heatStep==null)return;
        byte[] next=heatStep.join();
        heatStep=null;
        beforeHeat=null;
        pendingHeat=null;
        if(next==null){heating=false;cookTicks=0;residualTicks=0;}
        else{sentMeal=next;sentRevision=table.revision();}
        if(!isRemoved()&&level!=null)sync();
    }
    void publish(CurryModel.Meal next,long revision){
        view=next;
        pickBoxes=null;
        version=revision;
    }
    private long version;
    private long sentRevision;
    private byte[] sentMeal;
    private byte[] unreadable;
    private java.util.concurrent.CompletableFuture<SharedTable> restoring;

    private void finishRestore(){
        if(restoring==null)return;
        try{
            table=restoring.join();
            unreadable=null;
            if(pendingHeat!=null)heat(table,pendingHeat);
        }catch(java.util.concurrent.CompletionException e){
            LogUtils.getLogger().error("Cannot restore kitchen at {}",worldPosition,e.getCause());
        }finally{restoring=null;}
        if(table!=null&&!isRemoved()&&level!=null)sync();
    }
    private final static String BURNERS="Burners";
    private Station station=new Station();
    private byte[] damagedStation;
    private long stationVersion;
    private List<String> vessels=List.of();
    long stationVersion(){return level!=null&&level.isClientSide?stationVersion:station.revision();}
    boolean stationRunning(){return station.running();}
    List<String> vessels(){return vessels;}
    void advance(){
        if(restoring!=null){
            // Deadlines are in world time. An overdue job must commit on the
            // first loaded tick, before the player can change its ingredients.
            if(!restoring.isDone()&&timerJobs.stream().noneMatch(job->job.finish<=level.getGameTime()))return;
            finishRestore();
        }
        if(heatStep!=null&&heatStep.isDone())finishHeat();
        if(heatStep==null&&unreadable==null){
            ThermalControl.tick(this);
            if(getBlockState().is(Worktops.block("smokehouse")))smoker.tick(this);
            else if(heating||residualTicks>0)Appliance.tick(this);
        }
        if(station.running()&&station.tick())sync();
        if(heatStep==null)KitchenTimer.tick(this);
        if(owner==null)for(var dish:others)KitchenTimer.tick(dish);
    }
    @Override public void onChunkUnloaded(){
        if(station.suspend())setChanged();
        super.onChunkUnloaded();
    }
    private static final String SAVED="CookingTable",VIEW="MealView",ENERGY="cooking_engine:pending_kcal";
    KitchenEntity(BlockPos pos,BlockState state){super(CookingMod.ENTITY.get(),pos,state);}
    private SharedTable table(){
        finishRestore();
        finishHeat();
        if(unreadable!=null)throw new IllegalStateException("調理台の保存を読み込めません。元のデータを保持しています");
        if(table==null)try{
            var next=SharedTable.placed(Menu54.meal("plate"));
            var ware=Worktops.vessel(getBlockState());
            if(ware!=Ware526.PLATE)next.meal().apply("ware "+ware.name().toLowerCase(Locale.ROOT));
            table=next;
        }catch(Exception e){throw new IllegalStateException(e);}
        return table;
    }
    SharedTable shared(){return table();}
    void replace(SharedTable next){table=next;sync();}
    void cycleWare(Player player){
        if(!allowed(player))return;
        var meal=meal();
        act(player,version(),"ware "+Worktops.nextTableware(meal.ware()).name().toLowerCase(Locale.ROOT));
    }
    boolean allowed(Player player){return !bare&&!smoker.running()&&canAccess(player);}
    boolean canAccess(Player player){
        finishRestore();
        return level!=null&&!level.isClientSide&&!isRemoved()&&unreadable==null&&player.level()==level&&!player.isSpectator()&&player.isAlive()
            &&player.mayBuild()&&level.mayInteract(player,worldPosition)&&player.canInteractWithBlock(worldPosition,0);
    }
    CurryModel.Meal meal(){return level!=null&&level.isClientSide?view:table().meal();}
    boolean mealLoaded(){return level!=null&&level.isClientSide?view!=null:table!=null;}
    long version(){return level!=null&&level.isClientSide?version:table().revision();}
    // A packed vessel retains its meal, not the burner it was sitting on.
    void pack(ItemStack stack,HolderLookup.Provider provider){
        // Portable cookware readers expect a self-contained, finished table.
        finishRestore();
        finishHeat();
        saveToItem(stack,provider);
        if(heating||cookTicks!=0||residualTicks!=0||thermal.riceStage()!=ThermalControl.RICE_OFF||thermal.preheating())
            CustomData.update(DataComponents.BLOCK_ENTITY_DATA,stack,tag->{
                tag.remove("ResidualTicks");
                tag.remove("Heating");
                tag.remove("CookTicks");
                tag.remove("ThermalPreheat");
                tag.remove("ThermalPreheatBoost");
                tag.remove("ThermalRiceStage");
                tag.remove("ThermalRiceTicks");
            });
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider provider){
        super.saveAdditional(tag,provider);
        saveLayout(tag,provider,false);
        hygiene.save(tag,provider);
        saveAppliance(tag,provider);
        if(bare)tag.putBoolean("BareTable",true);
        if(heating)tag.putBoolean("Heating",true);
        if(cookTicks!=0)tag.putInt("CookTicks",cookTicks);
        if(heatPower!=3)tag.putInt("HeatPower",heatPower);
        if(residualTicks!=0)tag.putInt("ResidualTicks",residualTicks);
        KitchenTimer.save(this,tag);
        try{
            byte[] data=damagedStation!=null?damagedStation:station.save();
            if(data.length>0)tag.putByteArray(BURNERS,data);
        }catch(IOException e){throw new UncheckedIOException(e);}
        if(pendingHeat!=null)tag.putString("PendingHeat",pendingHeat);
        if(unreadable!=null)tag.putByteArray(SAVED,unreadable);
        else if(beforeHeat!=null)tag.putByteArray(SAVED,beforeHeat);
        else if(table!=null)try{tag.putByteArray(SAVED,table.save());}catch(IOException e){throw new UncheckedIOException(e);}
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider provider){
        super.loadAdditional(tag,provider);
        // A data replacement supersedes the old worker, which only owns its old table.
        heatStep=null;
        beforeHeat=null;
        pendingHeat=null;
        sentMeal=null;
        if(owner==null&&getBlockState().is(CookingMod.PLACED_DISH.get()))loadLayout(tag,provider);
        else centre=tag.getInt("DishCentre");
        heating=tag.getBoolean("Heating");
        bare=tag.getBoolean("BareTable");
        cookTicks=tag.getInt("CookTicks");
        heatPower=tag.contains("HeatPower")?Math.clamp(tag.getInt("HeatPower"),1,3):3;
        residualTicks=Math.clamp(tag.getInt("ResidualTicks"),0,2);
        ovenC=tag.contains("OvenC")?Math.clamp(tag.getInt("OvenC"),40,300):180;
        ovenDish=tag.getBoolean("OvenDish");
        cupboard.load(tag,provider);
        thermal.load(tag);
        machine.load(tag);
        smoker.load(tag);
        KitchenTimer.load(this,tag);
        if(!tag.contains("KitchenView")||Worktops.id(getBlockState()).equals("fridge")||getBlockState().is(Worktops.block("sink")))hygiene.load(tag,provider);
        if(!tag.contains("KitchenView")){
            table=null;
            if(restoring!=null)restoring.cancel(false);
            restoring=null;
            unreadable=null;
            damagedStation=null;
            station=new Station();
        }
        if(tag.contains(BURNERS)){
            damagedStation=tag.getByteArray(BURNERS);
            try{
                station=Station.load(damagedStation);
                damagedStation=null;
            }catch(IOException e){LogUtils.getLogger().error("Cannot restore burner at {}",worldPosition,e);}
        }
        if(tag.contains("Vessels")){
            stationVersion=tag.getLong("StationRevision");
            vessels=List.of(tag.getString("Vessels").split("\n"));
        }
        try{
            if(tag.contains(VIEW)&&level!=null&&level.isClientSide){
                long revision=tag.getLong("Revision");
                if(view==null||version!=revision)KitchenRenderer.receive(this,revision,tag.getByteArray(VIEW));
            }else if(tag.contains(SAVED)){
                byte[] bytes=tag.getByteArray(SAVED);
                // While replay is pending, save the original bytes verbatim. Placed
                // dishes need their footprint immediately for neighbouring hit tests.
                unreadable=bytes;
                if(getBlockState().is(CookingMod.PLACED_DISH.get())||!Worktops.hasFood(getBlockState())){
                    table=SharedTable.load(bytes);
                    unreadable=null;
                }else{
                    String step=tag.getString("PendingHeat");
                    if(!step.isEmpty()){
                        pendingHeat=step; // Keep unknown future formats intact on resave.
                        if(step.length()>64||!step.matches("(?:(?:pan all sear|(?:bake|steam) all|(?:boil|simmer|fry) (?:p[0-9]+|main),all|reduce (?:p[0-9]+|main)) 10 [0-9]{1,3}|residual (?:p[0-9]+|main) 10)"))
                            throw new IOException("Invalid pending heat step");
                    }
                    restoring=java.util.concurrent.CompletableFuture.supplyAsync(()->{
                        try{return SharedTable.load(bytes);}
                        catch(Exception e){throw new java.util.concurrent.CompletionException(e);}
                    },REPLAYS);
                }
            }
        }catch(Exception e){LogUtils.getLogger().error("Cannot restore kitchen at {}",worldPosition,e);}
    }
    private void cacheView(SharedTable current,long revision){
        if(sentMeal!=null&&sentRevision==revision)return;
        try{sentMeal=current.meal().save();}
        catch(IOException e){throw new UncheckedIOException(e);}
        sentRevision=revision;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider provider){
        var tag=new CompoundTag();
        tag.putBoolean("KitchenView",true);
        saveLayout(tag,provider,true);
        if(bare)tag.putBoolean("BareTable",true);
        tag.putBoolean("Heating",heating);
        tag.putInt("HeatPower",heatPower);
        tag.putInt("ResidualTicks",residualTicks);
        saveAppliance(tag,provider);
        KitchenTimer.save(this,tag);
        if(getBlockState().is(Worktops.block("sink"))||CabinetBlock.open(getBlockState())&&Worktops.id(getBlockState()).equals("fridge"))hygiene.save(tag,provider);
        if(unreadable!=null||!Worktops.hasFood(getBlockState()))return tag;
        // A new observer can join mid-step. Never block packet generation on a worker:
        // send the last complete frame; finishHeat broadcasts the next revision.
        if(heatStep==null)cacheView(table(),version());
        tag.putByteArray(VIEW,sentMeal);
        tag.putLong("Revision",sentRevision);
        tag.putLong("StationRevision",stationVersion());
        tag.putString("Vessels",String.join("\n",station.inspect()));
        return tag;
    }
    private byte[] broadcastMeal;
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){
        var packet=ClientboundBlockEntityDataPacket.create(this);
        // Tracking starts through getUpdateTag (always complete). Timer and heat-control
        // broadcasts need not repeat the same immutable event log every second.
        if(sentMeal!=null&&sentMeal==broadcastMeal)packet.getTag().remove(VIEW);
        broadcastMeal=sentMeal;
        return packet;
    }

    void sync(){
        pickBoxes=null;
        if(owner!=null){owner.sync();return;}
        setChanged();
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
    static void feed(Player player,double kcal){
        if(kcal<=0||player.isCreative())return;
        var data=player.getPersistentData();
        double energy=kcal+data.getDouble(ENERGY);
        int points=(int)(energy/40);
        data.putDouble(ENERGY,energy%40);
        if(points>0)player.getFoodData().eat(Math.min(20,points),.25F);
    }
    static boolean measurable(String id){
        return switch(CookingEngine.role(id)){
            case "flour","wheat","starch","sugar","salt","kansui","water","milk","stock409","soyMilk",
                 "egg","white","yolk","cream","oil","soy","vinegar","honey","syrup" -> true;
            default -> false;
        };
    }
    static boolean measuring(Player player,String id){
        var offhand=player.getOffhandItem();
        if(MeasureTools.isTool(offhand))return MeasureTools.measures(player,id);
        if(!measurable(id))return false;
        return offhand.is(KitchenTools.item("spoon"))||offhand.is(KitchenTools.item("ramen_spoon"));
    }
    static boolean wholeEgg(ItemStack stack,String id){
        return (id.equals("egg")||id.equals("jp12004"))&&id.equals(Ingredients.whole(stack));
    }
    private static String deposit(String id){
        return switch(CookingEngine.role(id)){
            case "rice","flour","wheat","riceFlour","riceflour","starch","crumb" -> "scoop";
            case "water","milk","oil","honey","syrup","egg","white","yolk","kansui","soy","vinegar","stock409","soyMilk" -> "pour";
            default -> "layer";
        };
    }
    private SharedTable.Result add(Player player,long revision,String[] args)throws Exception{
        boolean wash=args[0].equals("washware"),portion=args[0].equals("portion");
        if(wash?args.length!=2:portion?args.length!=5&&args.length!=6:args.length!=1&&args.length!=3)
            throw new IllegalArgumentException("harvest [X Z] / portion layer|scoop|pour g X Z [食材ID] / washware WARE");
        ItemStack stack=player.getMainHandItem();
        Freshness.update(stack,player,1);
        String id=Ingredients.id(stack);
        if(id==null||stack.isEmpty()||wash&&!id.equals("water"))throw new IllegalArgumentException(wash?"水を持ってください":"主手に食材を持ってください");
        if(portion&&args.length==6&&!id.equals(args[5]))throw new IllegalArgumentException(Dish53.label(args[5])+" を持ってください");
        boolean measured=!wash&&measuring(player,id);
        double held=Ingredients.available(stack)*stack.getCount();
        double grams=wash?Ingredients.measure(stack,100):measured?
            (MeasureTools.isTool(player.getOffhandItem())?MeasureTools.pourGrams(player,id,this,held):
                Ingredients.measure(stack,Math.min(player.isShiftKeyDown()?10:1,held))):
            portion?Ingredients.measure(stack,Double.parseDouble(args[2])):Ingredients.available(stack);
        String owner=player.getStringUUID();
        boolean frozen=!wash&&Freshness.frozen(stack);
        if(frozen){
            var empty=table.meal();
            if(empty.snapshot().activeMg()!=0||!empty.sources().isEmpty())throw new IllegalArgumentException("解凍用の空の器を用意してください");
        }
        if(measured&&MeasureTools.isTool(player.getOffhandItem())){
            if(grams<.01)return table.noop(owner);
            grams=Ingredients.measure(stack,grams);
        }
        SharedTable.Result result;
        if(wash)result=table.shape(owner,revision,"washware "+args[1]);
        else{
            var m=table.meal();
            if(m.dirtyWare().contains(m.ware()))throw new IllegalArgumentException("先に器を洗ってください");
            int x=args.length==1?16:Integer.parseInt(args[portion?3:1]),z=args.length==1?16:Integer.parseInt(args[portion?4:2]);
            boolean crack=!frozen&&!measured&&!portion&&player.isShiftKeyDown()&&wholeEgg(stack,id);
            String method=portion?args[1]:crack?"layer":deposit(id);
            if(frozen||crack){
                var next=table.withMeal(CurryModel.Meal.load(m.save()));
                next.put(owner,next.revision(),method,id,grams,x,z);
                if(crack){
                    lastTarget=next.meal().snapshot().parts().getLast().token();
                    result=next.shape(owner,next.revision(),"prep "+lastTarget+" crack");
                }else result=next.store(owner,next.revision(),"freeze",3600);
                table=next;
            }else result=table.put(owner,revision,method,id,grams,x,z);
        }
        if(result.revision()!=revision){
            Ingredients.consume(player,grams);
            if(wash){
                var clean=afterWash(table.meal());
                if(clean!=table.meal())table=table.withMeal(clean);
            }
        }
        return result;
    }
    static CurryModel.Meal afterWash(CurryModel.Meal meal)throws Exception{
        // Discard the old replay only when all vessels are empty and clean.
        if(!Worktops.clearForWare(meal))return meal;
        var clean=CurryModel.Meal.empty();
        if(meal.ware()!=Ware526.PLATE)clean.apply("ware "+meal.ware().name().toLowerCase(Locale.ROOT));
        return clean;
    }
    void act(Player player,long revision,String line){
        act(player,revision,stationVersion(),line);
    }
    void act(Player player,long revision,long expectedStation,String line){
        if(!execute(player,revision,expectedStation,line))return;
        var args=line.strip().split("\\s+");
        if(args[0].equals("portion")||args[0].equals("harvest")){
            boolean portion=args[0].equals("portion");
            int i=portion?3:1;
            int cell=args.length==1?16+32*16:Integer.parseInt(args[i])+32*Integer.parseInt(args[i+1]);
            String action=portion?args[1]:deposit(lastFood);
            boolean measure=MeasureTools.isTool(player.getOffhandItem())&&measuring(player,lastFood);
            KitchenMotion.play(player,this,measure?"measure":action.equals("pour")?"pour":"place",cell);
            return;
        }
        String verb=switch(args[0]){
            case "knife","section","carve" -> "cut";
            case "mix","stir","blend","whisk" -> "stir";
            case "flip","spatula" -> "flip";
            case "knead","flatten","fold","roll" -> "knead";
            case "slurp","bite","gnaw","swallow","eat" -> "eat";
            case "washware" -> "wash";
            case "ladle","take","transfer" -> "scoop";
            case "station","pan","simmer" -> "heat";
            default -> "";
        };
        if(!verb.isEmpty())KitchenMotion.play(player,worldPosition,verb);
    }
    boolean perform(Player player,long revision,String line){
        return execute(player,revision,stationVersion(),line);
    }
    private boolean execute(Player player,long revision,long expectedStation,String line){
        if(!allowed(player)||!Worktops.hasFood(getBlockState()))return false;
        if(getBlockState().getBlock() instanceof CabinetBlock&&(!CabinetBlock.open(getBlockState())||!line.startsWith("harvest ")))return false;
        try{
            var current=table();
            if(revision!=current.revision())throw new IllegalArgumentException("別の人が操作しました。食材を選び直してください");
            String[] args=line.strip().split(" +");
            String owner=player.getStringUUID();
            if((getBlockState().is(CookingMod.PLACED_DISH.get())||Worktops.vessel(getBlockState())!=Ware526.PLATE)&&switch(args[0]){
                case "ware","replate","equip","example","station" -> true;
                default -> false;
            })throw new IllegalArgumentException("器の変更や見本の配置は調理台で行ってください");
            switch(args[0]){
                case "station" -> {
                    if(damagedStation!=null)throw new IllegalStateException("コンロの保存を読み込めません。元のデータを保持しています");
                    if(expectedStation!=stationVersion())throw new IllegalArgumentException("コンロの状態が変わりました。再実行してください");
                    table=station.act(player,expectedStation,line,current);
                    sync();
                    return true;
                }
                case "example" -> {
                    if(!player.isCreative()||args.length!=2)throw new IllegalArgumentException("見本の配置はクリエイティブ専用です");
                    var meal=current.meal();
                    if(meal.snapshot().activeMg()!=0||meal.holding()||!meal.sources().isEmpty()||!meal.dirtyWare().isEmpty())
                        throw new IllegalArgumentException("空の清潔な器を使ってください");
                    int index=Integer.parseInt(args[1]);
                    if(index<0||index>=KitchenExamples.all().size())throw new IllegalArgumentException("見本番号を確認してください");
                    table=current.withMeal(KitchenExamples.all().get(index).prepare());
                    sync();
                    return true;
                }
                case "inspect" -> {for(String detail:KitchenActions.inspect(current))player.sendSystemMessage(Component.literal(detail));return false;}
                case "identify" -> {var dish=current.dish();player.sendSystemMessage(Component.literal(dish.name()+" · "+dish.stage()));return false;}
                case "taste" -> {for(String detail:KitchenActions.taste(current.meal()))player.sendSystemMessage(Component.literal(detail));return false;}
            }
            // Remember the ingredient before the final bite removes it from the synchronized model.
            if(!args[0].equals("swallow"))lastFood="";
            lastTarget="";
            if(args[0].equals("portion")||args[0].equals("harvest")){
                lastFood=Objects.toString(Ingredients.id(player.getMainHandItem()),"");
            }else if(args.length>1&&(args[1].startsWith("p")||args[0].equals("eat")||args[0].equals("slurp")
                    ||args[0].equals("spoon")||args[0].equals("pierce")||args[0].equals("pluck"))){
                String target=args[1];
                if(args[0].equals("spoon")||args[0].equals("pierce")||args[0].equals("pluck")){
                    int fields=args.length-(args[args.length-1].equals("grip")?1:0);
                    if(fields!=4&&fields!=5)throw new IllegalArgumentException("位置と半径を指定してください");
                    target=KitchenTools.target(current.meal(),Integer.parseInt(args[1]),Integer.parseInt(args[2]),
                            fields==5?Integer.parseInt(args[4]):31);
                }
                for(var part:current.meal().snapshot().parts()){
                    if(part.inputs().isEmpty())continue;
                    boolean match=target.equals(part.token());
                    if(match||lastFood.isEmpty())lastFood=part.inputs().getFirst();
                    if(match){lastTarget=target;break;}
                }
            }
            if(KitchenTimer.start(this,player,line))return true;
            boolean slicing=switch(args[0]){
                case "section","carve","divide" -> true;
                case "knife" -> args.length>2&&!args[2].equals("pound");
                default -> false;
            };
            int before=slicing?current.meal().snapshot().parts().size():0;
            long massBefore=current.snapshot().activeMg();
            var result=switch(args[0]){
                case "harvest","portion","washware" -> add(player,revision,args);
                default -> KitchenActions.apply(current,owner,revision,line);
            };
            if(result.revision()==revision)return false;
            if(args[0].equals("portion")||args[0].equals("harvest")){
                var parts=table.meal().snapshot().parts();
                if(lastTarget.isEmpty()&&!parts.isEmpty())lastTarget=parts.getLast().token();
            }
            sync();
            feed(player,result.delta().kcal());
            long addedMg=table.meal().snapshot().activeMg()-massBefore;
            Component message=result.removedMg()>0?Component.literal(result.removedMg()/1000.+" g · "+Math.round(result.delta().kcal())+" kcal"):
                addedMg>0&&(args[0].equals("portion")||args[0].equals("harvest"))?Component.translatable("message.cooking_engine.added",CookingEngine.fmt(addedMg/1000.)):SupplyGuide.translated(current.effect());
            if(slicing){
                int after=table.meal().snapshot().parts().size();
                if(after>before)message=Component.translatable("message.cooking_engine.sliced",before,after);
            }
            if(args[0].equals("ware")){
                var ware=table.meal().ware();
                player.displayClientMessage(Component.translatable("message.cooking_engine.ware_changed",
                    Component.translatable(Worktops.wareKey(ware)),ware.capacityMl,ware.depth),true);
            }else player.displayClientMessage(message,true);
            return true;
        }catch(Exception e){
            if(!(e instanceof IllegalArgumentException||e instanceof IllegalStateException))LogUtils.getLogger().error("Kitchen action at {}",worldPosition,e);
            player.displayClientMessage(Component.translatable("message.cooking_engine.cannot_cook",SupplyGuide.translated(Objects.toString(e.getMessage(),"食材と操作を確認してください"))),true);
            return false;
        }
    }
}
