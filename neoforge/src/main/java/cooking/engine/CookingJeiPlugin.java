package cooking.engine;

import java.util.LinkedHashSet;
import java.util.EnumMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;

import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.core.component.DataComponents;
import cooking.engine.SupplyGuide.Batch;
import cooking.engine.SupplyGuide.DoughFormula;
import cooking.engine.SupplyGuide.Station;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class CookingJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID=ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"jei_plugin");

    @Override public ResourceLocation getPluginUid(){return UID;}

    private static final RecipeType<Example> MEALS=RecipeType.create(CookingMod.ID,"meals",Example.class);
    private static final RecipeType<DoughFormula> DOUGH=RecipeType.create(CookingMod.ID,"handmade_dough",DoughFormula.class);
    private record Example(int index,String title,ItemStack output,Map<String,Double> inputs,List<Component> steps){}

    private static void addFood(IRecipeSlotBuilder slot,String id){
        var vanilla=Ingredients.vanilla(id);
        if(vanilla!=null)slot.addItemStack(new ItemStack(vanilla));
        if(id.equals("nigari")){slot.addItemStack(new ItemStack(Brine.NIGARI.get()));return;}
        if(id.equals("brine")){slot.addItemStack(new ItemStack(Brine.brine()));return;}
        var sample=Ingredients.sample(id);
        if(!sample.isEmpty())slot.addItemStack(sample);
    }

    @Override public void registerItemSubtypes(ISubtypeRegistration registration){
        var dish=new ISubtypeInterpreter<ItemStack>(){
            @Override public String getSubtypeData(ItemStack stack,UidContext context){
                var name=stack.get(DataComponents.ITEM_NAME);
                if(name==null)return null;
                String text=name.getString();
                int split=text.indexOf(" ・ ");
                return split<0?text:text.substring(split+3);
            }
            @Override public String getLegacyStringSubtypeInfo(ItemStack stack,UidContext context){
                return java.util.Objects.toString(getSubtypeData(stack,context),"");
            }
        };
        registration.registerSubtypeInterpreter(CookingMod.DISH.get(),dish);
        registration.registerSubtypeInterpreter(CookingMod.HAND_FOOD.get(),dish);
    }

    private record Doughs(IDrawable icon) implements IRecipeCategory<DoughFormula>{
        @Override public RecipeType<DoughFormula> getRecipeType(){return DOUGH;}
        @Override public IDrawable getIcon(){return icon;}
        @Override public Component getTitle(){return Component.literal(SupplyGuide.local("手作り生地 ・ 調理台"));}
        @Override public int getWidth(){return 160;}
        @Override public int getHeight(){return 128;}
        @Override public ResourceLocation getRegistryName(DoughFormula formula){
            return ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"handmade_dough/"+formula.output().toLowerCase(java.util.Locale.ROOT));
        }
        @Override public void setRecipe(IRecipeLayoutBuilder layout,DoughFormula formula,IFocusGroup focus){
            int i=0;
            for(var ingredient:formula.ingredients()){
                var slot=layout.addInputSlot(4+27*i,16).setStandardSlotBackground();
                addFood(slot,ingredient.id());
                slot.addRichTooltipCallback((view,tip)->tip.add(Component.literal(SupplyGuide.local("使用量：")+RecipeScreen.grams(ingredient.grams()))));
                i++;
            }
            var output=Ingredients.sample(formula.output());
            layout.addOutputSlot(136,16).setOutputSlotBackground().addItemStack(output)
                .addRichTooltipCallback((view,tip)->{
                    tip.add(Component.literal(SupplyGuide.local("調理台で手作り ・ 幅")+formula.widthMm()+"mm"));
                    formula.steps().forEach(step->tip.add(SupplyGuide.translated(step)));
                });
        }
        @Override public void draw(DoughFormula formula,IRecipeSlotsView slots,GuiGraphics g,double mx,double my){
            var font=Minecraft.getInstance().font;
            g.drawString(font,fit(SupplyGuide.local(formula.title())),2,2,0xff423124,false);
            g.drawString(font,"→",116,20,0xff423124,false);
            for(int i=0;i<formula.ingredients().size();i++)
                g.drawString(font,RecipeScreen.grams(formula.ingredients().get(i).grams()),2+27*i,36,0xff405a50,false);
            g.drawString(font,SupplyGuide.local("副手に計量器、主手に材料で右"),2,50,0xff405a50,false);
            for(int i=0;i<formula.steps().size();i++){
                String text=(i+1)+". "+SupplyGuide.local(formula.steps().get(i));
                g.drawString(font,fit(text),2,63+i*10,0xff423124,false);
            }
            g.drawString(font,SupplyGuide.local("空中で右クリック：道具の作業切替"),2,118,0xff405a50,false);
        }
    }

    private static String fit(String text){
        var font=Minecraft.getInstance().font;
        return font.width(text)>156?font.plainSubstrByWidth(text,144)+"…":text;
    }

    private record Meals(IDrawable icon) implements IRecipeCategory<Example>{
        @Override public RecipeType<Example> getRecipeType(){return MEALS;}
        @Override public IDrawable getIcon(){return icon;}
        @Override public Component getTitle(){return Component.literal(SupplyGuide.local("料理手帖 ・ 調理例"));}
        @Override public int getWidth(){return 160;}
        @Override public int getHeight(){return 126;}
        @Override public ResourceLocation getRegistryName(Example e){
            return ResourceLocation.fromNamespaceAndPath(CookingMod.ID,"meals/"+e.index);
        }
        @Override public void setRecipe(IRecipeLayoutBuilder layout,Example e,IFocusGroup focus){
            int i=0;
            for(var input:e.inputs.entrySet()){
                String id=input.getKey();
                var slot=layout.addInputSlot(2+18*(i%6),16+18*(i/6)).setStandardSlotBackground();
                var vanilla=Ingredients.vanilla(id);
                if(vanilla!=null)slot.addItemStack(new ItemStack(vanilla));
                slot.addItemStack(Ingredients.sample(id));
                slot.addRichTooltipCallback((view,tip)->tip.add(Component.literal(SupplyGuide.local("使用量：")+RecipeScreen.grams(input.getValue()))));
                i++;
            }
            layout.addOutputSlot(137,24).setOutputSlotBackground().addItemStack(e.output)
                    .addRichTooltipCallback((view,tip)->e.steps.forEach(tip::add));
            var hand=new ItemStack(CookingMod.HAND_FOOD.get());
            hand.set(DataComponents.ITEM_NAME,Component.literal(e.title));
            layout.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStack(hand);
        }
        @Override public void draw(Example e,IRecipeSlotsView slots,GuiGraphics g,double mx,double my){
            var font=Minecraft.getInstance().font;
            g.drawString(font,fit(e.title),2,2,0xff423124,false);
            g.drawString(font,"→",114,28,0xff423124,false);
            for(int i=0;i<Math.min(4,e.steps.size());i++){
                String text=e.steps.get(i).getString();
                g.drawString(font,fit(text),2,55+i*11,0xff423124,false);
            }
            g.drawString(font,SupplyGuide.local("完成品にカーソル：全")+e.steps.size()+SupplyGuide.local("工程"),2,102,0xff405a50,false);
            g.drawString(font,fit(SupplyGuide.local("調理台で手帖→立体→作り方")),2,114,0xff405a50,false);
        }
    }


    private static List<Example> meals(){
        var stacks=new ArrayList<ItemStack>();
        PreparedFoods.items(stack->{
            if(stack.is(CookingMod.DISH.get()))stacks.add(stack);
        });
        var meals=new ArrayList<Example>();
        for(var entry:KitchenExamples.MEALS){
            var script=entry.script().replace(';','\n');
            var steps=new ArrayList<Component>();
            for(String line:script.lines().toList()){
                var words=line.split(" +");
                if(words[0].equals("size")||words[0].equals("settle"))continue;
                steps.add(Component.literal((steps.size()+1)+". "+RecipeScreen.instruction(words)));
            }
            meals.add(new Example(meals.size(),SupplyGuide.local(entry.name()),stacks.get(meals.size()),
                RecipeScreen.ingredients(script,0),steps));
        }
        return meals;
    }

    private final EnumMap<Station,RecipeType<Batch>> types=new EnumMap<>(Station.class);
    @Override public void registerCategories(IRecipeCategoryRegistration registration){
        var gui=registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new Meals(gui.createDrawableItemLike(CookingMod.BOOK.get())));
        registration.addRecipeCategories(new Doughs(gui.createDrawableItemLike(KitchenTools.item("rolling_pin"))));
        for(var station:Station.values()){
            var type=RecipeType.create(CookingMod.ID,station.key(),Batch.class);
            types.put(station,type);
            registration.addRecipeCategories(new Category(type,station,gui.createDrawableItemLike(ProcessingBlock.block(station))));
        }
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration){
        types.forEach((station,type)->registration.addRecipeCatalysts(type,ProcessingBlock.block(station)));
        registration.addRecipeCatalysts(MEALS,CookingMod.BOOK.get(),CookingMod.TABLE.get());
        registration.addRecipeCatalysts(DOUGH,CookingMod.TABLE.get(),KitchenTools.item("rolling_pin"),KitchenTools.item("santoku"),KitchenTools.item("chef_knife"),CookingMod.BOOK.get());
        MeasureTools.items(item->registration.addRecipeCatalysts(DOUGH,item));
    }

    private record Category(RecipeType<Batch> type,Station station,IDrawable icon) implements IRecipeCategory<Batch>{
        @Override public RecipeType<Batch> getRecipeType(){return type;}
        @Override public IDrawable getIcon(){return icon;}
        @Override public Component getTitle(){return ProcessingBlock.block(station).getName();}
        @Override public int getWidth(){return 154;}
        @Override public int getHeight(){return 72;}
        @Override public ResourceLocation getRegistryName(Batch b){
            return ResourceLocation.fromNamespaceAndPath(CookingMod.ID,station.key()+"/"+b.output().toLowerCase(java.util.Locale.ROOT));
        }
        @Override public void setRecipe(IRecipeLayoutBuilder layout,Batch b,IFocusGroup focus){
            int i=0;
            for(String id:b.inputs()){
                var slot=layout.addInputSlot(2+18*(i%3),2+18*(i/3)).setStandardSlotBackground();
                addFood(slot,id);
                i++;
            }
            layout.addOutputSlot(108,20).setOutputSlotBackground().addItemStack(new ItemStack(Ingredients.item(b.output()),b.count()));
            if(b.bonus()!=null)layout.addOutputSlot(134,20).setStandardSlotBackground().addItemStack(Ingredients.sample(b.bonus()));
            if(b.output().equals("salt"))layout.addOutputSlot(134,20).setStandardSlotBackground().addItemStack(new ItemStack(Brine.NIGARI.get()));

        }
        @Override public void draw(Batch b,IRecipeSlotsView slots,GuiGraphics g,double mx,double my){
            var font=Minecraft.getInstance().font;
            g.drawString(font,station.seconds+SupplyGuide.local("秒"),65,16,0xff424242,false);
            g.drawString(font,"→",72,30,0xff424242,false);
            g.drawString(font,SupplyGuide.local("順不同 ・ 空手で開始 / 回収"),2,59,0xff424242,false);
        }
    }

    @Override public void registerRecipes(IRecipeRegistration registration){
        registration.addRecipes(MEALS,meals());
        registration.addRecipes(DOUGH,SupplyGuide.DOUGHS);
        types.forEach((station,type)->registration.addRecipes(type,SupplyGuide.batches.values().stream()
                .filter(b->b.station()==station).toList()));
        Brine.items(item->registration.addItemStackInfo(new ItemStack(item),Component.literal(SupplyGuide.describe("salt"))));
        for(String id:Supply594.ids())
            registration.addItemStackInfo(new ItemStack(Ingredients.item(id)),Component.literal(SupplyGuide.describe(id)));
        java.util.function.Consumer<net.minecraft.world.level.ItemLike> info=item->registration.addItemStackInfo(
            item.asItem().getDefaultInstance(),Component.literal(SupplyGuide.toolGuide(item.asItem())));
        CookingMod.tools(info);
        Worktops.items(info);
        for(var station:SupplyGuide.Station.values())
            registration.addItemStackInfo(new ItemStack(ProcessingBlock.block(station)),Component.literal(deviceGuide(station)));
    }

    private static String deviceGuide(SupplyGuide.Station station){
        var examples=new LinkedHashSet<String>();
        int count=0;
        for(var batch:SupplyGuide.batches.values())if(batch.station()==station){
            count++;
            if(examples.size()<4)examples.add(SupplyGuide.name(batch.output()));
        }
        if(station==Station.SMOKE_OVEN)return SupplyGuide.local("通常は食材を投入して空手で開始。空の炉を料理手帖で右クリックすると、乾燥（40秒）・燻製（60秒）・通常を切り替えます。生鮮食材を1個入れ、空手で開始・回収。");
        return SupplyGuide.local(station.label)+SupplyGuide.local("で加工。例：")+String.join("、",examples)+(count>examples.size()?SupplyGuide.local(" ほか")+(count-examples.size())+SupplyGuide.local("品"):"")
            +SupplyGuide.local("\n材料を1個ずつ右クリックで投入し、空手で右クリックして開始。完成後は空手で回収。手帖で仕上がり切替、空手Shift＋右クリックで1個戻す。");
    }
}
