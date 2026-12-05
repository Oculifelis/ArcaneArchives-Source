package com.aranaira.arcanearchives.legacy;
import net.minecraft.world.item.ItemStack;
public final class ItemHandlerHelper {
    private ItemHandlerHelper(){}
    /** Fills matching stacks first, then empty slots. */
    public static ItemStack insertItemStacked(IItemHandler h,ItemStack stack,boolean simulate){
        if(stack.isEmpty())return stack;
        ItemStack rest=stack;
        for(int i=0;i<h.getSlots()&&!rest.isEmpty();i++)if(ItemStack.isSameItemSameComponents(h.getStackInSlot(i),rest))rest=h.insertItem(i,rest,simulate);
        for(int i=0;i<h.getSlots()&&!rest.isEmpty();i++)if(h.getStackInSlot(i).isEmpty())rest=h.insertItem(i,rest,simulate);
        return rest;
    }
}
