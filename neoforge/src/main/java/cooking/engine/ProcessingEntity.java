package cooking.engine;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Hand-tool primary processing on worktops. Batch stations remain separate whole-item equipment. */
final class ProcessingEntity {
    private ProcessingEntity() {}
    static void register(){NeoForge.EVENT_BUS.addListener(ProcessingEntity::rightClick);}

    private record Action(String command,boolean nigari,String motion) {}
    private static String key(CookingEngine.Part p){return p.inputs().isEmpty()?"":p.inputs().getFirst();}
    private static CookingEngine.Part find(List<CookingEngine.Part> parts,String except,Predicate<String> test){
        for(var p:parts)if(!p.token().equals(except)&&!p.inputs().isEmpty()&&test.test(p.inputs().getFirst()))return p;
        return null;
    }
    private static boolean flour(String id){
        return switch(id){case "flour","wheat","jp01015","jp01016","jp01018","jp01019","semolina" -> true;default -> false;};
    }
    private static boolean acid(String id){return CookingEngine.hasRole(id,"vinegar")||id.equals("jp07156");}
    private static boolean milk(CookingEngine.Part p){return !p.inputs().isEmpty()&&CookingEngine.hasRole(p.inputs().getFirst(),"milk");}
    private static boolean cookedBean(String id){
        return switch(id){case "jp04024","jp04028","jp04081","jp04105","jp04106" -> true;default -> false;};
    }

    private static Action action(KitchenEntity kitchen,String tool,String token,ItemStack offhand){
        var meal=kitchen.meal();
        if(meal==null||meal.snapshot().activeMg()==0)return null;
        var parts=meal.snapshot().parts();
        CookingEngine.Part target=null;
        for(var p:parts)if(p.token().equals(token)){target=p;break;}
        if(target==null)return null;
        String id=key(target);
        switch(tool){
            case "mortar","pestle" -> {
                if(switch(id){
                    case "jp01012","jp01013","jp01014","jp01126","jp01131","barley_grain","oat_grain","rye_grain",
                         "peppercorn","thyme_sprig","sage_leaf","sansho_berry","turmeric_root","cumin_seed" -> true;
                    default -> false;
                })
                    return new Action("process "+token+" mill",false,"knead");
                if(switch(id){case "jp01080","jp01102","jp01153","jp01181","jp01182","jp01081","jp01103","jp01082","jp01104" -> true;default -> false;})
                    return new Action("process "+token+" polish",false,"knead");
                if(id.equals("jp05017")||id.equals("jp05018"))return new Action("process "+token+" oil",false,"knead");
                var water=find(parts,token,"water"::equals);
                if(target.product().equals("soaked"))
                    return water==null?new Action("process "+token+" boil",false,"stir"):
                        new Action("process "+token+","+water.token()+" grind",false,"stir");
                if(id.equals("jp04023")&&water!=null)
                    return new Action("process "+token+","+water.token()+" soak",false,"knead");
            }
            case "strainer" -> {
                if(flour(id)&&(target.product().isEmpty()||target.product().equals(CookingEngine.role(id))))
                    return new Action("process "+token+" sift",false,"stir");
                if(id.equals("jp13033"))return new Action("process "+token+" cheese",false,"scoop");
                if(id.equals("jp04052")&&offhand.is(Brine.NIGARI.get()))
                    return new Action("process "+token+" tofu",true,"scoop");
            }
            case "small_ladle","ladle","large_ladle" -> {
                if(milk(target))return new Action("process "+token+" cream",false,"scoop");
            }
            case "whisk" -> {
                if(!id.isEmpty()&&CookingEngine.hasRole(id,"cream")){
                    var seasoning=find(parts,token,k->CookingEngine.hasRole(k,"salt")||k.equals("salt"));
                    return new Action("process "+token+(seasoning==null?"":","+seasoning.token())+" butter",false,"stir");
                }
                var sour=find(parts,token,ProcessingEntity::acid);
                if(milk(target)&&sour!=null)
                    return new Action("process "+token+","+sour.token()+" curd",false,"stir");
                var oil=find(parts,token,k->CookingEngine.hasRole(k,"oil"));
                if((CookingEngine.hasRole(id,"egg")||CookingEngine.hasRole(id,"yolk"))&&oil!=null&&sour!=null)
                    return new Action("process "+token+","+oil.token()+","+sour.token()+" mayo",false,"stir");
                if(cookedBean(id)){
                    var wheat=find(parts,token,k->switch(k){
                        case "jp01012","jp01013","jp01014","flour","wheat","jp01015","jp01018","semolina" -> true;
                        default -> false;
                    });
                    var koji=find(parts,token,"jp01116"::equals);
                    var salt=find(parts,token,k->CookingEngine.hasRole(k,"salt")||k.equals("salt"));
                    if(wheat!=null&&koji!=null&&salt!=null)
                        return new Action("process "+token+","+wheat.token()+","+koji.token()+","+salt.token()+" shoyu",false,"stir");
                }
            }
            case "rubber_spatula" -> {
                var salt=find(parts,token,k->CookingEngine.hasRole(k,"salt")||k.equals("salt"));
                if(salt!=null&&cookedBean(id)){
                    var koji=find(parts,token,"jp01116"::equals);
                    if(koji!=null)return new Action("process "+token+","+koji.token()+","+salt.token()+" miso",false,"knead");
                }
                if(salt!=null&&switch(id){case "pork","jp11123","jp11127","ham","jp11154","belly" -> true;default -> false;})
                    return new Action("process "+token+","+salt.token()+" ham",false,"knead");
            }
        }
        return null;
    }

