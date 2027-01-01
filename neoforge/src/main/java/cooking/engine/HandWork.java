package cooking.engine;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.zip.CRC32C;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/** Empty-hand and glove shaping. Commands stay in the meal replay, so results survive reloads. */
final class HandWork {
    private static final String MODE="cooking_engine:hand_mode",TOKEN="cooking_engine:hand_token",POS="cooking_engine:hand_pos",
        CENTRE="cooking_engine:hand_centre",REVISION="cooking_engine:hand_revision",TURNS="cooking_engine:hand_turns",
        PORTION="cooking_engine:hand_portion";
    private static DeferredItem<Glove> GLOVE;

    private enum Mode {
        MOVE("移動"),TURN("回転"),ALIGN("整列"),ROUND("丸める"),STRETCH("伸ばす"),TEAR("裂く"),
        WRAP("包む"),FILL("詰める/餃子"),CRESCENT("三日月"),HALFMOON("半月"),SEALED("平らに密封"),BUN("肉まん"),
        PRESS("生地を押す"),PULL("生地を引く"),FOLD("端から折る");
        final String label;
        Mode(String label){this.label=label;}
    }

    private record Target(KitchenEntity dish,int cell,double gridX,double gridZ,String token){
        int x(){return cell&31;}
        int z(){return cell>>5&31;}
    }
    private record Action(KitchenEntity dish,int cell,String motion,List<String> commands,String select,KitchenEntity source,int turns,Portion portion){}

    /** Collision-adjusted placement ghost for the renderer. Coordinates use the destination meal's 1/32-grid. */
    record Box(int x,int y,int z,int w,int h,int d){}
    record Placement(KitchenEntity dish,int cell,int quarterTurns,boolean valid,String reason,List<Box> boxes){}
    private record PreviewKey(java.util.UUID player,long sourcePos,int sourceCentre,String token,long sourceRevision,
        long destPos,int destCentre,long destRevision,int cell,int turns){}
    private record Portion(String token,String packet,String food,long massMg,int homeCell,long sourceRevision,List<Box> boxes){}

    /** Carried or reserved geometry for the client renderer. Boxes are local voxels in the meal's 1/32 grid,
     * already rotated by quarterTurns and normalized so their minimum x/y/z is zero. */
    record Carried(KitchenEntity source,String token,String food,long massMg,int quarterTurns,boolean physical,boolean hideSource,List<Box> boxes){}
    private static PreviewKey lastPreviewKey;
    private static Placement lastPreview;

    private static final class Glove extends Item {
        private Glove(){super(new Item.Properties().stacksTo(1));}

