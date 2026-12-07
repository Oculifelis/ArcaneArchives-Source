package com.aranaira.arcanearchives;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Clicking is handled by the menu. Inventory helpers must never move its preview stack. */
public final class ArchiveDisplaySlot extends Slot {
    private final boolean active;
    public ArchiveDisplaySlot(Container container, int index, int x, int y) {
        this(container, index, x, y, true);
    }
    public ArchiveDisplaySlot(Container container, int index, int x, int y, boolean active) {
        super(container, index, x, y);
        this.active = active;
    }
    @Override public boolean isActive() {
        return active;
    }
    @Override public boolean mayPlace(ItemStack stack) { return false; }
    @Override public boolean mayPickup(Player player) { return false; }
}
