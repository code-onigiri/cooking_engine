package cooking.engine;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CookingMod.ID)
@PrefixGameTestTemplate(false)
public final class SupplyGameTests {
    private static ResourceLocation key(String id){return ResourceLocation.fromNamespaceAndPath(CookingMod.ID,id);}
    private static Item item(String id){return BuiltInRegistries.ITEM.get(key(id));}
    @GameTest(template="kitchen")
    public static void ingredientSources(GameTestHelper h){
        var level=h.getLevel();var manager=level.getRecipeManager();var errors=new ArrayList<String>();
        var ids=Supply594.ids();
        h.assertTrue(ids.size()==613&&ids.containsAll(List.of("jp01013","rye_grain","sage_leaf","peppercorn","cumin_powder","turmeric_powder","jp11209")),
            "grain and spice routes missing from the food catalog: "+ids.size());
        var reachable=new HashSet<String>();
        for(String id:ids){
            Item registered=item("food_"+id.toLowerCase(Locale.ROOT));
            h.assertTrue(registered!=Items.AIR,"missing registry item food_"+id.toLowerCase(Locale.ROOT));
            String source=SupplyGuide.direct(id);
            if(source!=null)reachable.add(id);
            else if(!SupplyGuide.batches.containsKey(id)&&!id.equals("salt"))errors.add("no direct source or processing route: "+id);
        }
        for(String id:SupplyGuide.batches.keySet())if(!ids.contains(id))errors.add("batch output absent from supply catalog: "+id);

        var routes=new HashSet<String>();
        for(var batch:SupplyGuide.batches.values()){
            if(!routes.add(batch.output()))errors.add("duplicate batch output "+batch.output());
            if(batch.count()<1)errors.add(batch.output()+" has no yield");
            if(batch.inputs().isEmpty()||batch.inputs().size()>9)errors.add(batch.output()+" has invalid input count");
            if(batch.station()==null&&!Set.of("jp01038","jp01047","jp01149").contains(batch.output()))
                errors.add(batch.output()+" has no in-world station");
            if(Set.of("jp01038","jp01047","jp01149").contains(batch.output())&&batch.station()!=null)
                errors.add(batch.output()+" must remain a manual dough workflow");
            if(batch.output().equals("oil")&&!batch.inputs().equals(List.of("jp05017","jp05017","jp05017")))errors.add("oil batch must use three sesame");
            if(Set.of("tofu","jp04032","jp04033").contains(batch.output())&&!batch.inputs().contains("nigari"))errors.add(batch.output()+" must require nigari");
        }

        for(var route:Map.of("jp01143","rye_grain","jp01122","jp01126","jp17063","peppercorn",
                "jp17070","sage_leaf","cumin_powder","cumin_seed","turmeric_powder","turmeric_root").entrySet()){
            var b=SupplyGuide.batches.get(route.getKey());
            h.assertTrue(b!=null&&b.station()==SupplyGuide.Station.MILL&&b.inputs().contains(route.getValue())
                    &&Farm.source(route.getValue())!=null,"missing seed-to-mill route "+route);
        }

        for(var holder:manager.getRecipes()){
            var id=holder.id();
            var output=holder.value().getResultItem(level.registryAccess());
            var outputId=BuiltInRegistries.ITEM.getKey(output.getItem());
            if(outputId.getNamespace().equals(CookingMod.ID)&&outputId.getPath().startsWith("food_"))
                errors.add("fixed recipe still outputs food: "+id);
            if(id.getNamespace().equals(CookingMod.ID)&&(id.getPath().startsWith("processed_")||id.getPath().equals("salt_from_brine")))
                errors.add("obsolete recipe still loaded: "+id);
        }
        errors.addAll(reachability(level,manager,reachable,ids));
        h.assertTrue(errors.isEmpty(),errors.size()+" supply errors: "+errors.stream().limit(4).toList());
        for(String id:ids)h.assertFalse(SupplyGuide.describe(id).isBlank(),"missing handbook entry: "+id);
        h.succeed();
    }

    private static List<String> reachability(net.minecraft.server.level.ServerLevel level,RecipeManager manager,Set<String> reachable,List<String> ids){
        var errors=new ArrayList<String>();
        Item seawater=item("seawater"),brine=item("brine"),nigari=item("nigari");
        if(seawater==Items.AIR||brine==Items.AIR||nigari==Items.AIR){errors.add("missing seawater/brine/nigari registry item");return errors;}
        reachable.add("seawater");
        ResourceLocation evap=key("seawater_evaporation");
        var evaporate=manager.byKey(evap).orElse(null);
        if(evaporate==null||!(evaporate.value() instanceof AbstractCookingRecipe heat)||!heat.getIngredients().getFirst().test(new ItemStack(seawater))||!heat.getResultItem(level.registryAccess()).is(brine))errors.add("seawater evaporation recipe is missing or mismatched");
        else reachable.add("brine");
        var salt=SupplyGuide.batches.get("salt");
        if(salt==null||!salt.inputs().equals(List.of("brine"))||salt.station()!=SupplyGuide.Station.BATCH_KETTLE)
            errors.add("salt crystallization must use brine in the batch kettle");
        else reachable.add("nigari");
        var graph=new LinkedHashMap<String,List<String>>();
        for(var batch:SupplyGuide.batches.values())graph.put(batch.output(),batch.inputs());
        var active=new LinkedHashSet<String>();var done=new HashSet<String>();
        for(String id:graph.keySet())cycle(id,graph,active,done,errors);
        boolean changed;
        do{
            changed=false;
            for(var entry:graph.entrySet())if(!reachable.contains(entry.getKey())&&reachable.containsAll(entry.getValue()))changed|=reachable.add(entry.getKey());
        }while(changed);
        for(String id:ids)if(!reachable.contains(id))errors.add("unreachable ingredient: "+id+" via "+graph.getOrDefault(id,List.of()));
        return errors;
    }
    private static void cycle(String id,Map<String,List<String>> graph,Set<String> active,Set<String> done,List<String> errors){
        if(done.contains(id))return;
        if(!active.add(id)){errors.add("ingredient dependency cycle: "+active+" -> "+id);return;}
        for(String input:graph.getOrDefault(id,List.of()))if(graph.containsKey(input))cycle(input,graph,active,done,errors);
        active.remove(id);done.add(id);
    }
}