        @Override public InteractionResult useOn(UseOnContext context){
            if(context.getHand()!=InteractionHand.MAIN_HAND||context.getPlayer()==null||context.getClickedFace()!=Direction.UP)
                return InteractionResult.PASS;
            if(!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof KitchenEntity root))return InteractionResult.PASS;
            var action=plan(context.getPlayer(),root,context.getClickLocation(),context.getItemInHand());
            if(action==null)return InteractionResult.PASS;
            act(context.getPlayer(),action,context.getItemInHand(),context.getLevel().isClientSide);
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }

        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(hand!=InteractionHand.MAIN_HAND||player.pick(player.blockInteractionRange(),1,false).getType()!=HitResult.Type.MISS)
                return InteractionResultHolder.pass(stack);
            cycle(player,stack,level.isClientSide);
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
            lines.add(Component.literal("素手作業： "+mode(stack).label).withColor(0xF5C577));
            lines.add(SupplyGuide.translated("空中で右クリック：作業変更").withColor(0xAAAAAA));
        }
    }

    static void register(){
        if(GLOVE!=null)return;
        GLOVE=CookingMod.ITEMS.register("kitchen_glove",Glove::new);
        NeoForge.EVENT_BUS.addListener(HandWork::rightClick);
        NeoForge.EVENT_BUS.addListener(HandWork::tick);
    }

    static Item item(){return GLOVE.get();}

    private static void tick(PlayerTickEvent.Post event){
        var player=event.getEntity();
        if(player.level().isClientSide)return;
        var carrier=activeCarrier(player);
        if(carrier.isEmpty()||selectedToken(carrier).isEmpty()||loaded(carrier))return;
        var source=heldDish(player,carrier);
        if(source==null||!leavingReach(player,source))return;
        try{
            pickup(player,source,carrier);
            player.displayClientMessage(SupplyGuide.translated("食材を持ち上げました ・ 置き先を右クリック"),true);
        }catch(Exception|AssertionError e){
            select(carrier,source,"");
            player.displayClientMessage(Component.literal("持ち上げられません: "+java.util.Objects.toString(e.getMessage(),"食材を選び直してください")),true);
        }
    }

    private static void rightClick(PlayerInteractEvent.RightClickBlock event){
        if(event.getHand()!=InteractionHand.MAIN_HAND||event.getFace()!=Direction.UP)return;
        var player=event.getEntity();
        if(!player.getMainHandItem().isEmpty()||!(player.getOffhandItem().getItem() instanceof KitchenTools))return;
        if(!(event.getLevel().getBlockEntity(event.getPos()) instanceof KitchenEntity root))return;
        var carrier=player.getOffhandItem();
        // Empty-hand shaping is deliberately limited to the fixed table, but an existing
        // move reservation or held portion may be carried to another work surface.
        if(!root.getBlockState().is(CookingMod.TABLE.get())&&(selectedToken(carrier).isEmpty()||mode(carrier)!=Mode.MOVE&&!loaded(carrier)))return;
        if(player.isShiftKeyDown()&&selectedToken(carrier).isEmpty())return;
        if(root.getBlockState().is(CookingMod.TABLE.get())&&corner(event.getHitVec().getLocation(),event.getPos())){
            cycle(player,carrier,event.getLevel().isClientSide);
        }else{
            var action=plan(player,root,event.getHitVec().getLocation(),carrier);
            if(action==null)return;
            act(player,action,carrier,event.getLevel().isClientSide);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    private static boolean corner(Vec3 point,BlockPos pos){
        double x=point.x-pos.getX(),z=point.z-pos.getZ();
        return (x<.125||x>.875)&&(z<.125||z>.875);
    }

    private static void cycle(Player player,ItemStack carrier,boolean client){
        int next=Math.floorMod(mode(carrier).ordinal()+(player.isShiftKeyDown()?-1:1),Mode.values().length);
        if(!client){
            CustomData.update(DataComponents.CUSTOM_DATA,carrier,tag->tag.putInt(MODE,next));
            player.displayClientMessage(Component.literal("素手作業 ・ "+Mode.values()[next].label+"  "+(next+1)+"/"+Mode.values().length),true);
            player.getCooldowns().addCooldown(carrier.getItem(),6);
        }
    }

    private static Mode mode(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        int index=data==null?0:data.copyTag().getInt(MODE);
        return Mode.values()[Math.floorMod(index,Mode.values().length)];
    }

    private static String selectedToken(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return data==null?"":data.copyTag().getString(TOKEN);
    }
    private static long selectedPos(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return data==null?0:data.copyTag().getLong(POS);
    }
    private static int selectedCentre(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return data==null?0:data.copyTag().getInt(CENTRE);
    }
    private static long selectedRevision(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return data==null?-1:data.copyTag().getLong(REVISION);
    }
    private static int selectedTurns(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return data==null?0:Math.floorMod(data.copyTag().getInt(TURNS),4);
    }
    private static void select(ItemStack stack,KitchenEntity dish,String token){
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->{
            tag.remove(TURNS);
            if(token.isEmpty()){
                tag.remove(TOKEN);tag.remove(POS);tag.remove(CENTRE);tag.remove(REVISION);tag.remove(PORTION);
            }else{
                tag.putString(TOKEN,token);tag.putLong(POS,dish.getBlockPos().asLong());
                tag.putInt(CENTRE,dish.centre);tag.putLong(REVISION,dish.version());
            }
        });
    }
    private static void turnSelection(ItemStack stack,int delta){
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->tag.putInt(TURNS,Math.floorMod(selectedTurns(stack)+delta,4)));
    }
    private static KitchenEntity sourceDish(Player player,ItemStack carrier){
        if(selectedToken(carrier).isEmpty()||!(player.level().getBlockEntity(BlockPos.of(selectedPos(carrier))) instanceof KitchenEntity root))return null;
        if(root.centre==selectedCentre(carrier))return root;
        for(var dish:root.others)if(dish.centre==selectedCentre(carrier))return dish;
        return null;
    }
    private static KitchenEntity heldDish(Player player,ItemStack carrier){
        var dish=sourceDish(player,carrier);
        String token=selectedToken(carrier);
        return dish!=null&&has(dish,token)&&dish.version()==selectedRevision(carrier)?dish:null;
    }

    private static int checksum(String packet){
        var crc=new CRC32C();
        crc.update(packet.getBytes(StandardCharsets.UTF_8));
        return (int)crc.getValue();
    }
    static boolean loaded(ItemStack stack){
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(PORTION);
    }
    static int heldTurns(CustomData data){
        return data==null?0:Math.floorMod(data.copyTag().getInt(TURNS),4);
    }
    static List<CurryModel.Block> heldBlocks(CustomData data){
        var held=portion(data);
        if(held==null)return List.of();
        try{
            return donorMeal(held.packet()).blocks().stream().filter(b->held.token().equals(b.token())).toList();
        }catch(Exception|AssertionError e){
            return List.of();
        }
    }
    private static Portion portion(ItemStack stack){
        return portion(stack.get(DataComponents.CUSTOM_DATA));
    }
    private static Portion portion(CustomData data){
        if(data==null||!data.contains(PORTION))return null;
        var payload=data.copyTag();
        var tag=payload.getCompound(PORTION);
        String token=tag.getString("Token"),packet=tag.getString("Packet"),food=tag.getString("Food");
        long mass=tag.getLong("Mass");
        int[] flat=tag.getIntArray("Shape");
        if(token.isEmpty()||!token.equals(payload.getString(TOKEN))||packet.isEmpty()||mass<=0
                ||flat.length==0||flat.length%6!=0||tag.getInt("Check")!=checksum(packet))return null;
        var boxes=new java.util.ArrayList<Box>();
        for(int i=0;i<flat.length;i+=6)boxes.add(new Box(flat[i],flat[i+1],flat[i+2],flat[i+3],flat[i+4],flat[i+5]));
        return new Portion(token,packet,food,mass,tag.getInt("Home"),tag.getLong("Revision"),List.copyOf(boxes));
    }
    private static CurryModel.Meal donorMeal(String packet)throws Exception{
        var parts=packet.split(" ");
        if(parts.length!=3)throw new IllegalArgumentException("持っている食材の記録が壊れています");
        return CurryModel.Meal.load(Base64.getDecoder().decode(parts[2]));
    }
    private static ItemStack activeCarrier(Player player){
        var main=player.getMainHandItem();
        if(main.getItem() instanceof Glove)return main;
        if(main.isEmpty()&&player.getOffhandItem().getItem() instanceof KitchenTools)return player.getOffhandItem();
        return ItemStack.EMPTY;
    }
    private static boolean leavingReach(Player player,KitchenEntity dish){
        double margin=Math.min(.75,player.blockInteractionRange()*.25);
        return !player.canInteractWithBlock(dish.getBlockPos(),-margin);
    }
    private static int homeCell(List<Box> boxes){
        int left=32,right=0,front=32,back=0;
        for(var b:boxes){
            left=Math.min(left,b.x());right=Math.max(right,b.x()+b.w());
            front=Math.min(front,b.z());back=Math.max(back,b.z()+b.d());
        }
        int x=Math.clamp((left+right)/2,1,30),z=Math.clamp((front+back)/2,1,30);
        return x+32*z;
    }
    private static void pickup(Player player,KitchenEntity source,ItemStack carrier)throws Exception{
        String token=selectedToken(carrier);
        var table=source.shared();
        synchronized(table){
            if(!source.allowed(player))throw new IllegalArgumentException("元の台に手が届きません");
            if(source.version()!=selectedRevision(carrier))throw new IllegalArgumentException("別の人が操作しました。食材を選び直してください");
            var next=CurryModel.Meal.load(table.meal().save());
            var part=next.snapshot().parts().stream().filter(p->p.token().equals(token)).findFirst()
                .orElseThrow(()->new IllegalArgumentException("食材が変わりました。選び直してください"));
            if(Liquids511.needsSpoon(part,next.qualityBlocks()))throw new IllegalArgumentException("汁やソースは道具で移してください");
            long mass=part.massMg(),before=next.snapshot().activeMg();
            var shape=boxes(next,token);
            if(mass<=0||shape.isEmpty())throw new IllegalArgumentException("持てる固形の食材がありません");
            String packet=next.dispatch(token,mass);
            if(before-next.snapshot().activeMg()!=mass)throw new IllegalStateException("持ち上げ前後の重さが一致しません");
            var nextTable=table.withMeal(next);
            String food=part.inputs().isEmpty()?"":part.inputs().getFirst();
            int home=homeCell(shape);
            CustomData.update(DataComponents.CUSTOM_DATA,carrier,tag->{
                var held=new net.minecraft.nbt.CompoundTag();
                held.putString("Token",token);held.putString("Packet",packet);held.putString("Food",food);
                held.putLong("Mass",mass);held.putInt("Check",checksum(packet));held.putInt("Home",home);
                held.putLong("Revision",nextTable.revision());
                int[] flat=new int[shape.size()*6];
                for(int i=0;i<shape.size();i++){
                    var b=shape.get(i);
                    flat[i*6]=b.x();flat[i*6+1]=b.y();flat[i*6+2]=b.z();flat[i*6+3]=b.w();flat[i*6+4]=b.h();flat[i*6+5]=b.d();
                }
                held.putIntArray("Shape",flat);
                tag.put(PORTION,held);
                tag.putLong(REVISION,nextTable.revision());
            });
            source.replace(nextTable);
        }
    }

    private static Target target(KitchenEntity dish,int cell,Vec3 point,String token){
        double x=(point.x-dish.getBlockPos().getX()-dish.shiftX())*32;
        double z=(point.z-dish.getBlockPos().getZ()-dish.shiftZ())*32;
        return new Target(dish,cell,x,z,token);
    }
    private static Target aim(KitchenEntity root,Vec3 point){
        var food=FoodHit.at(root,point);
        if(food!=null)return target(food.dish(),food.cell()&1023,point,food.token());
        var dish=DishLayout.pick(root,point);
        int cell=dish.cell(point);
        String token=dish.meal()==null?"":KitchenTools.target(dish.meal(),cell&31,cell>>5&31);
        return target(dish,cell,point,token);
    }

    private static int centreCoord(double at,int size){
        double shifted=(size&1)==0?at:at-.5;
        return Math.clamp((int)Math.floor(shifted+.5-1e-7),1,30);
    }
    private static int placementCell(Target aim,List<Box> blocks,int turns){
        int left=32,right=0,front=32,back=0;
        for(var b:blocks){
            left=Math.min(left,b.x());right=Math.max(right,b.x()+b.w());
            front=Math.min(front,b.z());back=Math.max(back,b.z()+b.d());
        }
        if(left>=right)return aim.cell();
        int width=turns%2==0?right-left:back-front,depth=turns%2==0?back-front:right-left;
        int x=centreCoord(aim.gridX(),width),z=centreCoord(aim.gridZ(),depth);
        return x+32*z;
    }

    private static boolean has(KitchenEntity dish,String token){
        return dish.meal()!=null&&dish.meal().blocks().stream().anyMatch(b->token.equals(b.token()));
    }

    private static Action plan(Player player,KitchenEntity root,Vec3 point,ItemStack carrier){
        if(root.getBlockState().getBlock() instanceof CabinetBlock||!Worktops.hasFood(root.getBlockState())||root.meal()==null)return null;
        var aim=aim(root,point);
        Mode mode=mode(carrier);
        var carried=portion(carrier);
        var held=carried==null?heldDish(player,carrier):null;
        if(carried==null&&loaded(carrier))return null;
        if(!selectedToken(carrier).isEmpty()&&carried==null&&held==null)
            return new Action(aim.dish(),aim.cell(),"shape",List.of(),"",null,0,null);
        if(mode==Mode.MOVE||carried!=null&&mode!=Mode.TURN)return move(player,aim,carrier);
        if((held!=null||carried!=null)&&mode==Mode.TURN)return rotateHeld(aim,held==null?aim.dish():held,selectedToken(carrier));
        if(aim.token().isEmpty())return null;
        String command=switch(mode){
            case TURN -> "turn "+aim.token()+" "+turnDirection(aim);
            case ALIGN -> "align "+aim.token()+" "+aim.x()+" "+aim.z();
            case ROUND -> "grip "+aim.token()+" oval";
            case STRETCH -> stretch(player,aim);
            case TEAR -> "tear "+aim.token()+" 2";
            case WRAP -> wrap(aim);
            case FILL -> fill(aim,false);
            case CRESCENT -> crescent(aim);
            case HALFMOON -> halfmoon(aim);
            case SEALED -> sealed(aim);
            case BUN -> fill(aim,true);
            case PRESS,PULL,FOLD -> "dough "+aim.token()+" "+(mode==Mode.PRESS?"press":mode==Mode.PULL?"pull":"foldedge")+" "+aim.x()+" "+aim.z();
            default -> null;
        };
        if(command==null)return null;
        String motion=switch(mode){case PULL,STRETCH->"stretch";case FOLD->"fold";case PRESS->"knead";default->"shape";};
        return new Action(aim.dish(),aim.cell(),motion,List.of(command),null,null,0,null);
    }

    private static Action rotateHeld(Target aim,KitchenEntity held,String selected){
        int delta=aim.token().equals(selected)?turnDirection(aim):1;
        return new Action(held,aim.cell(),"shape",List.of(),null,null,delta,null);
    }

    private static Action move(Player player,Target aim,ItemStack carrier){
        String selected=selectedToken(carrier);
        if(selected.isEmpty()){
            if(aim.token().isEmpty())return null;
            return new Action(aim.dish(),aim.cell(),"shape",List.of(),aim.token(),null,0,null);
        }
        var carried=portion(carrier);
        if(carried!=null){
            if(player.isShiftKeyDown()){
                var home=sourceDish(player,carrier);
                if(home!=null&&aim.dish()==home&&aim.token().isEmpty())
                    return new Action(home,carried.homeCell(),"restore",List.of(),null,null,0,carried);
                return rotateHeld(aim,aim.dish(),selected);
            }
            // A real portion is already out of its source. Never silently swap or discard it.
            if(!aim.token().isEmpty())return new Action(aim.dish(),aim.cell(),"occupied",List.of(),null,null,0,null);
            int cell=placementCell(aim,carried.boxes(),selectedTurns(carrier));
            return new Action(aim.dish(),cell,"place",List.of(),null,null,selectedTurns(carrier),carried);
        }
        var dish=heldDish(player,carrier);
        if(dish==null)return new Action(aim.dish(),aim.cell(),"shape",List.of(),"",null,0,null);
        if(player.isShiftKeyDown())return rotateHeld(aim,dish,selected);
        if(!aim.token().isEmpty())
            return new Action(aim.dish(),aim.cell(),"shape",List.of(),aim.dish()==dish&&aim.token().equals(selected)?"":aim.token(),null,0,null);
        int turns=selectedTurns(carrier),cell=placementCell(aim,boxes(dish.meal(),selected),turns),x=cell&31,z=cell>>5&31;
        if(aim.dish()==dish){
            String move="move "+selected+" "+x+" "+z+(turns==0?"":" "+turns);
            return new Action(dish,cell,"place",List.of(move),null,null,0,null);
        }
        return new Action(aim.dish(),cell,"place",List.of(),null,dish,turns,null);
    }

    private static int turnDirection(Target aim){
        int low=32,high=-1;
        for(var b:aim.dish().meal().blocks())if(aim.token().equals(b.token())){
            low=Math.min(low,b.x());high=Math.max(high,b.x()+b.w()-1);
        }
        return aim.x()>=(low+high+1)/2.?1:-1;
    }

    private static CookingEngine.Part part(CurryModel.Meal meal,String token){
        return meal.snapshot().parts().stream().filter(p->p.token().equals(token)).findFirst().orElse(null);
    }
    private static boolean sheet(CookingEngine.Part part){
        return part!=null&&(Material58.role(part,"flour")||Material58.role(part,"wheat")||Material58.role(part,"dough")
                ||Material58.role(part,"wrapper")||Material58.role(part,"loaf")||Material58.role(part,"bread")||Material58.role(part,"egg"));
    }

    /** Ordered pair: outer sheet first, filling or fat second. */
    private static String[] pair(Target aim){
        var meal=aim.dish().meal();
        var blocks=meal.blocks();
        var counts=new LinkedHashMap<String,Integer>();
        for(int radius=0;radius<=1&&counts.size()<2;radius++)
            for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                if(Math.max(Math.abs(dx),Math.abs(dz))!=radius)continue;
                int x=aim.x()+dx,z=aim.z()+dz;
                for(var b:blocks)if(b.token()!=null&&x>=b.x()&&x<b.x()+b.w()&&z>=b.z()&&z<b.z()+b.d())
                    counts.merge(b.token(),1,Integer::sum);
            }
        counts.putIfAbsent(aim.token(),0);
        String other=counts.entrySet().stream().filter(e->!e.getKey().equals(aim.token()))
                .max(java.util.Comparator.comparingInt(java.util.Map.Entry<String,Integer>::getValue)).map(java.util.Map.Entry::getKey).orElse("");
        if(other.isEmpty())return null;
        String first=aim.token(),second=other;
        var a=part(meal,first);
        var b=part(meal,second);
        if(sheet(b)&&!sheet(a)){
            first=other;second=aim.token();
        }else if(sheet(a)==sheet(b)&&bottom(meal,second,aim.x(),aim.z())<bottom(meal,first,aim.x(),aim.z())){
            first=other;second=aim.token();
        }
        return new String[]{first,second};
    }
    private static int bottom(CurryModel.Meal meal,String token,int x,int z){
        return meal.blocks().stream().filter(b->token.equals(b.token())&&x>=b.x()&&x<b.x()+b.w()&&z>=b.z()&&z<b.z()+b.d())
                .mapToInt(CurryModel.Block::y).min().orElse(32);
    }

    private static boolean filledCup(CurryModel.Meal meal,String token){
        int x0=32,x1=0,z0=32,z1=0,y0=32,y1=0;
        for(var b:meal.blocks())if(token.equals(b.token())){
            x0=Math.min(x0,b.x());x1=Math.max(x1,b.x()+b.w());
            z0=Math.min(z0,b.z());z1=Math.max(z1,b.z()+b.d());
            y0=Math.min(y0,b.y());y1=Math.max(y1,b.y()+b.h());
        }
        if(x1==0)return false;
        for(var b:meal.blocks())if(b.token()!=null&&!token.equals(b.token())){
            boolean x=Math.max(b.x(),x0+1)<Math.min(b.x()+b.w(),x1-1);
            boolean z=Math.max(b.z(),z0+1)<Math.min(b.z()+b.d(),z1-1);
            boolean y=b.y()<y1-1&&b.y()+b.h()>y0+1;
            if(x&&z&&y)return true;
        }
        return false;
    }

    private static String stretch(Player player,Target aim){
        if(player.getOffhandItem().is(KitchenTools.item("rolling_pin")))return "rollingpin "+aim.token()+" 1";
        var part=part(aim.dish().meal(),aim.token());
        if(part!=null&&(Material58.role(part,"dough")||Material58.role(part,"loaf")||Noodles529.noodle(part)))
            return "dough "+aim.token()+" stretch 35";
        return "pull "+aim.token()+" 8";
    }
    private static String wrap(Target aim){
        var pair=pair(aim);return pair==null?null:"wrap "+pair[0]+" "+pair[1];
    }
    private static String fill(Target aim,boolean bun){
        var meal=aim.dish().meal();
        var pair=pair(aim);
        String skin=pair==null?aim.token():pair[0];
        if(filledCup(meal,skin))return "crimp "+skin+(bun?" twist":" pleat");
        if(pair==null)return null;
        return "stuff "+pair[0]+" "+pair[1];
    }
    private static String crescent(Target aim){
        var pair=pair(aim);return pair==null?null:"crescent "+pair[0]+","+pair[1];
    }
    private static String halfmoon(Target aim){
        var pair=pair(aim);return pair==null?null:"pleat "+pair[0]+","+pair[1]+" pocket";
    }
    private static String sealed(Target aim){
        var pair=pair(aim);if(pair==null)return null;
        int w=7,d=7;
        for(var b:aim.dish().meal().blocks())if(pair[0].equals(b.token())){
            w=Math.max(w,Math.min(24,b.w()+2));d=Math.max(d,Math.min(24,b.d()+2));
        }
        return "mould "+pair[0]+","+pair[1]+" sealed "+w+" "+d;
    }

    private record Simulated(CurryModel.Meal sourceNext,CurryModel.Meal destNext,String token,String food,long massMg,List<Box> boxes){}

    private static List<Box> boxes(CurryModel.Meal meal,String token){
        var boxes=new java.util.ArrayList<Box>();
        for(var b:meal.blocks())if(token.equals(b.token()))boxes.add(new Box(b.x(),b.y(),b.z(),b.w(),b.h(),b.d()));
        return List.copyOf(boxes);
    }

    private static Simulated simulate(KitchenEntity source,KitchenEntity dest,String token,int cell,int turns)throws Exception{
        var sourceNext=CurryModel.Meal.load(source.meal().save());
        var destNext=source==dest?sourceNext:CurryModel.Meal.load(dest.meal().save());
        int x=cell&31,z=cell>>5&31;
        var part=sourceNext.snapshot().parts().stream().filter(p->p.token().equals(token)).findFirst()
            .orElseThrow(()->new IllegalArgumentException("食材が変わりました。選び直してください"));
        long mass=part.massMg();
        String food=part.inputs().isEmpty()?"":part.inputs().getFirst(),moved=token;
        if(source==dest){
            sourceNext.apply("move "+token+" "+x+" "+z+(turns==0?"":" "+turns));
        }else{
            if(Liquids511.needsSpoon(part,sourceNext.qualityBlocks()))throw new IllegalArgumentException("汁やソースは道具で移してください");
            var before=new java.util.HashSet<String>();
            for(var p:destNext.snapshot().parts())before.add(p.token());
            String packet=sourceNext.dispatch(token,mass);
            destNext.receive("layer",packet,x,z,turns);
            moved=destNext.snapshot().parts().stream().map(CookingEngine.Part::token).filter(id->!before.contains(id)).findFirst()
                .orElseThrow(()->new IllegalStateException("移した食材を特定できません"));
        }
        return new Simulated(sourceNext,destNext,moved,food,mass,boxes(destNext,moved));
    }

    private static Simulated simulateHeld(KitchenEntity dest,Portion portion,int cell,int turns)throws Exception{
        var destNext=CurryModel.Meal.load(dest.meal().save());
        long beforeMass=destNext.snapshot().activeMg();
        var before=new java.util.HashSet<String>();
        for(var p:destNext.snapshot().parts())before.add(p.token());
        destNext.receive("layer",portion.packet(),cell&31,cell>>5&31,turns);
        String moved=destNext.snapshot().parts().stream().map(CookingEngine.Part::token).filter(id->!before.contains(id)).findFirst()
            .orElseThrow(()->new IllegalStateException("移した食材を特定できません"));
        if(destNext.snapshot().activeMg()-beforeMass!=portion.massMg())
            throw new IllegalStateException("移動前後の重さが一致しません");
        return new Simulated(null,destNext,moved,portion.food(),portion.massMg(),boxes(destNext,moved));
    }

    private static Simulated placeHeld(Player player,KitchenEntity dest,int cell,Portion portion,int turns)throws Exception{
        var table=dest.shared();
        synchronized(table){
            if(!dest.allowed(player))throw new IllegalArgumentException("置き先の台に手が届きません");
            var moved=simulateHeld(dest,portion,cell,turns);
            dest.replace(table.withMeal(moved.destNext()));
            dest.lastFood=moved.food();
            dest.lastTarget=moved.token();
            return moved;
        }
    }

    private static Simulated restoreHeld(Player player,KitchenEntity source,Portion portion)throws Exception{
        var table=source.shared();
        synchronized(table){
            if(!source.allowed(player))throw new IllegalArgumentException("元の台に手が届きません");
            long beforeMass=table.snapshot().activeMg();
            CurryModel.Meal next;
            String moved;
            if(source.version()==portion.sourceRevision()){
                // Nothing else touched the source after pickup, so cancelling is an exact rollback.
                next=donorMeal(portion.packet());
                moved=portion.token();
            }else{
                next=CurryModel.Meal.load(table.meal().save());
                var before=new java.util.HashSet<String>();
                for(var p:next.snapshot().parts())before.add(p.token());
                next.receive("layer",portion.packet(),portion.homeCell()&31,portion.homeCell()>>5&31,0);
                moved=next.snapshot().parts().stream().map(CookingEngine.Part::token).filter(id->!before.contains(id)).findFirst()
                    .orElseThrow(()->new IllegalStateException("戻した食材を特定できません"));
            }
            if(next.snapshot().activeMg()-beforeMass!=portion.massMg())
                throw new IllegalStateException("移動前後の重さが一致しません");
            source.replace(table.withMeal(next));
            source.lastFood=portion.food();
            source.lastTarget=moved;
            return new Simulated(null,next,moved,portion.food(),portion.massMg(),boxes(next,moved));
        }
    }

    private static Simulated transfer(Player player,KitchenEntity source,KitchenEntity dest,int cell,String token,int turns,long expected)throws Exception{
        var sourceTable=source.shared();
        var destTable=dest.shared();
        Object first=System.identityHashCode(sourceTable)<=System.identityHashCode(destTable)?sourceTable:destTable;
        Object second=first==sourceTable?destTable:sourceTable;
        synchronized(first){
            synchronized(second){
                if(!source.allowed(player)||!dest.allowed(player))throw new IllegalArgumentException("両方の台に手が届きません");
                if(source.version()!=expected)throw new IllegalArgumentException("別の人が操作しました。食材を選び直してください");
                long before=sourceTable.snapshot().activeMg()+destTable.snapshot().activeMg();
                var moved=simulate(source,dest,token,cell,turns);
                long after=moved.sourceNext().snapshot().activeMg()+moved.destNext().snapshot().activeMg();
                if(before!=after)throw new IllegalStateException("移動前後の重さが一致しません");
                source.replace(sourceTable.withMeal(moved.sourceNext()));
                dest.replace(destTable.withMeal(moved.destNext()));
                dest.lastFood=moved.food();
                dest.lastTarget=moved.token();
                return moved;
            }
        }
    }

    private static List<Box> blockedFootprint(List<Box> blocks,int cell,int turns){
        int left=32,right=0,front=32,back=0;
        for(var b:blocks){
            left=Math.min(left,b.x());right=Math.max(right,b.x()+b.w());
            front=Math.min(front,b.z());back=Math.max(back,b.z()+b.d());
        }
        if(left>=right)return List.of();
        int w=turns%2==0?right-left:back-front,d=turns%2==0?back-front:right-left;
        return List.of(new Box((cell&31)-w/2,3,(cell>>5&31)-d/2,w,1,d));
    }
    private static List<Box> blockedFootprint(KitchenEntity source,String token,int cell,int turns){
        return blockedFootprint(boxes(source.meal(),token),cell,turns);
    }

    private static ItemStack handCarrier(Player player,KitchenEntity kitchen){
        var carrier=activeCarrier(player);
        if(carrier.isEmpty()||carrier.getItem() instanceof Glove)return carrier;
        return kitchen.getBlockState().is(CookingMod.TABLE.get())||!selectedToken(carrier).isEmpty()?carrier:ItemStack.EMPTY;
    }

    static Placement preview(Player player,KitchenEntity root,Vec3 point){
        if(player==null||root==null||point==null||root.getBlockState().getBlock() instanceof CabinetBlock
                ||!Worktops.hasFood(root.getBlockState())||root.meal()==null)return null;
        var carrier=handCarrier(player,root);
        if(carrier.isEmpty()||selectedToken(carrier).isEmpty())return null;
        var held=portion(carrier);
        var source=held==null?heldDish(player,carrier):sourceDish(player,carrier);
        if(held==null&&source==null)return null;
        var aim=aim(root,point);
        var dest=aim.dish();
        int turns=selectedTurns(carrier);
        var base=held==null?boxes(source.meal(),selectedToken(carrier)):held.boxes();
        int cell=placementCell(aim,base,turns);
        var key=new PreviewKey(player.getUUID(),selectedPos(carrier),selectedCentre(carrier),selectedToken(carrier),
            held==null?source.version():checksum(held.packet()),dest.getBlockPos().asLong(),dest.centre,dest.version(),cell,turns);
        if(key.equals(lastPreviewKey)&&lastPreview.dish()==dest)return lastPreview;
        Simulated moved=null;
        String reason="";
        try{
            moved=held==null?simulate(source,dest,selectedToken(carrier),cell,turns):simulateHeld(dest,held,cell,turns);
        }catch(Exception|AssertionError e){
            reason=java.util.Objects.toString(e.getMessage(),"置けません");
        }
        boolean occupied=!aim.token().isEmpty();
        if(occupied)reason=held!=null?"手持ちの食材を先に置いてください":
            source==dest&&aim.token().equals(selectedToken(carrier))?"同じ食材を右クリックすると選択解除":"別の食材を右クリックすると選択切替";
        var placement=new Placement(dest,cell,turns,moved!=null&&!occupied,reason,
            moved==null?blockedFootprint(base,cell,turns):moved.boxes());
        lastPreviewKey=key;
        lastPreview=placement;
        return placement;
    }

    private static void act(Player player,Action action,ItemStack carrier,boolean client){
        if(action.select()!=null){
            if(!client){
                select(carrier,action.dish(),action.select());
                player.displayClientMessage(Component.literal(action.select().isEmpty()?"選択を解除":"対象 "+action.select()+" ・ 移動先を右クリック"),true);
            }
            return;
        }
        if(action.portion()==null&&action.source()==null&&action.commands().isEmpty()&&action.turns()!=0){
            if(!client){
                turnSelection(carrier,action.turns());
                player.displayClientMessage(Component.literal("保持食材の向き "+selectedTurns(carrier)*90+"° ・ 空きを右クリック"),true);
            }
            return;
        }
        if(client)return;
        if(action.motion().equals("occupied")){
            player.displayClientMessage(SupplyGuide.translated("手持ちの食材を先に置いてください"),true);
            return;
        }
        if(action.portion()!=null){
            try{
                boolean restore=action.motion().equals("restore");
                var moved=restore?restoreHeld(player,action.dish(),action.portion())
                    :placeHeld(player,action.dish(),action.cell(),action.portion(),action.turns());
                select(carrier,action.dish(),"");
                player.displayClientMessage(Component.literal(CookingEngine.fmt(moved.massMg()/1000.)+(restore?" g 元に戻しました":" g 移しました")),true);
                KitchenMotion.play(player,action.dish(),restore?"place":action.motion(),action.cell());
            }catch(Exception|AssertionError e){
                player.displayClientMessage(Component.literal("移動できません: "+java.util.Objects.toString(e.getMessage(),"置き場所を確認してください")),true);
            }
            return;
        }
        if(action.source()!=null){
            try{
                var moved=transfer(player,action.source(),action.dish(),action.cell(),selectedToken(carrier),action.turns(),selectedRevision(carrier));
                select(carrier,action.dish(),"");
                player.displayClientMessage(Component.literal(CookingEngine.fmt(moved.massMg()/1000.)+" g 移しました"),true);
                KitchenMotion.play(player,action.dish(),action.motion(),action.cell());
            }catch(Exception|AssertionError e){
                player.displayClientMessage(Component.literal("移動できません: "+java.util.Objects.toString(e.getMessage(),"置き場所を確認してください")),true);
            }
            return;
        }
        boolean done=false;
        for(String command:action.commands()){
            if(!action.dish().perform(player,action.dish().version(),command))break;
            done=true;
        }
        if(done){
            if(action.commands().getFirst().startsWith("move "))select(carrier,action.dish(),"");
            KitchenMotion.play(player,action.dish(),action.motion(),action.cell());
        }
    }

    private static List<Box> localBoxes(List<Box> blocks,int quarterTurns){
        if(blocks.isEmpty())return List.of();
        int turns=Math.floorMod(quarterTurns,4);
        int minX=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,minZ=Integer.MAX_VALUE,maxZ=Integer.MIN_VALUE;
        for(var b:blocks){
            minX=Math.min(minX,b.x());maxX=Math.max(maxX,b.x()+b.w());
            minZ=Math.min(minZ,b.z());maxZ=Math.max(maxZ,b.z()+b.d());
        }
        int w=maxX-minX,d=maxZ-minZ,cx=minX+w/2,cz=minZ+d/2;
        int width=turns%2==0?w:d,depth=turns%2==0?d:w,x0=cx-width/2,z0=cz-depth/2;
        var rotated=new java.util.ArrayList<Box>(blocks.size());
        for(var b:blocks){
            int left=b.x()-minX,front=b.z()-minZ,bw=b.w(),bd=b.d();
            for(int i=0;i<turns;i++){
                int tmp=left;left=(i%2==0?d:w)-front-bd;front=tmp;
                tmp=bw;bw=bd;bd=tmp;
            }
            rotated.add(new Box(x0+left,b.y(),z0+front,bw,b.h(),bd));
        }
        int ox=Integer.MAX_VALUE,oy=Integer.MAX_VALUE,oz=Integer.MAX_VALUE;
        for(var b:rotated){ox=Math.min(ox,b.x());oy=Math.min(oy,b.y());oz=Math.min(oz,b.z());}
        var local=new java.util.ArrayList<Box>(rotated.size());
        for(var b:rotated)local.add(new Box(b.x()-ox,b.y()-oy,b.z()-oz,b.w(),b.h(),b.d()));
        return List.copyOf(local);
    }

    static Carried carried(Player player){
        if(player==null)return null;
        var carrier=activeCarrier(player);
        String token=selectedToken(carrier);
        if(carrier.isEmpty()||token.isEmpty())return null;
        var held=portion(carrier);
        KitchenEntity source;
        List<Box> base;
        long mass;
        String food;
        if(held!=null){
            source=sourceDish(player,carrier);
            base=held.boxes();mass=held.massMg();food=held.food();
        }else{
            source=heldDish(player,carrier);
            if(source==null)return null;
            base=boxes(source.meal(),token);
            var part=part(source.meal(),token);
            if(part==null||base.isEmpty())return null;
            mass=part.massMg();food=part.inputs().isEmpty()?"":part.inputs().getFirst();
        }
        int turns=selectedTurns(carrier);
        boolean hide=held!=null||source!=null&&leavingReach(player,source);
        return new Carried(source,token,food,mass,turns,held!=null,hide,localBoxes(base,turns));
    }

    static String carriedHud(Player player){
        var held=carried(player);
        if(held==null)return "";
        String name=held.food().isEmpty()?held.token():Dish53.label(held.food());
        int width=0,depth=0;
        for(var b:held.boxes()){
            width=Math.max(width,b.x()+b.w());depth=Math.max(depth,b.z()+b.d());
        }
        return (held.physical()?"手持ち ":"選択 ")+name+" "+CookingEngine.fmt(held.massMg()/1000.)+" g ・ "
                +width+"×"+depth+" ・ "+held.quarterTurns()*90+"°";
    }

    static String hint(Player player,KitchenEntity kitchen){
        if(player==null||kitchen==null||!Worktops.hasFood(kitchen.getBlockState()))return "";
        var main=player.getMainHandItem();
        ItemStack carrier=handCarrier(player,kitchen);
        if(carrier.isEmpty())return "";
        var mode=mode(carrier);
        String text="素手 "+mode.label;
        if(mode==Mode.MOVE)text+=selectedToken(carrier).isEmpty()?" ・ 食材を選ぶ":
            loaded(carrier)?" ・ 手持ち ・ 空きを右クリック ・ Shift＋元の台で取消":" ・ 空きを右クリック ・ Shift＋右で回転";
        else if(mode==Mode.TURN&&!selectedToken(carrier).isEmpty())text+=" ・ 保持食材を回転";
        else if(mode==Mode.FILL)text+=" ・ 2回目で餃子のひだ";
        else if(mode==Mode.BUN)text+=" ・ 2回目で口をひねる";
        else if(mode==Mode.PULL)text+=" ・ 端に近いほど強く引く";
        else if(mode==Mode.FOLD)text+=" ・ 折り返す側を狙う";
        else if(mode==Mode.PRESS)text+=" ・ 押し広げたい位置を狙う";
        text+=main.isEmpty()?" ・ 隅で切替":" ・ 空中で切替";
        return text;
    }
}
