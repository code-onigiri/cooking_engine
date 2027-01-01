package cooking.engine;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid=CookingMod.ID,value=Dist.CLIENT)
public final class KitchenClient {
    static void open(BlockPos pos){Minecraft.getInstance().setScreen(new RecipeScreen(pos));}
    private static String status, hint;
    private static int color;
    private static CurryModel.Meal shown;
    private static long shownVersion;
    private static int cell;
    private static String details;
    static String bladeTarget;
    static String focused;
    private static String detailTarget;
    private static KitchenEntity aimed;
    static boolean pointed(KitchenEntity entity,CurryModel.Meal meal){return aimed==entity&&shown==meal;}
    static int filmCell(CurryModel.Meal meal){
        if(focused==null||meal.snapshot().activeMg()>1000)return -1;
        var player=Minecraft.getInstance().player;
        return player!=null&&FoodHit.spoon(player)?cell:-1;
    }
    static int bladeDegrees;
    static HandWork.Placement placement;
    private static boolean sliceable;
    private static net.minecraft.world.item.component.CustomData lastParcel;
    private static String parcelLabel="";
    static int bladeCell(CurryModel.Meal meal){return shown==meal&&bladeTarget!=null?cell&1023:-1;}

    @SubscribeEvent
    public static void use(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event){
        if(!event.isUseItem()||event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||!(mc.hitResult instanceof BlockHitResult vanilla))return;
        var held=mc.player.getMainHandItem();
        if(held.getItem() instanceof KitchenTools||held.is(HandWork.item())||KitchenTools.cloth(held)
                ||MeasureTools.isTool(held)||Ingredients.id(held)!=null
                ||held.isEmpty()&&mc.player.getOffhandItem().getItem() instanceof KitchenTools){
            var food=FoodHit.aim(mc.player,vanilla);
            if(food!=null)mc.hitResult=food.hit();
        }
        if(mc.hitResult instanceof BlockHitResult hit&&MotionClient.waiting(mc.player,hit.getBlockPos())){
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void aim(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        status=null;
        bladeTarget=null;
        focused=null;
        aimed=null;
        placement=null;
        if(mc.screen!=null||mc.player==null||mc.level==null||mc.options.hideGui||mc.player.isSpectator()){
            shown=null;
            return;
        }
        var carrier=mc.player.getMainHandItem();
        if(carrier.isEmpty())carrier=mc.player.getOffhandItem();
        var parcel=HandWork.loaded(carrier)?carrier.get(DataComponents.CUSTOM_DATA):null;
        if(lastParcel!=parcel){
            lastParcel=parcel;
            parcelLabel=parcel==null?"":HandWork.carriedHud(mc.player);
        }
        String carried=parcelLabel;
        if(!carried.isEmpty()){
            status=carried;
            color=0xffffe2ae;
            hint=SupplyGuide.local("空きを右クリック ・ Shift＋右：回転 / 元の台で戻す");
        }
        if(!(mc.hitResult instanceof BlockHitResult hit)){shown=null;return;}
        var food=FoodHit.aim(mc.player,hit);
        KitchenEntity kitchen;
        if(food!=null){kitchen=food.dish();hit=food.hit();}
        else if(hit.getType()==HitResult.Type.BLOCK&&mc.level.getBlockEntity(hit.getBlockPos()) instanceof KitchenEntity root)
            kitchen=DishLayout.pick(root,hit.getLocation());
        else if(hit.getType()==HitResult.Type.BLOCK&&mc.level.getBlockEntity(hit.getBlockPos()) instanceof ProcessingBlock.Bin bin){
            shown=null;
            color=0xffffe2ae;
            status=bin.status();
            hint=bin.hint();
            return;
        }else{shown=null;return;}
        var state=kitchen.getBlockState();
        var hand=mc.player.getItemInHand(KitchenTools.workingHand(mc.player));
        String id=Worktops.id(state);
        var burner=id.equals("stove")&&mc.level.getBlockEntity(hit.getBlockPos().above()) instanceof KitchenEntity vessel?vessel:kitchen;
        boolean hot=burner.heating;
        color=hot?0xffffb459:0xffffe2ae;
        status=state.getBlock().getName().getString()+(hot?SupplyGuide.local("  ・ 加熱中"):"");
        if(Worktops.burner(Worktops.id(burner.getBlockState())))status+=SupplyGuide.local("  ・ 火力 ")+burner.heatPower+"/3"+(burner.residualTicks>0?SupplyGuide.local("  余熱"):"");
        if(hot||id.equals("oven")||id.equals("rice_cooker")||burner.residualTicks>0)status+=burner.thermal.status(burner);
        if(state.getBlock() instanceof CabinetBlock){
            int slot=CabinetBlock.control(state,hit);
            boolean open=CabinetBlock.open(state);
            if(mc.player.isShiftKeyDown()){
                hint=open?SupplyGuide.local("右：扉を閉める"):SupplyGuide.local("右：扉を開ける");
                return;
            }
            if(!id.equals("oven")){
                boolean cold=id.equals("fridge"),drawer=kitchen.cupboard.drawer();
                if(cold)status+=slot<0?SupplyGuide.local("  上段 −18℃ / 下2段 4℃"):slot<3?SupplyGuide.local("  冷凍 −18℃"):SupplyGuide.local("  冷蔵 4℃");
                if(slot==9)hint=drawer?SupplyGuide.local("空手：引き出しを戻す"):SupplyGuide.local("空手：引き出しを開ける");
                else if(slot>=6&&!cold&&!drawer)hint=SupplyGuide.local("下の取っ手で引き出しを開ける");
                else if(slot>=0){
                    var stack=cold?kitchen.hygiene.stored(slot):kitchen.cupboard.item(slot);
                    status+="  #"+(slot+1)+"  "+(stack.isEmpty()?SupplyGuide.local("空き"):stack.getHoverName().getString()+" ×"+stack.getCount());
                    if(cold&&!stack.isEmpty())status+="  "+Freshness.label(stack);
                    hint=!cold&&!hand.isEmpty()&&!Cupboard.storable(hand)?SupplyGuide.local("食器か調理道具のみ収納できます"):
                        stack.isEmpty()?(cold?SupplyGuide.local("食材を持って収納"):SupplyGuide.local("食器・道具を持って収納")):
                        (cold?SupplyGuide.local("空手：取り出す ・ 塩 / 酢：漬ける"):SupplyGuide.local("空手：取り出す"));
                }else hint=open?SupplyGuide.local("右：扉を閉める"):SupplyGuide.local("右：扉を開ける");
            }else{
                status+=SupplyGuide.local("  設定 ")+kitchen.ovenC+"℃";
                var contents=kitchen.meal();
                if(contents!=null&&!contents.snapshot().parts().isEmpty()){
                    var part=contents.snapshot().parts().getFirst();
                    status+="  "+KitchenScreen.ingredient(part)+SupplyGuide.local(" 表面 ")+Math.round(part.surfaceC())+"℃";
                }
                hint=switch(slot){
                    case 0 -> SupplyGuide.local("右：−10℃");
                    case 1 -> open?SupplyGuide.local("扉を閉めてから加熱"):hot?SupplyGuide.local("右：加熱停止"):SupplyGuide.local("右：加熱開始");
                    case 2 -> SupplyGuide.local("右：＋10℃");
                    case 3 -> SupplyGuide.local("右：入れる / 空手で取り出す  ・  空手Shift＋右で閉める");
                    case 4 -> SupplyGuide.local("右：上火・下火・両面を切り替える");
                    case 5 -> open?SupplyGuide.local("扉を閉めてから加熱"):SupplyGuide.local("空のオーブンで右：予熱を開始 / 停止");
                    default -> open?SupplyGuide.local("右：扉を閉める"):SupplyGuide.local("右：扉を開ける  ・  上のつまみ：− / 加熱 / ＋");
                };
            }
            return;
        }
        if(kitchen.bare){hint=SupplyGuide.local("器を持って右クリック：調理台に置く");return;}
        if(id.equals("sink"))status+="  "+kitchen.hygiene.water()+" / "+Hygiene.CAPACITY+" ml";
        hint=switch(id){
            case "sink" -> hand.is(net.minecraft.world.item.Items.BUCKET)?SupplyGuide.local("右：1,000 ml くみ出す"):
                hand.is(net.minecraft.world.item.Items.GLASS_BOTTLE)?SupplyGuide.local("右：250 ml くみ出す"):
                hand.is(CookingMod.DISH.get())||hand.getItem() instanceof net.minecraft.world.item.BlockItem?
                    SupplyGuide.local("右：空の器・まな板・フライパンを洗う（100 ml）"):SupplyGuide.local("右：給水・洗浄  ・  空バケツか空き瓶で排水");
            case "rack" -> SupplyGuide.local("右クリック：収納  ・  空手で取り出す");
            case "stove" -> SupplyGuide.local("空手：点火 / 消火  ・  Shift＋右：火力変更");
            default -> null;
        };
        if(hint!=null)return;
        var meal=kitchen.meal();
        if(meal==null){status=null;return;}
        int targetCell=food==null?kitchen.cell(hit):food.cell();
        aimed=kitchen;
        focused=food==null?null:food.token();
        if(shown!=meal||shownVersion!=kitchen.version()||cell!=targetCell||!java.util.Objects.equals(focused,detailTarget)){
            detailTarget=focused;
            sliceable=false;
            shown=meal;
            shownVersion=kitchen.version();
            cell=targetCell;
            var snapshot=meal.snapshot();
            if(!Worktops.hidePlate(state))
                details="  "+Component.translatable(Worktops.wareKey(meal.ware())).getString()+"  "+meal.ware().capacityMl+" ml";
            else details=Worktops.burner(id)?"  "+meal.ware().capacityMl+" ml":"";
            if(snapshot.activeMg()>0){
                var target=food==null?KitchenTools.target(meal,cell%32,cell/32):food.token();
                details+="  "+snapshot.activeMg()/1000.+" g";
                if(id.equals("cutting_board"))details+="  ・  "+snapshot.parts().size()+SupplyGuide.local(" 個");
                if(Worktops.pan(id)){
                    long oil=0;double heat=0;
                    for(var part:snapshot.parts())if(Craft59.fryingOil(part)){oil+=part.massMg();heat+=part.massMg()*part.tempC();}
                    if(oil>0)details+=SupplyGuide.local("  油 ")+Math.round(oil/1000.)+"g / "+Math.round(heat/oil)+"℃";
                }
                for(var part:snapshot.parts())if(part.token().equals(target)){
                    boolean dough=part.craft()!=null&&part.craft().blend()!=null;
                    sliceable=!Noodles529.noodle(part)&&!Material58.role(part,"dough");
                    details+="  ・ "+(dough?SupplyGuide.local("生地"):KitchenScreen.ingredient(part))+"  "+Math.round(part.surfaceC())+"℃";
                    if(Noodles529.noodle(part)){
                        var profile=Noodles529.profile(part);
                        details+="  "+profile.type()+" "+Math.round(profile.thickness()*10)/10.+SupplyGuide.local("mm  硬さ ")+Math.round(100*profile.firmness())+"%";
                    }else if(dough){
                        var blend=part.craft().blend();
                        details+=SupplyGuide.local("  加水")+Math.round(100*blend.hydration())+"% ・ "+blend.texture();
                        var stateDough=meal.qualitySurface().doughs.get(target);
                        if(stateDough!=null)details+=SupplyGuide.local(" ・ 弾力")+Math.round(100*stateDough.strength())+"%";
                    }
                    if(part.craft()!=null&&part.craft().coatMg()>0)details+=SupplyGuide.local("  衣 ")+part.craft().coatMg()/1000.+"g";
                    var face=meal.qualitySurface().faces.get(target);
                    if(face!=null)details+=SupplyGuide.local("  焼き色 上")+Math.round(100*face.up())+SupplyGuide.local(" / 下")+Math.round(100*face.down());
                    break;
                }
            }
        }
        status+=details;
        if(hand.is(HandWork.item())||hand.isEmpty()&&mc.player.getOffhandItem().getItem() instanceof KitchenTools){
            placement=HandWork.preview(mc.player,kitchen.root(),hit.getLocation());
            if(placement!=null){
                String label=carried.isEmpty()?Math.floorMod(placement.quarterTurns(),4)*90+"°":carried;
                hint=placement.valid()?SupplyGuide.local("右：ここに置く ・ ")+label:placement.reason();
                return;
            }
        }
        hint=KitchenTimer.hint(kitchen);
        if(!hint.isEmpty())return;
        if(hand.isEmpty()&&(id.equals("mixer")||id.equals("pasta_machine"))){hint=kitchen.machine.hint(kitchen);return;}
        if(id.equals("smokehouse")&&(kitchen.smoker.running()||hand.isEmpty()||hand.is(net.minecraft.tags.ItemTags.LOGS)||hand.is(net.minecraft.tags.ItemTags.PLANKS))){
            hint=kitchen.smoker.hint(kitchen);
            return;
        }
        if(MotionClient.waiting(mc.player,kitchen.getBlockPos())){hint=SupplyGuide.local("調理中…");return;}
        if(sliceable&&food!=null&&(hand.is(KitchenTools.item("santoku"))||hand.is(KitchenTools.item("chef_knife")))
                &&KitchenTools.strokeMode(KitchenTools.workingMode(mc.player,hand))){
            bladeTarget=food.token();
            bladeDegrees=KitchenTools.bladeAngle(mc.player);
            String cut=switch(KitchenTools.workingMode(mc.player,hand)){
                case 4->SupplyGuide.local("押し切り");case 5->SupplyGuide.local("引き切り");case 6->SupplyGuide.local("叩き切り");default->SupplyGuide.local("連続切り");
            };
            hint=(KitchenTools.dual(mc.player)?hands(mc.player):SupplyGuide.local("右長押し：")+cut+SupplyGuide.local(" ・ 横移動で厚さ調整"))+"  "+Math.floorMod(bladeDegrees,180)+"°";
            return;
        }
        if(KitchenTools.dual(mc.player)){hint=hands(mc.player);return;}
        hint=HandWork.hint(mc.player,kitchen);
        if(!hint.isEmpty())return;
        hint=MeasureTools.hint(mc.player,kitchen);
        if(!hint.isEmpty())return;
        hint=meal.dirtyWare().contains(meal.ware())?(id.equals("serving_dish")?SupplyGuide.local("水で洗う  ・  空手で回収"):SupplyGuide.local("水で洗う  ・  空手で側面をShift＋右：器を回収")):help(hand,id,meal);
    }

    private static String hands(net.minecraft.world.entity.player.Player player){
        return SupplyGuide.local("右：")+operation(player.getMainHandItem())+SupplyGuide.local("  ・  Shift＋右：")+operation(player.getOffhandItem());
    }
    private static String operation(ItemStack hand){
        if(Carry.loaded(hand))return CookingEngine.fmt(Carry.heldMg(hand)/1000.)+SupplyGuide.local(" g 移す");
        var task=((KitchenTools)hand.getItem()).task(hand);
        int split=task.indexOf(" / ");
        return split<0?task:task.substring(0,split);
    }

    private static String help(ItemStack hand,String id,CurryModel.Meal meal){
        if(PreparedFoods.ingredient(hand))return SupplyGuide.local("右：調理済みの食材を置く");
        if(Worktops.unloadable(id)&&hand.is(CookingMod.DISH.get())&&
                !hand.getOrDefault(DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).contains("cooking_engine:edible"))
            return SupplyGuide.local("右：空の器にまとめて取り出す");
        var cook=Minecraft.getInstance().player;
        if(hand.is(CookingMod.DISH.get())&&hand.has(DataComponents.CUSTOM_DATA)&&cook.getOffhandItem().is(MeasureTools.item("measuring_cup")))
            return (id.equals("kitchen_table")?SupplyGuide.local("Shift＋右"):SupplyGuide.local("右"))+SupplyGuide.local("：傾けて注ぐ ")+Carry.angle(cook)+SupplyGuide.local("° ・ 上限 ")+CookingEngine.fmt(MeasureTools.amount(cook.getOffhandItem()))+SupplyGuide.local(" g ・ 容量超過でこぼれる");
        if(hand.is(Worktops.block("cutting_board").asItem())&&hand.has(DataComponents.BLOCK_ENTITY_DATA))
            return SupplyGuide.local("右：中身をすべて移す");
        if(id.equals("kitchen_table")&&hand.getItem() instanceof BlockItem item
                &&Worktops.pan(Worktops.id(item.getBlock().defaultBlockState()))&&hand.has(DataComponents.BLOCK_ENTITY_DATA))
            return SupplyGuide.local("右：一品ずつ盛る  ・  Shift＋右：置く");
        if(Carry.continuousPourer(hand)&&cook.getOffhandItem().isEmpty())
            return cook.isUsingItem()?SupplyGuide.local("注ぎ中  ")+Carry.angle(cook)+SupplyGuide.local("° ・ 離して止める"):SupplyGuide.local("Shift＋右長押し：液体を注ぐ");
        if(id.equals("kitchen_table")&&hand.is(CookingMod.DISH.get()))return SupplyGuide.local("右：器を交換  ・  Shift＋右：注ぐ（副手のゴムべらで全量）");
        if(hand.is(CookingMod.DISH.get())&&hand.has(DataComponents.CUSTOM_DATA))
            return SupplyGuide.local("右：注ぐ  ・  副手にゴムべら：残さず移す");
        if((id.equals("kitchen_table")||id.equals("serving_dish"))&&hand.getItem() instanceof PortableMeal)
            return SupplyGuide.local("右：皿に戻す  ・  空中で長押し：食べる");
        if(hand.isEmpty()){
            if(id.equals("serving_dish"))return meal.snapshot().activeMg()==0?SupplyGuide.local("右：器を持つ"):SupplyGuide.local("右：器ごと持つ  ・  上面でShift＋右：料理だけ持つ");
            if(id.equals("kitchen_table")){
                if(Worktops.clearForWare(meal))return Component.translatable("hint.cooking_engine.cycle_ware").getString();
                return SupplyGuide.local("Shift＋右：上面は料理、側面は器ごと持つ");
            }
            if(id.equals("cutting_board"))return SupplyGuide.local("右：まな板ごと持ち上げる  ・  Shift＋右：状態");
            if(Worktops.pan(id))return SupplyGuide.local("右：持ち上げる ・ 下のコンロで点火 ・ Shift＋右：火力変更");
            if(Worktops.burner(id))return SupplyGuide.local("下のコンロで点火 / 消火  ・  Shift＋右：火力変更");
            return (Worktops.independent(id)?SupplyGuide.local("右：点火 / 消火"):SupplyGuide.local("右：料理名"))+SupplyGuide.local("  ・  Shift＋右：状態");
        }
        if(id.equals("cutting_board")&&hand.is(net.minecraft.world.item.Items.PAPER))return SupplyGuide.local("右：生麺を加工用に包む ・ 残りは小分けで回収");
        if(KitchenTools.cloth(hand))return SupplyGuide.local("生地を休ませる ・ 右：20℃ ・ Shift＋右：4℃");
        if(hand.is(KitchenTools.item("chopsticks_cook"))&&Worktops.burner(id)&&meal.snapshot().parts().stream().anyMatch(Noodles529::noodle))
            return SupplyGuide.local("右：")+((KitchenTools)hand.getItem()).task(hand)+SupplyGuide.local(" ・ Shift＋右：麺をほぐす");
        if(hand.is(KitchenTools.item("strainer"))&&Worktops.burner(id)&&!Carry.loaded(hand))
            return SupplyGuide.local("右：麺をすくう ・ 流し台の隣で Shift＋右：湯を捨てる");
        if(hand.getItem() instanceof KitchenTools tool){
            if(Carry.loaded(hand))return SupplyGuide.local("右：")+operation(hand)+SupplyGuide.local(" ・ 移し先を狙う");
            if(hand.is(KitchenTools.item("rolling_pin"))&&KitchenTools.mode(hand)==2)
                return SupplyGuide.local("副手に羊毛かカーペット ・ 右：20℃ ・ Shift＋右：4℃");
            return SupplyGuide.local("右：")+tool.task(hand)+SupplyGuide.local("  ・  空中で右：作業変更");
        }
        if(hand.is(CookingMod.BOOK.get()))return SupplyGuide.local("右：料理手帖を開く");
        String food=Ingredients.id(hand);
        if(food==null)return SupplyGuide.local("食材か道具を持って右クリック");
        if(KitchenEntity.wholeEgg(hand,food)&&!KitchenEntity.measuring(Minecraft.getInstance().player,food))
            return SupplyGuide.local("右：卵を入れる ・ Shift＋右：割り入れる");
        if(KitchenEntity.measuring(Minecraft.getInstance().player,food)){
            long mg=0;
            for(var part:meal.snapshot().parts())
                if(part.inputs().size()==1&&food.equals(part.inputs().getFirst()))mg+=part.massMg();
            return SupplyGuide.local("計量 ・ ")+SupplyGuide.food(food)+" "+mg/1000.+SupplyGuide.local("g 入り ・ 右：1g ・ Shift＋右：10g");
        }
        return SupplyGuide.local("右：食材を加える  ・  側面なら中央に投入");
    }

    @SubscribeEvent
    public static void overlay(RenderGuiEvent.Post event){
        if(status==null)return;
        var mc=Minecraft.getInstance();
        if(mc.screen!=null||mc.options.hideGui||mc.getDebugOverlay().showDebugScreen())return;
        var g=event.getGuiGraphics();
        int next=drawLine(g,status,7,color);
        drawLine(g,hint,next,0xffefefef);
    }
    private static int drawLine(net.minecraft.client.gui.GuiGraphics g,String line,int y,int tint){
        var font=Minecraft.getInstance().font;
        int limit=g.guiWidth()-20;
        while(!line.isEmpty()){
            String row=font.width(line)<=limit?line:font.plainSubstrByWidth(line,limit);
            if(row.isEmpty())break;
            g.fill(4,y-2,font.width(row)+12,y+10,0xa0181715);
            g.drawString(font,row,8,y,tint);
            y+=12;
            if(row.length()==line.length())break;
            line=line.substring(row.length()).stripLeading();
        }
        return y;
    }
}