    private static void rightClick(PlayerInteractEvent.RightClickBlock event){
        if(event.getHand()!=InteractionHand.MAIN_HAND)return;
        if(!(event.getLevel().getBlockEntity(event.getPos()) instanceof KitchenEntity root))return;
        var stack=event.getItemStack();
        if(!Worktops.hasFood(root.getBlockState())||root.getBlockState().getBlock() instanceof CabinetBlock)return;
        boolean top=event.getFace()==Direction.UP;
        if(!top&&(!event.getFace().getAxis().isHorizontal()||!Worktops.burner(Worktops.id(root.getBlockState()))))return;
        String ingredient=Ingredients.id(stack);
        if(event.getEntity().isShiftKeyDown()&&ingredient!=null&&(KitchenEntity.measuring(event.getEntity(),ingredient)
                ||KitchenEntity.wholeEgg(stack,ingredient))){
            event.setUseBlock(net.neoforged.neoforge.common.util.TriState.TRUE);
            return;
        }
        if(!top)return;
        String tool=KitchenTools.id(stack);
        if(tool.equals("whisk")&&KitchenTools.mode(stack)==3&&!event.getEntity().isShiftKeyDown())return;
        boolean cloth=tool.isEmpty()&&KitchenTools.cloth(stack);
        if(!cloth&&(tool.isEmpty()||Carry.loaded(stack)||!switch(tool){
            case "mortar","pestle","strainer","small_ladle","ladle","large_ladle","whisk","rubber_spatula" -> true;
            default -> false;
        }))return;
        var point=event.getHitVec().getLocation();
        var food=FoodHit.at(root,point);
        var kitchen=food==null?DishLayout.pick(root,point):food.dish();
        if(kitchen==null||kitchen.meal()==null)return;
        int local=food==null?kitchen.cell(point):food.cell();
        String token=food==null?KitchenTools.target(kitchen.meal(),local&31,local>>5&31):food.token();
        if(token.isEmpty())return;
        if(cloth){
            boolean dough=kitchen.meal().snapshot().parts().stream().anyMatch(p->p.token().equals(token)&&Material58.role(p,"dough"));
            if(!dough)return;
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            event.setCanceled(true);
            if(!event.getLevel().isClientSide)KitchenTools.restWithCloth(kitchen,event.getEntity(),point);
            return;
        }
        var action=action(kitchen,tool,token,event.getEntity().getOffhandItem());
        if(action==null)return;
        var level=event.getLevel();
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
        if(level.isClientSide)return;
        var player=event.getEntity();
        if(!kitchen.allowed(player)||!kitchen.perform(player,kitchen.version(),action.command()))return;
        if(action.nigari()&&!player.isCreative())player.getOffhandItem().shrink(1);
        player.getCooldowns().addCooldown(stack.getItem(),12);
        Hygiene.soil(stack);
        KitchenMotion.play(player,kitchen,action.motion(),local);
    }
}
