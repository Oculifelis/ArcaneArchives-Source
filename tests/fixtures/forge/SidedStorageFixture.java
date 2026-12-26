package com.aranaira.arcanearchives.testing.data;

import com.aranaira.arcanearchives.AA;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemStackHandler;

@Mod.EventBusSubscriber(modid = AA.ID)
public final class SidedStorageFixture {
    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<BlockEntity> event) {
        if (!(event.getObject() instanceof SignBlockEntity)) return;
        var inventory = LazyOptional.of(() -> new ItemStackHandler(1));
        event.addListener(inventory::invalidate);
        event.addCapability(AA.id("test_sided_storage"), new ICapabilityProvider() {
            @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction face) {
                return cap == ForgeCapabilities.ITEM_HANDLER && face != Direction.WEST
                        ? inventory.cast() : LazyOptional.empty();
            }
        });
    }
}
