package com.aranaira.arcanearchives;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
public final class GemcutterRecipes {
    public static final class Requirement {
        private final String id;private final boolean tag;private final int count;
        private final java.util.function.Predicate<ItemStack> predicate;private final List<ItemStack> examples;
        public Requirement(String id,boolean tag,int count){this(id,tag,count,null,List.of());}
        public Requirement(String id,boolean tag,int count,java.util.function.Predicate<ItemStack> predicate,List<ItemStack> examples){
            if(count<1||count>1000000)throw new IllegalArgumentException("Ingredient count outside1..1000000");
            this.id=id;this.tag=tag;this.count=count;this.predicate=predicate;this.examples=examples.stream().map(ItemStack::copy).toList();
        }
        public String id(){return id;}public boolean tag(){return tag;}public int count(){return count;}
        public boolean test(ItemStack s){return !s.isEmpty()&&(predicate!=null?predicate.test(s):tag?s.is(TagKey.create(Registries.ITEM,ResourceLocation.parse(id))):BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(id));}
        public List<ItemStack> examples(){return predicate!=null||!examples.isEmpty()?examples.stream().map(ItemStack::copy).toList():java.util.stream.StreamSupport.stream(BuiltInRegistries.ITEM.spliterator(),false).map(ItemStack::new).filter(this::test).toList();}
    }
    public static final class Recipe {
        private final String id,output;private final int count;private final boolean creator;private final List<Requirement> ingredients;private final ItemStack prototype;
        public Recipe(String id,String output,int count,boolean creator,List<Requirement> ingredients){this(id,output,count,creator,ingredients,ItemStack.EMPTY);}
        public Recipe(String id,String output,int count,boolean creator,List<Requirement> ingredients,ItemStack prototype){
            if(count<1||count>64||ingredients.size()>18)throw new IllegalArgumentException("Recipe needs at most18 ingredients and1..64 output items");
            this.id=id;this.output=output;this.count=count;this.creator=creator;this.ingredients=List.copyOf(ingredients);this.prototype=prototype.copy();
        }
        public String id(){return id;}public String output(){return output;}public int count(){return count;}public boolean creator(){return creator;}public List<Requirement> ingredients(){return ingredients;}
        public ItemStack result(){return prototype.isEmpty()?new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(output.contains(":")?output:AA.ID+":"+output)),count):prototype.copyWithCount(count);}
    }
    /** Preserve recovered outputs that already exceed their item's native stack size. */
    public static boolean legacyOutput(Recipe recipe){
        return ALL.stream().anyMatch(original->ArchiveRecipes.key(original.id()).equals(ArchiveRecipes.key(recipe.id()))
                &&original.count()==recipe.count()&&original.creator()==recipe.creator()
                &&ItemStack.isSameItemSameComponents(original.result(),recipe.result()));
    }
    /** Fallback display catalogue; the server reads the effective resource pack instead. */
    public static final List<Recipe> ALL=defaults();
    private static List<Recipe> defaults(){
        try(var stream=GemcutterRecipes.class.getResourceAsStream("/data/arcanearchives/gemcutting/defaults.json")){
            if(stream==null)throw new IllegalStateException("Missing Gemcutter defaults");
            var document=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var recipes=new ArrayList<Recipe>();
            for(var value:document.getAsJsonArray("recipes")){
                var entry=value.getAsJsonObject();if(ArchiveRecipeConfig.usesOmitted(entry))continue;var output=entry.getAsJsonObject("output");var inputs=new ArrayList<Requirement>();
                for(var ingredient:entry.getAsJsonArray("inputs")){
                    var spec=ingredient.getAsJsonObject();boolean tag=spec.has("tag");
                    inputs.add(new Requirement(spec.get(tag?"tag":"item").getAsString(),tag,spec.has("count")?spec.get("count").getAsInt():1));
                }
                recipes.add(new Recipe(entry.get("name").getAsString(),output.get("item").getAsString(),output.has("count")?output.get("count").getAsInt():1,entry.has("creator")&&entry.get("creator").getAsBoolean(),inputs));
            }
            return List.copyOf(recipes);
        }catch(java.io.IOException error){throw new IllegalStateException("Could not read Gemcutter defaults",error);}
    }
}
