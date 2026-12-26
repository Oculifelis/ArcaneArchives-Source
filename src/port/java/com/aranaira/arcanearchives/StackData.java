package com.aranaira.arcanearchives;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
public final class StackData {
    public static CompoundTag save(ItemStack s,Level l){return save(s,l.registryAccess());}
    public static CompoundTag save(ItemStack s,HolderLookup.Provider r){
        if(s.isEmpty())return new CompoundTag();
        return ItemStack.CODEC.encodeStart(r.createSerializationContext(NbtOps.INSTANCE),s)
                .resultOrPartial(error->System.getLogger("ArcaneArchives").log(System.Logger.Level.WARNING,"Could not save "+s+": "+error))
                .map(tag->tag instanceof CompoundTag saved?saved:null).orElseGet(CompoundTag::new);
    }
    public static ItemStack load(CompoundTag t,Level l){return load(t,l.registryAccess());}
    /** Empty when the saved item cannot be read. One bad stack never stops the rest from loading. */
    public static ItemStack load(CompoundTag t,HolderLookup.Provider r){
        if(t.isEmpty())return ItemStack.EMPTY;
        return ItemStack.CODEC.parse(r.createSerializationContext(NbtOps.INSTANCE),t).resultOrPartial(error->UnreadStacks.report(t,error)).orElse(ItemStack.EMPTY);
    }
    public static CompoundTag data(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    public static void data(ItemStack s,CompoundTag t){s.set(DataComponents.CUSTOM_DATA,CustomData.of(t));}
    public static String customName(ItemStack s){var name=s.get(DataComponents.CUSTOM_NAME);return name==null?"":name.getString();}
}
