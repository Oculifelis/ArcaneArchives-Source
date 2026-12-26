package com.aranaira.arcanearchives;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Gem charges, Orderstone changes and Munchstone foods from datapacks. A bad entry is logged and skipped. */
public final class ArchiveData {
    public record Recharge(ResourceLocation id,boolean tag,int count,int perItem,boolean full,Item returns){
        public boolean matches(ItemStack stack){
            return !stack.isEmpty()&&(tag?stack.is(TagKey.create(Registries.ITEM,id)):BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id));
        }
    }
    public record Gem(int charge,int upgraded,Recharge recharge){}
    public record Change(Block to,int cost,List<String> keep,Map<String,String> set){}
    private record Food(ResourceLocation id,boolean tag,int value){
        boolean matches(BlockState state){return tag?state.is(TagKey.create(Registries.BLOCK,id)):BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id);}
    }
    private static final int FILE_LIMIT=1048576,MAX_CHARGE=1000000;
    private static final String DEFAULTS="/defaults.json";
    private static volatile Map<String,Gem> gems=Map.of(),shown=Map.of();
    private static volatile Map<Block,Change> changes=Map.of();
    private static volatile List<Food> packFoods=List.of(),baseFoods=List.of();

    private static boolean serverThread(){var server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();return server!=null&&server.isSameThread();}
    /** The server uses its datapacks. A client shows what the server sent. */
    public static int maximum(String gem,boolean upgraded){
        var entry=(serverThread()?gems:shown).get(gem);
        if(entry!=null)return upgraded?entry.upgraded():entry.charge();
        var fallback=GemDefinitions.ALL.get(gem);return upgraded?fallback.upgraded():fallback.normal();
    }
    public static Recharge recharge(String gem){var entry=gems.get(gem);return entry==null?null:entry.recharge();}
    public static Change change(BlockState state){return changes.get(state.getBlock());}
    /** The result of an Orderstone change, or the same state when there is nothing left to do. */
    public static BlockState apply(Change change,BlockState state){
        var next=state.is(change.to())?state:change.to().defaultBlockState();
        for(String name:change.keep()){var property=next.getBlock().getStateDefinition().getProperty(name);if(property!=null&&state.hasProperty(property))next=copy(state,next,property);}
        for(var entry:change.set().entrySet())next=with(next,entry.getKey(),entry.getValue());
        return next;
    }
    private static <T extends Comparable<T>> BlockState copy(BlockState from,BlockState to,Property<T> property){return to.setValue(property,from.getValue(property));}
    private static BlockState with(BlockState state,String name,String value){
        var property=state.getBlock().getStateDefinition().getProperty(name);
        if(property==null)throw new IllegalArgumentException("no block property "+name);
        return with(state,property,value);
    }
    private static <T extends Comparable<T>> BlockState with(BlockState state,Property<T> property,String value){
        return state.setValue(property,property.getValue(value).orElseThrow(()->new IllegalArgumentException("bad value "+value+" for "+property.getName())));
    }
    /** Added files win over the built-in list. Null means no file names the block. */
    static Integer packFood(BlockState state){return food(packFoods,state);}
    static Integer baseFood(BlockState state){return food(baseFoods,state);}
    private static Integer food(List<Food> foods,BlockState state){for(var food:foods)if(food.matches(state))return food.value();return null;}

    public static void reload(MinecraftServer server){
        if(!ArchiveModules.ARSENAL)return;
        var loadedGems=new HashMap<String,Gem>();
        GemDefinitions.ALL.forEach((name,gem)->loadedGems.put(name,new Gem(gem.normal(),gem.upgraded(),null)));
        files(server,"gem_charge",(id,json)->{
            for(var entry:object(json,"gems").entrySet())guard(id,entry.getKey(),()->{
                var old=loadedGems.get(entry.getKey());if(old==null)throw new IllegalArgumentException("unknown gem");
                loadedGems.put(entry.getKey(),gem(old,entry.getValue().getAsJsonObject()));
            });
        });
        var loadedChanges=new HashMap<Block,Change>();
        files(server,"orderstone",(id,json)->{
            int at=0;for(var element:array(json,"changes")){String name="change "+at++;guard(id,name,()->{
                var spec=element.getAsJsonObject();var from=block(text(spec,"from"),spec);if(from==null)return;
                if(spec.has("disabled")&&spec.get("disabled").getAsBoolean()){loadedChanges.remove(from);return;}
                var to=block(text(spec,"to"),spec);if(to==null)return;
                var keep=new ArrayList<String>();if(spec.has("keep"))spec.getAsJsonArray("keep").forEach(value->keep.add(value.getAsString()));
                var set=new LinkedHashMap<String,String>();if(spec.has("set"))spec.getAsJsonObject("set").entrySet().forEach(value->set.put(value.getKey(),value.getValue().getAsString()));
                var change=new Change(to,number(spec,"cost",1,0,MAX_CHARGE),List.copyOf(keep),set);
                apply(change,from.defaultBlockState());loadedChanges.put(from,change);
            });}
        });
        var added=new ArrayList<Food>();var base=new ArrayList<Food>();
        files(server,"munchstone",(id,json)->{
            var target=id.getNamespace().equals(AA.ID)&&id.getPath().endsWith("munchstone"+DEFAULTS)?base:added;
            int at=0;for(var element:array(json,"foods")){String name="food "+at++;guard(id,name,()->{
                var spec=element.getAsJsonObject();String block=text(spec,"block");boolean tag=block.startsWith("#");
                if(!tag&&block(block,spec)==null)return;
                target.add(new Food(id(tag?block.substring(1):block),tag,number(spec,"food",-1,0,1000)));
            });}
        });
        gems=Map.copyOf(loadedGems);changes=Map.copyOf(loadedChanges);packFoods=List.copyOf(added);baseFoods=List.copyOf(base);
    }
    private static Gem gem(Gem old,JsonObject spec){
        var recharge=old.recharge();
        if(spec.has("recharge")){
            if(spec.get("recharge").isJsonNull())recharge=null;else{
                var fuel=spec.getAsJsonObject("recharge");String item=text(fuel,"item");boolean tag=item.startsWith("#");
                if(!tag)item(item);
                boolean full=fuel.has("full")&&fuel.get("full").getAsBoolean();
                recharge=new Recharge(id(tag?item.substring(1):item),tag,number(fuel,"count",1,1,64),full?0:number(fuel,"charge_per_item",-1,1,MAX_CHARGE),full,
                        fuel.has("returns")?item(text(fuel,"returns")):null);
            }
        }
        return new Gem(number(spec,"charge",old.charge(),1,MAX_CHARGE),number(spec,"upgraded_charge",old.upgraded(),1,MAX_CHARGE),recharge);
    }

    /** Reads the winning copy of every file in a folder, the built-in one first and the rest by name. */
    private static void files(MinecraftServer server,String folder,BiConsumer<ResourceLocation,JsonObject> reader){
        var found=server.getResourceManager().listResources(folder,id->id.getPath().endsWith(".json"));
        var ids=new ArrayList<>(found.keySet());String first=AA.ID+":"+folder+DEFAULTS;
        ids.sort(Comparator.comparing((ResourceLocation id)->!id.toString().equals(first)).thenComparing(ResourceLocation::toString));
        for(var id:ids)guard(id,"file",()->{
            byte[] bytes;
            try(var input=found.get(id).open()){bytes=input.readNBytes(FILE_LIMIT+1);}
            catch(java.io.IOException failure){throw new IllegalArgumentException("unreadable",failure);}
            if(bytes.length>FILE_LIMIT)throw new IllegalArgumentException("larger than 1 MiB");
            reader.accept(id,JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject());
        });
    }
    private static void guard(ResourceLocation file,String entry,Runnable read){
        try{read.run();}catch(RuntimeException problem){com.mojang.logging.LogUtils.getLogger().warn("Skipped {} in {}: {}",entry,file,problem.toString());}
    }
    private static JsonObject object(JsonObject json,String key){if(!json.has(key))throw new IllegalArgumentException("missing "+key);return json.getAsJsonObject(key);}
    private static JsonArray array(JsonObject json,String key){if(!json.has(key))throw new IllegalArgumentException("missing "+key);return json.getAsJsonArray(key);}
    private static String text(JsonObject json,String key){if(!json.has(key))throw new IllegalArgumentException("missing "+key);return json.get(key).getAsString();}
    private static int number(JsonObject json,String key,int fallback,int low,int high){
        double value=json.has(key)?json.get(key).getAsDouble():fallback;
        if(value!=Math.rint(value)||value<low||value>high)throw new IllegalArgumentException(key+" must be a whole number from "+low+" to "+high);
        return (int)value;
    }
    private static ResourceLocation id(String value){var id=ResourceLocation.tryParse(value);if(id==null)throw new IllegalArgumentException("bad id "+value);return id;}
    private static Item item(String value){
        var id=id(value);if(!BuiltInRegistries.ITEM.containsKey(id))throw new IllegalArgumentException("unknown item "+value);
        return BuiltInRegistries.ITEM.get(id);
    }
    /** Null for a block marked optional that this game does not have. */
    private static Block block(String value,JsonObject spec){
        var id=id(value);if(BuiltInRegistries.BLOCK.containsKey(id))return BuiltInRegistries.BLOCK.get(id);
        if(spec.has("optional")&&spec.get("optional").getAsBoolean())return null;
        throw new IllegalArgumentException("unknown block "+value);
    }

    public static void sync(ServerPlayer player){if(ArchiveModules.ARSENAL)ArchiveNetwork.view(player,charges());}
    /** What a client is told about the gems. */
    public static CompoundTag charges(){
        var tag=new CompoundTag();tag.putString("Kind","gem_charges");var list=new ListTag();
        gems.forEach((name,gem)->{var entry=new CompoundTag();entry.putString("Gem",name);entry.putInt("Charge",gem.charge());entry.putInt("Upgraded",gem.upgraded());list.add(entry);});
        tag.put("Gems",list);return tag;
    }
    /** Charges sent by the server, or null after leaving it. */
    public static void show(CompoundTag tag){
        if(tag==null){shown=Map.of();return;}
        var received=new HashMap<String,Gem>();var list=tag.getList("Gems",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++){var entry=list.getCompound(i);received.put(entry.getString("Gem"),new Gem(Math.max(1,entry.getInt("Charge")),Math.max(1,entry.getInt("Upgraded")),null));}
        shown=Map.copyOf(received);
    }
}
