package com.aranaira.arcanearchives;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.*;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;

/**
 * Saved items and fluids that this game cannot read, such as those of a removed mod or a switched off group.
 * Their saved data is kept beside the readable contents and returns to a free slot once it can be read again.
 */
public final class UnreadStacks {
    private static final Set<String> REPORTED=ConcurrentHashMap.newKeySet();
    private final List<CompoundTag> kept=new ArrayList<>();

    /** The id in a saved item or fluid, or an empty text when nothing was saved. */
    public static String id(CompoundTag tag){
        String id=tag.getStringOr("id","");
        if(id.isEmpty())id=tag.getStringOr("FluidName","");
        if(id.isEmpty())id=tag.getCompoundOrEmpty("Fluid").getStringOr("id","");
        return id.equals("minecraft:air")||id.equals("minecraft:empty")?"":id;
    }
    public static boolean unread(CompoundTag tag,ItemStack loaded){return loaded.isEmpty()&&!id(tag).isEmpty();}
    /** Logs each unreadable id once. Filters are read on every pickup. */
    public static void report(CompoundTag tag,String reason){
        String id=id(tag);if(id.isEmpty()||REPORTED.size()>=512||!REPORTED.add(id))return;
        System.getLogger("ArcaneArchives").log(System.Logger.Level.WARNING,"Skipped a saved stack of "+id+" that this game cannot read. The rest of the contents is not affected."+(reason.isEmpty()?"":" "+reason));
    }

    public boolean isEmpty(){return kept.isEmpty();}
    public void begin(ListTag saved){kept.clear();for(int i=0;i<saved.size();i++)kept.add(saved.getCompoundOrEmpty(i).copy());}
    public void keep(CompoundTag saved){kept.add(saved.copy());}
    public void save(CompoundTag into,String key){
        if(kept.isEmpty())return;
        var list=new ListTag();for(var tag:kept)list.add(tag.copy());into.put(key,list);
    }
    /** Reads one saved value. A free place takes back the first kept value that can be read again. */
    public <T> T load(CompoundTag saved,Function<CompoundTag,T> read,Predicate<T> empty){
        T value=read.apply(saved);
        if(!empty.test(value))return value;
        if(!id(saved).isEmpty()){keep(saved);return value;}
        for(var tag:List.copyOf(kept)){
            T back=read.apply(tag);
            if(!empty.test(back)){kept.remove(tag);return back;}
        }
        return value;
    }
    /** Reads a numbered inventory. Kept stacks return to their own slot, or to the first free one. */
    public void loadSlots(CompoundTag tag,List<ItemStack> stacks,Function<CompoundTag,ItemStack> read,Predicate<ItemStack> fits){
        Collections.fill(stacks,ItemStack.EMPTY);
        begin(tag.getListOrEmpty("Unread"));var waiting=List.copyOf(kept);kept.clear();
        var list=tag.getListOrEmpty("Items");
        for(int i=0;i<list.size();i++){
            var entry=list.getCompoundOrEmpty(i);int slot=entry.getIntOr("Slot",0);if(slot<0||slot>=stacks.size())continue;
            var saved=entry.getCompoundOrEmpty("Stack");var stack=read.apply(saved);
            if(!stack.isEmpty()){stack.setCount(Math.max(0,entry.getIntOr("Amount",0)));stacks.set(slot,stack);}
            else if(unread(saved,stack))keep(entry);
        }
        for(var entry:waiting){
            var stack=read.apply(entry.getCompoundOrEmpty("Stack"));int slot=entry.getIntOr("Slot",0);
            if(!stack.isEmpty()&&fits.test(stack)){
                if(slot<0||slot>=stacks.size()||!stacks.get(slot).isEmpty()){slot=0;while(slot<stacks.size()&&!stacks.get(slot).isEmpty())slot++;}
                if(slot<stacks.size()){stack.setCount(Math.max(0,entry.getIntOr("Amount",0)));stacks.set(slot,stack);continue;}
            }
            keep(entry);
        }
    }
}
