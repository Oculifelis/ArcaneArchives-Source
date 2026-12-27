package com.aranaira.arcanearchives;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Version-specific serialization lives here, never in the routing algorithm. */
public final class StackData {
    public static CompoundTag save(ItemStack stack, Level level) { return stack.save(new CompoundTag()); }
    /** Empty when the saved item cannot be read. One bad stack never stops the rest from loading. */
    public static ItemStack load(CompoundTag tag, Level level) {
        ItemStack stack = ItemStack.of(tag);
        if (stack.isEmpty()) UnreadStacks.report(tag, "");
        return stack;
    }
    public static CompoundTag data(ItemStack stack) { return stack.getTag() == null ? new CompoundTag() : stack.getTag().copy(); }
    public static void data(ItemStack stack, CompoundTag tag) { stack.setTag(tag); }
    public static String customName(ItemStack stack){return stack.hasCustomHoverName()?stack.getHoverName().getString():"";}
}
